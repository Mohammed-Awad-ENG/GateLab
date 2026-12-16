package com.gatelab.android.ui.settings

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gatelab.android.ui.render.GatePaths
import com.gatelab.android.ui.theme.CircuitTheme
import com.gatelab.android.ui.theme.CustomThemeSpec
import com.gatelab.android.ui.theme.toCustomSpec
import com.gatelab.android.ui.theme.toTheme
import com.gatelab.core.circuit.ComponentKind
import com.gatelab.core.circuit.Vec2
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

private const val DarkCanvas = 0xFF0B1017L
private const val DarkFill = 0xFF17212DL
private const val LightCanvas = 0xFFF3F5F2L
private const val LightFill = 0xFFFBFCFAL

@Composable
internal fun CustomThemeEditorDialog(
    existing: CircuitTheme?,
    onDismiss: () -> Unit,
    onSave: (CustomThemeSpec) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val initial = remember(existing?.id) {
        existing?.toCustomSpec() ?: CustomThemeSpec.fresh()
    }
    var name by remember(initial.id) { mutableStateOf(initial.name) }
    var isDark by remember(initial.id) { mutableStateOf(initial.isDark) }
    var canvas by remember(initial.id) { mutableStateOf(initial.canvas) }
    var fill by remember(initial.id) { mutableStateOf(initial.fill) }
    var accent by remember(initial.id) { mutableStateOf(initial.accent) }
    var signalOn by remember(initial.id) { mutableStateOf(initial.signalOn) }
    var pickerSlot by remember { mutableStateOf<ColorSlot?>(null) }

    val spec = CustomThemeSpec(
        id = initial.id,
        name = name,
        isDark = isDark,
        canvas = canvas,
        fill = fill,
        accent = accent,
        signalOn = signalOn
    )
    val previewTheme = remember(spec) { spec.toTheme() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 680.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (existing == null) "Create custom theme" else "Edit theme",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Name it, pick your colors, and go.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    NotCircuitPreview(previewTheme)
                    Spacer(Modifier.height(16.dp))

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(32) },
                        label = { Text("Theme name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Base style",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isDark,
                            onClick = {
                                if (!isDark) {
                                    isDark = true
                                    canvas = DarkCanvas
                                    fill = DarkFill
                                }
                            },
                            label = { Text("Dark") }
                        )
                        FilterChip(
                            selected = !isDark,
                            onClick = {
                                if (isDark) {
                                    isDark = false
                                    canvas = LightCanvas
                                    fill = LightFill
                                }
                            },
                            label = { Text("Light") }
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    ColorChoiceRow(
                        label = "Canvas background",
                        color = Color(canvas),
                        onClick = { pickerSlot = ColorSlot.Canvas }
                    )
                    ColorChoiceRow(
                        label = "Component fill",
                        color = Color(fill),
                        onClick = { pickerSlot = ColorSlot.Fill }
                    )
                    ColorChoiceRow(
                        label = "Accent",
                        color = Color(accent),
                        onClick = { pickerSlot = ColorSlot.Accent }
                    )
                    ColorChoiceRow(
                        label = "Signal color",
                        color = Color(signalOn),
                        onClick = { pickerSlot = ColorSlot.Signal }
                    )

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Tap a color circle to open the color wheel.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onDelete != null) {
                            TextButton(
                                onClick = onDelete,
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Delete")
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = onDismiss) {
                            Text("Cancel")
                        }
                        Spacer(Modifier.width(6.dp))
                        Button(
                            onClick = {
                                onSave(spec.copy(name = name.trim().ifBlank { "Custom theme" }))
                            },
                            enabled = name.isNotBlank()
                        ) {
                            Text(if (existing == null) "Create" else "Save")
                        }
                    }
                }
            }
        }
    }

    val slot = pickerSlot
    if (slot != null) {
        ColorWheelDialog(
            initial = when (slot) {
                ColorSlot.Canvas -> Color(canvas)
                ColorSlot.Fill -> Color(fill)
                ColorSlot.Accent -> Color(accent)
                ColorSlot.Signal -> Color(signalOn)
            },
            onDismiss = { pickerSlot = null },
            onConfirm = { picked ->
                when (slot) {
                    ColorSlot.Canvas -> canvas = picked.toArgbLong()
                    ColorSlot.Fill -> fill = picked.toArgbLong()
                    ColorSlot.Accent -> accent = picked.toArgbLong()
                    ColorSlot.Signal -> signalOn = picked.toArgbLong()
                }
                pickerSlot = null
            }
        )
    }
}

private enum class ColorSlot { Canvas, Fill, Accent, Signal }

@Composable
private fun ColorChoiceRow(
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = color.toHex(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ColorWheelDialog(
    initial: Color,
    onDismiss: () -> Unit,
    onConfirm: (Color) -> Unit
) {
    val initialHsv = remember(initial) {
        FloatArray(3).also { AndroidColor.colorToHSV(initial.toArgb(), it) }
    }
    var hue by remember(initial) { mutableStateOf(initialHsv[0]) }
    var saturation by remember(initial) { mutableStateOf(initialHsv[1]) }
    var brightness by remember(initial) { mutableStateOf(initialHsv[2]) }
    val color = Color(
        AndroidColor.HSVToColor(floatArrayOf(hue, saturation, brightness))
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Pick a color", modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Canvas(
                    modifier = Modifier
                        .size(220.dp)
                        .pointerInput(Unit) {
                            val radius = min(size.width, size.height) / 2f
                            val center = Offset(size.width / 2f, size.height / 2f)

                            fun pick(position: Offset) {
                                val dx = position.x - center.x
                                val dy = position.y - center.y
                                val distance = hypot(dx, dy).coerceAtMost(radius)
                                hue = (
                                    Math.toDegrees(
                                        atan2(dy.toDouble(), dx.toDouble())
                                    ).toFloat() + 360f
                                    ) % 360f
                                saturation = (distance / radius).coerceIn(0f, 1f)
                            }

                            awaitEachGesture {
                                val down = awaitFirstDown()
                                pick(down.position)
                                down.consume()
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes
                                        .firstOrNull { it.id == down.id }
                                        ?: break
                                    if (!change.pressed) break
                                    pick(change.position)
                                    change.consume()
                                }
                            }
                        }
                ) {
                    val radius = min(size.width, size.height) / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val rainbow = listOf(
                        Color.Red,
                        Color.Yellow,
                        Color.Green,
                        Color.Cyan,
                        Color.Blue,
                        Color.Magenta,
                        Color.Red
                    )

                    drawCircle(
                        brush = Brush.sweepGradient(colors = rainbow),
                        radius = radius,
                        center = center
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White, Color.Transparent),
                            center = center,
                            radius = radius
                        ),
                        radius = radius,
                        center = center
                    )
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.35f),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )

                    val angle = Math.toRadians(hue.toDouble())
                    val marker = Offset(
                        x = center.x + cos(angle).toFloat() * saturation * radius,
                        y = center.y + sin(angle).toFloat() * saturation * radius
                    )
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.55f),
                        radius = 10.dp.toPx(),
                        center = marker,
                        style = Stroke(width = 4.dp.toPx())
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 9.dp.toPx(),
                        center = marker,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Brightness",
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = brightness,
                    onValueChange = { brightness = it },
                    valueRange = 0f..1f,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = color.toHex(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(color) }) {
                Text("Use color")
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
private fun NotCircuitPreview(theme: CircuitTheme) {
    val palette = theme.palette
    val textMeasurer = rememberTextMeasurer()
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(palette.canvasBackground)

            val step = 20.dp.toPx()
            var x = 0f
            var column = 0
            while (x <= size.width) {
                drawLine(
                    color = if (column % 3 == 0) palette.gridMajor else palette.gridMinor,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1.dp.toPx()
                )
                x += step
                column++
            }
            var y = 0f
            var row = 0
            while (y <= size.height) {
                drawLine(
                    color = if (row % 3 == 0) palette.gridMajor else palette.gridMinor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
                y += step
                row++
            }

            val centerY = size.height * 0.52f
            val buttonRadius = size.height * 0.17f
            val buttonCenter = Offset(size.width * 0.17f, centerY)
            val buttonBorder = 1.2.dp.toPx()

            drawCircle(
                color = palette.componentFillAlt,
                radius = buttonRadius,
                center = buttonCenter
            )
            drawCircle(
                color = palette.componentBorder,
                radius = buttonRadius,
                center = buttonCenter,
                style = Stroke(width = buttonBorder)
            )
            drawCircle(
                color = palette.ledRed.copy(alpha = 0.20f),
                radius = buttonRadius * 0.82f,
                center = buttonCenter
            )
            drawCircle(
                color = palette.ledRed,
                radius = buttonRadius * 0.58f,
                center = buttonCenter
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = buttonRadius * 0.18f,
                center = Offset(
                    buttonCenter.x - buttonRadius * 0.22f,
                    buttonCenter.y - buttonRadius * 0.26f
                )
            )

            val gateUnit = size.height * 0.44f
            val gateCenter = Offset(size.width * 0.50f, centerY)
            val halfGate = gateUnit / 2f
            val wireWidth = 2.dp.toPx()

            drawLine(
                color = palette.signalOff,
                start = Offset(buttonCenter.x + buttonRadius, centerY),
                end = Offset(gateCenter.x - halfGate, centerY),
                strokeWidth = wireWidth,
                cap = StrokeCap.Round
            )

            withTransform({
                translate(gateCenter.x, gateCenter.y)
                scale(gateUnit, gateUnit, pivot = Offset.Zero)
            }) {
                val gate = GatePaths.bodyPath(ComponentKind.NOT, Vec2(1f, 1f))
                drawPath(gate, palette.componentFill)
                drawPath(
                    gate,
                    palette.componentBorder,
                    style = Stroke(width = 0.045f)
                )
            }

            val bubbleRadius = gateUnit * 0.09f
            val bubbleCenter = Offset(
                gateCenter.x + halfGate + bubbleRadius * 1.1f,
                centerY
            )
            drawCircle(palette.componentFill, bubbleRadius, bubbleCenter)
            drawCircle(
                palette.componentBorder,
                bubbleRadius,
                bubbleCenter,
                style = Stroke(width = 1.2.dp.toPx())
            )

            val ledCenter = Offset(size.width * 0.86f, centerY)
            drawLine(
                color = palette.signalOn,
                start = Offset(bubbleCenter.x + bubbleRadius, centerY),
                end = Offset(ledCenter.x - 12.dp.toPx(), centerY),
                strokeWidth = wireWidth,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = palette.signalOn.copy(alpha = 0.18f),
                radius = 18.dp.toPx(),
                center = ledCenter
            )
            drawCircle(
                color = palette.ledGreen,
                radius = 8.dp.toPx(),
                center = ledCenter
            )
            drawCircle(
                color = palette.signalOn,
                radius = 8.dp.toPx(),
                center = ledCenter,
                style = Stroke(width = wireWidth)
            )

            drawRoundRect(
                color = palette.componentSelectedBorder,
                topLeft = Offset(
                    gateCenter.x - gateUnit * 0.65f,
                    centerY - gateUnit * 0.65f
                ),
                size = Size(gateUnit * 1.3f, gateUnit * 1.3f),
                cornerRadius = CornerRadius(8.dp.toPx()),
                style = Stroke(width = 1.5.dp.toPx())
            )

            val labelStyle = TextStyle(
                color = palette.componentText,
                fontSize = 10.sp
            )
            listOf(
                "BTN" to Offset(buttonCenter.x, centerY + buttonRadius + 8.dp.toPx()),
                "NOT" to Offset(gateCenter.x, centerY + gateUnit * 0.65f + 8.dp.toPx()),
                "OUT" to Offset(ledCenter.x, centerY + 22.dp.toPx())
            ).forEach { (label, position) ->
                val layout = textMeasurer.measure(label, labelStyle)
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(
                        position.x - layout.size.width / 2f,
                        position.y
                    )
                )
            }
        }

        Text(
            text = "Theme preview",
            style = MaterialTheme.typography.labelSmall,
            color = palette.mutedText,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        )
    }
}

private fun Color.toHex(): String = "#%06X".format(toArgb() and 0xFFFFFF)

private fun Color.toArgbLong(): Long = toArgb().toLong() and 0xFFFFFFFFL
