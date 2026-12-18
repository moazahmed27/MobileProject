package com.example.expensetracker.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.expensetracker.agent.AgentMessage
import com.example.expensetracker.agent.AgentRole
import com.example.expensetracker.agent.PendingToolConfirmation
import com.example.expensetracker.ui.AgentUiState
import com.example.expensetracker.ui.components.AgentStepCard

private val quickAgentPrompts = listOf(
    "Add 180 EGP Uber ride and check budget",
    "Summarize my spending by category",
    "Set monthly budget to 6000",
    "Export expenses JSON for Flutter"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentScreen(
    state: AgentUiState,
    onBack: () -> Unit,
    onSendGoal: (String) -> Unit,
    onResolveConfirmation: (Boolean) -> Unit,
    onSaveSettings: (String, Boolean) -> Unit
) {
    var input by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("AI Expense Agent")
                        Text(
                            text = if (state.apiKey.isNotBlank()) "Mode: Gemini 2.5 Flash (Live)" else "Mode: Smart Offline Agent",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("agent_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showSettings = true }, modifier = Modifier.testTag("agent_settings_button")) {
                        Icon(Icons.Default.Settings, contentDescription = "Agent settings")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            if (state.isRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickAgentPrompts.forEach { prompt ->
                    AssistChip(
                        onClick = { onSendGoal(prompt) },
                        label = { Text(prompt) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.messages, key = { it.id }) { msg ->
                    AgentMessageBubble(msg)
                }
            }

            state.pendingConfirmation?.let { pending ->
                DestructiveConfirmationBanner(
                    pending = pending,
                    onApprove = { onResolveConfirmation(true) },
                    onDecline = { onResolveConfirmation(false) }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("agent_input"),
                    placeholder = { Text("Ask agent to log, analyze, edit, or export...") },
                    singleLine = true
                )
                IconButton(
                    onClick = {
                        val text = input.trim()
                        if (text.isNotEmpty()) {
                            onSendGoal(text)
                            input = ""
                        }
                    },
                    enabled = input.isNotBlank() && !state.isRunning,
                    modifier = Modifier.testTag("agent_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send to agent")
                }
            }
        }
    }

    if (showSettings) {
        AgentSettingsDialog(
            initialApiKey = state.apiKey,
            initialConfirmDestructive = state.confirmDestructive,
            toolNames = state.availableToolNames,
            onDismiss = { showSettings = false },
            onSave = { key, confirm ->
                onSaveSettings(key, confirm)
                showSettings = false
            }
        )
    }
}

@Composable
private fun AgentMessageBubble(message: AgentMessage) {
    val isUser = message.role == AgentRole.USER
    val containerColor = if (isUser) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = containerColor,
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isUser) "You" else if (message.usedLiveLlm) "Gemini Agent" else "Expense Agent",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(text = message.text, style = MaterialTheme.typography.bodyMedium)
                if (message.steps.isNotEmpty()) {
                    Text(
                        text = "Tool Execution Trace (${message.steps.size} step${if (message.steps.size == 1) "" else "s"})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    message.steps.forEach { step ->
                        AgentStepCard(step = step)
                    }
                }
            }
        }
    }
}

@Composable
private fun DestructiveConfirmationBanner(
    pending: PendingToolConfirmation,
    onApprove: () -> Unit,
    onDecline: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Warning, contentDescription = null)
                Text(
                    text = "Confirm Agent Action: ${pending.toolCall.name}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "${pending.reason}\nArgs: ${pending.toolCall.args}",
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onApprove) { Text("Approve") }
                OutlinedButton(onClick = onDecline) { Text("Cancel") }
            }
        }
    }
}

@Composable
private fun AgentSettingsDialog(
    initialApiKey: String,
    initialConfirmDestructive: Boolean,
    toolNames: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, Boolean) -> Unit
) {
    var apiKey by remember { mutableStateOf(initialApiKey) }
    var confirmDestructive by remember { mutableStateOf(initialConfirmDestructive) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Agentic LLM Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("Gemini API Key (optional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                Text(
                    text = "Leave blank to use the built-in Smart Offline Agent for testing without network.",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Confirm destructive tools", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = confirmDestructive, onCheckedChange = { confirmDestructive = it })
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Registered Tools: ${toolNames.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(apiKey, confirmDestructive) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
