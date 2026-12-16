package com.gatelab.android.ui.dialogs

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gatelab.core.circuit.BooleanExpressionParser

@Composable
fun ExpressionToCircuitDialog(
    onDismiss: () -> Unit,
    onGenerate: (String, Boolean) -> Unit
) {
    var expression by remember { mutableStateOf("(A & B) | !C") }
    var chipReady by remember { mutableStateOf(false) }
    val parseResult = remember(expression) {
        runCatching { BooleanExpressionParser.parse(expression) }
    }
    val parsed = parseResult.getOrNull()
    val error = parseResult.exceptionOrNull()?.message
    val variables = parsed?.let(BooleanExpressionParser::variables).orEmpty()
    val evaluation = remember(parsed) {
        parsed?.let { expr ->
            runCatching { BooleanExpressionParser.evaluateAll(expr) }.getOrNull()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Expression → Circuit", fontWeight = FontWeight.SemiBold)
                Text(
                    text = if (chipReady) {
                        "Input and output pins are generated so the circuit can become a chip."
                    } else {
                        "Switches, gates and an LED are generated automatically."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column {
                OutlinedTextField(
                    value = expression,
                    onValueChange = { expression = it },
                    label = { Text("Boolean expression") },
                    minLines = 2,
                    maxLines = 4,
                    isError = error != null,
                    supportingText = {
                        Text(
                            text = error ?: "Operators: ! ~ & | ^ + *  ·  parentheses supported",
                            color = if (error != null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf("A & B", "(A | B) & !C", "A ^ B ^ C").forEach { sample ->
                        AssistChip(
                            onClick = { expression = sample },
                            label = { Text(sample, fontFamily = FontFamily.Monospace) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Chip-ready pins",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Use Input/Output Pins instead of switches and an LED",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = chipReady, onCheckedChange = { chipReady = it })
                }

                if (parsed != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (variables.isEmpty()) {
                            "Constant expression"
                        } else {
                            "Variables: ${variables.joinToString(", ")}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (evaluation != null && variables.size <= 4) {
                        Spacer(Modifier.height(8.dp))
                        TruthTable(
                            variables = variables,
                            rows = evaluation
                        )
                    } else if (variables.size > 4) {
                        Text(
                            text = "${variables.size} variables — truth table hidden",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onGenerate(expression, chipReady) },
                enabled = parsed != null
            ) {
                Text("Generate")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun TruthTable(
    variables: List<String>,
    rows: List<Pair<Map<String, Boolean>, Boolean>>
) {
    val headerStyle = MaterialTheme.typography.labelSmall.copy(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
    )
    val cellStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 168.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row {
            variables.forEach { variable ->
                Text(
                    text = variable,
                    style = headerStyle,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(34.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "OUT",
                style = headerStyle,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(40.dp)
            )
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        rows.forEach { (assignment, output) ->
            Row {
                variables.forEach { variable ->
                    Text(
                        text = if (assignment[variable] == true) "1" else "0",
                        style = cellStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(34.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (output) "1" else "0",
                    style = cellStyle,
                    color = if (output) {
                        com.gatelab.android.ui.theme.CircuitColors.SignalOn
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(40.dp)
                )
            }
        }
    }
}
