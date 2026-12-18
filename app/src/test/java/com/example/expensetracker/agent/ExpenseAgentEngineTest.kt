package com.example.expensetracker.agent

import com.example.expensetracker.data.BudgetConfigStore
import com.example.expensetracker.data.Expense
import com.example.expensetracker.data.ExpenseRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class ExpenseAgentEngineTest {

    private lateinit var repository: ExpenseRepository
    private lateinit var budgetStore: BudgetConfigStore
    private lateinit var toolExecutor: AgentToolExecutor
    private lateinit var liveClient: LlmClient
    private lateinit var fallbackClient: LlmClient
    private lateinit var engine: ExpenseAgentEngine

    @Before
    fun setUp() {
        repository = mock()
        budgetStore = mock()
        liveClient = mock()
        fallbackClient = mock()
        whenever(budgetStore.getMonthlyBudget()).thenReturn(5000.0)
        whenever(budgetStore.isConfirmDestructiveEnabled()).thenReturn(true)
        toolExecutor = AgentToolExecutor(repository, budgetStore)
        engine = ExpenseAgentEngine(toolExecutor, liveClient, fallbackClient, budgetStore, maxSteps = 5)
    }

    @Test
    fun runGoal_multiStepLiveLlm_executesToolsAndReturnsFinalAnswer() = runTest {
        whenever(budgetStore.getApiKey()).thenReturn("test-key")
        whenever(repository.insert(any())).thenReturn(11L)
        whenever(repository.getAllOnce()).thenReturn(
            listOf(Expense(id = 11, title = "Uber", amount = 150.0, category = "Transport"))
        )

        whenever(liveClient.decideNextStep(any(), any(), any(), eq("test-key")))
            .thenReturn(
                LlmDecision.UseTool(
                    "Adding Uber ride",
                    ToolCall(
                        AgentToolExecutor.TOOL_ADD_EXPENSE,
                        mapOf("title" to "Uber", "amount" to "150", "category" to "Transport")
                    )
                ),
                LlmDecision.UseTool(
                    "Checking budget",
                    ToolCall(AgentToolExecutor.TOOL_GET_BUDGET_SUMMARY)
                ),
                LlmDecision.FinalAnswer("Done", "Added Uber (150 EGP). Total spent is 150 / 5000 EGP.")
            )

        val result = engine.runGoal("Add 150 EGP Uber and check budget")

        assertTrue(result.usedLiveLlm)
        assertNull(result.pendingConfirmation)
        assertEquals(3, result.steps.size)
        assertTrue(result.answer.contains("150"))
        verify(liveClient, times(3)).decideNextStep(any(), any(), any(), eq("test-key"))
    }

    @Test
    fun runGoal_destructiveTool_pausesForConfirmationAndExecutesOnApprove() = runTest {
        whenever(budgetStore.getApiKey()).thenReturn("")
        whenever(repository.deleteById(5)).thenReturn(1)

        whenever(fallbackClient.decideNextStep(any(), any(), any(), eq("")))
            .thenReturn(
                LlmDecision.UseTool(
                    "Deleting expense #5",
                    ToolCall(AgentToolExecutor.TOOL_DELETE_EXPENSE, mapOf("id" to "5"))
                ),
                LlmDecision.FinalAnswer("Confirmed", "Expense #5 deleted.")
            )

        val paused = engine.runGoal("Delete expense #5")

        assertNotNull(paused.pendingConfirmation)
        verify(repository, never()).deleteById(any())

        val resumed = engine.resumeAfterConfirmation(
            goal = "Delete expense #5",
            pending = paused.pendingConfirmation!!,
            approved = true
        )

        assertNull(resumed.pendingConfirmation)
        verify(repository).deleteById(5)
        assertEquals("Expense #5 deleted.", resumed.answer)
    }

    @Test
    fun runGoal_liveClientFailure_fallsBackToLocalPlanner() = runTest {
        whenever(budgetStore.getApiKey()).thenReturn("bad-key")
        whenever(repository.getAllOnce()).thenReturn(emptyList())
        whenever(liveClient.decideNextStep(any(), any(), any(), eq("bad-key")))
            .thenThrow(RuntimeException("Network timeout"))

        val realFallbackEngine = ExpenseAgentEngine(
            toolExecutor = toolExecutor,
            liveLlmClient = liveClient,
            fallbackLlmClient = LocalFallbackLlmClient(),
            budgetStore = budgetStore
        )

        val result = realFallbackEngine.runGoal("Summarize my budget")

        assertTrue(result.answer.contains("Budget Summary"))
        assertEquals(false, result.usedLiveLlm)
    }
}
