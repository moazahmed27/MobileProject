package com.example.expensetracker.agent

import com.example.expensetracker.data.BudgetConfigStore

/**
 * Multi-step ReAct / Tool-Calling agent engine.
 * Lets the LLM inspect and mutate Room expenses, change budget settings, and trigger UI navigation,
 * while enforcing a step ceiling and optional human confirmation on destructive tools.
 */
open class ExpenseAgentEngine(
    private val toolExecutor: AgentToolExecutor,
    private val liveLlmClient: LlmClient,
    private val fallbackLlmClient: LlmClient,
    private val budgetStore: BudgetConfigStore,
    private val maxSteps: Int = 5
) {
    open suspend fun runGoal(goal: String): AgentRunResult {
        val apiKey = budgetStore.getApiKey().trim()
        val useLive = apiKey.isNotEmpty()
        return executeLoop(
            userGoal = goal,
            initialSteps = emptyList(),
            initialHistory = emptyList(),
            useLive = useLive,
            apiKey = apiKey
        )
    }

    open suspend fun resumeAfterConfirmation(
        goal: String,
        pending: PendingToolConfirmation,
        approved: Boolean
    ): AgentRunResult {
        if (!approved) {
            val cancelledResult = ToolResult(
                toolName = pending.toolCall.name,
                success = false,
                output = "Cancelled by user confirmation policy."
            )
            val updatedSteps = pending.priorSteps + AgentStep(
                stepNumber = pending.priorSteps.size + 1,
                thought = "User declined destructive action ${pending.toolCall.name}",
                toolCall = pending.toolCall,
                toolResult = cancelledResult
            )
            return AgentRunResult(
                answer = "Cancelled `${pending.toolCall.name}` as requested. No database changes were made.",
                steps = updatedSteps
            )
        }

        val result = toolExecutor.execute(pending.toolCall)
        val steps = pending.priorSteps + AgentStep(
            stepNumber = pending.priorSteps.size + 1,
            thought = "Executed confirmed action ${pending.toolCall.name}",
            toolCall = pending.toolCall,
            toolResult = result
        )
        val history = steps.flatMap { step ->
            listOfNotNull(
                step.toolCall?.let { LlmTurnMessage(role = "model", toolCall = it) },
                step.toolResult?.let { LlmTurnMessage(role = "user", toolResult = it) }
            )
        }
        val apiKey = budgetStore.getApiKey().trim()
        return executeLoop(
            userGoal = goal,
            initialSteps = steps,
            initialHistory = history,
            useLive = apiKey.isNotEmpty(),
            apiKey = apiKey
        )
    }

    private suspend fun executeLoop(
        userGoal: String,
        initialSteps: List<AgentStep>,
        initialHistory: List<LlmTurnMessage>,
        useLive: Boolean,
        apiKey: String
    ): AgentRunResult {
        val steps = initialSteps.toMutableList()
        val history = initialHistory.toMutableList()
        val uiActions = mutableListOf<AgentUiAction>()
        var usingLive = useLive

        for (stepIdx in (steps.size + 1)..maxSteps) {
            val decision = try {
                val client = if (usingLive) liveLlmClient else fallbackLlmClient
                client.decideNextStep(userGoal, history, toolExecutor.toolSpecs, apiKey)
            } catch (ex: Exception) {
                if (usingLive) {
                    usingLive = false
                    fallbackLlmClient.decideNextStep(userGoal, history, toolExecutor.toolSpecs, "")
                } else {
                    return AgentRunResult(
                        answer = "Agent error: ${ex.message ?: "Unexpected failure"}",
                        steps = steps,
                        uiActions = uiActions,
                        usedLiveLlm = false
                    )
                }
            }

            when (decision) {
                is LlmDecision.FinalAnswer -> {
                    steps.add(AgentStep(stepIdx, decision.thought, null, null))
                    return AgentRunResult(
                        answer = decision.answer,
                        steps = steps,
                        uiActions = uiActions,
                        usedLiveLlm = usingLive
                    )
                }

                is LlmDecision.UseTool -> {
                    if (budgetStore.isConfirmDestructiveEnabled() &&
                        toolExecutor.isDestructive(decision.toolCall.name)
                    ) {
                        return AgentRunResult(
                            answer = "Confirmation required before executing `${decision.toolCall.name}`.",
                            steps = steps,
                            pendingConfirmation = PendingToolConfirmation(
                                toolCall = decision.toolCall,
                                reason = "This action modifies or deletes persisted expense data.",
                                priorSteps = steps.toList()
                            ),
                            uiActions = uiActions,
                            usedLiveLlm = usingLive
                        )
                    }

                    val result = toolExecutor.execute(decision.toolCall)
                    result.uiAction?.let { uiActions.add(it) }
                    steps.add(AgentStep(stepIdx, decision.thought, decision.toolCall, result))
                    history.add(LlmTurnMessage(role = "model", toolCall = decision.toolCall))
                    history.add(LlmTurnMessage(role = "user", toolResult = result))
                }
            }
        }

        return AgentRunResult(
            answer = "Reached maximum agent step limit ($maxSteps). Review the tool trace above for details.",
            steps = steps,
            uiActions = uiActions,
            usedLiveLlm = usingLive
        )
    }
}
