package com.gatelab.android.ui.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.gatelab.android.ui.Viewport
import com.gatelab.android.ui.theme.CircuitColors
import com.gatelab.core.circuit.ComponentGeometry
import kotlin.math.floor

object GridRenderer {

    private const val MINOR_STEP = 0.25f
    private const val MAJOR_STEP = 1.0f

    fun DrawScope.drawGrid(viewport: Viewport) {
        val topLeft = viewport.toWorld(Offset.Zero)
        val bottomRight = viewport.toWorld(Offset(size.width, size.height))

        val minorPx = MINOR_STEP * viewport.scale
        if (minorPx >= 9f) {
            drawGridLines(
                viewport = viewport,
                step = MINOR_STEP,
                minX = topLeft.x,
                maxX = bottomRight.x,
                minY = topLeft.y,
                maxY = bottomRight.y,
                color = CircuitColors.GridMinor,
                width = 1f
            )
        }
        drawGridLines(
            viewport = viewport,
            step = MAJOR_STEP,
            minX = topLeft.x,
            maxX = bottomRight.x,
            minY = topLeft.y,
            maxY = bottomRight.y,
            color = CircuitColors.GridMajor,
            width = 1.2f
        )
    }

    private fun DrawScope.drawGridLines(
        viewport: Viewport,
        step: Float,
        minX: Float,
        maxX: Float,
        minY: Float,
        maxY: Float,
        color: androidx.compose.ui.graphics.Color,
        width: Float
    ) {
        val startX = floor(minX / step) * step
        var x = startX
        var guard = 0
        while (x <= maxX + step && guard++ < 500) {
            val sx = viewport.toScreen(x, 0f).x
            drawLine(color, Offset(sx, 0f), Offset(sx, size.height), strokeWidth = width)
            x += step
        }
        val startY = floor(minY / step) * step
        var y = startY
        guard = 0
        while (y <= maxY + step && guard++ < 500) {
            val sy = viewport.toScreen(0f, y).y
            drawLine(color, Offset(0f, sy), Offset(size.width, sy), strokeWidth = width)
            y += step
        }
    }

    fun DrawScope.drawAlignmentGuides(
        viewport: Viewport,
        guides: List<ComponentGeometry.SnapGuide>
    ) {
        val effect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
        for (guide in guides) {
            if (guide.vertical) {
                val x = viewport.toScreen(guide.position, 0f).x
                drawLine(
                    color = CircuitColors.AlignmentGuide.copy(alpha = 0.8f),
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1.6f,
                    pathEffect = effect
                )
            } else {
                val y = viewport.toScreen(0f, guide.position).y
                drawLine(
                    color = CircuitColors.AlignmentGuide.copy(alpha = 0.8f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.6f,
                    pathEffect = effect
                )
            }
        }
    }

    fun DrawScope.drawSelectionBox(
        start: Offset,
        end: Offset
    ) {
        val left = minOf(start.x, end.x)
        val top = minOf(start.y, end.y)
        val width = kotlin.math.abs(end.x - start.x)
        val height = kotlin.math.abs(end.y - start.y)
        drawRect(
            color = CircuitColors.SelectionBox.copy(alpha = 0.12f),
            topLeft = Offset(left, top),
            size = androidx.compose.ui.geometry.Size(width, height)
        )
        drawRect(
            color = CircuitColors.SelectionBox,
            topLeft = Offset(left, top),
            size = androidx.compose.ui.geometry.Size(width, height),
            style = Stroke(width = 2f)
        )
    }
}
