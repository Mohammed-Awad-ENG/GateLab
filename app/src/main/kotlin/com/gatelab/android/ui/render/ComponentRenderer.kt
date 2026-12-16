package com.gatelab.android.ui.render

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gatelab.android.ui.Viewport
import com.gatelab.android.ui.theme.AppSettings
import com.gatelab.android.ui.theme.CircuitColors
import com.gatelab.core.circuit.ComponentCatalog
import com.gatelab.core.circuit.ComponentCategory
import com.gatelab.core.circuit.ComponentGeometry
import com.gatelab.core.circuit.ComponentKind
import com.gatelab.core.circuit.DigitalCircuit
import com.gatelab.core.circuit.DigitalComponent
import com.gatelab.core.circuit.DisplayMath
import com.gatelab.core.circuit.LabelCatalog
import com.gatelab.core.circuit.LabelFont
import com.gatelab.core.circuit.LabelStyle
import com.gatelab.core.circuit.isLabelKind
import com.gatelab.core.circuit.PortDirection
import com.gatelab.core.circuit.Signal
import com.gatelab.core.circuit.Vec2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ComponentRenderer {

    fun DrawScope.drawComponent(
        circuit: DigitalCircuit,
        component: DigitalComponent,
        signals: Map<String, Signal>,
        viewport: Viewport,
        selected: Boolean,
        textMeasurer: TextMeasurer,
        scopeHistory: List<List<Signal>> = emptyList()
    ) {
        if (component.kind == ComponentKind.WIRE_NODE) {
            drawWireNode(component, signals, viewport)
            return
        }

        drawPortStems(circuit, component, signals, viewport)

        val size = ComponentGeometry.size(component)
        val halfW = size.x / 2f
        val halfH = size.y / 2f
        val center = viewport.toScreen(component.position)
        val pxScale = viewport.scale

        if (component.kind == ComponentKind.LED) {
            drawLedGlow(component, circuit, signals, viewport)
        }

        withTransform({
            translate(center.x, center.y)
            rotate(component.normalizedRotation * 90f, pivot = Offset.Zero)
            scale(pxScale, pxScale, pivot = Offset.Zero)
        }) {
            drawBody(component, size, signals, circuit, selected)
        }

        when (component.kind) {
            ComponentKind.BCD_DISPLAY -> drawBcdDisplay(component, circuit, signals, viewport, textMeasurer)
            ComponentKind.SEGMENT_DISPLAY -> drawSegmentDisplay(component, circuit, signals, viewport)
            ComponentKind.ASCII_DISPLAY -> drawAsciiDisplay(component, circuit, signals, viewport, textMeasurer)
            ComponentKind.OSCILLOSCOPE -> drawOscilloscope(component, viewport, scopeHistory)
            ComponentKind.LABEL, ComponentKind.LABEL_HEADING, ComponentKind.LABEL_NOTE,
            ComponentKind.LABEL_BADGE, ComponentKind.LABEL_CODE ->
                drawLabelComponent(component, viewport, textMeasurer)
            else -> Unit
        }

        if (!component.kind.isLabelKind) {
            drawInlineValues(component, circuit, signals, viewport, textMeasurer)
            drawPinNames(circuit, component, viewport, textMeasurer)
            drawComponentLabel(component, viewport, textMeasurer)
        }
    }

    private fun DrawScope.drawBody(
        component: DigitalComponent,
        size: Vec2,
        signals: Map<String, Signal>,
        circuit: DigitalCircuit,
        selected: Boolean
    ) {
        val kind = component.kind
        val halfW = size.x / 2f
        val halfH = size.y / 2f
        val border = if (selected) CircuitColors.ComponentSelectedBorder else CircuitColors.ComponentBorder
        val borderWidth = if (selected) 0.045f else 0.028f
        val fill = CircuitColors.ComponentFill

        when {
            kind in ComponentCatalog.gateKinds -> {
                val path = GatePaths.bodyPath(kind, size)
                drawPath(path, fill)
                drawPath(path, border, style = Stroke(width = borderWidth))
                if (GatePaths.isOrStyle(kind)) {
                    if (kind == ComponentKind.XOR || kind == ComponentKind.XNOR) {
                        drawPath(
                            GatePaths.xorArcPath(size),
                            border,
                            style = Stroke(width = borderWidth)
                        )
                    }
                    for (arc in GatePaths.stackedBackArcs(
                        size,
                        ComponentCatalog.effectiveInputCount(component)
                    )) {
                        drawPath(arc, border.copy(alpha = 0.35f), style = Stroke(width = 0.02f))
                    }
                }
                ComponentGeometry.inversionBubble(component)?.let { (pos, radius, _) ->
                    drawCircle(fill, radius = radius, center = Offset(pos.x, pos.y))
                    drawCircle(
                        border,
                        radius = radius,
                        center = Offset(pos.x, pos.y),
                        style = Stroke(width = borderWidth)
                    )
                }
            }

            kind == ComponentKind.SWITCH -> {
                drawRoundRect(
                    color = CircuitColors.ComponentFillAlt,
                    topLeft = Offset(-halfW, -halfH),
                    size = Size(size.x, size.y),
                    cornerRadius = CornerRadius(0.16f, 0.16f)
                )
                drawRoundRect(
                    color = border,
                    topLeft = Offset(-halfW, -halfH),
                    size = Size(size.x, size.y),
                    cornerRadius = CornerRadius(0.16f, 0.16f),
                    style = Stroke(width = borderWidth)
                )
                drawRoundRect(
                    color = CircuitColors.FaceBackground,
                    topLeft = Offset(-halfW + 0.14f, -halfH + 0.16f),
                    size = Size(size.x - 0.28f, size.y - 0.32f),
                    cornerRadius = CornerRadius(0.12f, 0.12f)
                )
                val active = component.isActive
                val rockerColor = if (active) CircuitColors.SignalOn else Color(0xFF38495C)
                drawRoundRect(
                    color = rockerColor.copy(alpha = 0.22f),
                    topLeft = Offset(-0.40f, -0.52f),
                    size = Size(0.80f, 1.04f),
                    cornerRadius = CornerRadius(0.12f, 0.12f)
                )
                drawRoundRect(
                    color = rockerColor,
                    topLeft = Offset(-0.34f, if (active) -0.44f else 0.10f),
                    size = Size(0.68f, 0.34f),
                    cornerRadius = CornerRadius(0.10f, 0.10f)
                )
                drawCircle(
                    color = if (active) CircuitColors.SignalOn else CircuitColors.SignalOff,
                    radius = 0.07f,
                    center = Offset(0f, if (active) -0.27f else 0.27f)
                )
            }

            kind == ComponentKind.BUTTON -> {
                drawCircle(
                    color = CircuitColors.ComponentFillAlt,
                    radius = 0.48f,
                    center = Offset.Zero
                )
                drawCircle(
                    color = border,
                    radius = 0.48f,
                    center = Offset.Zero,
                    style = Stroke(width = borderWidth)
                )
                val capColor = if (component.isActive) CircuitColors.SignalOn else CircuitColors.LedRed
                drawCircle(
                    color = capColor.copy(alpha = 0.20f),
                    radius = 0.40f,
                    center = Offset.Zero
                )
                drawCircle(
                    color = capColor,
                    radius = if (component.isActive) 0.26f else 0.30f,
                    center = Offset(0f, if (component.isActive) 0.03f else 0f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.22f),
                    radius = 0.09f,
                    center = Offset(-0.09f, -0.11f)
                )
            }

            kind == ComponentKind.CLOCK -> {
                drawRoundRect(
                    color = fill,
                    topLeft = Offset(-halfW, -halfH),
                    size = Size(size.x, size.y),
                    cornerRadius = CornerRadius(0.10f, 0.10f)
                )
                drawRoundRect(
                    color = border,
                    topLeft = Offset(-halfW, -halfH),
                    size = Size(size.x, size.y),
                    cornerRadius = CornerRadius(0.10f, 0.10f),
                    style = Stroke(width = borderWidth)
                )
                val outSignal = circuit.getOutputPorts(component.id).firstOrNull()
                    ?.let { signals[it.id] } ?: Signal.OFF
                scale(
                    scaleX = 1f,
                    scaleY = if (outSignal == Signal.ON) -1f else 1f,
                    pivot = Offset.Zero
                ) {
                    drawPath(
                        GatePaths.clockWavePath(),
                        color = when (outSignal) {
                            Signal.ON -> CircuitColors.SignalOn
                            Signal.METASTABLE -> CircuitColors.SignalMetastable
                            Signal.OFF -> CircuitColors.SignalOff
                        },
                        style = Stroke(width = 0.045f, cap = StrokeCap.Round)
                    )
                }
            }

            kind == ComponentKind.CONSTANT_HIGH || kind == ComponentKind.CONSTANT_LOW -> {
                drawCircle(fill, radius = 0.44f, center = Offset.Zero)
                drawCircle(border, radius = 0.44f, center = Offset.Zero, style = Stroke(width = borderWidth))
                drawPath(
                    GatePaths.constantRailPath(),
                    color = if (kind == ComponentKind.CONSTANT_HIGH) CircuitColors.SignalOn else CircuitColors.SignalOff,
                    style = Stroke(width = 0.045f, cap = StrokeCap.Round)
                )
            }

            kind == ComponentKind.CONSTANT_NUMBER -> {
                drawRoundRect(
                    color = fill,
                    topLeft = Offset(-halfW, -halfH),
                    size = Size(size.x, size.y),
                    cornerRadius = CornerRadius(0.12f, 0.12f)
                )
                drawRoundRect(
                    color = border,
                    topLeft = Offset(-halfW, -halfH),
                    size = Size(size.x, size.y),
                    cornerRadius = CornerRadius(0.12f, 0.12f),
                    style = Stroke(width = borderWidth)
                )
            }

            kind == ComponentKind.INPUT_PIN -> {
                val active = component.isActive
                val tagFill = if (active) {
                    CircuitColors.SignalOn.copy(alpha = 0.22f)
                } else {
                    CircuitColors.ComponentFillAlt
                }
                val tag = Path().apply {
                    moveTo(-halfW, -halfH)
                    lineTo(halfW - 0.20f, -halfH)
                    lineTo(halfW, 0f)
                    lineTo(halfW - 0.20f, halfH)
                    lineTo(-halfW, halfH)
                    close()
                }
                drawPath(tag, tagFill)
                drawPath(
                    tag,
                    if (active) CircuitColors.SignalOn.copy(alpha = 0.85f) else border,
                    style = Stroke(width = borderWidth)
                )
            }

            kind == ComponentKind.OUTPUT_PIN -> {
                val inputPort = circuit.getInputPorts(component.id).firstOrNull()
                val signal = inputPort?.let { signals[it.id] } ?: Signal.OFF
                val tagFill = when (signal) {
                    Signal.ON -> CircuitColors.SignalOn.copy(alpha = 0.22f)
                    Signal.METASTABLE -> CircuitColors.SignalMetastable.copy(alpha = 0.22f)
                    Signal.OFF -> CircuitColors.ComponentFillAlt
                }
                val tag = Path().apply {
                    moveTo(halfW, -halfH)
                    lineTo(-halfW + 0.20f, -halfH)
                    lineTo(-halfW, 0f)
                    lineTo(-halfW + 0.20f, halfH)
                    lineTo(halfW, halfH)
                    close()
                }
                drawPath(tag, tagFill)
                drawPath(
                    tag,
                    when (signal) {
                        Signal.ON -> CircuitColors.SignalOn.copy(alpha = 0.85f)
                        Signal.METASTABLE -> CircuitColors.SignalMetastable.copy(alpha = 0.85f)
                        Signal.OFF -> border
                    },
                    style = Stroke(width = borderWidth)
                )
            }

            kind == ComponentKind.IC -> {
                drawRoundRect(
                    color = CircuitColors.ComponentFillAlt,
                    topLeft = Offset(-halfW, -halfH),
                    size = Size(size.x, size.y),
                    cornerRadius = CornerRadius(0.10f, 0.10f)
                )
                drawRoundRect(
                    color = border,
                    topLeft = Offset(-halfW, -halfH),
                    size = Size(size.x, size.y),
                    cornerRadius = CornerRadius(0.10f, 0.10f),
                    style = Stroke(width = borderWidth)
                )
                drawCircle(
                    color = border.copy(alpha = 0.75f),
                    radius = 0.07f,
                    center = Offset(-halfW + 0.24f, -halfH + 0.24f),
                    style = Stroke(width = borderWidth)
                )
                drawCircle(
                    color = border.copy(alpha = 0.35f),
                    radius = 0.03f,
                    center = Offset(-halfW + 0.24f, -halfH + 0.24f)
                )
            }

            kind == ComponentKind.LED -> {
                val path = GatePaths.ledDomePath()
                val ledColor = ColorUtils.parse(component.colorHex) ?: CircuitColors.LedGreen
                val inputPort = circuit.getInputPorts(component.id).firstOrNull()
                val on = inputPort != null && signals[inputPort.id] == Signal.ON
                val meta = inputPort != null && signals[inputPort.id] == Signal.METASTABLE
                drawPath(
                    path,
                    if (on) ledColor else if (meta) CircuitColors.SignalMetastable else CircuitColors.ComponentFillAlt
                )
                drawPath(path, border, style = Stroke(width = borderWidth))
                drawLine(
                    color = border,
                    start = Offset(-0.40f, 0.20f),
                    end = Offset(0.40f, 0.20f),
                    strokeWidth = 0.035f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = border,
                    start = Offset(-0.30f, 0.36f),
                    end = Offset(-0.30f, 0.48f),
                    strokeWidth = 0.035f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = border,
                    start = Offset(0.30f, 0.36f),
                    end = Offset(0.30f, 0.48f),
                    strokeWidth = 0.035f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = if (on) ledColor else CircuitColors.SignalOff,
                    start = Offset(0f, 0.20f),
                    end = Offset(0f, 0.48f),
                    strokeWidth = 0.035f,
                    cap = StrokeCap.Round
                )
            }

            kind == ComponentKind.MULTIPLEXER || kind == ComponentKind.DEMULTIPLEXER -> {
                val path = GatePaths.bodyPath(kind, size)
                drawPath(path, fill)
                drawPath(path, border, style = Stroke(width = borderWidth))
            }

            kind == ComponentKind.SEGMENT_DISPLAY || kind == ComponentKind.BCD_DISPLAY ||
                kind == ComponentKind.ASCII_DISPLAY -> {
                drawRoundRect(
                    color = Color(0xFF101820),
                    topLeft = Offset(-halfW, -halfH),
                    size = Size(size.x, size.y),
                    cornerRadius = CornerRadius(0.16f, 0.16f)
                )
                drawRoundRect(
                    color = border,
                    topLeft = Offset(-halfW, -halfH),
                    size = Size(size.x, size.y),
                    cornerRadius = CornerRadius(0.16f, 0.16f),
                    style = Stroke(width = borderWidth)
                )
            }

            kind == ComponentKind.OSCILLOSCOPE -> {
                drawRoundRect(
                    color = Color(0xFF0E1620),
                    topLeft = Offset(-halfW, -halfH),
                    size = Size(size.x, size.y),
                    cornerRadius = CornerRadius(0.14f, 0.14f)
                )
                drawRoundRect(
                    color = border,
                    topLeft = Offset(-halfW, -halfH),
                    size = Size(size.x, size.y),
                    cornerRadius = CornerRadius(0.14f, 0.14f),
                    style = Stroke(width = borderWidth)
                )
            }

            kind.isLabelKind -> Unit

            else -> {
                val path = GatePaths.roundedRectPath(size, 0.08f)
                drawPath(path, fill)
                drawPath(path, border, style = Stroke(width = borderWidth))
                if (kind in ComponentCatalog.flipFlopKinds) {
                    drawLine(
                        color = border.copy(alpha = 0.6f),
                        start = Offset(-halfW + 0.08f, -halfH + 0.08f),
                        end = Offset(halfW - 0.08f, -halfH + 0.08f),
                        strokeWidth = 0.015f
                    )
                }
            }
        }
    }

    private fun DrawScope.drawPortStems(
        circuit: DigitalCircuit,
        component: DigitalComponent,
        signals: Map<String, Signal>,
        viewport: Viewport
    ) {
        val stemWidth = WireRenderer.strokeWidth(viewport)
        for (port in circuit.ports.values.filter { it.componentId == component.id }) {
            val anchor = ComponentGeometry.worldPortAnchor(component, port)
            val origin = viewport.toScreen(anchor.origin)
            val target = viewport.toScreen(anchor.target)
            val signal = signals[port.id] ?: Signal.OFF
            drawLine(
                color = WireRenderer.signalColor(signal, component.colorHex),
                start = origin,
                end = target,
                strokeWidth = stemWidth,
                cap = StrokeCap.Round
            )
        }
    }

    private fun DrawScope.drawWireNode(
        component: DigitalComponent,
        signals: Map<String, Signal>,
        viewport: Viewport
    ) {
        val center = viewport.toScreen(component.position)
        val inputPort = signals.keys.firstOrNull { it.startsWith("${component.id}_in_") }
        val signal = inputPort?.let { signals[it] } ?: Signal.OFF
        drawCircle(
            color = WireRenderer.signalColor(signal),
            radius = max(4f, 0.14f * viewport.scale),
            center = center
        )
        drawCircle(
            color = CircuitColors.CanvasBackground,
            radius = max(5f, 0.17f * viewport.scale),
            center = center,
            style = Stroke(width = 1.5f)
        )
    }

    private fun DrawScope.drawLedGlow(
        component: DigitalComponent,
        circuit: DigitalCircuit,
        signals: Map<String, Signal>,
        viewport: Viewport
    ) {
        val inputPort = circuit.getInputPorts(component.id).firstOrNull() ?: return
        val signal = signals[inputPort.id] ?: Signal.OFF
        if (signal == Signal.OFF) return
        val base = ColorUtils.parse(component.colorHex) ?: CircuitColors.LedGreen
        val color = if (signal == Signal.METASTABLE) CircuitColors.SignalMetastable else base
        val center = viewport.toScreen(component.position)
        val radius = 1.55f * viewport.scale
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = 0.42f), color.copy(alpha = 0.08f), Color.Transparent),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
    }

    private fun DrawScope.drawInlineValues(
        component: DigitalComponent,
        circuit: DigitalCircuit,
        signals: Map<String, Signal>,
        viewport: Viewport,
        textMeasurer: TextMeasurer
    ) {
        val center = viewport.toScreen(component.position)
        when (component.kind) {
            ComponentKind.CONSTANT_HIGH -> drawCenteredText("1", center, viewport, textMeasurer, 22f)
            ComponentKind.CONSTANT_LOW -> drawCenteredText("0", center, viewport, textMeasurer, 22f)
            ComponentKind.CONSTANT_NUMBER -> drawCenteredText(
                component.value.coerceIn(0, 15).toString(),
                center,
                viewport,
                textMeasurer,
                22f
            )
            ComponentKind.INPUT_PIN -> drawCenteredText(
                component.label.ifBlank { "IN" },
                center,
                viewport,
                textMeasurer,
                9f,
                if (component.isActive) CircuitColors.SignalOn else CircuitColors.ComponentText
            )
            ComponentKind.OUTPUT_PIN -> {
                val port = circuit.getInputPorts(component.id).firstOrNull()
                val signal = port?.let { signals[it.id] } ?: Signal.OFF
                drawCenteredText(
                    component.label.ifBlank { "OUT" },
                    center,
                    viewport,
                    textMeasurer,
                    9f,
                    when (signal) {
                        Signal.ON -> CircuitColors.SignalOn
                        Signal.METASTABLE -> CircuitColors.SignalMetastable
                        Signal.OFF -> CircuitColors.ComponentText
                    }
                )
            }
            ComponentKind.IC -> drawCenteredText(
                "IC",
                center,
                viewport,
                textMeasurer,
                8f,
                CircuitColors.MutedText.copy(alpha = 0.75f)
            )
            ComponentKind.CLOCK -> {
                val label = if (component.paused) "paused" else "CLK"
                drawCenteredText(
                    label,
                    center + Offset(0f, 0.30f * viewport.scale),
                    viewport,
                    textMeasurer,
                    8f,
                    CircuitColors.MutedText
                )
            }
            ComponentKind.SWITCH -> drawCenteredText(
                if (component.isActive) "1" else "0",
                center + Offset(0f, 0.58f * viewport.scale),
                viewport,
                textMeasurer,
                8f,
                if (component.isActive) CircuitColors.SignalOn else CircuitColors.SignalOff
            )
            ComponentKind.BUTTON -> Unit
            ComponentKind.D_LATCH, ComponentKind.SR_LATCH,
            ComponentKind.D_FLIP_FLOP, ComponentKind.SR_FLIP_FLOP,
            ComponentKind.JK_FLIP_FLOP, ComponentKind.T_FLIP_FLOP -> {
                drawCenteredText(
                    component.label.ifBlank { component.kind.shortName },
                    center + Offset(0f, -0.32f * viewport.scale),
                    viewport,
                    textMeasurer,
                    9f,
                    CircuitColors.MutedText
                )
            }
            ComponentKind.MULTIPLEXER, ComponentKind.DEMULTIPLEXER,
            ComponentKind.ENCODER, ComponentKind.DECODER,
            ComponentKind.COMPARATOR -> {
                drawCenteredText(
                    component.label.ifBlank { component.kind.shortName },
                    center,
                    viewport,
                    textMeasurer,
                    9f,
                    CircuitColors.MutedText
                )
            }
            else -> Unit
        }
    }

    private fun DrawScope.drawComponentLabel(
        component: DigitalComponent,
        viewport: Viewport,
        textMeasurer: TextMeasurer
    ) {
        if (!AppSettings.showComponentLabels) return
        if (component.kind == ComponentKind.INPUT_PIN || component.kind == ComponentKind.OUTPUT_PIN) return
        // The clock already prints CLK inside the body; avoid a second default label.
        if (component.kind == ComponentKind.CLOCK && isDefaultLabel(component)) return
        if (
            AppSettings.hideDefaultComponentLabels &&
            isDefaultLabel(component) &&
            !component.kind.isLabelKind &&
            component.kind.category != ComponentCategory.INPUTS &&
            component.kind.category != ComponentCategory.CHIPS
        ) {
            return
        }
        val label = if (component.kind == ComponentKind.IC && component.label.isBlank()) {
            component.icName
        } else {
            component.label
        }
        if (label.isBlank()) return
        val bounds = ComponentGeometry.bounds(component)
        val isInput = component.kind.category == ComponentCategory.INPUTS
        val isOutput = component.kind.category == ComponentCategory.OUTPUTS
        val anchorWorld = when {
            isInput -> Vec2(bounds.minX - 0.28f, component.position.y)
            isOutput -> Vec2(bounds.maxX + 0.28f, component.position.y)
            else -> Vec2(component.position.x, bounds.maxY + 0.28f)
        }
        val screen = viewport.toScreen(anchorWorld)
        val style = TextStyle(
            color = CircuitColors.MutedText,
            fontSize = (10f * min(viewport.scale / 64f, 1.4f)).coerceIn(8f, 13f).sp,
            fontWeight = FontWeight.Medium
        )
        val layout = textMeasurer.measure(label, style)
        val topLeft = when {
            isInput -> Offset(screen.x - layout.size.width, screen.y - layout.size.height / 2f)
            isOutput -> Offset(screen.x, screen.y - layout.size.height / 2f)
            else -> Offset(screen.x - layout.size.width / 2f, screen.y)
        }
        drawText(textLayoutResult = layout, topLeft = topLeft)
    }

    private fun isDefaultLabel(component: DigitalComponent): Boolean {
        val label = component.label.trim()
        return label.isEmpty() ||
            label.equals(component.kind.shortName, ignoreCase = true) ||
            label.equals(component.kind.displayName, ignoreCase = true)
    }

    private fun DrawScope.drawPinNames(
        circuit: DigitalCircuit,
        component: DigitalComponent,
        viewport: Viewport,
        textMeasurer: TextMeasurer
    ) {
        if (!ComponentGeometry.displaysPortLabel(component)) return
        val style = TextStyle(
            color = CircuitColors.MutedText,
            fontSize = (8.5f * min(viewport.scale / 64f, 1.4f)).coerceIn(7f, 12f).sp,
            fontWeight = FontWeight.Medium
        )
        for (port in circuit.ports.values.filter { it.componentId == component.id }) {
            val anchor = ComponentGeometry.worldPortAnchor(component, port)
            val origin = viewport.toScreen(anchor.origin)
            if (port.name == ">" || port.group == "clk") {
                val dir = anchor.direction
                val tip = origin + Offset(dir.x * 7f, dir.y * 7f)
                val wing = Offset(-dir.y * 5f, dir.x * 5f)
                val path = Path().apply {
                    moveTo(origin.x - wing.x, origin.y - wing.y)
                    lineTo(tip.x, tip.y)
                    lineTo(origin.x + wing.x, origin.y + wing.y)
                }
                drawPath(path, CircuitColors.MutedText, style = Stroke(width = 1.6f, cap = StrokeCap.Round))
                continue
            }
            val layout = textMeasurer.measure(port.name, style)
            val offset = when {
                anchor.direction.x < -0.5f -> Offset(6f, -layout.size.height / 2f)
                anchor.direction.x > 0.5f -> Offset(-layout.size.width - 6f, -layout.size.height / 2f)
                anchor.direction.y > 0.5f -> Offset(-layout.size.width / 2f, -layout.size.height - 5f)
                else -> Offset(-layout.size.width / 2f, 5f)
            }
            drawText(layout, topLeft = origin + offset)
        }
    }

    private fun DrawScope.drawLabelComponent(
        component: DigitalComponent,
        viewport: Viewport,
        textMeasurer: TextMeasurer
    ) {
        val kind = component.kind
        val text = component.text.ifBlank {
            component.label.ifBlank { LabelCatalog.defaultText(kind) }
        }
        if (text.isBlank()) return
        val center = viewport.toScreen(component.position)
        val size = ComponentGeometry.size(component)
        val boxW = size.x * viewport.scale
        val boxH = size.y * viewport.scale
        val textColor = ColorUtils.parse(component.colorHex)
            ?: ColorUtils.parse(LabelCatalog.defaultTextColorHex(kind))
            ?: CircuitColors.ComponentText
        val fontFamily = when (component.labelFont) {
            LabelFont.SANS -> FontFamily.SansSerif
            LabelFont.SERIF -> FontFamily.Serif
            LabelFont.MONO -> FontFamily.Monospace
            LabelFont.CURSIVE -> FontFamily.Cursive
        }
        val fontStyle = if (component.labelStyle == LabelStyle.ITALIC) FontStyle.Italic else FontStyle.Normal
        val fontWeight = FontWeight(component.labelWeight.weight)

        withTransform({
            rotate(component.normalizedRotation * 90f, pivot = center)
        }) {
            // Legacy plain text labels (no background, untouched size) keep their original
            // free-floating look and sizing so saved circuits do not visually jump.
            val legacyPlain = kind == ComponentKind.LABEL &&
                !component.labelBackground &&
                component.labelWidth <= 0f &&
                component.labelHeight <= 0f
            if (legacyPlain) {
                val style = TextStyle(
                    color = textColor,
                    fontSize = (13f * min(viewport.scale / 64f, 1.5f)).coerceIn(10f, 20f).sp,
                    fontWeight = fontWeight,
                    fontStyle = fontStyle,
                    fontFamily = fontFamily
                )
                val layout = textMeasurer.measure(text, style)
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f)
                )
            } else {
                if (component.labelBackground) {
                    val backgroundColor = ColorUtils.parse(component.labelBackgroundColorHex)
                        ?: ColorUtils.parse(LabelCatalog.defaultBackgroundColorHex(kind))
                        ?: CircuitColors.ComponentFillAlt
                    val radius = if (kind == ComponentKind.LABEL_BADGE) {
                        boxH / 2f
                    } else {
                        min(boxH * 0.22f, boxH / 2f)
                    }
                    val boxTopLeft = Offset(center.x - boxW / 2f, center.y - boxH / 2f)
                    val boxSize = Size(boxW, boxH)
                    drawRoundRect(
                        color = backgroundColor,
                        topLeft = boxTopLeft,
                        size = boxSize,
                        cornerRadius = CornerRadius(radius, radius)
                    )
                    // Preset note/code cards get a subtle edge so they read clearly on the dark canvas.
                    val presetBorder = when (kind) {
                        ComponentKind.LABEL_NOTE -> Color(0xFFB45309).copy(alpha = 0.45f)
                        ComponentKind.LABEL_CODE -> Color(0xFF334155)
                        else -> null
                    }
                    if (presetBorder != null && component.labelBackgroundColorHex == null) {
                        drawRoundRect(
                            color = presetBorder,
                            topLeft = boxTopLeft,
                            size = boxSize,
                            cornerRadius = CornerRadius(radius, radius),
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    }
                }

                val defaultSize = LabelCatalog.defaultSize(kind)
                val sizeScale = size.y / defaultSize.y
                val zoom = viewport.scale / 64f
                var fontSp = (LabelCatalog.baseFontSp(kind) * zoom * sizeScale)
                    .coerceIn(3f, 96f)

                val padWorld = if (component.labelBackground) 0.12f else 0.06f
                val padPx = (padWorld * viewport.scale).coerceAtMost(min(boxW, boxH) * 0.25f)
                val availableW = (boxW - 2f * padPx).coerceAtLeast(1f)
                val availableH = (boxH - 2f * padPx).coerceAtLeast(1f)
                val baseStyle = TextStyle(
                    color = textColor,
                    fontWeight = fontWeight,
                    fontStyle = fontStyle,
                    fontFamily = fontFamily,
                    textAlign = TextAlign.Center
                )
                val maxWidthPx = availableW.roundToInt().coerceAtLeast(1)

                fun measure(atSp: Float) = textMeasurer.measure(
                    text = text,
                    style = baseStyle.copy(fontSize = atSp.sp),
                    overflow = TextOverflow.Clip,
                    softWrap = true,
                    maxLines = 8,
                    constraints = Constraints(maxWidth = maxWidthPx)
                )

                var layout = measure(fontSp)
                var attempts = 0
                while (
                    attempts < 4 &&
                    fontSp > 3.2f &&
                    (layout.size.height > availableH + 0.5f || layout.size.width > availableW + 0.5f)
                ) {
                    val heightRatio = availableH / max(1f, layout.size.height.toFloat())
                    val widthRatio = availableW / max(1f, layout.size.width.toFloat())
                    val ratio = min(heightRatio, widthRatio).coerceAtMost(0.96f)
                    fontSp = (fontSp * ratio).coerceAtLeast(3f)
                    layout = measure(fontSp)
                    attempts++
                }
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(
                        center.x - layout.size.width / 2f,
                        center.y - layout.size.height / 2f
                    )
                )
            }
        }
    }

    private fun DrawScope.drawBcdDisplay(
        component: DigitalComponent,
        circuit: DigitalCircuit,
        signals: Map<String, Signal>,
        viewport: Viewport,
        textMeasurer: TextMeasurer
    ) {
        val center = viewport.toScreen(component.position)
        val size = ComponentGeometry.size(component)
        val face = Size((size.x - 0.28f) * viewport.scale, (size.y - 0.42f) * viewport.scale)
        val topLeft = Offset(center.x - face.width / 2f, center.y - face.height / 2f)
        drawRoundRect(
            color = CircuitColors.FaceBackground,
            topLeft = topLeft,
            size = face,
            cornerRadius = CornerRadius(10f, 10f)
        )
        val bits = circuit.getInputPorts(component.id).map { signals[it.id] ?: Signal.OFF }
        val pattern = DisplayMath.sevenSegmentPatternForBcd(bits)
        val segmentSize = min(face.width * 0.62f, face.height * 0.52f)
        val digitCenter = Offset(center.x, center.y - face.height * 0.04f)
        drawSevenSegment(
            center = digitCenter,
            width = segmentSize * 0.62f,
            height = segmentSize,
            on = pattern,
            metastable = pattern == null
        )
        if (pattern == null) {
            val style = TextStyle(color = CircuitColors.SignalMetastable, fontSize = 14.sp)
            val layout = textMeasurer.measure("?", style)
            drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f, topLeft.y + 6f))
        }
    }

    private fun DrawScope.drawSegmentDisplay(
        component: DigitalComponent,
        circuit: DigitalCircuit,
        signals: Map<String, Signal>,
        viewport: Viewport
    ) {
        val center = viewport.toScreen(component.position)
        val size = ComponentGeometry.size(component)
        val face = Size((size.x - 0.30f) * viewport.scale, (size.y - 0.44f) * viewport.scale)
        val topLeft = Offset(center.x - face.width / 2f, center.y - face.height / 2f)
        drawRoundRect(
            color = CircuitColors.FaceBackground,
            topLeft = topLeft,
            size = face,
            cornerRadius = CornerRadius(10f, 10f)
        )
        val inputs = circuit.getInputPorts(component.id).map { signals[it.id] ?: Signal.OFF }
        val width = min(face.width * 0.45f, face.height * 0.45f)
        val height = min(face.height * 0.72f, width * 1.6f)
        val active = (0 until 7).filter { inputs.getOrNull(it)?.isOn == true }.toSet()
        val meta = inputs.take(7).any { it.isMetastable }
        drawSevenSegment(
            center = Offset(center.x, center.y),
            width = width,
            height = height,
            on = if (meta) null else active,
            metastable = meta
        )
        // Extra segments/dots for 9, 14 and 16 segment displays.
        if (inputs.size > 7) {
            val r = max(3f, width * 0.10f)
            for (index in 7 until inputs.size) {
                val col = (index - 7) % 4
                val row = (index - 7) / 4
                val x = center.x - width * 0.55f + col * width * 0.38f
                val y = center.y + height * 0.58f + row * r * 3f
                val s = inputs[index]
                drawCircle(
                    color = when (s) {
                        Signal.ON -> CircuitColors.SignalOn
                        Signal.METASTABLE -> CircuitColors.SignalMetastable
                        Signal.OFF -> CircuitColors.SegmentOff
                    },
                    radius = r,
                    center = Offset(x, y)
                )
            }
        }
    }

    private fun DrawScope.drawAsciiDisplay(
        component: DigitalComponent,
        circuit: DigitalCircuit,
        signals: Map<String, Signal>,
        viewport: Viewport,
        textMeasurer: TextMeasurer
    ) {
        val center = viewport.toScreen(component.position)
        val size = ComponentGeometry.size(component)
        val face = Size((size.x - 0.30f) * viewport.scale, (size.y - 0.34f) * viewport.scale)
        val topLeft = Offset(center.x - face.width / 2f, center.y - face.height / 2f)
        drawRoundRect(
            color = CircuitColors.FaceBackground,
            topLeft = topLeft,
            size = face,
            cornerRadius = CornerRadius(10f, 10f)
        )
        val bits = circuit.getInputPorts(component.id).map { signals[it.id] ?: Signal.OFF }
        val ch = DisplayMath.asciiCharacter(bits)
        val text = ch?.toString() ?: if (bits.any { it.isMetastable }) "?" else " "
        val style = TextStyle(
            color = if (ch != null) CircuitColors.SignalOn else CircuitColors.SignalMetastable,
            fontSize = (0.85f * viewport.scale).coerceIn(14f, 54f).sp,
            fontWeight = FontWeight.Bold
        )
        val layout = textMeasurer.measure(text, style)
        drawText(
            layout,
            topLeft = Offset(
                center.x - layout.size.width / 2f,
                center.y - layout.size.height / 2f
            )
        )
    }

    private fun DrawScope.drawOscilloscope(
        component: DigitalComponent,
        viewport: Viewport,
        history: List<List<Signal>>
    ) {
        val center = viewport.toScreen(component.position)
        val size = ComponentGeometry.size(component)
        val face = Size((size.x - 0.36f) * viewport.scale, (size.y - 0.34f) * viewport.scale)
        val topLeft = Offset(center.x - face.width / 2f, center.y - face.height / 2f)
        drawRoundRect(
            color = CircuitColors.FaceBackground,
            topLeft = topLeft,
            size = face,
            cornerRadius = CornerRadius(8f, 8f)
        )
        // Grid
        for (i in 1 until 4) {
            val x = topLeft.x + face.width * i / 4f
            drawLine(CircuitColors.GridMajor, Offset(x, topLeft.y), Offset(x, topLeft.y + face.height), 1f)
        }
        for (i in 1 until 3) {
            val y = topLeft.y + face.height * i / 3f
            drawLine(CircuitColors.GridMajor, Offset(topLeft.x, y), Offset(topLeft.x + face.width, y), 1f)
        }
        val channels = (history.maxOfOrNull { it.size } ?: 0).coerceAtLeast(1)
        val laneHeight = face.height / channels
        for (channel in 0 until channels) {
            val color = CircuitColors.ScopeChannels[channel % CircuitColors.ScopeChannels.size]
            val yHigh = topLeft.y + channel * laneHeight + laneHeight * 0.22f
            val yLow = topLeft.y + channel * laneHeight + laneHeight * 0.82f
            if (history.isEmpty()) {
                drawLine(color.copy(alpha = 0.45f), Offset(topLeft.x + 4f, yLow), Offset(topLeft.x + face.width - 4f, yLow), 1.5f)
                continue
            }
            val count = history.size
            val denom = max(1, count - 1)
            for (i in 0 until count - 1) {
                val s0 = history[i].getOrNull(channel) ?: Signal.OFF
                val s1 = history[i + 1].getOrNull(channel) ?: Signal.OFF
                val x0 = topLeft.x + 4f + (face.width - 8f) * i / denom
                val x1 = topLeft.x + 4f + (face.width - 8f) * (i + 1) / denom
                val y0 = when (s0) {
                    Signal.ON -> yHigh
                    Signal.METASTABLE -> (yHigh + yLow) / 2f
                    Signal.OFF -> yLow
                }
                val y1 = when (s1) {
                    Signal.ON -> yHigh
                    Signal.METASTABLE -> (yHigh + yLow) / 2f
                    Signal.OFF -> yLow
                }
                drawLine(color, Offset(x0, y0), Offset(x1, y1), strokeWidth = 1.8f)
            }
            val last = history.last().getOrNull(channel)
            val lastColor = if (last == Signal.METASTABLE) CircuitColors.SignalMetastable else color
            drawCircle(lastColor, radius = 2.5f, center = Offset(topLeft.x + face.width - 4f, if (last == Signal.ON) yHigh else yLow))
        }
    }

    private fun DrawScope.drawSevenSegment(
        center: Offset,
        width: Float,
        height: Float,
        on: Set<Int>?,
        metastable: Boolean
    ) {
        val halfW = width / 2f
        val halfH = height / 2f
        val thickness = max(2f, min(width, height) * 0.10f)
        val gap = thickness * 0.55f
        val onColor = if (metastable) CircuitColors.SignalMetastable else CircuitColors.SignalOn
        val offColor = CircuitColors.SegmentOff

        fun colorFor(index: Int): Color = when {
            metastable -> CircuitColors.SignalMetastable
            on?.contains(index) == true -> onColor
            else -> offColor
        }

        fun horizontal(y: Float, x0: Float, x1: Float, index: Int) {
            drawLine(
                color = colorFor(index),
                start = Offset(center.x + x0 + gap, center.y + y),
                end = Offset(center.x + x1 - gap, center.y + y),
                strokeWidth = thickness,
                cap = StrokeCap.Round
            )
        }

        fun vertical(x: Float, y0: Float, y1: Float, index: Int) {
            drawLine(
                color = colorFor(index),
                start = Offset(center.x + x, center.y + y0 + gap),
                end = Offset(center.x + x, center.y + y1 - gap),
                strokeWidth = thickness,
                cap = StrokeCap.Round
            )
        }

        horizontal(-halfH, -halfW, halfW, 0)          // A
        vertical(halfW, -halfH, 0f, 1)                // B
        vertical(halfW, 0f, halfH, 2)                 // C
        horizontal(halfH, -halfW, halfW, 3)           // D
        vertical(-halfW, 0f, halfH, 4)                // E
        vertical(-halfW, -halfH, 0f, 5)               // F
        horizontal(0f, -halfW, halfW, 6)              // G
    }

    private fun DrawScope.drawCenteredText(
        text: String,
        center: Offset,
        viewport: Viewport,
        textMeasurer: TextMeasurer,
        sizeSp: Float,
        color: Color = CircuitColors.ComponentText
    ) {
        val style = TextStyle(
            color = color,
            fontSize = (sizeSp * min(viewport.scale / 64f, 1.6f)).coerceIn(6f, 28f).sp,
            fontWeight = FontWeight.Bold
        )
        val layout = textMeasurer.measure(text, style)
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f)
        )
    }
}
