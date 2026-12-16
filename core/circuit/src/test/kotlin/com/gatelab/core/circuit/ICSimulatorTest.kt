package com.gatelab.core.circuit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ICSimulatorTest {

    private fun halfAdderCircuit(): DigitalCircuit {
        var c = DigitalCircuit(name = "Half Adder Chip")
        val (c1, pinA) = c.addComponent(ComponentKind.INPUT_PIN, Vec2(-4f, -2f), label = "A")
        val (c2, pinB) = c1.addComponent(ComponentKind.INPUT_PIN, Vec2(-4f, 2f), label = "B")
        val (c3, xor) = c2.addComponent(ComponentKind.XOR, Vec2(-0.5f, -1.4f))
        val (c4, and) = c3.addComponent(ComponentKind.AND, Vec2(-0.5f, 1.4f))
        val (c5, sumPin) = c4.addComponent(ComponentKind.OUTPUT_PIN, Vec2(3f, -1.4f), label = "SUM")
        val (c6, carryPin) = c5.addComponent(ComponentKind.OUTPUT_PIN, Vec2(3f, 1.4f), label = "CARRY")
        c = c6
        c = c
            .connect(c.getOutputPorts(pinA.id)[0].id, c.getInputPorts(xor.id)[0].id)
            .connect(c.getOutputPorts(pinA.id)[0].id, c.getInputPorts(and.id)[0].id)
            .connect(c.getOutputPorts(pinB.id)[0].id, c.getInputPorts(xor.id)[1].id)
            .connect(c.getOutputPorts(pinB.id)[0].id, c.getInputPorts(and.id)[1].id)
            .connect(c.getOutputPorts(xor.id)[0].id, c.getInputPorts(sumPin.id)[0].id)
            .connect(c.getOutputPorts(and.id)[0].id, c.getInputPorts(carryPin.id)[0].id)
        return c
    }

    private fun fullAdderCircuit(half: ICDefinition): DigitalCircuit {
        var c = DigitalCircuit(name = "Full Adder Chip")
        val (c1, pinA) = c.addComponent(ComponentKind.INPUT_PIN, Vec2(-8f, -3f), label = "A")
        val (c2, pinB) = c1.addComponent(ComponentKind.INPUT_PIN, Vec2(-8f, 0f), label = "B")
        val (c3, pinCin) = c2.addComponent(ComponentKind.INPUT_PIN, Vec2(-8f, 3f), label = "CIN")
        val (c4, ha1) = c3.addICComponent(half, Vec2(-4.5f, -2f))
        val (c5, ha2) = c4.addICComponent(half, Vec2(0.5f, 1.2f))
        val (c6, or) = c5.addComponent(ComponentKind.OR, Vec2(4.5f, 3.2f))
        val (c7, sumPin) = c6.addComponent(ComponentKind.OUTPUT_PIN, Vec2(7.5f, 1.2f), label = "SUM")
        val (c8, carryPin) = c7.addComponent(ComponentKind.OUTPUT_PIN, Vec2(7.5f, 3.8f), label = "CARRY")
        c = c8
        c = c
            .connect(c.getOutputPorts(pinA.id)[0].id, c.getInputPorts(ha1.id)[0].id)
            .connect(c.getOutputPorts(pinB.id)[0].id, c.getInputPorts(ha1.id)[1].id)
            .connect(c.getOutputPorts(ha1.id)[0].id, c.getInputPorts(ha2.id)[0].id)
            .connect(c.getOutputPorts(ha1.id)[1].id, c.getInputPorts(or.id)[0].id)
            .connect(c.getOutputPorts(pinCin.id)[0].id, c.getInputPorts(ha2.id)[1].id)
            .connect(c.getOutputPorts(ha2.id)[0].id, c.getInputPorts(sumPin.id)[0].id)
            .connect(c.getOutputPorts(ha2.id)[1].id, c.getInputPorts(or.id)[1].id)
            .connect(c.getOutputPorts(or.id)[0].id, c.getInputPorts(carryPin.id)[0].id)
        return c
    }

    @Test
    fun `packaged half adder pin names are derived from pin labels`() {
        val half = ICDefinition.create(halfAdderCircuit(), "Half Adder")
        assertNotNull(half)
        assertEquals(listOf("A", "B"), half!!.inputs.map { it.name })
        assertEquals(listOf("SUM", "CARRY"), half.outputs.map { it.name })
        assertEquals(2, half.inputCount)
        assertEquals(2, half.outputCount)
    }

    @Test
    fun `full adder built from half adder ICs is correct for all eight input combinations`() {
        val half = ICDefinition.create(halfAdderCircuit(), "Half Adder")!!
        val full = ICDefinition.create(fullAdderCircuit(half), "Full Adder")!!
        val definitions = mapOf(half.id to half, full.id to full)

        var c = DigitalCircuit(name = "IC Test Bench")
        val (c1, swA) = c.addComponent(ComponentKind.SWITCH, Vec2(-10f, -3f), label = "A")
        val (c2, swB) = c1.addComponent(ComponentKind.SWITCH, Vec2(-10f, 0f), label = "B")
        val (c3, swCin) = c2.addComponent(ComponentKind.SWITCH, Vec2(-10f, 3f), label = "CIN")
        val (c4, chip) = c3.addICComponent(full, Vec2(-2f, 0f))
        val (c5, ledSum) = c4.addComponent(ComponentKind.LED, Vec2(6f, -1.5f), label = "SUM")
        val (c6, ledCarry) = c5.addComponent(ComponentKind.LED, Vec2(6f, 1.5f), label = "CARRY")
        c = c6
        c = c
            .connect(c.getOutputPorts(swA.id)[0].id, c.getInputPorts(chip.id)[0].id)
            .connect(c.getOutputPorts(swB.id)[0].id, c.getInputPorts(chip.id)[1].id)
            .connect(c.getOutputPorts(swCin.id)[0].id, c.getInputPorts(chip.id)[2].id)
            .connect(c.getOutputPorts(chip.id)[0].id, c.getInputPorts(ledSum.id)[0].id)
            .connect(c.getOutputPorts(chip.id)[1].id, c.getInputPorts(ledCarry.id)[0].id)

        val sim = DigitalSimulator(c, definitions)
        sim.reset()

        for (a in listOf(false, true)) {
            for (b in listOf(false, true)) {
                for (cin in listOf(false, true)) {
                    c = c
                        .setComponentActive(swA.id, a)
                        .setComponentActive(swB.id, b)
                        .setComponentActive(swCin.id, cin)
                    sim.updateCircuit(c, setOf(swA.id, swB.id, swCin.id))
                    val total = (if (a) 1 else 0) + (if (b) 1 else 0) + (if (cin) 1 else 0)
                    assertEquals("SUM for A=$a B=$b CIN=$cin", total % 2 == 1, sim.isComponentLit(ledSum.id))
                    assertEquals("CARRY for A=$a B=$b CIN=$cin", total >= 2, sim.isComponentLit(ledCarry.id))
                }
            }
        }
    }

    @Test
    fun `ic definitions round trip through json`() {
        val half = ICDefinition.create(halfAdderCircuit(), "Half Adder")!!
        val encoded = CircuitSerializer.encodeIC(half)
        val decoded = CircuitSerializer.decodeIC(encoded)
        assertNotNull(decoded)
        assertEquals(half.id, decoded!!.id)
        assertEquals("Half Adder", decoded.name)
        assertEquals(half.inputs, decoded.inputs)
        assertEquals(half.outputs, decoded.outputs)
        assertEquals(half.circuit.components.size, decoded.circuit.components.size)
        assertEquals(half.circuit.wires.size, decoded.circuit.wires.size)
    }

    @Test
    fun `pin sides control geometry and survive packaging round trip`() {
        var c = DigitalCircuit(name = "Layout")
        val (c1, pinA) = c.addComponent(ComponentKind.INPUT_PIN, Vec2(-2f, -1f), label = "A")
        val (c2, pinB) = c1.addComponent(ComponentKind.INPUT_PIN, Vec2(-2f, 1f), label = "B")
        val (c3, pinY) = c2.addComponent(ComponentKind.OUTPUT_PIN, Vec2(2f, 0f), label = "Y")
        c = c3

        val definition = ICDefinition.create(
            c,
            "Layout Chip",
            mapOf(
                pinA.id to ICPinSide.TOP,
                pinB.id to ICPinSide.LEFT,
                pinY.id to ICPinSide.BOTTOM
            )
        )!!
        assertEquals(ICPinSide.TOP, definition.inputSide(0))
        assertEquals(ICPinSide.LEFT, definition.inputSide(1))
        assertEquals(ICPinSide.BOTTOM, definition.outputSide(0))

        val decoded = CircuitSerializer.decodeIC(CircuitSerializer.encodeIC(definition))!!
        assertEquals(ICPinSide.TOP, decoded.inputSide(0))
        assertEquals(ICPinSide.LEFT, decoded.inputSide(1))
        assertEquals(ICPinSide.BOTTOM, decoded.outputSide(0))

        val (withChip, chip) = c.addICComponent(decoded, Vec2(0f, 0f))
        val encodedCircuit = CircuitSerializer.decode(CircuitSerializer.encode(withChip))!!
        val decodedChip = encodedCircuit.components.getValue(chip.id)
        assertEquals(listOf(ICPinSide.TOP, ICPinSide.LEFT), decodedChip.icInputSides)
        assertEquals(listOf(ICPinSide.BOTTOM), decodedChip.icOutputSides)

        val inputAnchors = encodedCircuit.getInputPorts(chip.id).map {
            ComponentGeometry.worldPortAnchor(decodedChip, it)
        }
        assertEquals(0f, inputAnchors[0].direction.x, 0.001f)
        assertEquals(-1f, inputAnchors[0].direction.y, 0.001f)
        assertEquals(-1f, inputAnchors[1].direction.x, 0.001f)
        assertEquals(0f, inputAnchors[1].direction.y, 0.001f)
        val outputAnchor = ComponentGeometry.worldPortAnchor(
            decodedChip,
            encodedCircuit.getOutputPorts(chip.id).first()
        )
        assertEquals(0f, outputAnchor.direction.x, 0.001f)
        assertEquals(1f, outputAnchor.direction.y, 0.001f)
    }

    @Test
    fun `pins sharing an edge are spread apart`() {
        val pins = ICPinLayout.pins(
            inputLabels = listOf("A", "B", "C"),
            outputLabels = listOf("Y"),
            inputSides = listOf(ICPinSide.TOP, ICPinSide.TOP, ICPinSide.TOP),
            outputSides = listOf(ICPinSide.RIGHT)
        )
        val topXs = pins.filter { it.direction == PortDirection.INPUT }
            .map { it.anchor.origin.x }
        assertEquals(3, topXs.toSet().size)
        assertEquals(topXs.sorted(), topXs)
    }

    @Test
    fun `legacy chip files default inputs left and outputs right`() {
        val json = """
            {
              "format": "gatelab-android-ic",
              "version": 1,
              "id": "legacy-chip",
              "name": "Legacy",
              "inputs": [{"name": "A", "componentId": "a"}],
              "outputs": [{"name": "Y", "componentId": "y"}],
              "circuit": {
                "format": "gatelab-android",
                "version": 1,
                "name": "Legacy",
                "components": [
                  {"id": "a", "kind": "INPUT_PIN", "label": "A", "x": -2, "y": 0},
                  {"id": "y", "kind": "OUTPUT_PIN", "label": "Y", "x": 2, "y": 0}
                ],
                "wires": []
              }
            }
        """.trimIndent()

        val decoded = CircuitSerializer.decodeIC(json)
        assertNotNull(decoded)
        assertEquals(ICPinSide.AUTO, decoded!!.inputs.first().side)
        assertEquals(ICPinSide.LEFT, decoded.inputSide(0))
        assertEquals(ICPinSide.RIGHT, decoded.outputSide(0))
    }

    @Test
    fun `input pins can be driven directly without external switches`() {
        var c = DigitalCircuit()
        val (c1, pin) = c.addComponent(ComponentKind.INPUT_PIN, Vec2(-2f, 0f), label = "A")
        val (c2, led) = c1.addComponent(ComponentKind.LED, Vec2(2f, 0f), label = "OUT")
        c = c2
        c = c.connect(c.getOutputPorts(pin.id)[0].id, c.getInputPorts(led.id)[0].id)

        val sim = DigitalSimulator(c)
        sim.reset()
        assertFalse(sim.isComponentLit(led.id))

        sim.setExternalInputs(mapOf(pin.id to Signal.ON))
        assertTrue(sim.isComponentLit(led.id))

        sim.setExternalInputs(mapOf(pin.id to Signal.OFF))
        assertFalse(sim.isComponentLit(led.id))
    }
}
