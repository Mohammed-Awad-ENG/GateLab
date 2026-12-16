package com.gatelab.android.ui.palette

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gatelab.android.ui.render.GatePaths
import com.gatelab.android.ui.theme.CircuitColors
import com.gatelab.core.circuit.ComponentCatalog
import com.gatelab.core.circuit.ComponentCategory
import com.gatelab.core.circuit.ComponentKind
import com.gatelab.core.circuit.ICDefinition
import com.gatelab.core.circuit.LabelCatalog
import com.gatelab.core.circuit.Vec2
import com.gatelab.core.circuit.isLabelKind
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComponentPaletteSheet(
    selectedCategory: ComponentCategory,
    onSelectCategory: (ComponentCategory) -> Unit,
    onAdd: (ComponentKind) -> Unit,
    icDefinitions: List<ICDefinition> = emptyList(),
    onAddIC: (ICDefinition) -> Unit = {},
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Add component",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                ComponentCategory.entries.forEach { category ->
                    FilterChip(
                        selected = category == selectedCategory,
                        onClick = { onSelectCategory(category) },
                        label = { Text(category.displayName) }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            if (selectedCategory == ComponentCategory.CHIPS) {
                if (icDefinitions.isEmpty()) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text(
                                text = "No chips yet",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Add Input Pin and Output Pin components to a circuit, " +
                                    "then use Save as IC from the overflow menu to package it.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(380.dp)
                    ) {
                        items(icDefinitions, key = { it.id }) { definition ->
                            ICCard(
                                definition = definition,
                                onClick = { onAddIC(definition) }
                            )
                        }
                    }
                }
            } else {
                val kinds = ComponentKind.entries.filter {
                    it.category == selectedCategory &&
                        it != ComponentKind.WIRE_NODE &&
                        it != ComponentKind.IC
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                ) {
                    items(kinds, key = { it.name }) { kind ->
                        PaletteCard(kind = kind, onClick = { onAdd(kind) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ICCard(definition: ICDefinition, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .height(78.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            ComponentThumbnail(kind = ComponentKind.IC, modifier = Modifier.size(52.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = definition.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
                Text(
                    text = "${definition.inputCount} in · ${definition.outputCount} out",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PaletteCard(kind: ComponentKind, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .height(78.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            ComponentThumbnail(kind = kind, modifier = Modifier.size(52.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = kind.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = if (kind.isLabelKind) LabelCatalog.paletteHint(kind) else kind.shortName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Small vector preview used by palette cards and the properties sheet. */
@Composable
fun ComponentThumbnail(kind: ComponentKind, modifier: Modifier = Modifier) {
    if (kind.isLabelKind) {
        LabelThumbnail(kind = kind, modifier = modifier)
        return
    }
    Canvas(modifier = modifier) {
        val unit = min(size.width, size.height) / 1.9f
        if (unit <= 0f) return@Canvas
        withTransform({
            translate(size.width / 2f, size.height / 2f)
            scale(unit, unit, pivot = Offset.Zero)
        }) {
            drawThumbnail(kind)
        }
    }
}

/**
 * Label previews are built from Compose text and shapes so the glyphs stay crisp and
 * readable at icon size, with a clearly distinct look for each label type.
 */
@Composable
private fun LabelThumbnail(kind: ComponentKind, modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when (kind) {
            ComponentKind.LABEL_HEADING -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "H1",
                        color = CircuitColors.ComponentText,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.SansSerif,
                        lineHeight = 22.sp,
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .width(22.dp)
                            .height(3.dp)
                            .background(CircuitColors.SignalOn, RoundedCornerShape(2.dp))
                    )
                }
            }

            ComponentKind.LABEL_NOTE -> {
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(38.dp)
                        .background(Color(0xFFFEF3C7), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Note",
                        color = Color(0xFF3B2F1E),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif,
                        maxLines = 1
                    )
                }
            }

            ComponentKind.LABEL_BADGE -> {
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(22.dp)
                        .background(Color(0xFF2563EB), RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "TAG",
                        color = Color(0xFFF8FAFC),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.SansSerif,
                        letterSpacing = 0.6.sp,
                        maxLines = 1
                    )
                }
            }

            ComponentKind.LABEL_CODE -> {
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(32.dp)
                        .background(Color(0xFF0F172A), RoundedCornerShape(6.dp))
                        .border(1.dp, Color(0xFF334155), RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "</>",
                        color = Color(0xFF7DD3FC),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                }
            }

            else -> {
                Text(
                    text = "T",
                    color = CircuitColors.ComponentText,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.SansSerif,
                    maxLines = 1
                )
            }
        }
    }
}

private fun DrawScope.drawThumbnail(kind: ComponentKind) {
    val fill = CircuitColors.ComponentFill
    val border = CircuitColors.ComponentBorder
    val stroke = Stroke(width = 0.05f)
    val text = CircuitColors.ComponentText

    fun body(size: Vec2, radius: Float = 0.08f) {
        drawRoundRect(
            color = fill,
            topLeft = Offset(-size.x / 2f, -size.y / 2f),
            size = Size(size.x, size.y),
            cornerRadius = CornerRadius(radius, radius)
        )
        drawRoundRect(
            color = border,
            topLeft = Offset(-size.x / 2f, -size.y / 2f),
            size = Size(size.x, size.y),
            cornerRadius = CornerRadius(radius, radius),
            style = stroke
        )
    }

    fun pinLine(x0: Float, y0: Float, x1: Float, y1: Float) {
        drawLine(border, Offset(x0, y0), Offset(x1, y1), strokeWidth = 0.045f)
    }

    fun label(
        value: String,
        y: Float = 0.12f,
        size: Float = 0.30f,
        color: Color = text,
        typeface: Typeface = Typeface.DEFAULT_BOLD
    ) {
        val paint = Paint().apply {
            this.color = color.toArgb()
            textSize = size
            textAlign = Paint.Align.CENTER
            this.typeface = typeface
            isAntiAlias = true
        }
        drawContext.canvas.nativeCanvas.drawText(value, 0f, y, paint)
    }

    when {
        kind in ComponentCatalog.gateKinds -> {
            val gateSize = if (GatePaths.isOrStyle(kind)) Vec2(1.2f, 1f) else Vec2(1f, 1f)
            val path = GatePaths.bodyPath(kind, gateSize)
            drawPath(path, fill)
            drawPath(path, border, style = stroke)
            if (kind == ComponentKind.XOR || kind == ComponentKind.XNOR) {
                drawPath(GatePaths.xorArcPath(gateSize), border, style = stroke)
            }
            if (GatePaths.isInverted(kind)) {
                val cx = gateSize.x / 2f + 0.07f
                drawCircle(fill, radius = 0.075f, center = Offset(cx, 0f))
                drawCircle(border, radius = 0.075f, center = Offset(cx, 0f), style = stroke)
            }
            val inputCount = if (kind == ComponentKind.BUF || kind == ComponentKind.NOT) 1 else 2
            if (inputCount == 1) {
                pinLine(-0.82f, 0f, -0.48f, 0f)
            } else {
                pinLine(-0.82f, -0.18f, -0.52f, -0.18f)
                pinLine(-0.82f, 0.18f, -0.52f, 0.18f)
            }
            pinLine(gateSize.x / 2f + 0.14f, 0f, 0.86f, 0f)
        }

        kind == ComponentKind.SWITCH -> {
            body(Vec2(1.24f, 1.54f), radius = 0.16f)
            drawRoundRect(
                color = CircuitColors.ComponentFillAlt,
                topLeft = Offset(-0.46f, -0.58f),
                size = Size(0.92f, 1.16f),
                cornerRadius = CornerRadius(0.12f, 0.12f)
            )
            drawRoundRect(
                color = CircuitColors.SignalOn,
                topLeft = Offset(-0.34f, -0.44f),
                size = Size(0.68f, 0.34f),
                cornerRadius = CornerRadius(0.09f, 0.09f)
            )
            pinLine(0.62f, 0f, 0.86f, 0f)
        }

        kind == ComponentKind.BUTTON -> {
            drawCircle(
                color = CircuitColors.ComponentFillAlt,
                radius = 0.58f,
                center = Offset.Zero
            )
            drawCircle(
                color = border,
                radius = 0.58f,
                center = Offset.Zero,
                style = stroke
            )
            drawCircle(
                color = CircuitColors.LedRed.copy(alpha = 0.35f),
                radius = 0.44f,
                center = Offset.Zero
            )
            drawCircle(
                color = CircuitColors.LedRed,
                radius = 0.29f,
                center = Offset.Zero
            )
            pinLine(0.58f, 0f, 0.86f, 0f)
        }

        kind == ComponentKind.CLOCK -> {
            body(Vec2(1.2f, 0.84f), radius = 0.10f)
            drawPath(GatePaths.clockWavePath(), CircuitColors.SignalOn, style = Stroke(width = 0.055f))
            pinLine(0.60f, 0f, 0.86f, 0f)
        }

        kind == ComponentKind.CONSTANT_HIGH || kind == ComponentKind.CONSTANT_LOW -> {
            drawCircle(fill, radius = 0.52f, center = Offset.Zero)
            drawCircle(border, radius = 0.52f, center = Offset.Zero, style = stroke)
            drawPath(
                GatePaths.constantRailPath(),
                if (kind == ComponentKind.CONSTANT_HIGH) CircuitColors.SignalOn else CircuitColors.SignalOff,
                style = Stroke(width = 0.05f)
            )
            label(if (kind == ComponentKind.CONSTANT_HIGH) "1" else "0", y = 0.48f, size = 0.30f)
            pinLine(0.52f, 0f, 0.86f, 0f)
        }

        kind == ComponentKind.CONSTANT_NUMBER -> {
            body(Vec2(1.2f, 1.2f), radius = 0.12f)
            label("7", y = 0.14f, size = 0.55f)
            pinLine(0.60f, 0f, 0.86f, 0f)
        }

        kind == ComponentKind.INPUT_PIN -> {
            body(Vec2(1.10f, 0.78f), radius = 0.12f)
            label("IN", y = 0.10f, size = 0.26f)
            val arrow = Path().apply {
                moveTo(-0.10f, -0.16f)
                lineTo(0.14f, 0f)
                lineTo(-0.10f, 0.16f)
            }
            drawPath(arrow, CircuitColors.SignalOn.copy(alpha = 0.75f))
            pinLine(0.56f, 0f, 0.88f, 0f)
        }

        kind == ComponentKind.OUTPUT_PIN -> {
            body(Vec2(1.25f, 0.78f), radius = 0.12f)
            label("OUT", y = 0.10f, size = 0.23f)
            val arrow = Path().apply {
                moveTo(0.12f, -0.16f)
                lineTo(-0.12f, 0f)
                lineTo(0.12f, 0.16f)
            }
            drawPath(arrow, CircuitColors.SignalOn.copy(alpha = 0.75f))
            pinLine(-0.88f, 0f, -0.62f, 0f)
        }

        kind == ComponentKind.IC -> {
            val chip = Vec2(1.55f, 1.25f)
            body(chip, radius = 0.09f)
            for (index in 0..2) {
                val y = -0.36f + index * 0.36f
                pinLine(-0.98f, y, -0.78f, y)
                pinLine(0.78f, y, 0.98f, y)
            }
            drawCircle(
                color = border,
                radius = 0.055f,
                center = Offset(-0.58f, 0.43f),
                style = Stroke(width = 0.03f)
            )
            label("IC", y = 0.10f, size = 0.27f)
        }

        kind == ComponentKind.LED -> {
            drawCircle(
                color = CircuitColors.LedGreen.copy(alpha = 0.25f),
                radius = 0.70f,
                center = Offset.Zero
            )
            val path = GatePaths.ledDomePath()
            drawPath(path, CircuitColors.LedGreen.copy(alpha = 0.8f))
            drawPath(path, border, style = stroke)
            drawLine(border, Offset(-0.40f, 0.20f), Offset(0.40f, 0.20f), strokeWidth = 0.045f)
            pinLine(0f, 0.20f, 0f, 0.68f)
        }

        kind in ComponentCatalog.flipFlopKinds || kind in ComponentCatalog.latchKinds -> {
            body(Vec2(1.25f, 1.6f), radius = 0.10f)
            label(kind.shortName, y = 0.04f, size = 0.24f)
            pinLine(-0.62f, -0.38f, -0.16f, -0.38f)
            pinLine(-0.62f, 0.10f, -0.16f, 0.10f)
            pinLine(0.62f, 0.10f, 0.86f, 0.10f)
            drawLine(border, Offset(-0.20f, -0.55f), Offset(-0.20f, 0.55f), strokeWidth = 0.03f)
        }

        kind == ComponentKind.MULTIPLEXER || kind == ComponentKind.DEMULTIPLEXER -> {
            val path = GatePaths.trapezoid(Vec2(1.35f, 1.5f), wideLeft = kind == ComponentKind.MULTIPLEXER)
            drawPath(path, fill)
            drawPath(path, border, style = stroke)
            label(if (kind == ComponentKind.MULTIPLEXER) "MUX" else "DMUX", y = 0.10f, size = 0.22f)
            pinLine(-0.74f, -0.35f, -0.66f, -0.35f)
            pinLine(-0.74f, 0.35f, -0.66f, 0.35f)
            pinLine(0.66f, 0f, 0.86f, 0f)
        }

        kind == ComponentKind.ENCODER || kind == ComponentKind.DECODER ||
            kind == ComponentKind.COMPARATOR -> {
            body(Vec2(1.25f, 1.5f), radius = 0.10f)
            label(kind.shortName, y = 0.10f, size = 0.25f)
            pinLine(-0.70f, -0.35f, -0.18f, -0.35f)
            pinLine(-0.70f, 0.35f, -0.18f, 0.35f)
            pinLine(0.18f, 0f, 0.86f, 0f)
        }

        kind == ComponentKind.SEGMENT_DISPLAY || kind == ComponentKind.BCD_DISPLAY ||
            kind == ComponentKind.ASCII_DISPLAY -> {
            body(Vec2(1.35f, 1.6f), radius = 0.14f)
            drawRoundRect(
                color = CircuitColors.FaceBackground,
                topLeft = Offset(-0.50f, -0.60f),
                size = Size(1.0f, 1.20f),
                cornerRadius = CornerRadius(0.10f, 0.10f)
            )
            label(if (kind == ComponentKind.ASCII_DISPLAY) "A" else "8", y = 0.20f, size = 0.62f, color = CircuitColors.SignalOn)
        }

        kind == ComponentKind.OSCILLOSCOPE -> {
            body(Vec2(1.7f, 1.2f), radius = 0.12f)
            drawRoundRect(
                color = CircuitColors.FaceBackground,
                topLeft = Offset(-0.70f, -0.42f),
                size = Size(1.40f, 0.84f),
                cornerRadius = CornerRadius(0.08f, 0.08f)
            )
            val wave = Path().apply {
                moveTo(-0.56f, 0.20f)
                lineTo(-0.56f, -0.20f)
                lineTo(-0.20f, -0.20f)
                lineTo(-0.20f, 0.16f)
                lineTo(0.16f, 0.16f)
                lineTo(0.16f, -0.14f)
                lineTo(0.52f, -0.14f)
            }
            drawPath(wave, CircuitColors.SignalOn, style = Stroke(width = 0.05f))
        }

        else -> {
            body(Vec2(1.2f, 1.2f))
            label(kind.shortName.ifBlank { "?" }, y = 0.10f, size = 0.26f)
        }
    }
}
