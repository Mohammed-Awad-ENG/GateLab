package com.gatelab.core.circuit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CircuitSerializerTest {

    @Test
    fun `round trip preserves components props wires and rotations`() {
        var c = DigitalCircuit(name = "My Circuit")
        val (c1, sw) = c.addComponent(
            ComponentKind.SWITCH,
            Vec2(1.5f, -2f),
            label = "INPUT A",
            rotationSteps = 1,
            isActive = true
        )
        val (c2, gate) = c1.addComponent(
            ComponentKind.AND,
            Vec2(4f, 2f),
            label = "Custom AND",
            rotationSteps = 3,
            inputCount = 4,
            colorHex = "#123456"
        )
        val (c3, led) = c2.addComponent(
            ComponentKind.LED,
            Vec2(7f, 2f),
            label = "OUT",
            colorHex = "#FF0000"
        )
        val (c4, clock) = c3.addComponent(
            ComponentKind.CLOCK,
            Vec2(0f, 4f),
            label = "CLK",
            delayTicks = 7,
            paused = true
        )
        val (c5, display) = c4.addComponent(
            ComponentKind.BCD_DISPLAY,
            Vec2(9f, 5f),
            label = "HEX"
        )
        c = c5
        c = c.connect(c.getOutputPorts(sw.id).first().id, c.getInputPorts(gate.id).first().id)
        c = c.connect(c.getOutputPorts(gate.id).first().id, c.getInputPorts(led.id).first().id)
        c = c.setWireColor(c.wires.keys.first(), "#00FF00")

        val text = CircuitSerializer.encode(c)
        val decoded = CircuitSerializer.decode(text)
        assertNotNull(decoded)
        decoded!!

        assertEquals(c.id, decoded.id)
        assertEquals(c.name, decoded.name)
        assertEquals(c.components.size, decoded.components.size)
        assertEquals(c.wires.size, decoded.wires.size)

        val decodedSw = decoded.components.getValue(sw.id)
        assertEquals("INPUT A", decodedSw.label)
        assertEquals(Vec2(1.5f, -2f), decodedSw.position)
        assertEquals(true, decodedSw.isActive)
        assertEquals(1, decodedSw.normalizedRotation)

        val decodedGate = decoded.components.getValue(gate.id)
        assertEquals(4, decodedGate.inputCount)
        assertEquals(3, decodedGate.normalizedRotation)
        assertEquals("#123456", decodedGate.colorHex)

        val decodedClock = decoded.components.getValue(clock.id)
        assertEquals(7, decodedClock.delayTicks)
        assertTrue(decodedClock.paused)

        assertEquals(4, decoded.getInputPorts(gate.id).size)
        assertEquals(4, decoded.getInputPorts(display.id).size)

        val wire = decoded.wires.values.first { it.fromPortId == c.getOutputPorts(sw.id).first().id }
        assertEquals("#00FF00", wire.colorHex)
    }

    @Test
    fun `unknown kinds and invalid wires are dropped safely`() {
        val json = """
            {
              "format": "gatelab-android",
              "version": 1,
              "name": "Broken",
              "components": [
                {"id": "a", "kind": "SWITCH", "x": 0, "y": 0},
                {"id": "b", "kind": "NOT_A_KIND", "x": 1, "y": 1},
                {"id": "c", "kind": "LED", "x": 2, "y": 0}
              ],
              "wires": [
                {"from": "a_out_0", "to": "c_in_0"},
                {"from": "c_in_0", "to": "a_out_0"},
                {"from": "missing", "to": "c_in_0"}
              ]
            }
        """.trimIndent()
        val circuit = CircuitSerializer.decode(json)
        assertNotNull(circuit)
        circuit!!
        assertEquals(2, circuit.components.size)
        assertEquals(1, circuit.wires.size)
    }

    @Test
    fun `old files without new fields load with defaults`() {
        val json = """
            {
              "name": "Legacy",
              "components": [
                {"id": "g", "kind": "AND", "x": 0, "y": 0}
              ],
              "wires": []
            }
        """.trimIndent()
        val circuit = CircuitSerializer.decode(json)
        assertNotNull(circuit)
        circuit!!
        assertEquals(2, circuit.getInputPorts("g").size)
        assertEquals(0f, circuit.components.getValue("g").position.x, 0.001f)
        assertEquals(0, circuit.components.getValue("g").normalizedRotation)
    }

    @Test
    fun `label typography background and size round trip`() {
        val (withLabel, label) = DigitalCircuit(name = "Labels").addComponent(
            ComponentKind.LABEL_BADGE,
            Vec2(2f, -1.5f),
            text = "READY",
            colorHex = "#F8FAFC",
            labelFont = LabelFont.MONO,
            labelStyle = LabelStyle.ITALIC,
            labelWeight = LabelWeight.BLACK,
            labelBackground = true,
            labelBackgroundColorHex = "#E11D48",
            labelWidth = 3.25f,
            labelHeight = 1.1f
        )
        val restored = CircuitSerializer.decode(CircuitSerializer.encode(withLabel))
        assertNotNull(restored)
        restored!!
        val decoded = restored.components.getValue(label.id)
        assertEquals(ComponentKind.LABEL_BADGE, decoded.kind)
        assertEquals("READY", decoded.text)
        assertEquals("#F8FAFC", decoded.colorHex)
        assertEquals(LabelFont.MONO, decoded.labelFont)
        assertEquals(LabelStyle.ITALIC, decoded.labelStyle)
        assertEquals(LabelWeight.BLACK, decoded.labelWeight)
        assertTrue(decoded.labelBackground)
        assertEquals("#E11D48", decoded.labelBackgroundColorHex)
        assertEquals(3.25f, decoded.labelWidth, 0.001f)
        assertEquals(1.1f, decoded.labelHeight, 0.001f)
        assertEquals(Vec2(3.25f, 1.1f), ComponentGeometry.size(decoded))
    }

    @Test
    fun `legacy label files load with plain defaults`() {
        val json = """
            {
              "name": "Legacy Label",
              "components": [
                {"id": "l", "kind": "LABEL", "label": "LABEL", "text": "hello", "x": 1, "y": 2}
              ],
              "wires": []
            }
        """.trimIndent()
        val circuit = CircuitSerializer.decode(json)
        assertNotNull(circuit)
        val label = circuit!!.components.getValue("l")
        assertEquals("hello", label.text)
        assertEquals(LabelFont.SANS, label.labelFont)
        assertEquals(LabelStyle.NORMAL, label.labelStyle)
        assertEquals(LabelWeight.SEMIBOLD, label.labelWeight)
        assertFalse(label.labelBackground)
        assertEquals(null, label.labelBackgroundColorHex)
        assertEquals(0f, label.labelWidth, 0.001f)
        assertEquals(0f, label.labelHeight, 0.001f)
        assertEquals(ComponentCategory.LABELS, label.kind.category)
    }

    @Test
    fun `sample circuits round trip`() {
        for (sample in SampleCircuits.all()) {
            val decoded = CircuitSerializer.decode(CircuitSerializer.encode(sample))
            assertNotNull("Failed to decode ${sample.name}", decoded)
            decoded!!
            assertEquals(sample.name, decoded.name)
            assertEquals(sample.components.size, decoded.components.size)
            assertEquals(sample.wires.size, decoded.wires.size)
        }
    }

    @Test
    fun `export embeds referenced chips transitively and skips unused ones`() {
        val innerChip = simpleChip("Inner Chip")
        val outerChip = chipUsing("Outer Chip", innerChip)
        val unusedChip = simpleChip("Unused Chip")

        var parent = DigitalCircuit(name = "Parent")
        val (withIC, _) = parent.addICComponent(outerChip, Vec2(2f, 2f))
        parent = withIC

        val text = CircuitSerializer.encode(
            parent,
            mapOf(
                outerChip.id to outerChip,
                innerChip.id to innerChip,
                unusedChip.id to unusedChip
            )
        )
        val file = CircuitSerializer.decodeFile(text)
        assertNotNull(file)
        file!!
        assertEquals(setOf(outerChip.id, innerChip.id), file.embeddedICs.map { it.id }.toSet())
        assertEquals(0, file.embeddedICs.flatMap { it.circuit.embeddedICs }.size)

        val restored = CircuitSerializer.embeddedDefinitions(file)
        assertEquals(2, restored.size)
        val restoredOuter = restored.first { it.id == outerChip.id }
        assertEquals("IN1", restoredOuter.inputs.single().name)
        assertEquals("OUT1", restoredOuter.outputs.single().name)
        assertTrue(restoredOuter.circuit.components.values.any { it.kind == ComponentKind.IC })

        // The circuit itself decodes independently of the embedded templates.
        val decoded = CircuitSerializer.decode(text)
        assertNotNull(decoded)
        assertEquals(1, decoded!!.components.size)
    }

    @Test
    fun `legacy circuit files have no embedded chips`() {
        val file = CircuitSerializer.decodeFile(
            """{"name":"Legacy","components":[],"wires":[]}"""
        )
        assertNotNull(file)
        assertTrue(file!!.embeddedICs.isEmpty())
    }

    private fun simpleChip(name: String): ICDefinition {
        var inner = DigitalCircuit(name = name)
        val (withInput, _) = inner.addComponent(
            ComponentKind.INPUT_PIN,
            Vec2(0f, 0f),
            label = "IN1"
        )
        val (withOutput, _) = withInput.addComponent(
            ComponentKind.OUTPUT_PIN,
            Vec2(4f, 0f),
            label = "OUT1"
        )
        return ICDefinition.create(withOutput, name)!!
    }

    private fun chipUsing(name: String, innerChip: ICDefinition): ICDefinition {
        var circuit = DigitalCircuit(name = name)
        val (withInput, _) = circuit.addComponent(
            ComponentKind.INPUT_PIN,
            Vec2(0f, 0f),
            label = "IN1"
        )
        val (withIC, _) = withInput.addICComponent(innerChip, Vec2(3f, 0f))
        val (withOutput, _) = withIC.addComponent(
            ComponentKind.OUTPUT_PIN,
            Vec2(6f, 0f),
            label = "OUT1"
        )
        return ICDefinition.create(withOutput, name)!!
    }
}
