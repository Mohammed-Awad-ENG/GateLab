package com.gatelab.core.circuit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BooleanExpressionParserTest {

    @Test
    fun `parser honors standard precedence`() {
        val expr = BooleanExpressionParser.parse("A & B | !C")
        val vars = BooleanExpressionParser.variables(expr)
        assertEquals(listOf("A", "B", "C"), vars)
        assertTrue(BooleanExpressionParser.evaluate(expr, mapOf("A" to true, "B" to true, "C" to false)))
        assertTrue(BooleanExpressionParser.evaluate(expr, mapOf("A" to false, "B" to false, "C" to false)))
        assertFalse(BooleanExpressionParser.evaluate(expr, mapOf("A" to false, "B" to true, "C" to true)))
    }

    @Test
    fun `parser supports nested parentheses and alternate symbols`() {
        val expr = BooleanExpressionParser.parse("((A xor B) && (C || !A))")
        assertTrue(BooleanExpressionParser.evaluate(expr, mapOf("A" to false, "B" to true, "C" to false)))
        assertFalse(BooleanExpressionParser.evaluate(expr, mapOf("A" to true, "B" to true, "C" to true)))
    }

    @Test
    fun `parser rejects malformed expressions`() {
        assertEquals(null, BooleanExpressionParser.tryParse("A &"))
        assertEquals(null, BooleanExpressionParser.tryParse("(A | B"))
        assertEquals(null, BooleanExpressionParser.tryParse("A @ B"))
    }

    @Test
    fun `generated circuit matches expression truth table`() {
        val expressionText = "(A & B) | (!A & C)"
        val expr = BooleanExpressionParser.parse(expressionText)
        var circuit = BooleanExpressionParser.buildCircuit(expressionText, "Generated")
        val sim = DigitalSimulator(circuit)
        sim.reset()

        val switches = circuit.components.values.filter { it.kind == ComponentKind.SWITCH }
            .associateBy { it.label }
        val led = circuit.components.values.first { it.kind == ComponentKind.LED }

        for (mask in 0 until 8) {
            val assignment = mapOf(
                "A" to (mask and 1 != 0),
                "B" to (mask and 2 != 0),
                "C" to (mask and 4 != 0)
            )
            for ((name, value) in assignment) {
                circuit = circuit.setComponentActive(switches.getValue(name).id, value)
            }
            sim.updateCircuit(circuit, switches.values.map { it.id }.toSet())
            val expected = BooleanExpressionParser.evaluate(expr, assignment)
            assertEquals("Expression $expressionText with $assignment", expected, sim.isComponentLit(led.id))
        }
    }

    @Test
    fun `chip-ready generation uses pins and can be packaged`() {
        val expressionText = "(A & B) ^ C"
        val expr = BooleanExpressionParser.parse(expressionText)
        val circuit = BooleanExpressionParser.buildCircuit(
            expressionText,
            name = "Expression Chip",
            useChipPins = true
        )
        assertEquals(0, circuit.components.values.count { it.kind == ComponentKind.SWITCH })
        assertEquals(0, circuit.components.values.count { it.kind == ComponentKind.LED })
        assertEquals(3, circuit.components.values.count { it.kind == ComponentKind.INPUT_PIN })
        assertEquals(1, circuit.components.values.count { it.kind == ComponentKind.OUTPUT_PIN })

        val inputPins = circuit.components.values
            .filter { it.kind == ComponentKind.INPUT_PIN }
            .associateBy { it.label }
        val outputPin = circuit.components.values.first { it.kind == ComponentKind.OUTPUT_PIN }
        val outputPort = circuit.getInputPorts(outputPin.id).single()
        val sim = DigitalSimulator(circuit)
        sim.reset()

        for (mask in 0 until 8) {
            val assignment = mapOf(
                "A" to (mask and 1 != 0),
                "B" to (mask and 2 != 0),
                "C" to (mask and 4 != 0)
            )
            sim.setExternalInputs(
                assignment.map { (name, value) ->
                    inputPins.getValue(name).id to if (value) Signal.ON else Signal.OFF
                }.toMap()
            )
            val expected = BooleanExpressionParser.evaluate(expr, assignment)
            assertEquals(
                "Chip circuit $expressionText with $assignment",
                expected,
                sim.getSignal(outputPort.id).isOn
            )
        }

        val definition = ICDefinition.create(circuit, "Expression Chip")
        assertNotNull(definition)
        assertEquals(listOf("A", "B", "C"), definition!!.inputs.map { it.name })
        assertEquals(listOf("OUT1"), definition.outputs.map { it.name })
    }

    @Test
    fun `generated circuits wire every gate input without fan-in violations`() {
        val circuit = BooleanExpressionParser.buildCircuit("A ^ B ^ C & D")
        assertEquals(4, circuit.components.values.count { it.kind == ComponentKind.SWITCH })
        assertEquals(1, circuit.components.values.count { it.kind == ComponentKind.LED })
        val drivenInputs = circuit.wires.values.map { it.toPortId }
        assertEquals(drivenInputs.size, drivenInputs.toSet().size)
        assertTrue(circuit.components.values.count { it.kind in ComponentCatalog.gateKinds } >= 3)
    }

    @Test
    fun `literal expressions build constant circuits`() {
        val circuit = BooleanExpressionParser.buildCircuit("1 & A")
        assertEquals(1, circuit.components.values.count { it.kind == ComponentKind.CONSTANT_HIGH })
        assertEquals(3, circuit.wires.size)
    }

    @Test
    fun `wide expressions spread every level so components do not overlap`() {
        val circuit = BooleanExpressionParser.buildCircuit(
            "(A & B & C) | (!A & B & D) | (A & !C & E) | (!B & !D & F) | (A ^ B ^ C)"
        )
        assertTrue(circuit.components.size >= 15)
        assertComponentsDoNotOverlap(circuit)
    }

    @Test
    fun `literal rows are separated instead of stacking at the origin`() {
        val circuit = BooleanExpressionParser.buildCircuit("1 & 0 & A & 1")
        assertEquals(2, circuit.components.values.count { it.kind == ComponentKind.CONSTANT_HIGH })
        assertEquals(1, circuit.components.values.count { it.kind == ComponentKind.CONSTANT_LOW })
        assertComponentsDoNotOverlap(circuit)
    }

    private fun assertComponentsDoNotOverlap(circuit: DigitalCircuit) {
        val components = circuit.components.values.toList()
        for (i in components.indices) {
            val a = ComponentGeometry.bounds(components[i], padding = 0.2f)
            for (j in i + 1 until components.size) {
                val b = ComponentGeometry.bounds(components[j], padding = 0.2f)
                val overlap = a.minX < b.maxX &&
                    b.minX < a.maxX &&
                    a.minY < b.maxY &&
                    b.minY < a.maxY
                assertFalse(
                    "Components ${components[i].kind} and ${components[j].kind} overlap",
                    overlap
                )
            }
        }
    }
}
