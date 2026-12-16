package com.gatelab.core.circuit

import kotlin.math.abs
import kotlin.math.max

/**
 * Finds a free spot for a newly inserted component. The editor normally drops new
 * parts at the centre of the visible canvas; when the user has panned into a busy
 * area that centre can already be occupied, so this walks outward in rings until it
 * finds a spot that does not collide with an existing part.
 */
object ComponentPlacement {

    private const val DEFAULT_PADDING = 0.7f
    private const val DEFAULT_STEP = 1.0f
    private const val DEFAULT_MAX_RINGS = 64

    fun findFreePosition(
        circuit: DigitalCircuit,
        candidate: DigitalComponent,
        preferred: Vec2,
        padding: Float = DEFAULT_PADDING,
        step: Float = DEFAULT_STEP,
        maxRings: Int = DEFAULT_MAX_RINGS
    ): Vec2 {
        val base = preferred.snapped(0.5f)
        if (circuit.components.isEmpty()) return base

        val size = ComponentGeometry.size(candidate)
        val half = Vec2(size.x / 2f, size.y / 2f)
        val existing = circuit.components.values.map { ComponentGeometry.bounds(it) }

        fun isFree(center: Vec2): Boolean {
            val candidateBounds = Bounds(
                minX = center.x - half.x - padding,
                minY = center.y - half.y - padding,
                maxX = center.x + half.x + padding,
                maxY = center.y + half.y + padding
            )
            return existing.none { bounds ->
                candidateBounds.minX < bounds.maxX &&
                    bounds.minX < candidateBounds.maxX &&
                    candidateBounds.minY < bounds.maxY &&
                    bounds.minY < candidateBounds.maxY
            }
        }

        if (isFree(base)) return base

        for (ring in 1..maxRings) {
            for (dx in -ring..ring) {
                for (dy in -ring..ring) {
                    if (max(abs(dx), abs(dy)) != ring) continue
                    val candidatePosition = Vec2(
                        base.x + dx * step,
                        base.y + dy * step
                    ).snapped(0.5f)
                    if (isFree(candidatePosition)) return candidatePosition
                }
            }
        }
        return base
    }
}
