package com.example.expensetracker.agent

import com.example.expensetracker.data.BudgetConfigStore
import com.example.expensetracker.data.Categories
import com.example.expensetracker.data.Expense
import com.example.expensetracker.data.ExpenseRepository
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Executes structured tool calls requested by the LLM against Room persistence,
 * budget preferences, and UI navigation intents.
 */
open class AgentToolExecutor(
    private val repository: ExpenseRepository,
    private val budgetStore: BudgetConfigStore
) {
    open val toolSpecs: List<ToolSpec> = listOf(
        ToolSpec(
            name = TOOL_GET_EXPENSES,
            description = "List expenses from the local Room database, optionally filtered by category or search query.",
            parameters = listOf(
                ToolParamSpec("category", "string", "Optional category: Food, Transport, Study, Shopping, Other"),
                ToolParamSpec("query", "string", "Optional search text matching title, note, or category"),
                ToolParamSpec("limit", "integer", "Max items to return (default 20)")
            )
        ),
        ToolSpec(
            name = TOOL_ADD_EXPENSE,
            description = "Create and save a new expense in the Room database.",
            parameters = listOf(
                ToolParamSpec("title", "string", "Short expense title", required = true),
                ToolParamSpec("amount", "number", "Positive amount in EGP", required = true),
                ToolParamSpec("category", "string", "One of: Food, Transport, Study, Shopping, Other", required = true),
                ToolParamSpec("note", "string", "Optional note")
            )
        ),
        ToolSpec(
            name = TOOL_UPDATE_EXPENSE,
            description = "Update fields of an existing expense by its integer id.",
            parameters = listOf(
                ToolParamSpec("id", "integer", "Expense id to update", required = true),
                ToolParamSpec("title", "string", "Updated title"),
                ToolParamSpec("amount", "number", "Updated positive amount in EGP"),
                ToolParamSpec("category", "string", "Updated category"),
                ToolParamSpec("note", "string", "Updated note")
            )
        ),
        ToolSpec(
            name = TOOL_DELETE_EXPENSE,
            description = "Delete an expense by its integer id from Room.",
            parameters = listOf(
                ToolParamSpec("id", "integer", "Expense id to delete", required = true)
            ),
            isDestructive = true
        ),
        ToolSpec(
            name = TOOL_GET_BUDGET_SUMMARY,
            description = "Compute total spending, monthly budget, remaining balance, percentage used, and breakdown by category.",
            parameters = emptyList()
        ),
        ToolSpec(
            name = TOOL_SET_MONTHLY_BUDGET,
            description = "Update the user's monthly budget target in EGP.",
            parameters = listOf(
                ToolParamSpec("budget", "number", "New monthly budget in EGP (> 0)", required = true)
            )
        ),
        ToolSpec(
            name = TOOL_OPEN_EXPENSE_DETAIL,
            description = "Navigate the Android app to the XML ExpenseDetailActivity for a specific expense id.",
            parameters = listOf(
                ToolParamSpec("id", "integer", "Expense id to open", required = true)
            )
        ),
        ToolSpec(
            name = TOOL_EXPORT_EXPENSES_JSON,
            description = "Export all expenses and monthly budget as JSON compatible with the external Flutter companion app.",
            parameters = emptyList()
        )
    )

    open fun isDestructive(toolName: String): Boolean =
        toolSpecs.firstOrNull { it.name == toolName }?.isDestructive == true

    open suspend fun execute(call: ToolCall): ToolResult = when (call.name) {
        TOOL_GET_EXPENSES -> handleGetExpenses(call.args)
        TOOL_ADD_EXPENSE -> handleAddExpense(call.args)
        TOOL_UPDATE_EXPENSE -> handleUpdateExpense(call.args)
        TOOL_DELETE_EXPENSE -> handleDeleteExpense(call.args)
        TOOL_GET_BUDGET_SUMMARY -> handleGetBudgetSummary()
        TOOL_SET_MONTHLY_BUDGET -> handleSetMonthlyBudget(call.args)
        TOOL_OPEN_EXPENSE_DETAIL -> handleOpenExpenseDetail(call.args)
        TOOL_EXPORT_EXPENSES_JSON -> handleExportJson()
        else -> ToolResult(call.name, false, "Unknown tool: ${call.name}")
    }

    private suspend fun handleGetExpenses(args: Map<String, String>): ToolResult {
        val query = args["query"]?.trim().orEmpty()
        val category = args["category"]?.trim().orEmpty()
        val limit = args["limit"]?.toIntOrNull()?.coerceIn(1, 100) ?: 20

        val baseList = if (query.isNotEmpty()) repository.search(query) else repository.getAllOnce()
        val filtered = if (category.isNotEmpty()) {
            baseList.filter { it.category.equals(category, ignoreCase = true) }
        } else {
            baseList
        }.take(limit)

        val items = JSONArray().apply {
            filtered.forEach { put(expenseToJson(it)) }
        }
        val payload = JSONObject()
            .put("count", filtered.size)
            .put("expenses", items)
        return ToolResult(TOOL_GET_EXPENSES, true, payload.toString())
    }

    private suspend fun handleAddExpense(args: Map<String, String>): ToolResult {
        val title = args["title"]?.trim().orEmpty()
        val amount = args["amount"]?.toDoubleOrNull()
        val rawCategory = args["category"]?.trim().orEmpty()
        val category = normalizeCategory(rawCategory)
        val note = args["note"]?.trim().orEmpty()

        if (title.isEmpty()) return ToolResult(TOOL_ADD_EXPENSE, false, "Validation error: title is required")
        if (amount == null || amount <= 0.0) {
            return ToolResult(TOOL_ADD_EXPENSE, false, "Validation error: amount must be > 0")
        }

        val expense = Expense(title = title, amount = amount, category = category, note = note)
        val insertedId = repository.insert(expense).toInt()
        val payload = JSONObject()
            .put("status", "inserted")
            .put("id", insertedId)
            .put("title", title)
            .put("amount", amount)
            .put("category", category)
        return ToolResult(TOOL_ADD_EXPENSE, true, payload.toString())
    }

    private suspend fun handleUpdateExpense(args: Map<String, String>): ToolResult {
        val id = args["id"]?.toIntOrNull()
            ?: return ToolResult(TOOL_UPDATE_EXPENSE, false, "Validation error: valid integer id is required")
        val existing = repository.getById(id)
            ?: return ToolResult(TOOL_UPDATE_EXPENSE, false, "Not found: expense #$id does not exist")

        val newTitle = args["title"]?.trim()?.takeIf { it.isNotEmpty() } ?: existing.title
        val newAmount = args["amount"]?.toDoubleOrNull()?.also {
            if (it <= 0.0) return ToolResult(TOOL_UPDATE_EXPENSE, false, "Validation error: amount must be > 0")
        } ?: existing.amount
        val newCategory = args["category"]?.trim()?.takeIf { it.isNotEmpty() }?.let(::normalizeCategory)
            ?: existing.category
        val newNote = args["note"]?.trim() ?: existing.note

        val updated = existing.copy(title = newTitle, amount = newAmount, category = newCategory, note = newNote)
        repository.update(updated)
        return ToolResult(TOOL_UPDATE_EXPENSE, true, expenseToJson(updated).toString())
    }

    private suspend fun handleDeleteExpense(args: Map<String, String>): ToolResult {
        val id = args["id"]?.toIntOrNull()
            ?: return ToolResult(TOOL_DELETE_EXPENSE, false, "Validation error: valid integer id is required")
        val rows = repository.deleteById(id)
        return if (rows > 0) {
            ToolResult(TOOL_DELETE_EXPENSE, true, JSONObject().put("deletedId", id).toString())
        } else {
            ToolResult(TOOL_DELETE_EXPENSE, false, "Not found: expense #$id does not exist")
        }
    }

    private suspend fun handleGetBudgetSummary(): ToolResult {
        val expenses = repository.getAllOnce()
        val budget = budgetStore.getMonthlyBudget()
        val total = expenses.sumOf { it.amount }
        val remaining = budget - total
        val percentUsed = if (budget > 0) (total / budget) * 100.0 else 0.0

        val byCategory = JSONObject()
        expenses.groupBy { it.category }.forEach { (cat, list) ->
            byCategory.put(cat, list.sumOf { it.amount })
        }

        val summary = JSONObject()
            .put("expenseCount", expenses.size)
            .put("totalSpent", total)
            .put("monthlyBudget", budget)
            .put("remaining", remaining)
            .put("percentUsed", String.format(Locale.US, "%.1f", percentUsed).toDouble())
            .put("byCategory", byCategory)
        return ToolResult(TOOL_GET_BUDGET_SUMMARY, true, summary.toString())
    }

    private fun handleSetMonthlyBudget(args: Map<String, String>): ToolResult {
        val budget = args["budget"]?.toDoubleOrNull()
            ?: return ToolResult(TOOL_SET_MONTHLY_BUDGET, false, "Validation error: numeric budget required")
        if (budget <= 0.0) {
            return ToolResult(TOOL_SET_MONTHLY_BUDGET, false, "Validation error: budget must be > 0")
        }
        budgetStore.setMonthlyBudget(budget)
        return ToolResult(
            TOOL_SET_MONTHLY_BUDGET,
            true,
            JSONObject().put("monthlyBudget", budget).toString()
        )
    }

    private suspend fun handleOpenExpenseDetail(args: Map<String, String>): ToolResult {
        val id = args["id"]?.toIntOrNull()
            ?: return ToolResult(TOOL_OPEN_EXPENSE_DETAIL, false, "Validation error: integer id required")
        val existing = repository.getById(id)
            ?: return ToolResult(TOOL_OPEN_EXPENSE_DETAIL, false, "Not found: expense #$id does not exist")
        return ToolResult(
            toolName = TOOL_OPEN_EXPENSE_DETAIL,
            success = true,
            output = JSONObject().put("navigatedToExpenseId", existing.id).put("title", existing.title).toString(),
            uiAction = AgentUiAction.OpenExpenseDetail(existing.id)
        )
    }

    private suspend fun handleExportJson(): ToolResult {
        val expenses = repository.getAllOnce()
        val json = exportExpensesBundleJson(expenses, budgetStore.getMonthlyBudget())
        return ToolResult(
            toolName = TOOL_EXPORT_EXPENSES_JSON,
            success = true,
            output = "Exported ${expenses.size} expenses for Flutter companion.",
            uiAction = AgentUiAction.ShareText(json, "Export Expense JSON (Flutter Sync)")
        )
    }

    companion object {
        const val TOOL_GET_EXPENSES = "get_expenses"
        const val TOOL_ADD_EXPENSE = "add_expense"
        const val TOOL_UPDATE_EXPENSE = "update_expense"
        const val TOOL_DELETE_EXPENSE = "delete_expense"
        const val TOOL_GET_BUDGET_SUMMARY = "get_budget_summary"
        const val TOOL_SET_MONTHLY_BUDGET = "set_monthly_budget"
        const val TOOL_OPEN_EXPENSE_DETAIL = "open_expense_detail"
        const val TOOL_EXPORT_EXPENSES_JSON = "export_expenses_json"

        fun normalizeCategory(raw: String): String =
            Categories.all.firstOrNull { it.equals(raw.trim(), ignoreCase = true) } ?: "Other"

        fun expenseToJson(expense: Expense): JSONObject = JSONObject()
            .put("id", expense.id)
            .put("title", expense.title)
            .put("amount", expense.amount)
            .put("category", expense.category)
            .put("note", expense.note)
            .put("date", expense.date)

        fun exportExpensesBundleJson(expenses: List<Expense>, monthlyBudget: Double): String {
            val array = JSONArray().apply { expenses.forEach { put(expenseToJson(it)) } }
            return JSONObject()
                .put("schemaVersion", 1)
                .put("monthlyBudget", monthlyBudget)
                .put("expenses", array)
                .toString(2)
        }
    }
}
