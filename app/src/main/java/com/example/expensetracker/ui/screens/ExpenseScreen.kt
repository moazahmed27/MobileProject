package com.example.expensetracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.expensetracker.data.Categories
import com.example.expensetracker.data.Expense
import com.example.expensetracker.ui.components.AddExpenseDialog
import com.example.expensetracker.ui.components.ExpenseCard
import com.example.expensetracker.ui.components.SpendingBanner

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseScreen(
    expenses: List<Expense>,
    monthlyBudget: Double = Categories.MONTHLY_BUDGET,
    onAdd: (String, Double, String, String) -> Unit,
    onDelete: (Expense) -> Unit,
    onOpen: (Expense) -> Unit,
    onOpenAgent: () -> Unit = {},
    onExportJson: () -> Unit = {}
) {
    var showDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Expense Tracker") },
                actions = {
                    IconButton(onClick = onExportJson, modifier = Modifier.testTag("export_json_button")) {
                        Icon(Icons.Default.Share, contentDescription = "Export JSON for Flutter")
                    }
                    TextButton(onClick = onOpenAgent, modifier = Modifier.testTag("open_agent_button")) {
                        Icon(Icons.Default.Star, contentDescription = null)
                        Text(" AI Agent")
                    }
                }
            )
        },
        floatingActionButton = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ExtendedFloatingActionButton(
                    onClick = onOpenAgent,
                    icon = { Icon(Icons.Default.Star, contentDescription = null) },
                    text = { Text("Ask Agent") }
                )
                FloatingActionButton(
                    onClick = { showDialog = true },
                    modifier = Modifier.testTag("add_expense_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add expense")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            SpendingBanner(
                total = expenses.sumOf { it.amount },
                monthlyBudget = monthlyBudget
            )

            if (expenses.isEmpty()) {
                Text("No expenses yet. Tap + to add one.", Modifier.padding(24.dp))
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(expenses, key = { it.id }) { expense ->
                        ExpenseCard(expense, onDelete, onOpen)
                    }
                }
            }
        }
    }

    if (showDialog) {
        AddExpenseDialog(
            onDismiss = { showDialog = false },
            onConfirm = { title, amount, category, note ->
                onAdd(title, amount, category, note)
                showDialog = false
            }
        )
    }
}
