package com.gatelab.core.circuit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComponentGeometryTest {

    @Test
    fun `gate sizes follow the GateLab catalog`() {
        val and = DigitalComponent(id = "a", kind = ComponentKind.AND)
        val or = DigitalComponent(id = "o", kind = ComponentKind.OR)
        val xor = DigitalComponent(id = "x", kind = ComponentKind.XOR)
        val switch = DigitalComponent(id = "s", kind = ComponentKind.SWITCH)
        val clock = DigitalComponent(id = "c", kind = ComponentKind.CLOCK)

        assertEquals(1.0f, ComponentGeometry.size(and).x, 0.001f)
        assertEquals(1.2f, ComponentGeometry.size(or).x, 0.001f)
        assertEquals(1.2f, ComponentGeometry.size(xor).x, 0.001f)
        assertEquals(1.24f, ComponentGeometry.size(switch).x, 0.001f)
        assertEquals(1.54f, ComponentGeometry.size(switch).y, 0.001f)
        assertEquals(1.2f, ComponentGeometry.size(clock).x, 0.001f)
        assertEquals(0.84f, ComponentGeometry.size(clock).y, 0.001f)
    }

    @Test
    fun `rotation steps move ports around the component center`() {
        val comp = DigitalComponent(id = "s", kind = ComponentKind.SWITCH, position = Vec2(0f, 0f))
        val port = Port("p", "s", "out", "outputs", PortDirection.OUTPUT, 0)
        val expected = listOf(
            Vec2(1.12f, 0f),
            Vec2(0f, 1.12f),
            Vec2(-1.12f, 0f),
            Vec2(0f, -1.12f)
        )
        for (step in 0..3) {
            val anchor = ComponentGeometry.worldPortAnchor(comp.copy(rotationSteps = step), port)
            assertEquals("rotation $step x", expected[step].x, anchor.target.x, 0.001f)
            assertEquals("rotation $step y", expected[step].y, anchor.target.y, 0.001f)
        }
    }

    @Test
    fun `or gates project input stems onto the curved back`() {
        var c = DigitalCircuit()
        val (c1, or) = c.addComponent(ComponentKind.OR, Vec2.Zero, inputCount = 4)
        c = c1
        val origins = c.getInputPorts(or.id).map {
            ComponentGeometry.worldPortAnchor(or, it).origin
        }
        assertTrue(origins.all { it.x in -0.56f..-0.30f })
        assertTrue(origins.first().x < origins[1].x)
        assertTrue(origins.last().x < origins[2].x)
    }

    @Test
    fun `eight input gates expand vertically with even spacing`() {
        var c = DigitalCircuit()
        val (c1, gate) = c.addComponent(ComponentKind.AND, inputCount = 8)
        c = c1
        val size = ComponentGeometry.size(gate)
        assertTrue(size.y >= 3.5f)
        val ys = c.getInputPorts(gate.id).map { ComponentGeometry.worldPortAnchor(gate, it).origin.y }
        assertEquals(8, ys.size)
        for (i in 1 until ys.size) {
            assertEquals(0.5f, ys[i] - ys[i - 1], 0.001f)
        }
    }

    @Test
    fun `inversion bubbles extend output stems`() {
        val or = DigitalComponent(id = "o", kind = ComponentKind.OR)
        val nor = DigitalComponent(id = "n", kind = ComponentKind.NOR)
        val orPort = Port("p1", "o", "out", "outputs", PortDirection.OUTPUT, 0)
        val norPort = Port("p2", "n", "out", "outputs", PortDirection.OUTPUT, 0)
        val orTarget = ComponentGeometry.worldPortAnchor(or, orPort).target.x
        val norTarget = ComponentGeometry.worldPortAnchor(nor, norPort).target.x
        assertEquals(0.18f, norTarget - orTarget, 0.001f)
        assertTrue(ComponentGeometry.inversionBubble(nor) != null)
        assertEquals(null, ComponentGeometry.inversionBubble(or))
    }

    @Test
    fun `rotated hit testing and bounds stay consistent`() {
        val comp = DigitalComponent(id = "s", kind = ComponentKind.SWITCH, position = Vec2(2f, 2f), rotationSteps = 1)
        assertTrue(ComponentGeometry.contains(comp, Vec2(2f, 2.6f)))
        assertFalse(ComponentGeometry.contains(comp, Vec2(3.5f, 2.6f)))
        val bounds = ComponentGeometry.bounds(comp)
        assertEquals(1.54f, bounds.width, 0.01f)
        assertEquals(1.24f, bounds.height, 0.01f)
    }

    @Test
    fun `constant number exposes four vertically distributed outputs`() {
        var circuit = DigitalCircuit()
        val result = circuit.addComponent(ComponentKind.CONSTANT_NUMBER, Vec2.Zero)
        circuit = result.first
        val component = result.second
        val ys = circuit.getOutputPorts(component.id).map {
            ComponentGeometry.worldPortAnchor(component, it).target.y
        }
        assertEquals(4, ys.size)
        assertEquals(ys.sorted(), ys)
        assertTrue(ys.distinct().size == 4)
    }

    @Test
    fun `label family has multiple presets and resizable geometry`() {
        val kinds = ComponentKind.entries.filter { it.category == ComponentCategory.LABELS }
        assertEquals(
            setOf(
                ComponentKind.LABEL,
                ComponentKind.LABEL_HEADING,
                ComponentKind.LABEL_NOTE,
                ComponentKind.LABEL_BADGE,
                ComponentKind.LABEL_CODE
            ),
            kinds.toSet()
        )
        assertTrue(kinds.map { LabelCatalog.defaultText(it) }.distinct().size == kinds.size)
        assertTrue(LabelCatalog.defaultBackground(ComponentKind.LABEL_NOTE))
        assertTrue(LabelCatalog.defaultBackground(ComponentKind.LABEL_BADGE))
        assertFalse(LabelCatalog.defaultBackground(ComponentKind.LABEL))
        assertEquals(LabelFont.SERIF, LabelCatalog.defaultFont(ComponentKind.LABEL_NOTE))
        assertEquals(LabelFont.MONO, LabelCatalog.defaultFont(ComponentKind.LABEL_CODE))
        assertTrue(LabelCatalog.defaultWeight(ComponentKind.LABEL_HEADING).weight > LabelWeight.REGULAR.weight)

        var circuit = DigitalCircuit()
        for (kind in kinds) {
            val (next, component) = circuit.addComponent(kind, Vec2.Zero)
            circuit = next
            assertTrue(circuit.getPortsForComponent(component.id).isEmpty())
            assertEquals(LabelCatalog.defaultText(kind), component.text)
            assertEquals(LabelCatalog.defaultSize(kind), ComponentGeometry.size(component))
        }

        val resized = DigitalCircuit().addComponent(ComponentKind.LABEL_NOTE, Vec2(1f, 2f)).second.copy(
            labelWidth = 4.5f,
            labelHeight = 2.25f
        )
        assertEquals(Vec2(4.5f, 2.25f), ComponentGeometry.size(resized))
        val clamped = resized.copy(labelWidth = 99f, labelHeight = 0.01f)
        assertEquals(LabelCatalog.MAX_WIDTH, ComponentGeometry.size(clamped).x, 0.001f)
        assertEquals(LabelCatalog.MIN_HEIGHT, ComponentGeometry.size(clamped).y, 0.001f)
    }

    @Test
    fun `snap move applies grid and connection guides`() {
        var c = DigitalCircuit()
        val (c1, led) = c.addComponent(ComponentKind.LED, Vec2(0f, 0f))
        val (c2, sw) = c1.addComponent(ComponentKind.SWITCH, Vec2(-4f, 0f))
        c = c2
        // LED input sits at (0, 0.5) + stem (0, 1) = (0,1). Drag switch near vertical alignment.
        val result = ComponentGeometry.snapMove(
            circuit = c,
            movingIds = setOf(sw.id),
            proposed = mapOf(sw.id to Vec2(-1.1f, 0.98f)),
            snapToGrid = true,
            snapToConnections = true
        )
        assertTrue(result.positions.getValue(sw.id).y in 0.8f..1.2f)
        assertTrue(result.guides.isNotEmpty())
    }
}
