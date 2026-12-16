package com.gatelab.android.ui.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.gatelab.android.ui.Viewport
import com.gatelab.android.ui.theme.CircuitColors
import com.gatelab.core.circuit.DigitalCircuit
import com.gatelab.core.circuit.Signal
import com.gatelab.core.circuit.Vec2
import com.gatelab.core.circuit.Wire
import com.gatelab.core.circuit.WireGeometry

object WireRenderer {

    fun signalColor(signal: Signal, customHex: String? = null): Color = when (signal) {
        Signal.ON -> CircuitColors.SignalOn
        Signal.METASTABLE -> CircuitColors.SignalMetastable
        Signal.OFF -> ColorUtils.parse(customHex) ?: CircuitColors.WireDefault
    }

    /** Shared stroke width so wires and their port stems read as one continuous line. */
    fun strokeWidth(viewport: Viewport): Float =
        (0.055f * viewport.scale).coerceIn(2.4f, 6.5f)

    fun DrawScope.drawWire(
        viewport: Viewport,
        circuit: DigitalCircuit,
        wire: Wire,
        signal: Signal,
        selected: Boolean
    ) {
        val loopPoints = WireGeometry.selfFeedbackLoop(circuit, wire)
        val path = if (loopPoints != null) {
            polylinePath(viewport, loopPoints)
        } else {
            val cubic = WireGeometry.forWire(circuit, wire) ?: return
            bezierPath(viewport, cubic)
        }
        val color = signalColor(signal, wire.colorHex)
        val width = strokeWidth(viewport)

        if (selected) {
            drawPath(
                path = path,
                color = CircuitColors.ComponentSelectedBorder.copy(alpha = 0.28f),
                style = Stroke(width = width + 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        if (loopPoints != null) {
            drawLoopArrow(viewport, loopPoints, color, width)
        }
        if (signal == Signal.METASTABLE) {
            drawPath(
                path = path,
                color = CircuitColors.SignalMetastable.copy(alpha = 0.35f),
                style = Stroke(
                    width = width + 5f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 7f), 0f)
                )
            )
        }
    }

    private fun DrawScope.drawLoopArrow(
        viewport: Viewport,
        points: List<Vec2>,
        color: Color,
        wireWidth: Float
    ) {
        if (points.size < 4) return
        // points[2] -> points[3] is the long outside run, heading from output to input.
        val start = viewport.toScreen(points[2])
        val end = viewport.toScreen(points[3])
        val delta = end - start
        val length = delta.getDistance()
        if (length < 1f) return
        val dir = delta / length
        val normal = Offset(-dir.y, dir.x)
        val mid = (start + end) / 2f
        val arrowSize = maxOf(wireWidth * 2.4f, 9f).coerceAtMost(16f)
        val tip = mid + dir * (arrowSize * 0.75f)
        val baseCenter = mid - dir * (arrowSize * 0.55f)
        val arrow = Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(baseCenter.x + normal.x * arrowSize * 0.55f, baseCenter.y + normal.y * arrowSize * 0.55f)
            lineTo(baseCenter.x - normal.x * arrowSize * 0.55f, baseCenter.y - normal.y * arrowSize * 0.55f)
            close()
        }
        drawPath(arrow, color)
    }

    private fun polylinePath(viewport: Viewport, points: List<Vec2>): Path {
        val screenPoints = points.map { viewport.toScreen(it) }
        return Path().apply {
            if (screenPoints.isEmpty()) return@apply
            moveTo(screenPoints.first().x, screenPoints.first().y)
            for (index in 1 until screenPoints.size) {
                lineTo(screenPoints[index].x, screenPoints[index].y)
            }
        }
    }

    fun DrawScope.drawPreview(
        viewport: Viewport,
        cubic: WireGeometry.Cubic,
        snapped: Boolean
    ) {
        val path = bezierPath(viewport, cubic)
        val color = if (snapped) CircuitColors.SnapHighlight else CircuitColors.PendingWire
        drawPath(
            path = path,
            color = color.copy(alpha = 0.22f),
            style = Stroke(
                width = (0.09f * viewport.scale).coerceIn(4f, 10f),
                cap = StrokeCap.Round
            )
        )
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = (0.045f * viewport.scale).coerceIn(2f, 5f),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            )
        )
        drawCircle(color, radius = 5f, center = viewport.toScreen(cubic.p1))
    }

    fun DrawScope.drawSnapRing(viewport: Viewport, world: Vec2) {
        val center = viewport.toScreen(world)
        drawCircle(
            color = CircuitColors.SnapHighlight.copy(alpha = 0.22f),
            radius = 20f,
            center = center
        )
        drawCircle(
            color = CircuitColors.SnapHighlight,
            radius = 15f,
            center = center,
            style = Stroke(width = 2.5f)
        )
        drawCircle(
            color = CircuitColors.SnapHighlight.copy(alpha = 0.7f),
            radius = 24f,
            center = center,
            style = Stroke(width = 1.2f)
        )
    }

    fun bezierPath(viewport: Viewport, cubic: WireGeometry.Cubic): Path {
        val p0 = viewport.toScreen(cubic.p0)
        val c0 = viewport.toScreen(cubic.c0)
        val c1 = viewport.toScreen(cubic.c1)
        val p1 = viewport.toScreen(cubic.p1)
        return Path().apply {
            moveTo(p0.x, p0.y)
            cubicTo(c0.x, c0.y, c1.x, c1.y, p1.x, p1.y)
        }
    }

    fun controlPoints(viewport: Viewport, cubic: WireGeometry.Cubic): List<Offset> =
        listOf(cubic.p0, cubic.c0, cubic.c1, cubic.p1).map { viewport.toScreen(it) }
}
