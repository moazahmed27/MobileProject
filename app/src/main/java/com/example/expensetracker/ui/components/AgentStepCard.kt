package com.example.expensetracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.expensetracker.agent.AgentStep

/** Displays a single agent reasoning & tool-execution step inside an assistant message. */
@Composable
fun AgentStepCard(step: AgentStep, modifier: Modifier = Modifier) {
    val isSuccess = step.toolResult?.success != false
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isSuccess) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
            } else {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Step ${step.stepNumber}: ${step.toolCall?.name ?: "Final"}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                step.toolResult?.let {
                    Text(
                        text = if (it.success) "OK" else "FAILED",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (it.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
            }
            Text(
                text = step.thought,
                style = MaterialTheme.typography.bodySmall
            )
            step.toolCall?.takeIf { it.args.isNotEmpty() }?.let { call ->
                Text(
                    text = "Args: ${call.args.entries.joinToString { "${it.key}=${it.value}" }}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace
                )
            }
            step.toolResult?.let { res ->
                Text(
                    text = "Result: ${res.output}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}
