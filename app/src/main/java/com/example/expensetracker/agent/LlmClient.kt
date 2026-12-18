package com.example.expensetracker.agent

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class LlmTurnMessage(
    val role: String,
    val text: String = "",
    val toolCall: ToolCall? = null,
    val toolResult: ToolResult? = null
)

interface LlmClient {
    suspend fun decideNextStep(
        userGoal: String,
        history: List<LlmTurnMessage>,
        tools: List<ToolSpec>,
        apiKey: String
    ): LlmDecision
}

/**
 * Calls Google Gemini REST API with native functionDeclarations so the LLM
 * autonomously chooses which app tools to invoke and interprets tool outputs.
 */
class GeminiLlmClient(
    private val model: String = "gemini-2.5-flash"
) : LlmClient {

    override suspend fun decideNextStep(
        userGoal: String,
        history: List<LlmTurnMessage>,
        tools: List<ToolSpec>,
        apiKey: String
    ): LlmDecision = withContext(Dispatchers.IO) {
        val endpoint =
            "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val body = buildRequestJson(userGoal, history, tools)

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }

        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(body.toString())
            }
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val rawResponse = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            if (status !in 200..299) {
                throw IllegalStateException("Gemini HTTP $status: $rawResponse")
            }
            parseGeminiResponse(rawResponse)
        } finally {
            conn.disconnect()
        }
    }

    internal fun buildRequestJson(
        userGoal: String,
        history: List<LlmTurnMessage>,
        tools: List<ToolSpec>
    ): JSONObject {
        val contents = JSONArray()
        contents.put(
            JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(JSONObject().put("text", userGoal)))
        )

        history.forEach { turn ->
            turn.toolCall?.let { call ->
                val argsJson = JSONObject().apply {
                    call.args.forEach { (k, v) -> put(k, v) }
                }
                contents.put(
                    JSONObject()
                        .put("role", "model")
                        .put(
                            "parts",
                            JSONArray().put(
                                JSONObject().put(
                                    "functionCall",
                                    JSONObject().put("name", call.name).put("args", argsJson)
                                )
                            )
                        )
                )
            }
            turn.toolResult?.let { result ->
                contents.put(
                    JSONObject()
                        .put("role", "user")
                        .put(
                            "parts",
                            JSONArray().put(
                                JSONObject().put(
                                    "functionResponse",
                                    JSONObject()
                                        .put("name", result.toolName)
                                        .put("response", JSONObject().put("result", result.output))
                                )
                            )
                        )
                )
            }
        }

        val declarations = JSONArray().apply {
            tools.forEach { spec ->
                val props = JSONObject()
                val required = JSONArray()
                spec.parameters.forEach { param ->
                    props.put(
                        param.name,
                        JSONObject()
                            .put("type", param.type.uppercase(Locale.US))
                            .put("description", param.description)
                    )
                    if (param.required) required.put(param.name)
                }
                val parametersObj = JSONObject()
                    .put("type", "OBJECT")
                    .put("properties", props)
                if (required.length() > 0) parametersObj.put("required", required)

                put(
                    JSONObject()
                        .put("name", spec.name)
                        .put("description", spec.description)
                        .put("parameters", parametersObj)
                )
            }
        }

        val systemInstruction = JSONObject().put(
            "parts",
            JSONArray().put(
                JSONObject().put(
                    "text",
                    "You are an agentic personal finance assistant inside an Android Expense Tracker app (currency: EGP). " +
                        "Use the provided tools to inspect, add, update, delete expenses, adjust monthly budget, " +
                        "open detail screens, or export JSON for the Flutter companion. Always verify state via tools before claiming changes."
                )
            )
        )

        return JSONObject()
            .put("systemInstruction", systemInstruction)
            .put("contents", contents)
            .put("tools", JSONArray().put(JSONObject().put("functionDeclarations", declarations)))
    }

    internal fun parseGeminiResponse(rawJson: String): LlmDecision {
        val root = JSONObject(rawJson)
        val candidates = root.optJSONArray("candidates")
            ?: return LlmDecision.FinalAnswer("No candidates returned", "Unable to reach a model response.")
        val first = candidates.optJSONObject(0)
            ?: return LlmDecision.FinalAnswer("Empty candidate", "Empty model response.")
        val parts = first.optJSONObject("content")?.optJSONArray("parts")
            ?: return LlmDecision.FinalAnswer("Empty parts", "No output parts returned.")

        val textParts = mutableListOf<String>()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            val fnCall = part.optJSONObject("functionCall")
            if (fnCall != null) {
                val name = fnCall.getString("name")
                val argsObj = fnCall.optJSONObject("args") ?: JSONObject()
                val args = buildMap<String, String> {
                    val keys = argsObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        put(key, argsObj.opt(key)?.toString().orEmpty())
                    }
                }
                return LlmDecision.UseTool(
                    thought = textParts.joinToString(" ").ifBlank { "Invoking tool $name" },
                    toolCall = ToolCall(name = name, args = args)
                )
            }
            part.optString("text").takeIf { it.isNotBlank() }?.let { textParts.add(it) }
        }
        val answer = textParts.joinToString("\n").ifBlank { "Completed." }
        return LlmDecision.FinalAnswer(thought = "Synthesized final response", answer = answer)
    }
}

/**
 * Deterministic offline planner that executes the exact same multi-step ToolCall protocol
 * when no Gemini API key is configured or the device is offline.
 */
class LocalFallbackLlmClient : LlmClient {

    override suspend fun decideNextStep(
        userGoal: String,
        history: List<LlmTurnMessage>,
        tools: List<ToolSpec>,
        apiKey: String
    ): LlmDecision {
        val goal = userGoal.trim()
        val lower = goal.lowercase(Locale.US)
        val completedTools = history.mapNotNull { it.toolResult }

        if (completedTools.isEmpty()) {
            return planInitialTool(goal, lower)
        }

        val lastResult = completedTools.last()
        val alreadyCheckedBudget = completedTools.any {
            it.toolName == AgentToolExecutor.TOOL_GET_BUDGET_SUMMARY
        }
        if (!alreadyCheckedBudget &&
            (lastResult.toolName == AgentToolExecutor.TOOL_ADD_EXPENSE ||
                lastResult.toolName == AgentToolExecutor.TOOL_SET_MONTHLY_BUDGET) &&
            (lower.contains("budget") || lower.contains("warn") || lower.contains("check") || lower.contains("summary"))
        ) {
            return LlmDecision.UseTool(
                thought = "Checking updated budget summary after state change",
                toolCall = ToolCall(AgentToolExecutor.TOOL_GET_BUDGET_SUMMARY)
            )
        }

        return LlmDecision.FinalAnswer(
            thought = "Summarizing tool results for the user",
            answer = formatSummary(completedTools)
        )
    }

    private fun planInitialTool(goal: String, lower: String): LlmDecision {
        val idMatch = Regex("#?(\\d+)").find(lower)
        val amountMatch = Regex("(\\d+(?:\\.\\d+)?)").find(lower)

        return when {
            lower.contains("export") || lower.contains("flutter") || lower.contains("json") ->
                LlmDecision.UseTool(
                    "Exporting expenses JSON bundle for Flutter companion",
                    ToolCall(AgentToolExecutor.TOOL_EXPORT_EXPENSES_JSON)
                )

            (lower.contains("open") || lower.contains("detail")) && idMatch != null ->
                LlmDecision.UseTool(
                    "Opening XML detail screen for expense #${idMatch.groupValues[1]}",
                    ToolCall(AgentToolExecutor.TOOL_OPEN_EXPENSE_DETAIL, mapOf("id" to idMatch.groupValues[1]))
                )

            (lower.contains("delete") || lower.contains("remove")) && idMatch != null ->
                LlmDecision.UseTool(
                    "Requesting deletion of expense #${idMatch.groupValues[1]}",
                    ToolCall(AgentToolExecutor.TOOL_DELETE_EXPENSE, mapOf("id" to idMatch.groupValues[1]))
                )

            (lower.contains("set") || lower.contains("change") || lower.contains("update")) &&
                lower.contains("budget") && amountMatch != null ->
                LlmDecision.UseTool(
                    "Updating monthly budget target",
                    ToolCall(AgentToolExecutor.TOOL_SET_MONTHLY_BUDGET, mapOf("budget" to amountMatch.groupValues[1]))
                )

            (lower.contains("add") || lower.contains("log") || lower.contains("spent") || lower.contains("paid")) &&
                amountMatch != null -> {
                val amount = amountMatch.groupValues[1]
                val category = inferCategory(lower)
                val title = inferTitle(goal, amount, category)
                LlmDecision.UseTool(
                    "Logging new $category expense ($amount EGP)",
                    ToolCall(
                        AgentToolExecutor.TOOL_ADD_EXPENSE,
                        mapOf("title" to title, "amount" to amount, "category" to category, "note" to "Added by AI Agent")
                    )
                )
            }

            lower.contains("list") || lower.contains("show") || lower.contains("find") || lower.contains("search") -> {
                val matchedCat = listOf("Food", "Transport", "Study", "Shopping", "Other")
                    .firstOrNull { lower.contains(it.lowercase(Locale.US)) }
                val args = if (matchedCat != null) mapOf("category" to matchedCat) else emptyMap()
                LlmDecision.UseTool("Fetching matching expenses from Room", ToolCall(AgentToolExecutor.TOOL_GET_EXPENSES, args))
            }

            else ->
                LlmDecision.UseTool(
                    "Inspecting live spending and monthly budget summary",
                    ToolCall(AgentToolExecutor.TOOL_GET_BUDGET_SUMMARY)
                )
        }
    }

    private fun inferCategory(lower: String): String = when {
        listOf("uber", "careem", "taxi", "bus", "metro", "train", "transport", "fuel").any { it in lower } -> "Transport"
        listOf("lunch", "dinner", "breakfast", "coffee", "tea", "burger", "pizza", "food", "snack").any { it in lower } -> "Food"
        listOf("book", "course", "notebook", "pen", "print", "study", "tuition").any { it in lower } -> "Study"
        listOf("shirt", "shoes", "bag", "shop", "shopping", "mall", "clothes").any { it in lower } -> "Shopping"
        else -> "Other"
    }

    private fun inferTitle(goal: String, amount: String, category: String): String {
        val cleaned = goal
            .replace(Regex("(?i)\\b(add|log|spent|paid|for|egp|under|and|check|budget|my|expense|please)\\b"), " ")
            .replace(amount, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned.takeIf { it.length >= 2 }?.replaceFirstChar { it.uppercaseChar() } ?: "$category expense"
    }

    private fun formatSummary(results: List<ToolResult>): String = buildString {
        results.forEachIndexed { idx, res ->
            if (idx > 0) append("\n\n")
            if (!res.success) {
                append("Tool `${res.toolName}` reported: ${res.output}")
                return@forEachIndexed
            }
            when (res.toolName) {
                AgentToolExecutor.TOOL_ADD_EXPENSE -> {
                    val obj = JSONObject(res.output)
                    append("Added expense #${obj.optInt("id")}: ${obj.optString("title")} (${obj.optDouble("amount")} EGP, ${obj.optString("category")}).")
                }
                AgentToolExecutor.TOOL_GET_BUDGET_SUMMARY -> {
                    val obj = JSONObject(res.output)
                    val spent = obj.optDouble("totalSpent")
                    val budget = obj.optDouble("monthlyBudget")
                    val pct = obj.optDouble("percentUsed")
                    val remaining = obj.optDouble("remaining")
                    append(
                        String.format(
                            Locale.US,
                            "Budget Summary: Spent %.2f / %.0f EGP (%.1f%% used, %.2f EGP remaining across %d expenses).",
                            spent, budget, pct, remaining, obj.optInt("expenseCount")
                        )
                    )
                    if (pct >= 80.0) {
                        append("\nAlert: You have reached or exceeded 80% of your monthly budget!")
                    }
                }
                AgentToolExecutor.TOOL_GET_EXPENSES -> {
                    val obj = JSONObject(res.output)
                    val count = obj.optInt("count")
                    val arr = obj.optJSONArray("expenses") ?: JSONArray()
                    append("Found $count expense(s):")
                    for (i in 0 until arr.length()) {
                        val item = arr.getJSONObject(i)
                        append("\n• #${item.optInt("id")} ${item.optString("title")} — ${item.optDouble("amount")} EGP (${item.optString("category")})")
                    }
                }
                AgentToolExecutor.TOOL_SET_MONTHLY_BUDGET -> {
                    val obj = JSONObject(res.output)
                    append("Updated monthly budget to ${obj.optDouble("monthlyBudget")} EGP.")
                }
                AgentToolExecutor.TOOL_DELETE_EXPENSE -> {
                    val obj = JSONObject(res.output)
                    append("Deleted expense #${obj.optInt("deletedId")} from database.")
                }
                else -> append(res.output)
            }
        }
    }
}
