package com.gatelab.android.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gatelab.android.ui.CircuitUiState
import com.gatelab.android.ui.theme.CircuitColors
import com.gatelab.core.circuit.CircuitLogicAnalyzer
import com.gatelab.core.circuit.LogicAnalysis
import com.gatelab.core.circuit.LogicOutput
import com.gatelab.core.circuit.LogicRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CircuitLogicSheet(
    uiState: CircuitUiState,
    onDismiss: () -> Unit
) {
    val definitions = remember(uiState.icDefinitions) {
        uiState.icDefinitions.associateBy { it.id }
    }
    val analysis = remember(uiState.circuit, definitions) {
        CircuitLogicAnalyzer.analyze(uiState.circuit, definitions)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Circuit logic",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Boolean expression and truth table for the current circuit.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(18.dp))
            Text(
                text = "EXPRESSION",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            if (analysis.outputs.isEmpty()) {
                EmptyLogicMessage("This circuit has no output yet. Add an LED or Output Pin.")
            } else {
                for (output in analysis.outputs) {
                    OutputExpressionCard(output)
                    Spacer(Modifier.height(8.dp))
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "TRUTH TABLE",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            when {
                analysis.outputs.isEmpty() -> EmptyLogicMessage("No outputs to tabulate.")
                analysis.inputs.size > CircuitLogicAnalyzer.MAX_TRUTH_TABLE_INPUTS -> {
                    EmptyLogicMessage(
                        "This circuit has ${analysis.inputs.size} inputs. Truth tables are " +
                            "limited to ${CircuitLogicAnalyzer.MAX_TRUTH_TABLE_INPUTS}."
                    )
                }
                analysis.hasTruthTable -> {
                    TruthTable(analysis = analysis)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${analysis.rows.size} input combinations",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (analysis.warnings.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                for (warning in analysis.warnings) {
                    Text(
                        text = warning,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Switches, buttons, clocks, and input pins are variables. LEDs and output " +
                    "pins are outputs.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OutputExpressionCard(output: LogicOutput) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                text = output.name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = output.expression ?: "Expression unavailable for this output.",
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                color = if (output.expression != null) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun EmptyLogicMessage(message: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun TruthTable(analysis: LogicAnalysis) {
    val horizontal = rememberScrollState()
    val vertical = rememberScrollState()
    val columnWidth = if (analysis.inputs.size + analysis.outputs.size > 6) 40.dp else 46.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(horizontal)
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 270.dp)
                .verticalScroll(vertical)
        ) {
            Row(Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                analysis.inputs.forEach { input ->
                    TableHeading(input.name, columnWidth)
                }
                analysis.outputs.forEach { output ->
                    TableHeading(output.name, columnWidth)
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 3.dp))
            analysis.rows.forEachIndexed { index, row ->
                TableRow(
                    row = row,
                    outputCount = analysis.outputs.size,
                    columnWidth = columnWidth,
                    shaded = index % 2 == 0
                )
            }
        }
    }
}

@Composable
private fun TableHeading(text: String, width: androidx.compose.ui.unit.Dp) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        ),
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(vertical = 6.dp)
    )
}

@Composable
private fun TableRow(
    row: LogicRow,
    outputCount: Int,
    columnWidth: androidx.compose.ui.unit.Dp,
    shaded: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(
                if (shaded) {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
                } else {
                    androidx.compose.ui.graphics.Color.Transparent
                }
            )
    ) {
        row.inputs.forEach { value ->
            TableCell(
                text = if (value) "1" else "0",
                width = columnWidth,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        repeat(outputCount) { outputIndex ->
            val value = row.outputs.getOrNull(outputIndex)
            TableCell(
                text = when (value) {
                    true -> "1"
                    false -> "0"
                    null -> "?"
                },
                width = columnWidth,
                color = when (value) {
                    true -> CircuitColors.SignalOn
                    false -> MaterialTheme.colorScheme.onSurfaceVariant
                    null -> CircuitColors.SignalMetastable
                },
                bold = value == true
            )
        }
    }
}

@Composable
private fun TableCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    color: androidx.compose.ui.graphics.Color,
    bold: Boolean = false
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        ),
        color = color,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .width(width)
            .padding(vertical = 5.dp)
    )
}
