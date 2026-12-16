package com.gatelab.android.ui.inspector

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gatelab.android.ui.CircuitUiState
import com.gatelab.android.ui.palette.ComponentThumbnail
import com.gatelab.android.ui.render.ColorUtils
import com.gatelab.android.ui.theme.CircuitColors
import com.gatelab.core.circuit.ComponentCatalog
import com.gatelab.core.circuit.ComponentGeometry
import com.gatelab.core.circuit.ComponentKind
import com.gatelab.core.circuit.DigitalComponent
import com.gatelab.core.circuit.ICDefinition
import com.gatelab.core.circuit.LabelCatalog
import com.gatelab.core.circuit.LabelFont
import com.gatelab.core.circuit.LabelStyle
import com.gatelab.core.circuit.LabelWeight
import com.gatelab.core.circuit.isLabelKind
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PropertiesSheet(
    uiState: CircuitUiState,
    onDismiss: () -> Unit,
    onLabel: (String) -> Unit,
    onText: (String) -> Unit,
    onRotation: (Int) -> Unit,
    onInputCount: (Int) -> Unit,
    onSelectCount: (Int) -> Unit,
    onBitWidth: (Int) -> Unit,
    onConstantValue: (Int) -> Unit,
    onColor: (String?) -> Unit,
    onLabelFont: (LabelFont) -> Unit,
    onLabelStyle: (LabelStyle) -> Unit,
    onLabelWeight: (LabelWeight) -> Unit,
    onLabelBackground: (Boolean) -> Unit,
    onLabelBackgroundColor: (String?) -> Unit,
    onLabelWidth: (Float) -> Unit,
    onLabelHeight: (Float) -> Unit,
    onDelay: (Int) -> Unit,
    onPaused: (Boolean) -> Unit,
    onChannels: (Int) -> Unit,
    onSamples: (Int) -> Unit,
    onWireColor: (String?) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding()
        ) {
            val component = uiState.singleSelectedComponent
            val wire = uiState.selectedWire
            when {
                component != null -> ComponentProperties(
                    component = component,
                    icDefinitions = uiState.icDefinitions,
                    onLabel = onLabel,
                    onText = onText,
                    onRotation = onRotation,
                    onInputCount = onInputCount,
                    onSelectCount = onSelectCount,
                    onBitWidth = onBitWidth,
                    onConstantValue = onConstantValue,
                    onColor = onColor,
                    onLabelFont = onLabelFont,
                    onLabelStyle = onLabelStyle,
                    onLabelWeight = onLabelWeight,
                    onLabelBackground = onLabelBackground,
                    onLabelBackgroundColor = onLabelBackgroundColor,
                    onLabelWidth = onLabelWidth,
                    onLabelHeight = onLabelHeight,
                    onDelay = onDelay,
                    onPaused = onPaused,
                    onChannels = onChannels,
                    onSamples = onSamples,
                    onDuplicate = onDuplicate,
                    onDelete = {
                        onDelete()
                        onDismiss()
                    }
                )
                wire != null -> WireProperties(
                    colorHex = wire.colorHex,
                    onWireColor = onWireColor,
                    onDelete = {
                        onDelete()
                        onDismiss()
                    }
                )
                else -> Text(
                    text = "Select a component or wire to edit its properties.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ComponentProperties(
    component: DigitalComponent,
    icDefinitions: List<ICDefinition>,
    onLabel: (String) -> Unit,
    onText: (String) -> Unit,
    onRotation: (Int) -> Unit,
    onInputCount: (Int) -> Unit,
    onSelectCount: (Int) -> Unit,
    onBitWidth: (Int) -> Unit,
    onConstantValue: (Int) -> Unit,
    onColor: (String?) -> Unit,
    onLabelFont: (LabelFont) -> Unit,
    onLabelStyle: (LabelStyle) -> Unit,
    onLabelWeight: (LabelWeight) -> Unit,
    onLabelBackground: (Boolean) -> Unit,
    onLabelBackgroundColor: (String?) -> Unit,
    onLabelWidth: (Float) -> Unit,
    onLabelHeight: (Float) -> Unit,
    onDelay: (Int) -> Unit,
    onPaused: (Boolean) -> Unit,
    onChannels: (Int) -> Unit,
    onSamples: (Int) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(64.dp)
        ) {
            ComponentThumbnail(
                kind = component.kind,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(
                text = component.kind.displayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = component.kind.category.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    Spacer(Modifier.height(18.dp))
    val linkedChip = if (component.kind == ComponentKind.IC) {
        icDefinitions.firstOrNull { it.id == component.icId }
    } else {
        null
    }
    val hint = when (component.kind) {
        ComponentKind.INPUT_PIN ->
            "Chip input. Its label becomes the external pin name when this circuit is " +
                "packaged. Tap it on the canvas to change its value."
        ComponentKind.OUTPUT_PIN ->
            "Chip output. Its label becomes the external pin name when this circuit is packaged."
        ComponentKind.IC -> if (linkedChip != null) {
            "Chip \"${linkedChip.name}\" · ${linkedChip.inputCount} inputs, " +
                "${linkedChip.outputCount} outputs. Inputs are on the left, outputs on the right."
        } else {
            "This chip template is missing. Pins are preserved, but its outputs stay Off. " +
                "Recreate or import \"${component.icName.ifBlank { component.icId ?: "chip" }}\" to simulate it."
        }
        else -> null
    }
    if (hint != null) {
        Spacer(Modifier.height(12.dp))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (component.kind == ComponentKind.IC && linkedChip == null) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = if (component.kind == ComponentKind.IC && linkedChip == null) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.padding(12.dp)
            )
        }
    }

    Spacer(Modifier.height(18.dp))
    if (component.kind.isLabelKind) {
        SectionLabel("Text")
        var textValue by remember(component.id) { mutableStateOf(component.text) }
        LaunchedEffect(component.id, textValue) {
            if (textValue != component.text) {
                delay(350)
                onText(textValue)
            }
        }
        OutlinedTextField(
            value = textValue,
            onValueChange = { textValue = it },
            placeholder = { Text(LabelCatalog.defaultText(component.kind)) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            maxLines = 4
        )

        Spacer(Modifier.height(8.dp))
        LabelStyleControls(
            component = component,
            onColor = onColor,
            onLabelFont = onLabelFont,
            onLabelStyle = onLabelStyle,
            onLabelWeight = onLabelWeight,
            onLabelBackground = onLabelBackground,
            onLabelBackgroundColor = onLabelBackgroundColor,
            onLabelWidth = onLabelWidth,
            onLabelHeight = onLabelHeight
        )
        Spacer(Modifier.height(12.dp))
    } else {
        SectionLabel("Label")
        var labelText by remember(component.id) { mutableStateOf(component.label) }
        LaunchedEffect(component.id, labelText) {
            if (labelText != component.label) {
                delay(350)
                onLabel(labelText)
            }
        }
        OutlinedTextField(
            value = labelText,
            onValueChange = { labelText = it },
            singleLine = true,
            placeholder = { Text(component.kind.shortName) },
            modifier = Modifier.fillMaxWidth()
        )
    }

    Spacer(Modifier.height(16.dp))
    SectionLabel("Rotation")
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
        for (step in 0..3) {
            FilterChip(
                selected = component.normalizedRotation == step,
                onClick = { onRotation(step) },
                label = { Text("${step * 90}°") }
            )
        }
    }

    val configurableGate = component.kind in ComponentCatalog.gateKinds &&
        component.kind.configurableInputs
    when {
        configurableGate -> {
            Spacer(Modifier.height(8.dp))
            StepperRow(
                label = "Inputs",
                value = component.inputCount,
                range = component.kind.minInputCount..component.kind.maxInputCount,
                onChange = onInputCount
            )
        }

        component.kind == ComponentKind.SEGMENT_DISPLAY -> {
            Spacer(Modifier.height(8.dp))
            SectionLabel("Segments")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(7, 9, 14, 16).forEach { count ->
                    FilterChip(
                        selected = component.inputCount == count,
                        onClick = { onInputCount(count) },
                        label = { Text("$count") }
                    )
                }
            }
        }

        component.kind in setOf(
            ComponentKind.MULTIPLEXER,
            ComponentKind.DEMULTIPLEXER,
            ComponentKind.ENCODER,
            ComponentKind.DECODER
        ) -> {
            Spacer(Modifier.height(8.dp))
            StepperRow(
                label = "Select lines",
                value = component.selectCount,
                range = component.kind.minSelectCount..component.kind.maxSelectCount,
                onChange = onSelectCount
            )
            Text(
                text = "${1 shl component.selectCount} data lines",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        component.kind == ComponentKind.COMPARATOR -> {
            Spacer(Modifier.height(8.dp))
            StepperRow(
                label = "Bit width",
                value = component.bitWidth,
                range = 1..4,
                onChange = onBitWidth
            )
        }

        component.kind == ComponentKind.CONSTANT_NUMBER -> {
            Spacer(Modifier.height(8.dp))
            StepperRow(
                label = "Value (0-15)",
                value = component.value,
                range = 0..15,
                onChange = onConstantValue
            )
        }

        component.kind == ComponentKind.CLOCK -> {
            Spacer(Modifier.height(8.dp))
            StepperRow(
                label = "Tick delay",
                value = component.delayTicks,
                range = 1..20,
                onChange = onDelay,
                suffix = "ticks"
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Paused",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium
                )
                Switch(checked = component.paused, onCheckedChange = onPaused)
            }
        }

        component.kind == ComponentKind.OSCILLOSCOPE -> {
            Spacer(Modifier.height(8.dp))
            StepperRow(
                label = "Channels",
                value = component.channels,
                range = 1..8,
                onChange = onChannels
            )
            Spacer(Modifier.height(10.dp))
            SectionLabel("Samples")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(32, 64, 128, 256).forEach { count ->
                    FilterChip(
                        selected = component.samples == count,
                        onClick = { onSamples(count) },
                        label = { Text("$count") }
                    )
                }
            }
        }
    }

    if (component.kind == ComponentKind.LED) {
        Spacer(Modifier.height(16.dp))
        SectionLabel("LED color")
        ColorSwatches(current = component.colorHex, onSelect = onColor)
    }

    Spacer(Modifier.height(20.dp))
    HorizontalDivider()
    Spacer(Modifier.height(14.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = onDuplicate, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Duplicate")
        }
        Button(
            onClick = onDelete,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
            ),
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Delete")
        }
    }
}

@Composable
private fun LabelStyleControls(
    component: DigitalComponent,
    onColor: (String?) -> Unit,
    onLabelFont: (LabelFont) -> Unit,
    onLabelStyle: (LabelStyle) -> Unit,
    onLabelWeight: (LabelWeight) -> Unit,
    onLabelBackground: (Boolean) -> Unit,
    onLabelBackgroundColor: (String?) -> Unit,
    onLabelWidth: (Float) -> Unit,
    onLabelHeight: (Float) -> Unit
) {
    val size = ComponentGeometry.size(component)

    SectionLabel("Resize")
    Text(
        text = "Drag the corner handle on the label, or fine tune its box here.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    LabelDimensionRow(
        label = "Width",
        value = size.x,
        range = LabelCatalog.MIN_WIDTH..LabelCatalog.MAX_WIDTH,
        step = 0.2f,
        onChange = onLabelWidth
    )
    LabelDimensionRow(
        label = "Height",
        value = size.y,
        range = LabelCatalog.MIN_HEIGHT..LabelCatalog.MAX_HEIGHT,
        step = 0.1f,
        onChange = onLabelHeight
    )

    Spacer(Modifier.height(12.dp))
    SectionLabel("Font")
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
        LabelFont.entries.forEach { font ->
            FilterChip(
                selected = component.labelFont == font,
                onClick = { onLabelFont(font) },
                label = { Text(font.displayName) }
            )
        }
    }

    Spacer(Modifier.height(8.dp))
    SectionLabel("Style")
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
        LabelStyle.entries.forEach { style ->
            FilterChip(
                selected = component.labelStyle == style,
                onClick = { onLabelStyle(style) },
                label = { Text(style.displayName) }
            )
        }
    }

    Spacer(Modifier.height(8.dp))
    SectionLabel("Thickness")
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
        LabelWeight.entries.forEach { weight ->
            FilterChip(
                selected = component.labelWeight == weight,
                onClick = { onLabelWeight(weight) },
                label = { Text(weight.displayName) }
            )
        }
    }

    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "Background",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = if (component.labelBackground) {
                    "Filled rounded label box"
                } else {
                    "Text only, no fill"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = component.labelBackground, onCheckedChange = onLabelBackground)
    }
    if (component.labelBackground) {
        Spacer(Modifier.height(10.dp))
        SectionLabel("Background color")
        ColorSwatches(
            current = component.labelBackgroundColorHex,
            onSelect = onLabelBackgroundColor,
            options = labelBackgroundColorOptions
        )
    }

    Spacer(Modifier.height(14.dp))
    SectionLabel("Text color")
    ColorSwatches(
        current = component.colorHex,
        onSelect = onColor,
        options = labelTextColorOptions
    )
}

@Composable
private fun LabelDimensionRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    onChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        FilledTonalIconButton(
            onClick = { onChange((value - step).coerceIn(range)) },
            enabled = value > range.start + 0.001f
        ) {
            Icon(Icons.Default.Remove, contentDescription = "Decrease $label")
        }
        Text(
            text = formatLabelDimension(value),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.width(54.dp)
        )
        FilledTonalIconButton(
            onClick = { onChange((value + step).coerceIn(range)) },
            enabled = value < range.endInclusive - 0.001f
        ) {
            Icon(Icons.Default.Add, contentDescription = "Increase $label")
        }
    }
}

private fun formatLabelDimension(value: Float): String {
    val rounded = (value * 100f).roundToInt() / 100f
    return if (rounded % 1f == 0f) {
        rounded.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
    }
}

@Composable
private fun WireProperties(
    colorHex: String?,
    onWireColor: (String?) -> Unit,
    onDelete: () -> Unit
) {
    Text(
        text = "Wire",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold
    )
    Text(
        text = "Select a color for this connection.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(16.dp))
    SectionLabel("Wire color")
    ColorSwatches(current = colorHex, onSelect = onWireColor)
    Spacer(Modifier.height(20.dp))
    HorizontalDivider()
    Spacer(Modifier.height(14.dp))
    Button(
        onClick = onDelete,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Delete wire")
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun StepperRow(
    label: String,
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
    suffix: String = ""
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = if (suffix.isBlank()) "" else suffix,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FilledTonalIconButton(
            onClick = { onChange((value - 1).coerceIn(range)) },
            enabled = value > range.first
        ) {
            Icon(Icons.Default.Remove, contentDescription = "Decrease")
        }
        Text(
            text = value.toString(),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.width(42.dp)
        )
        FilledTonalIconButton(
            onClick = { onChange((value + 1).coerceIn(range)) },
            enabled = value < range.last
        ) {
            Icon(Icons.Default.Add, contentDescription = "Increase")
        }
    }
}

private val defaultColorOptions = listOf<Pair<String?, String>>(
    null to "Default",
    "#EF4444" to "Red",
    "#22C55E" to "Green",
    "#38BDF8" to "Blue",
    "#FACC15" to "Amber",
    "#F8FAFC" to "White"
)

private val labelTextColorOptions = defaultColorOptions + ("#0F172A" to "Ink")

private val labelBackgroundColorOptions = listOf<Pair<String?, String>>(
    null to "Default",
    "#0F172A" to "Ink",
    "#334155" to "Slate",
    "#2563EB" to "Blue",
    "#0D9488" to "Teal",
    "#F59E0B" to "Amber",
    "#E11D48" to "Rose",
    "#FEF3C7" to "Cream",
    "#F8FAFC" to "White"
)

@Composable
private fun ColorSwatches(
    current: String?,
    onSelect: (String?) -> Unit,
    options: List<Pair<String?, String>> = defaultColorOptions
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        options.forEach { (hex, name) ->
            val swatch = hex?.let(ColorUtils::parse) ?: CircuitColors.SignalOff
            val selected = current == hex
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .border(
                            BorderStroke(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                }
                            ),
                            shape = CircleShape
                        )
                        .clickable { onSelect(hex) }
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
