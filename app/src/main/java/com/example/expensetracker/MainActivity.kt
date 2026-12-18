package com.example.expensetracker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.expensetracker.agent.AgentUiAction
import com.example.expensetracker.ui.AgentViewModel
import com.example.expensetracker.ui.ExpenseViewModel
import com.example.expensetracker.ui.detail.ExpenseDetailActivity
import com.example.expensetracker.ui.screens.AgentScreen
import com.example.expensetracker.ui.screens.ExpenseScreen

class MainActivity : ComponentActivity() {
    private val viewModel: ExpenseViewModel by viewModels()
    private val agentViewModel: AgentViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                var showAgent by rememberSaveable { mutableStateOf(false) }
                val expenses by viewModel.expenses.collectAsStateWithLifecycle()
                val monthlyBudget by viewModel.monthlyBudget.collectAsStateWithLifecycle()
                val agentState by agentViewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(Unit) {
                    agentViewModel.uiEffects.collect { action ->
                        when (action) {
                            is AgentUiAction.OpenExpenseDetail -> openDetail(action.expenseId)
                            is AgentUiAction.ShareText -> shareText(action.text, action.chooserTitle)
                        }
                    }
                }

                if (showAgent) {
                    AgentScreen(
                        state = agentState,
                        onBack = { showAgent = false },
                        onSendGoal = agentViewModel::sendGoal,
                        onResolveConfirmation = agentViewModel::resolvePendingConfirmation,
                        onSaveSettings = agentViewModel::saveSettings
                    )
                } else {
                    ExpenseScreen(
                        expenses = expenses,
                        monthlyBudget = monthlyBudget,
                        onAdd = viewModel::add,
                        onDelete = viewModel::delete,
                        onOpen = { expense -> openDetail(expense.id) },
                        onOpenAgent = { showAgent = true },
                        onExportJson = {
                            shareText(
                                text = viewModel.exportForFlutterJson(),
                                chooserTitle = "Export Expense JSON (Flutter Sync)"
                            )
                        }
                    )
                }
            }
        }
    }

    private fun openDetail(expenseId: Int) {
        startActivity(
            Intent(this, ExpenseDetailActivity::class.java)
                .putExtra(ExpenseDetailActivity.EXTRA_ID, expenseId)
        )
    }

    private fun shareText(text: String, chooserTitle: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(send, chooserTitle))
    }
}
