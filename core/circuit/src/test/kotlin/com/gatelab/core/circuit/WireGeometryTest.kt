package com.gatelab.core.circuit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WireGeometryTest {

    @Test
    fun `ordinary wires are not routed as feedback loops`() {
        var c = DigitalCircuit()
        val (c1, sw) = c.addComponent(ComponentKind.SWITCH)
        val (c2, led) = c1.addComponent(ComponentKind.LED)
        c = c2
        c = c.connect(
            c.getOutputPorts(sw.id).first().id,
            c.getInputPorts(led.id).first().id
        )
        assertNull(WireGeometry.selfFeedbackLoop(c, c.wires.values.first()))
    }

    @Test
    fun `self feedback wires loop outside the gate on opposite sides`() {
        var c = DigitalCircuit()
        val (c1, and) = c.addComponent(ComponentKind.AND)
        c = c1
        val out = c.getOutputPorts(and.id).first().id
        val inputs = c.getInputPorts(and.id)
        c = c.connect(out, inputs[0].id).connect(out, inputs[1].id)

        val loops = c.wires.values.mapNotNull { WireGeometry.selfFeedbackLoop(c, it) }
        assertEquals(2, loops.size)

        val outTarget = ComponentGeometry.worldPortAnchor(
            and,
            c.getOutputPorts(and.id).first()
        ).target
        val inputTargets = inputs.map {
            ComponentGeometry.worldPortAnchor(and, it).target
        }

        for (loop in loops) {
            assertEquals(outTarget.x, loop.first().x, 0.001f)
            assertEquals(outTarget.y, loop.first().y, 0.001f)
            assertTrue(inputTargets.any { target ->
                target.distanceTo(loop.last()) < 0.001f
            })
        }

        val minY = loops.minOf { loop -> loop.minOf { it.y } }
        val maxY = loops.maxOf { loop -> loop.maxOf { it.y } }
        assertTrue("one loop should sit above the gate", minY < -0.9f)
        assertTrue("one loop should sit below the gate", maxY > 0.9f)
    }

    @Test
    fun `feedback loops rotate with their component`() {
        var c = DigitalCircuit()
        val (c1, and) = c.addComponent(ComponentKind.AND, rotationSteps = 1)
        c = c1
        val out = c.getOutputPorts(and.id).first().id
        val input = c.getInputPorts(and.id).first()
        c = c.connect(out, input.id)

        val loop = WireGeometry.selfFeedbackLoop(c, c.wires.values.first())
        assertNotNull(loop)
        val rotated = c.components.getValue(and.id)
        val outTarget = ComponentGeometry.worldPortAnchor(rotated, c.getOutputPorts(and.id).first()).target
        val inTarget = ComponentGeometry.worldPortAnchor(rotated, input).target
        assertEquals(outTarget.x, loop!!.first().x, 0.001f)
        assertEquals(outTarget.y, loop.first().y, 0.001f)
        assertEquals(inTarget.x, loop.last().x, 0.001f)
        assertEquals(inTarget.y, loop.last().y, 0.001f)
    }

    @Test
    fun `polyline distance finds the nearest segment`() {
        val points = listOf(Vec2(0f, 0f), Vec2(10f, 0f), Vec2(10f, 10f))
        assertEquals(0f, WireGeometry.distanceToPolyline(Vec2(5f, 0f), points), 0.001f)
        assertEquals(3f, WireGeometry.distanceToPolyline(Vec2(7f, 3f), points), 0.001f)
    }
}
