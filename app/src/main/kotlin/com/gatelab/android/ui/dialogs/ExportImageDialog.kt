package com.gatelab.android.ui.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gatelab.android.export.ImageExportOptions
import com.gatelab.android.export.ImageFormat
import com.gatelab.android.export.LogicIncludeMode
import com.gatelab.core.circuit.LogicAnalysis

@Composable
fun ExportImageDialog(
    analysis: LogicAnalysis,
    onDismiss: () -> Unit,
    onSave: (ImageExportOptions) -> Unit,
    onShare: (ImageExportOptions) -> Unit
) {
    val hasExpression = analysis.outputs.any { it.expression != null }
    val hasTruthTable = analysis.hasTruthTable

    var format by remember { mutableStateOf(ImageFormat.PNG) }
    var includeExpression by remember { mutableStateOf(false) }
    var includeTruthTable by remember { mutableStateOf(false) }
    var logicMode by remember { mutableStateOf(LogicIncludeMode.SAME_IMAGE) }

    val effectiveOptions = ImageExportOptions(
        format = format,
        includeExpression = includeExpression && hasExpression,
        includeTruthTable = includeTruthTable && hasTruthTable,
        logicMode = logicMode
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Export as image", fontWeight = FontWeight.SemiBold)
                Text(
                    text = "Save or share this circuit as a PNG or SVG picture.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "FORMAT",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImageFormat.entries.forEach { item ->
                        FilterChip(
                            selected = format == item,
                            onClick = { format = item },
                            label = { Text(item.label) }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "LOGIC & TRUTH TABLE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))

                OptionCheckRow(
                    title = "Include Boolean expression",
                    subtitle = if (hasExpression) {
                        "${analysis.outputs.size} output expression(s)"
                    } else {
                        "No expression available for this circuit"
                    },
                    checked = includeExpression && hasExpression,
                    enabled = hasExpression,
                    onCheckedChange = { includeExpression = it }
                )

                OptionCheckRow(
                    title = "Include truth table",
                    subtitle = if (hasTruthTable) {
                        "${analysis.rows.size} row(s)"
                    } else {
                        "No truth table available for this circuit"
                    },
                    checked = includeTruthTable && hasTruthTable,
                    enabled = hasTruthTable,
                    onCheckedChange = { includeTruthTable = it }
                )

                if (effectiveOptions.wantsAnyLogic) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "PLACEMENT",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(4.dp))

                    OptionRadioRow(
                        title = "In same image",
                        subtitle = "Combine the circuit and logic into one ${format.label} file",
                        selected = logicMode == LogicIncludeMode.SAME_IMAGE,
                        onClick = { logicMode = LogicIncludeMode.SAME_IMAGE }
                    )
                    OptionRadioRow(
                        title = "Send / save separately",
                        subtitle = "Keep the circuit image and the logic/truth table separate",
                        selected = logicMode == LogicIncludeMode.SEPARATE,
                        onClick = { logicMode = LogicIncludeMode.SEPARATE }
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = {
                    onDismiss()
                    onSave(effectiveOptions)
                }) {
                    Text("Save")
                }
                TextButton(onClick = {
                    onDismiss()
                    onShare(effectiveOptions)
                }) {
                    Text("Share")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun OptionCheckRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 4.dp)
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = if (enabled) onCheckedChange else null,
            enabled = enabled
        )
        Column(Modifier.padding(start = 6.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OptionRadioRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.padding(start = 6.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
