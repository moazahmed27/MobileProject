package com.example.expensetracker.agent

enum class AgentRole { USER, ASSISTANT }

data class ToolParamSpec(
    val name: String,
    val type: String,
    val description: String,
    val required: Boolean = false
)

data class ToolSpec(
    val name: String,
    val description: String,
    val parameters: List<ToolParamSpec>,
    val isDestructive: Boolean = false
)

data class ToolCall(
    val name: String,
    val args: Map<String, String> = emptyMap()
)

sealed interface AgentUiAction {
    data class OpenExpenseDetail(val expenseId: Int) : AgentUiAction
    data class ShareText(val text: String, val chooserTitle: String) : AgentUiAction
}

data class ToolResult(
    val toolName: String,
    val success: Boolean,
    val output: String,
    val uiAction: AgentUiAction? = null
)

data class AgentStep(
    val stepNumber: Int,
    val thought: String,
    val toolCall: ToolCall?,
    val toolResult: ToolResult?
)

data class AgentMessage(
    val id: String,
    val role: AgentRole,
    val text: String,
    val steps: List<AgentStep> = emptyList(),
    val usedLiveLlm: Boolean = false
)

data class PendingToolConfirmation(
    val toolCall: ToolCall,
    val reason: String,
    val priorSteps: List<AgentStep>
)

sealed interface LlmDecision {
    data class UseTool(val thought: String, val toolCall: ToolCall) : LlmDecision
    data class FinalAnswer(val thought: String, val answer: String) : LlmDecision
}

data class AgentRunResult(
    val answer: String,
    val steps: List<AgentStep>,
    val pendingConfirmation: PendingToolConfirmation? = null,
    val uiActions: List<AgentUiAction> = emptyList(),
    val usedLiveLlm: Boolean = false
)
