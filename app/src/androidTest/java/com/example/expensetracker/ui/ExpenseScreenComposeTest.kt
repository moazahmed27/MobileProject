package com.example.expensetracker.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.expensetracker.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpenseScreenComposeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun fabOpensAddDialog_andAgentButtonNavigatesToAiScreen() {
        composeRule.onNodeWithTag("add_expense_fab").performClick()
        composeRule.onNodeWithText("New expense").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.onNodeWithTag("open_agent_button").performClick()
        composeRule.onNodeWithText("AI Expense Agent").assertIsDisplayed()
        composeRule.onNodeWithTag("agent_back_button").performClick()
        composeRule.onNodeWithText("Expense Tracker").assertIsDisplayed()
    }
}
