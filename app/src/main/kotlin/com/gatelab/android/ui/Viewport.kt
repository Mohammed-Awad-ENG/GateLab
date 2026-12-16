package com.gatelab.android.ui

import androidx.compose.ui.geometry.Offset
import com.gatelab.core.circuit.Vec2

/** Maps schematic world units to screen pixels. [scale] is pixels per world unit. */
data class Viewport(
    val pan: Offset = Offset.Zero,
    val scale: Float = 64f
) {
    fun toScreen(world: Vec2): Offset = Offset(world.x * scale + pan.x, world.y * scale + pan.y)

    fun toScreen(x: Float, y: Float): Offset = Offset(x * scale + pan.x, y * scale + pan.y)

    fun toWorld(screen: Offset): Vec2 = Vec2((screen.x - pan.x) / scale, (screen.y - pan.y) / scale)
}
