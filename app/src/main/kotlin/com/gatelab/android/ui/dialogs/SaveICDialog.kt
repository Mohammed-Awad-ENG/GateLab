package com.gatelab.android.ui.dialogs

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gatelab.core.circuit.ICPackagePin
import com.gatelab.core.circuit.ICPinLayout
import com.gatelab.core.circuit.ICPinSide
import com.gatelab.core.circuit.PortDirection
import com.gatelab.core.circuit.Vec2
import kotlin.math.min

/**
 * Packages the visible circuit as a reusable chip. External pins come from the
 * Input Pin and Output Pin components placed on the canvas. Each pin's edge can be
 * changed in the layout preview before saving.
 */
@Composable
fun SaveICDialog(
    defaultName: String,
    pins: List<ICPackagePin>,
    editing: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (String, Map<String, ICPinSide>) -> Unit
) {
    var name by remember(defaultName) { mutableStateOf(defaultName) }
    val choices = remember(pins) {
        mutableStateMapOf<String, ICPinSide>().apply {
            pins.forEach { pin ->
                val initial = pin.side.takeUnless { it == ICPinSide.AUTO }
                    ?: if (pin.direction == PortDirection.INPUT) ICPinSide.LEFT else ICPinSide.RIGHT
                put(pin.componentId, initial)
            }
        }
    }

    val inputCount = pins.count { it.direction == PortDirection.INPUT }
    val outputCount = pins.count { it.direction == PortDirection.OUTPUT }
    val canPackage = inputCount > 0 && outputCount > 0 && name.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = if (editing) "Update chip" else "Save as chip",
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (editing) {
                        "Apply these changes to the existing chip. Its identity and placement stay the same."
                    } else {
                        "Reuse this circuit as a component in other circuits."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Chip name") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PinCountBadge(if (inputCount == 1) "Input" else "Inputs", inputCount)
                    PinCountBadge(if (outputCount == 1) "Output" else "Outputs", outputCount)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Input Pins become chip inputs. Output Pins become chip outputs. " +
                        "Names come from their labels.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (inputCount == 0 || outputCount == 0) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Add at least one Input Pin and one Output Pin before packaging.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (pins.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    ChipPinPreview(
                        pins = pins,
                        sides = choices,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "PIN LAYOUT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = {
                                pins.forEach { pin ->
                                    choices[pin.componentId] =
                                        if (pin.direction == PortDirection.INPUT) {
                                            ICPinSide.LEFT
                                        } else {
                                            ICPinSide.RIGHT
                                        }
                                }
                            }
                        ) {
                            Text("Defaults")
                        }
                    }
                    pins.forEach { pin ->
                        PinLayoutRow(
                            pin = pin,
                            side = choices[pin.componentId] ?: pin.side,
                            onSide = { choices[pin.componentId] = it }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Pins are spaced automatically along each edge in packaging order.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim(), choices.toMap()) },
                enabled = canPackage
            ) {
                Text(if (editing) "Update chip" else "Save chip")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun PinLayoutRow(
    pin: ICPackagePin,
    side: ICPinSide,
    onSide: (ICPinSide) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        val isInput = pin.direction == PortDirection.INPUT
        Surface(
            shape = RoundedCornerShape(5.dp),
            color = if (isInput) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
            }
        ) {
            Text(
                text = if (isInput) "IN" else "OUT",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = pin.name,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        PinSideSelector(side = side, onSide = onSide)
    }
}

@Composable
private fun PinSideSelector(
    side: ICPinSide,
    onSide: (ICPinSide) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Text(side.displayName, style = MaterialTheme.typography.labelMedium)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            listOf(ICPinSide.LEFT, ICPinSide.TOP, ICPinSide.RIGHT, ICPinSide.BOTTOM).forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.displayName) },
                    onClick = {
                        onSide(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

/**
 * Live, schematic-style preview of the package. It deliberately uses the same
 * [ICPinLayout] math as the canvas so saved chips look like the preview.
 */
@Composable
private fun ChipPinPreview(
    pins: List<ICPackagePin>,
    sides: Map<String, ICPinSide>,
    modifier: Modifier = Modifier
) {
    val inputPins = pins.filter { it.direction == PortDirection.INPUT }
    val outputPins = pins.filter { it.direction == PortDirection.OUTPUT }
    val inputLabels = inputPins.map { it.name }
    val outputLabels = outputPins.map { it.name }
    val inputSides = inputPins.map { sides[it.componentId] ?: ICPinSide.LEFT }
    val outputSides = outputPins.map { sides[it.componentId] ?: ICPinSide.RIGHT }
    val body = ICPinLayout.bodySize(inputLabels, outputLabels, inputSides, outputSides)
    val layoutPins = ICPinLayout.pins(inputLabels, outputLabels, inputSides, outputSides)
    val maxSidePins = layoutPins.groupingBy { it.side }.eachCount().values.maxOrNull() ?: 0
    val previewHeight = (142 + maxSidePins.coerceAtLeast(2) * 5).coerceIn(152, 194).dp
    val labelSp = when {
        maxSidePins >= 7 -> 6.5f
        maxSidePins >= 5 -> 7.5f
        maxSidePins >= 4 -> 8f
        else -> 9f
    }

    val inputColor = MaterialTheme.colorScheme.primary
    val outputColor = MaterialTheme.colorScheme.tertiary
    val bodyFill = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val bodyBorder = MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)
    val mutedText = MaterialTheme.colorScheme.onSurfaceVariant
    val density = LocalDensity.current
    val labelTextPx = with(density) { labelSp.sp.toPx() }
    val centerTextPx = with(density) { 12.sp.toPx() }

    Canvas(modifier = modifier.height(previewHeight)) {
        val horizontalMargin = 56.dp.toPx()
        val verticalMargin = 24.dp.toPx()
        val scale = min(
            (size.width - horizontalMargin * 2f) / (body.x + 2.0f),
            (size.height - verticalMargin * 2f) / (body.y + 1.2f)
        ).coerceAtLeast(1f)
        val center = Offset(size.width / 2f, size.height / 2f)
        val halfW = body.x * scale / 2f
        val halfH = body.y * scale / 2f

        fun project(v: Vec2): Offset = Offset(center.x + v.x * scale, center.y + v.y * scale)

        drawRoundRect(
            color = bodyFill,
            topLeft = Offset(center.x - halfW, center.y - halfH),
            size = Size(halfW * 2f, halfH * 2f),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
        )
        drawRoundRect(
            color = bodyBorder,
            topLeft = Offset(center.x - halfW, center.y - halfH),
            size = Size(halfW * 2f, halfH * 2f),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
            style = Stroke(width = 1.6.dp.toPx())
        )
        drawCircle(
            color = bodyBorder.copy(alpha = 0.8f),
            radius = 3.5.dp.toPx(),
            center = project(Vec2(-body.x / 2f + 0.24f, -body.y / 2f + 0.24f)),
            style = Stroke(width = 1.2.dp.toPx())
        )

        val paint = Paint().apply {
            isAntiAlias = true
            textSize = labelTextPx
            typeface = Typeface.DEFAULT_BOLD
        }
        val stemColor = Color.Gray.copy(alpha = 0.9f)
        layoutPins.forEach { pin ->
            val origin = project(pin.anchor.origin)
            val target = project(pin.anchor.target)
            drawLine(
                color = stemColor,
                start = origin,
                end = target,
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
            val color = if (pin.direction == PortDirection.INPUT) inputColor else outputColor
            paint.color = color.toArgb()
            when (pin.side) {
                ICPinSide.LEFT -> {
                    paint.textAlign = Paint.Align.RIGHT
                    drawContext.canvas.nativeCanvas.drawText(
                        pin.label,
                        target.x - 5.dp.toPx(),
                        target.y + labelTextPx * 0.35f,
                        paint
                    )
                }
                ICPinSide.RIGHT -> {
                    paint.textAlign = Paint.Align.LEFT
                    drawContext.canvas.nativeCanvas.drawText(
                        pin.label,
                        target.x + 5.dp.toPx(),
                        target.y + labelTextPx * 0.35f,
                        paint
                    )
                }
                ICPinSide.TOP -> {
                    paint.textAlign = Paint.Align.CENTER
                    drawContext.canvas.nativeCanvas.drawText(
                        pin.label,
                        target.x,
                        target.y - 5.dp.toPx(),
                        paint
                    )
                }
                ICPinSide.BOTTOM -> {
                    paint.textAlign = Paint.Align.CENTER
                    drawContext.canvas.nativeCanvas.drawText(
                        pin.label,
                        target.x,
                        target.y + labelTextPx + 5.dp.toPx(),
                        paint
                    )
                }
                ICPinSide.AUTO -> Unit
            }
        }

        val centerPaint = Paint().apply {
            isAntiAlias = true
            textSize = centerTextPx
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
            color = mutedText.toArgb()
        }
        drawContext.canvas.nativeCanvas.drawText(
            "IC",
            center.x,
            center.y + centerTextPx * 0.35f,
            centerPaint
        )
    }
}

@Composable
private fun PinCountBadge(label: String, count: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
