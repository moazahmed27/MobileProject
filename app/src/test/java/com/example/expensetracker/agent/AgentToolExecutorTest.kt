package com.example.expensetracker.agent

import com.example.expensetracker.data.BudgetConfigStore
import com.example.expensetracker.data.Expense
import com.example.expensetracker.data.ExpenseRepository
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class AgentToolExecutorTest {

    private lateinit var repository: ExpenseRepository
    private lateinit var budgetStore: BudgetConfigStore
    private lateinit var executor: AgentToolExecutor

    @Before
    fun setUp() {
        repository = mock()
        budgetStore = mock()
        whenever(budgetStore.getMonthlyBudget()).thenReturn(5000.0)
        executor = AgentToolExecutor(repository, budgetStore)
    }

    @Test
    fun addExpense_validatesAmountAndInsertsIntoRepository() = runTest {
        whenever(repository.insert(any())).thenReturn(7L)

        val badResult = executor.execute(
            ToolCall(
                AgentToolExecutor.TOOL_ADD_EXPENSE,
                mapOf("title" to "Coffee", "amount" to "-5", "category" to "Food")
            )
        )
        assertFalse(badResult.success)
        verify(repository, never()).insert(any())

        val okResult = executor.execute(
            ToolCall(
                AgentToolExecutor.TOOL_ADD_EXPENSE,
                mapOf("title" to "Coffee", "amount" to "75", "category" to "food")
            )
        )
        assertTrue(okResult.success)
        val json = JSONObject(okResult.output)
        assertEquals(7, json.getInt("id"))
        assertEquals("Food", json.getString("category"))
    }

    @Test
    fun getBudgetSummary_calculatesTotalAndRemainingCorrectly() = runTest {
        whenever(repository.getAllOnce()).thenReturn(
            listOf(
                Expense(id = 1, title = "Dinner", amount = 300.0, category = "Food"),
                Expense(id = 2, title = "Uber", amount = 200.0, category = "Transport")
            )
        )

        val result = executor.execute(ToolCall(AgentToolExecutor.TOOL_GET_BUDGET_SUMMARY))

        assertTrue(result.success)
        val json = JSONObject(result.output)
        assertEquals(500.0, json.getDouble("totalSpent"), 0.01)
        assertEquals(4500.0, json.getDouble("remaining"), 0.01)
        assertEquals(10.0, json.getDouble("percentUsed"), 0.01)
    }

    @Test
    fun setMonthlyBudget_updatesStoreWhenPositive() = runTest {
        val result = executor.execute(
            ToolCall(AgentToolExecutor.TOOL_SET_MONTHLY_BUDGET, mapOf("budget" to "8000"))
        )

        assertTrue(result.success)
        verify(budgetStore).setMonthlyBudget(8000.0)
    }

    @Test
    fun openExpenseDetail_emitsNavigationUiAction() = runTest {
        whenever(repository.getById(42)).thenReturn(
            Expense(id = 42, title = "Textbook", amount = 400.0, category = "Study")
        )

        val result = executor.execute(
            ToolCall(AgentToolExecutor.TOOL_OPEN_EXPENSE_DETAIL, mapOf("id" to "42"))
        )

        assertTrue(result.success)
        assertEquals(AgentUiAction.OpenExpenseDetail(42), result.uiAction)
    }
}
