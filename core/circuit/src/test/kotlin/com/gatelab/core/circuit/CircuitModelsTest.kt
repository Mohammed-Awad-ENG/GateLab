package com.gatelab.core.circuit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CircuitModelsTest {

    @Test
    fun `connect accepts either port order and rejects invalid directions`() {
        var c = DigitalCircuit()
        val (c1, sw) = c.addComponent(ComponentKind.SWITCH)
        val (c2, and) = c1.addComponent(ComponentKind.AND)
        c = c2

        val out = c.getOutputPorts(sw.id).first().id
        val inputs = c.getInputPorts(and.id)
        c = c.connect(inputs[0].id, out) // reverse order input/output

        assertEquals(1, c.wires.size)
        assertNotNull(c.getWireToPort(inputs[0].id))

        // Same input cannot be driven twice (fan-in forbidden)
        val (c3, otherSw) = c.addComponent(ComponentKind.SWITCH)
        c = c3
        val otherOut = c.getOutputPorts(otherSw.id).first().id
        val unchanged = c.connect(otherOut, inputs[0].id)
        assertEquals(1, unchanged.wires.size)

        // Output -> output is forbidden
        assertEquals(1, c.connect(otherOut, out).wires.size)
        // Input -> input is forbidden
        assertEquals(1, c.connect(inputs[1].id, inputs[0].id).wires.size)
    }

    @Test
    fun `output fans out to multiple inputs`() {
        var c = DigitalCircuit()
        val (c1, sw) = c.addComponent(ComponentKind.SWITCH)
        val (c2, and) = c1.addComponent(ComponentKind.AND)
        c = c2
        val out = c.getOutputPorts(sw.id).first().id
        val inputs = c.getInputPorts(and.id)
        c = c.connect(out, inputs[0].id).connect(out, inputs[1].id)
        assertEquals(2, c.wires.size)
    }

    @Test
    fun `split wire inserts node and preserves connectivity`() {
        var c = DigitalCircuit()
        val (c1, sw) = c.addComponent(ComponentKind.SWITCH)
        val (c2, led) = c1.addComponent(ComponentKind.LED)
        c = c2
        val out = c.getOutputPorts(sw.id).first().id
        val ledIn = c.getInputPorts(led.id).first().id
        c = c.connect(out, ledIn)
        val wireId = c.wires.keys.first()

        val result = c.splitWire(wireId, Vec2(2f, 3f))
        assertNotNull(result)
        val (split, node) = result!!
        assertEquals(ComponentKind.WIRE_NODE, node.kind)
        assertEquals(2, split.wires.size)
        assertEquals(1, split.getWiresFromPort(out).size)
        assertNotNull(split.getWireToPort(split.getInputPorts(node.id).first().id))
        assertNotNull(split.getWireToPort(ledIn))

        val sim = DigitalSimulator(split)
        sim.reset()
        split.setComponentActive(sw.id, true).let { sim.updateCircuit(it, setOf(sw.id)) }
        assertTrue(sim.isComponentLit(led.id))
    }

    @Test
    fun `rotation keeps port positions consistent`() {
        val c0 = DigitalCircuit()
        val (c1, comp) = c0.addComponent(ComponentKind.SWITCH, Vec2(10f, 5f))
        val port = c1.getOutputPorts(comp.id).first()
        val target = ComponentGeometry.worldPortAnchor(comp, port).target
        assertEquals(11.12f, target.x, 0.001f)
        assertEquals(5f, target.y, 0.001f)

        val rotated = comp.copy(rotationSteps = 1)
        val rotatedTarget = ComponentGeometry.worldPortAnchor(rotated, port).target
        assertEquals(10f, rotatedTarget.x, 0.001f)
        assertEquals(6.12f, rotatedTarget.y, 0.001f)
    }

    @Test
    fun `changing input count keeps existing wires and ports stable`() {
        var c = DigitalCircuit()
        val (c1, and) = c.addComponent(ComponentKind.AND, inputCount = 2)
        val (c2, sw) = c1.addComponent(ComponentKind.SWITCH)
        c = c2
        val out = c.getOutputPorts(sw.id).first().id
        val firstInput = c.getInputPorts(and.id).first().id
        c = c.connect(out, firstInput)

        val grown = c.updateComponent(and.copy(inputCount = 4))
        assertEquals(1, grown.wires.size)
        assertEquals(4, grown.getInputPorts(and.id).size)
        assertNotNull(grown.getWireToPort(firstInput))
    }

    @Test
    fun `duplicate components copies internal wires only`() {
        var c = DigitalCircuit()
        val (c1, sw) = c.addComponent(ComponentKind.SWITCH, Vec2(0f, 0f))
        val (c2, led) = c1.addComponent(ComponentKind.LED, Vec2(2f, 0f))
        c = c2
        c = c.connect(c.getOutputPorts(sw.id).first().id, c.getInputPorts(led.id).first().id)

        val (copy, newIds) = c.duplicateComponents(setOf(sw.id, led.id), Vec2(1f, 1f))
        assertEquals(4, copy.components.size)
        assertEquals(2, copy.wires.size)
        assertEquals(2, newIds.size)
        val newPositions = newIds.map { copy.components.getValue(it).position }.toSet()
        assertEquals(setOf(Vec2(1f, 1f), Vec2(3f, 1f)), newPositions)
    }

    @Test
    fun `different components may self connect for feedback loops`() {
        var c = DigitalCircuit()
        val (c1, dff) = c.addComponent(ComponentKind.D_FLIP_FLOP)
        c = c1
        val qn = c.getOutputsByGroup(dff.id, "Qinv").first().id
        val d = c.getPortsByGroup(dff.id, "D").first().id
        val connected = c.connect(qn, d)
        assertEquals(1, connected.wires.size)
    }

    @Test
    fun `wire node id and component ids are stable across updates`() {
        var c = DigitalCircuit()
        val (c1, sw) = c.addComponent(ComponentKind.SWITCH)
        val (c2, led) = c1.addComponent(ComponentKind.LED)
        c = c2
        c = c.connect(c.getOutputPorts(sw.id).first().id, c.getInputPorts(led.id).first().id)
        val split = c.splitWire(c.wires.keys.first(), Vec2(1f, 1f))!!.first
        val node = split.components.values.first { it.kind == ComponentKind.WIRE_NODE }
        val moved = split.moveComponent(node.id, Vec2(3f, 3f))
        assertEquals(Vec2(3f, 3f), moved.components.getValue(node.id).position)
        assertNotEquals(0, moved.wires.size)
        assertFalse(moved.isEmpty())
    }

    @Test
    fun `cutting a plain wire removes the connection and keeps components`() {
        var c = DigitalCircuit()
        val (c1, sw) = c.addComponent(ComponentKind.SWITCH)
        val (c2, led) = c1.addComponent(ComponentKind.LED)
        c = c2
        c = c.connect(c.getOutputPorts(sw.id).first().id, c.getInputPorts(led.id).first().id)
        val wireId = c.wires.keys.first()

        val cut = c.cutWires(setOf(wireId))
        assertTrue(cut.wires.isEmpty())
        assertEquals(2, cut.components.size)
        assertNotNull(cut.components[sw.id])
        assertNotNull(cut.components[led.id])
    }

    @Test
    fun `cutting one segment of a split wire clears the junction and stub`() {
        var c = DigitalCircuit()
        val (c1, sw) = c.addComponent(ComponentKind.SWITCH)
        val (c2, led) = c1.addComponent(ComponentKind.LED)
        c = c2
        c = c.connect(c.getOutputPorts(sw.id).first().id, c.getInputPorts(led.id).first().id)
        val splitResult = c.splitWire(c.wires.keys.first(), Vec2(1f, 1f))!!
        val (split, node) = splitResult
        val segment = split.getWiresFromPort(split.getOutputPorts(node.id).first().id).first().id

        val cut = split.cutWires(setOf(segment))
        assertTrue(cut.wires.isEmpty())
        assertEquals(2, cut.components.size)
        assertNull(cut.components[node.id])
    }
}
