package com.gatelab.android.ui.render

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import com.gatelab.core.circuit.ComponentKind
import com.gatelab.core.circuit.Vec2

/**
 * Vector silhouettes approximating the GateLab SVG assets. All paths are built in
 * world units centered on the component origin, so the renderer can translate/rotate/
 * scale them once and get crisp shapes at any zoom.
 */
object GatePaths {

    fun isOrStyle(kind: ComponentKind): Boolean = kind in setOf(
        ComponentKind.OR, ComponentKind.NOR, ComponentKind.XOR, ComponentKind.XNOR
    )

    fun isInverted(kind: ComponentKind): Boolean = kind in setOf(
        ComponentKind.NOT, ComponentKind.NAND, ComponentKind.NOR, ComponentKind.XNOR
    )

    fun bodyPath(kind: ComponentKind, size: Vec2): Path {
        val halfW = size.x / 2f
        val halfH = size.y / 2f
        return when (kind) {
            ComponentKind.BUF, ComponentKind.NOT -> Path().apply {
                moveTo(-halfW + 0.02f, -halfH + 0.04f)
                lineTo(halfW - 0.02f, 0f)
                lineTo(-halfW + 0.02f, halfH - 0.04f)
                close()
            }

            ComponentKind.AND, ComponentKind.NAND -> Path().apply {
                val hh = halfH * 0.96f
                moveTo(-halfW, -hh)
                lineTo(0f, -hh)
                cubicTo(halfW, -hh, halfW, 0f, halfW, 0f)
                cubicTo(halfW, 0f, halfW, hh, 0f, hh)
                lineTo(-halfW, hh)
                close()
            }

            ComponentKind.OR, ComponentKind.NOR, ComponentKind.XOR, ComponentKind.XNOR -> Path().apply {
                val hh = halfH * 0.94f
                val top = -hh
                val bottom = hh
                val tip = halfW - 0.02f
                moveTo(-0.55f, top)
                lineTo(-0.04f, top)
                cubicTo(0.36f, top, tip, 0f, tip, 0f)
                cubicTo(tip, 0f, 0.36f, bottom, -0.04f, bottom)
                lineTo(-0.55f, bottom)
                quadraticBezierTo(-0.21f, 0f, -0.55f, top)
                close()
            }

            ComponentKind.MULTIPLEXER -> trapezoid(size, wideLeft = true)
            ComponentKind.DEMULTIPLEXER -> trapezoid(size, wideLeft = false)

            else -> Path().apply {
                addRoundRect(
                    RoundRect(
                        Rect(-halfW, -halfH, halfW, halfH),
                        CornerRadius(0.10f, 0.10f)
                    )
                )
            }
        }
    }

    fun trapezoid(size: Vec2, wideLeft: Boolean): Path = Path().apply {
        val hw = size.x / 2f
        val hh = size.y / 2f
        val inset = hh * 0.42f
        if (wideLeft) {
            moveTo(-hw, -hh)
            lineTo(hw, -hh + inset)
            lineTo(hw, hh - inset)
            lineTo(-hw, hh)
        } else {
            moveTo(-hw, -hh + inset)
            lineTo(hw, -hh)
            lineTo(hw, hh)
            lineTo(-hw, hh - inset)
        }
        close()
    }

    /** Detached second back arc for XOR/XNOR gates. */
    fun xorArcPath(size: Vec2): Path = Path().apply {
        val hh = size.y / 2f * 0.94f
        moveTo(-0.79f, -hh)
        quadraticBezierTo(-0.45f, 0f, -0.79f, hh)
    }

    /** Extra stacked back-edge arcs used for gates with four or more inputs. */
    fun stackedBackArcs(size: Vec2, inputCount: Int): List<Path> {
        if (inputCount < 4) return emptyList()
        val amount = 2 * (inputCount / 4) + 1
        val hh = size.y / 2f * 0.94f
        val result = mutableListOf<Path>()
        for (i in 0 until amount) {
            val offset = (i - (amount - 1) / 2f) * size.y * 0.16f
            result += Path().apply {
                moveTo(-0.55f, -hh + offset)
                quadraticBezierTo(-0.21f, offset, -0.55f, hh + offset)
            }
        }
        return result
    }

    fun ledDomePath(): Path = Path().apply {
        moveTo(-0.34f, 0.20f)
        lineTo(0.34f, 0.20f)
        lineTo(0.34f, -0.04f)
        cubicTo(0.34f, -0.44f, -0.34f, -0.44f, -0.34f, -0.04f)
        close()
    }

    fun clockWavePath(): Path = Path().apply {
        moveTo(-0.36f, 0.14f)
        lineTo(-0.36f, -0.14f)
        lineTo(-0.10f, -0.14f)
        lineTo(-0.10f, 0.12f)
        lineTo(0.16f, 0.12f)
        lineTo(0.16f, -0.16f)
        lineTo(0.36f, -0.16f)
    }

    fun constantRailPath(): Path = Path().apply {
        moveTo(-0.30f, 0.18f)
        lineTo(0.30f, 0.18f)
        moveTo(0f, 0.18f)
        lineTo(0f, -0.22f)
        moveTo(-0.22f, -0.22f)
        lineTo(0.22f, -0.22f)
    }

    fun buttonCapPath(): Path = Path().apply {
        addOval(Rect(-0.28f, -0.28f, 0.28f, 0.28f))
    }

    fun roundedRectPath(size: Vec2, radius: Float = 0.10f): Path = Path().apply {
        val hw = size.x / 2f
        val hh = size.y / 2f
        addRoundRect(RoundRect(Rect(-hw, -hh, hw, hh), CornerRadius(radius, radius)))
    }
}
