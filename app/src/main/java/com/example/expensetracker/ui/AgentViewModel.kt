package com.example.expensetracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.expensetracker.agent.AgentMessage
import com.example.expensetracker.agent.AgentRole
import com.example.expensetracker.agent.AgentRunResult
import com.example.expensetracker.agent.AgentToolExecutor
import com.example.expensetracker.agent.AgentUiAction
import com.example.expensetracker.agent.ExpenseAgentEngine
import com.example.expensetracker.agent.GeminiLlmClient
import com.example.expensetracker.agent.LocalFallbackLlmClient
import com.example.expensetracker.agent.PendingToolConfirmation
import com.example.expensetracker.data.AppDatabase
import com.example.expensetracker.data.BudgetPreferences
import com.example.expensetracker.data.ExpenseRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class AgentUiState(
    val messages: List<AgentMessage> = emptyList(),
    val isRunning: Boolean = false,
    val pendingConfirmation: PendingToolConfirmation? = null,
    val apiKey: String = "",
    val confirmDestructive: Boolean = true,
    val availableToolNames: List<String> = emptyList()
)

class AgentViewModel(app: Application) : AndroidViewModel(app) {
    private val budgetStore = BudgetPreferences(app)
    private val repository = ExpenseRepository(AppDatabase.get(app).expenseDao())
    private val toolExecutor = AgentToolExecutor(repository, budgetStore)
    private val engine = ExpenseAgentEngine(
        toolExecutor = toolExecutor,
        liveLlmClient = GeminiLlmClient(),
        fallbackLlmClient = LocalFallbackLlmClient(),
        budgetStore = budgetStore
    )

    private var lastGoal: String = ""

    private val _uiState = MutableStateFlow(
        AgentUiState(
            messages = listOf(
                AgentMessage(
                    id = "welcome",
                    role = AgentRole.ASSISTANT,
                    text = "Hi! I'm your Agentic Expense Assistant. I can add, edit, search, or delete expenses, update your monthly budget, open detail screens, and export JSON for the Flutter companion."
                )
            ),
            apiKey = budgetStore.getApiKey(),
            confirmDestructive = budgetStore.isConfirmDestructiveEnabled(),
            availableToolNames = toolExecutor.toolSpecs.map { it.name }
        )
    )
    val uiState: StateFlow<AgentUiState> = _uiState.asStateFlow()

    private val _uiEffects = MutableSharedFlow<AgentUiAction>()
    val uiEffects: SharedFlow<AgentUiAction> = _uiEffects.asSharedFlow()

    fun sendGoal(goal: String) {
        val trimmed = goal.trim()
        if (trimmed.isEmpty() || _uiState.value.isRunning) return
        lastGoal = trimmed

        _uiState.update { state ->
            state.copy(
                messages = state.messages + AgentMessage(
                    id = UUID.randomUUID().toString(),
                    role = AgentRole.USER,
                    text = trimmed
                ),
                isRunning = true,
                pendingConfirmation = null
            )
        }

        viewModelScope.launch {
            val result = engine.runGoal(trimmed)
            applyResult(result)
        }
    }

    fun resolvePendingConfirmation(approved: Boolean) {
        val pending = _uiState.value.pendingConfirmation ?: return
        _uiState.update { it.copy(isRunning = true, pendingConfirmation = null) }
        viewModelScope.launch {
            val result = engine.resumeAfterConfirmation(lastGoal, pending, approved)
            applyResult(result)
        }
    }

    fun saveSettings(apiKey: String, confirmDestructive: Boolean) {
        budgetStore.setApiKey(apiKey)
        budgetStore.setConfirmDestructiveEnabled(confirmDestructive)
        _uiState.update {
            it.copy(
                apiKey = budgetStore.getApiKey(),
                confirmDestructive = confirmDestructive
            )
        }
    }

    private suspend fun applyResult(result: AgentRunResult) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages + AgentMessage(
                    id = UUID.randomUUID().toString(),
                    role = AgentRole.ASSISTANT,
                    text = result.answer,
                    steps = result.steps,
                    usedLiveLlm = result.usedLiveLlm
                ),
                isRunning = false,
                pendingConfirmation = result.pendingConfirmation
            )
        }
        result.uiActions.forEach { _uiEffects.emit(it) }
    }
}
