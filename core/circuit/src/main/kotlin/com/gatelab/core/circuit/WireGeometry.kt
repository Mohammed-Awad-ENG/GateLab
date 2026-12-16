package com.gatelab.core.circuit

/**
 * Cubic Bezier routing for wires. Control points extend along each port's tangent so
 * rotated components get natural S-curves and right-angle exits.
 */
object WireGeometry {

    data class Cubic(val p0: Vec2, val c0: Vec2, val c1: Vec2, val p1: Vec2) {
        fun pointAt(t: Float): Vec2 {
            val u = 1f - t
            return p0 * (u * u * u) +
                c0 * (3f * u * u * t) +
                c1 * (3f * u * t * t) +
                p1 * (t * t * t)
        }

        fun distanceTo(point: Vec2, samples: Int = 48): Float {
            var best = Float.MAX_VALUE
            var previous = pointAt(0f)
            for (i in 1..samples) {
                val current = pointAt(i / samples.toFloat())
                best = minOf(best, distancePointToSegment(point, previous, current))
                previous = current
            }
            return best
        }
    }

    fun forWire(circuit: DigitalCircuit, wire: Wire): Cubic? {
        val from = circuit.ports[wire.fromPortId] ?: return null
        val to = circuit.ports[wire.toPortId] ?: return null
        val fromComp = circuit.components[from.componentId] ?: return null
        val toComp = circuit.components[to.componentId] ?: return null

        val fromAnchor = ComponentGeometry.worldPortAnchor(fromComp, from)
        val toAnchor = ComponentGeometry.worldPortAnchor(toComp, to)

        val start = fromAnchor.target
        val end = toAnchor.target
        val startDir = fromAnchor.direction
        val endDir = toAnchor.direction

        val controlDistance = (start.distanceTo(end) * 0.55f).coerceIn(0.55f, 2.4f)
        val c0 = start + startDir * controlDistance
        val c1 = end + endDir * controlDistance
        return Cubic(start, c0, c1, end)
    }

    /**
     * A wire whose two ends belong to the same component normally disappears behind
     * the body. Route those feedback wires around the outside instead so the loop and
     * its direction stay visible. Returns null for ordinary wires (or for self-wires
     * with vertical pins, where the generic curve is still used).
     */
    fun selfFeedbackLoop(circuit: DigitalCircuit, wire: Wire): List<Vec2>? {
        val from = circuit.ports[wire.fromPortId] ?: return null
        val to = circuit.ports[wire.toPortId] ?: return null
        if (from.componentId != to.componentId) return null
        val component = circuit.components[from.componentId] ?: return null

        val fromAnchor = ComponentGeometry.localPortAnchor(component, from)
        val toAnchor = ComponentGeometry.localPortAnchor(component, to)
        // Only horizontal pin pairs get the top/bottom loop treatment.
        if (kotlin.math.abs(fromAnchor.direction.y) > 0.01f) return null
        if (kotlin.math.abs(toAnchor.direction.y) > 0.01f) return null

        val half = ComponentGeometry.size(component) / 2f
        val lead = 0.35f
        val outLead = fromAnchor.target + fromAnchor.direction * lead
        val inLead = toAnchor.target + toAnchor.direction * lead
        val top = to.index % 2 == 0
        val tier = to.index / 2
        val loopY = if (top) {
            -(half.y + 0.55f + tier * 0.35f)
        } else {
            half.y + 0.55f + tier * 0.35f
        }

        val points = listOf(
            fromAnchor.target,
            outLead,
            Vec2(outLead.x, loopY),
            Vec2(inLead.x, loopY),
            inLead,
            toAnchor.target
        )
        return points.map { ComponentGeometry.toWorld(component, it) }
    }

    fun distanceToPolyline(point: Vec2, points: List<Vec2>): Float {
        if (points.size < 2) return Float.MAX_VALUE
        var best = Float.MAX_VALUE
        for (index in 0 until points.size - 1) {
            best = minOf(best, distancePointToSegment(point, points[index], points[index + 1]))
        }
        return best
    }

    fun preview(
        fromPos: Vec2,
        fromDir: Vec2,
        toPos: Vec2,
        toDir: Vec2? = null,
        controlDistance: Float? = null
    ): Cubic {
        val distance = controlDistance
            ?: (fromPos.distanceTo(toPos) * 0.55f).coerceIn(0.55f, 2.4f)
        val c0 = fromPos + fromDir * distance
        val c1 = if (toDir != null) toPos + toDir * distance else toPos - Vec2(fromDir.x, fromDir.y) * distance
        return Cubic(fromPos, c0, c1, toPos)
    }

    private fun distancePointToSegment(point: Vec2, a: Vec2, b: Vec2): Float {
        val ab = b - a
        val lengthSq = ab.x * ab.x + ab.y * ab.y
        if (lengthSq <= 1e-9f) return point.distanceTo(a)
        val t = (((point - a).x * ab.x + (point - a).y * ab.y) / lengthSq).coerceIn(0f, 1f)
        return point.distanceTo(a + ab * t)
    }
}
