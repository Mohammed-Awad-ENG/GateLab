package com.gatelab.core.circuit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CircuitLogicAnalyzerTest {

    @Test
    fun `and gate expression and truth table match the circuit`() {
        var circuit = DigitalCircuit(name = "AND")
        val (c1, a) = circuit.addComponent(ComponentKind.SWITCH, Vec2(0f, -1f), label = "A")
        val (c2, b) = c1.addComponent(ComponentKind.SWITCH, Vec2(0f, 1f), label = "B")
        val (c3, gate) = c2.addComponent(ComponentKind.AND, Vec2(3f, 0f))
        val (c4, led) = c3.addComponent(ComponentKind.LED, Vec2(6f, 0f), label = "OUT")
        circuit = c4
            .connect(c4.getOutputPorts(a.id).first().id, c4.getInputPorts(gate.id)[0].id)
            .connect(c4.getOutputPorts(b.id).first().id, c4.getInputPorts(gate.id)[1].id)
            .connect(c4.getOutputPorts(gate.id).first().id, c4.getInputPorts(led.id).first().id)

        val analysis = CircuitLogicAnalyzer.analyze(circuit)

        assertEquals(listOf("A", "B"), analysis.inputs.map { it.name })
        assertEquals(1, analysis.outputs.size)
        assertEquals("OUT", analysis.outputs.first().name)
        assertEquals("A & B", analysis.outputs.first().expression)
        assertEquals(4, analysis.rows.size)
        assertEquals(listOf(false, false, false, true), analysis.rows.map { it.outputs.first() })
        assertTrue(analysis.warnings.isEmpty())
    }

    @Test
    fun `nand expression keeps its grouping`() {
        var circuit = DigitalCircuit()
        val (c1, a) = circuit.addComponent(ComponentKind.SWITCH, Vec2(0f, -1f), label = "A")
        val (c2, b) = c1.addComponent(ComponentKind.SWITCH, Vec2(0f, 1f), label = "B")
        val (c3, gate) = c2.addComponent(ComponentKind.NAND, Vec2(3f, 0f))
        val (c4, led) = c3.addComponent(ComponentKind.LED, Vec2(6f, 0f), label = "OUT")
        circuit = c4
            .connect(c4.getOutputPorts(a.id).first().id, c4.getInputPorts(gate.id)[0].id)
            .connect(c4.getOutputPorts(b.id).first().id, c4.getInputPorts(gate.id)[1].id)
            .connect(c4.getOutputPorts(gate.id).first().id, c4.getInputPorts(led.id).first().id)

        val analysis = CircuitLogicAnalyzer.analyze(circuit)

        assertEquals("!(A & B)", analysis.outputs.first().expression)
        assertEquals(listOf(true, true, true, false), analysis.rows.map { it.outputs.first() })
    }

    @Test
    fun `input pins and output pins are evaluated with external signals`() {
        var circuit = DigitalCircuit()
        val (c1, a) = circuit.addComponent(ComponentKind.INPUT_PIN, Vec2(0f, -1f), label = "A")
        val (c2, b) = c1.addComponent(ComponentKind.INPUT_PIN, Vec2(0f, 1f), label = "B")
        val (c3, gate) = c2.addComponent(ComponentKind.XOR, Vec2(3f, 0f))
        val (c4, out) = c3.addComponent(ComponentKind.OUTPUT_PIN, Vec2(6f, 0f), label = "Y")
        circuit = c4
            .connect(c4.getOutputPorts(a.id).first().id, c4.getInputPorts(gate.id)[0].id)
            .connect(c4.getOutputPorts(b.id).first().id, c4.getInputPorts(gate.id)[1].id)
            .connect(c4.getOutputPorts(gate.id).first().id, c4.getInputPorts(out.id).first().id)

        val analysis = CircuitLogicAnalyzer.analyze(circuit)

        assertEquals("A ^ B", analysis.outputs.first().expression)
        assertEquals(listOf(false, true, true, false), analysis.rows.map { it.outputs.first() })
    }

    @Test
    fun `unsupported parts fall back to a sum of products expression`() {
        var circuit = DigitalCircuit()
        val (c1, a) = circuit.addComponent(ComponentKind.SWITCH, Vec2(0f, -2f), label = "A")
        val (c2, b) = c1.addComponent(ComponentKind.SWITCH, Vec2(0f, -1f), label = "B")
        val (c3, select) = c2.addComponent(ComponentKind.SWITCH, Vec2(0f, 0f), label = "S")
        val (c4, mux) = c3.addComponent(
            ComponentKind.MULTIPLEXER,
            Vec2(3f, 0f),
            selectCount = 1
        )
        val (c5, led) = c4.addComponent(ComponentKind.LED, Vec2(6f, 0f), label = "OUT")
        circuit = c5
            .connect(c5.getOutputPorts(a.id).first().id, c5.getInputPorts(mux.id)[0].id)
            .connect(c5.getOutputPorts(b.id).first().id, c5.getInputPorts(mux.id)[1].id)
            .connect(c5.getOutputPorts(select.id).first().id, c5.getPortsByGroup(mux.id, "selects")[0].id)
            .connect(c5.getOutputPorts(mux.id).first().id, c5.getInputPorts(led.id).first().id)

        val analysis = CircuitLogicAnalyzer.analyze(circuit)

        assertNotNull(analysis.outputs.first().expression)
        assertTrue(analysis.outputs.first().expression!!.contains("|"))
        assertEquals(8, analysis.rows.size)
        // A=0, B=1, S=1 -> the mux selects B.
        assertEquals(true, analysis.rows[0b110].outputs.first())
    }

    @Test
    fun `too many inputs hide the table but keep the expression`() {
        var circuit = DigitalCircuit()
        val switches = mutableListOf<DigitalComponent>()
        for (index in 0 until CircuitLogicAnalyzer.MAX_TRUTH_TABLE_INPUTS + 1) {
            val (updated, switch) = circuit.addComponent(
                ComponentKind.SWITCH,
                Vec2(0f, index.toFloat()),
                label = "S$index"
            )
            circuit = updated
            switches += switch
        }
        val (withGate, gate) = circuit.addComponent(
            ComponentKind.AND,
            Vec2(3f, 0f),
            inputCount = switches.size
        )
        val (withLed, led) = withGate.addComponent(ComponentKind.LED, Vec2(6f, 0f))
        circuit = withLed
        switches.forEachIndexed { index, switch ->
            circuit = circuit.connect(
                circuit.getOutputPorts(switch.id).first().id,
                circuit.getInputPorts(gate.id)[index].id
            )
        }
        circuit = circuit.connect(
            circuit.getOutputPorts(gate.id).first().id,
            circuit.getInputPorts(led.id).first().id
        )

        val analysis = CircuitLogicAnalyzer.analyze(circuit)

        assertFalse(analysis.hasTruthTable)
        assertNotNull(analysis.outputs.first().expression)
        assertTrue(analysis.warnings.any { it.contains("Truth table hidden") })
    }

    @Test
    fun `generated expression circuits match the parser truth table`() {
        val source = "(A & B) | !C"
        val parsed = BooleanExpressionParser.parse(source)
        val circuit = BooleanExpressionParser.buildCircuit(source, name = "Round trip")

        val analysis = CircuitLogicAnalyzer.analyze(circuit)

        assertEquals(BooleanExpressionParser.variables(parsed), analysis.inputs.map { it.name })
        assertEquals(
            BooleanExpressionParser.evaluateAll(parsed).map { it.second },
            analysis.rows.map { it.outputs.first() }
        )
        assertEquals("A & B | !C", analysis.outputs.first().expression)
    }

    @Test
    fun `duplicate labels get stable unique names`() {
        var circuit = DigitalCircuit()
        val (c1, first) = circuit.addComponent(ComponentKind.SWITCH, Vec2(0f, -1f), label = "A")
        val (c2, second) = c1.addComponent(ComponentKind.SWITCH, Vec2(0f, 1f), label = "A")
        val (c3, gate) = c2.addComponent(ComponentKind.OR, Vec2(3f, 0f))
        val (c4, led) = c3.addComponent(ComponentKind.LED, Vec2(6f, 0f))
        circuit = c4
            .connect(c4.getOutputPorts(first.id).first().id, c4.getInputPorts(gate.id)[0].id)
            .connect(c4.getOutputPorts(second.id).first().id, c4.getInputPorts(gate.id)[1].id)
            .connect(c4.getOutputPorts(gate.id).first().id, c4.getInputPorts(led.id).first().id)

        val analysis = CircuitLogicAnalyzer.analyze(circuit)

        assertEquals(listOf("A", "A2"), analysis.inputs.map { it.name })
        assertEquals("A | A2", analysis.outputs.first().expression)
    }

    @Test
    fun `clock acts as an input variable for combinational logic`() {
        var circuit = DigitalCircuit()
        val (c1, clk) = circuit.addComponent(ComponentKind.CLOCK, Vec2(0f, -1f))
        val (c2, sw) = c1.addComponent(ComponentKind.SWITCH, Vec2(0f, 1f), label = "A")
        val (c3, gate) = c2.addComponent(ComponentKind.AND, Vec2(3f, 0f))
        val (c4, led) = c3.addComponent(ComponentKind.LED, Vec2(6f, 0f), label = "OUT")
        circuit = c4
            .connect(c4.getOutputPorts(clk.id).first().id, c4.getInputPorts(gate.id)[0].id)
            .connect(c4.getOutputPorts(sw.id).first().id, c4.getInputPorts(gate.id)[1].id)
            .connect(c4.getOutputPorts(gate.id).first().id, c4.getInputPorts(led.id).first().id)

        val analysis = CircuitLogicAnalyzer.analyze(circuit)

        assertEquals(listOf("CLK", "A"), analysis.inputs.map { it.name })
        assertEquals("CLK & A", analysis.outputs.first().expression)
        assertEquals(listOf(false, false, false, true), analysis.rows.map { it.outputs.first() })
        assertTrue(analysis.warnings.isEmpty())
    }

    @Test
    fun `clock rising edge triggers flip-flop after data inputs settle`() {
        var circuit = DigitalCircuit()
        val (c1, d) = circuit.addComponent(ComponentKind.INPUT_PIN, Vec2(0f, -1f), label = "D", isActive = true)
        val (c2, notGate) = c1.addComponent(ComponentKind.NOT, Vec2(2f, -1f))
        val (c3, clk) = c2.addComponent(ComponentKind.CLOCK, Vec2(0f, 1f), label = "CLK")
        val (c4, dff) = c3.addComponent(ComponentKind.D_FLIP_FLOP, Vec2(4f, 0f))
        val (c5, led) = c4.addComponent(ComponentKind.LED, Vec2(7f, 0f), label = "Q")
        val dffInputs = c5.getInputPorts(dff.id)
        circuit = c5
            .connect(c5.getOutputPorts(d.id).first().id, c5.getInputPorts(notGate.id).first().id)
            .connect(c5.getOutputPorts(notGate.id).first().id, dffInputs[0].id) // D = !D_in
            .connect(c5.getOutputPorts(clk.id).first().id, dffInputs[1].id) // clk
            .connect(c5.getOutputPorts(dff.id)[0].id, c5.getInputPorts(led.id).first().id)

        val analysis = CircuitLogicAnalyzer.analyze(circuit)

        assertEquals(listOf("D", "CLK"), analysis.inputs.map { it.name })
        // D=0, CLK=0 -> 0; D=1, CLK=0 -> 0; D=0, CLK=1 -> !0 = 1; D=1, CLK=1 -> !1 = 0
        assertEquals(listOf(false, false, true, false), analysis.rows.map { it.outputs.first() })
        assertEquals("!D & CLK", analysis.outputs.first().expression)
        assertTrue(analysis.warnings.any { it.contains("Sequential parts") })
    }

    @Test
    fun `clock toggle sample circuit evaluates rising edge accurately`() {
        val analysis = CircuitLogicAnalyzer.analyze(SampleCircuits.clockToggle())

        assertEquals(listOf("CLK"), analysis.inputs.map { it.name })
        assertEquals(listOf("Q", "Q2"), analysis.outputs.map { it.name })
        assertEquals("CLK", analysis.outputs[0].expression)
        assertEquals("!CLK", analysis.outputs[1].expression)
        assertEquals(listOf(false, true), analysis.rows[0].outputs)
        assertEquals(listOf(true, false), analysis.rows[1].outputs)
    }

    @Test
    fun `round trip between expression parser and circuit logic analyzer is exact`() {
        val expressions = listOf(
            "0",
            "1",
            "A",
            "!A",
            "!!A",
            "A & B",
            "A | B",
            "A ^ B",
            "!(A & B)",
            "!(A | B)",
            "!(A ^ B)",
            "A & B | C",
            "A | B & C",
            "A ^ B & C",
            "(A | B) ^ C",
            "(A & B) | (!A & C)",
            "A ^ B ^ C",
            "1 & A",
            "0 | A",
            "(A & B) ^ (C | !D)"
        )

        for (source in expressions) {
            val parsed = BooleanExpressionParser.parse(source)
            val expectedTable = BooleanExpressionParser.evaluateAll(parsed)
            val circuit = BooleanExpressionParser.buildCircuit(source)
            val analysis = CircuitLogicAnalyzer.analyze(circuit)

            assertEquals("Input mismatch for '$source'", BooleanExpressionParser.variables(parsed), analysis.inputs.map { it.name })
            assertEquals("Row count mismatch for '$source'", expectedTable.size, analysis.rows.size)
            assertEquals(
                "Truth table mismatch for '$source'",
                expectedTable.map { it.second },
                analysis.rows.map { it.outputs.first() }
            )

            val rendered = analysis.outputs.first().expression
            assertNotNull("Missing expression for '$source'", rendered)
            val reparsed = BooleanExpressionParser.parse(rendered!!)
            for ((index, row) in analysis.rows.withIndex()) {
                val assignment = analysis.inputs.mapIndexed { i, input ->
                    input.name to row.inputs[i]
                }.toMap()
                assertEquals(
                    "Rendered expression '$rendered' disagrees on row $index for '$source'",
                    row.outputs.first(),
                    BooleanExpressionParser.evaluate(reparsed, assignment)
                )
            }
        }
    }

    @Test
    fun `all 3-input gates structural expressions match simulator truth tables`() {
        val gateKinds = listOf(
            ComponentKind.AND,
            ComponentKind.NAND,
            ComponentKind.OR,
            ComponentKind.NOR,
            ComponentKind.XOR,
            ComponentKind.XNOR
        )
        for (kind in gateKinds) {
            var circuit = DigitalCircuit()
            val (c1, a) = circuit.addComponent(ComponentKind.SWITCH, Vec2(0f, -2f), label = "A")
            val (c2, b) = c1.addComponent(ComponentKind.SWITCH, Vec2(0f, 0f), label = "B")
            val (c3, c) = c2.addComponent(ComponentKind.SWITCH, Vec2(0f, 2f), label = "C")
            val (c4, gate) = c3.addComponent(kind, Vec2(3f, 0f), inputCount = 3)
            val (c5, led) = c4.addComponent(ComponentKind.LED, Vec2(6f, 0f), label = "Y")
            circuit = c5
                .connect(c5.getOutputPorts(a.id).first().id, c5.getInputPorts(gate.id)[0].id)
                .connect(c5.getOutputPorts(b.id).first().id, c5.getInputPorts(gate.id)[1].id)
                .connect(c5.getOutputPorts(c.id).first().id, c5.getInputPorts(gate.id)[2].id)
                .connect(c5.getOutputPorts(gate.id).first().id, c5.getInputPorts(led.id).first().id)

            val analysis = CircuitLogicAnalyzer.analyze(circuit)
            val rendered = analysis.outputs.first().expression!!
            val parsed = BooleanExpressionParser.parse(rendered)

            assertEquals(8, analysis.rows.size)
            for (row in analysis.rows) {
                val assignment = mapOf("A" to row.inputs[0], "B" to row.inputs[1], "C" to row.inputs[2])
                assertEquals(
                    "Gate $kind expression '$rendered' disagreed for $assignment",
                    row.outputs.first(),
                    BooleanExpressionParser.evaluate(parsed, assignment)
                )
            }
        }
    }

    @Test
    fun `four to one mux minimizes 32 minterms into four product terms`() {
        var circuit = DigitalCircuit()
        val dataSwitches = (0 until 4).map { index ->
            val (updated, sw) = circuit.addComponent(
                ComponentKind.SWITCH,
                Vec2(0f, index.toFloat()),
                label = "D$index"
            )
            circuit = updated
            sw
        }
        val selectSwitches = (0 until 2).map { index ->
            val (updated, sw) = circuit.addComponent(
                ComponentKind.SWITCH,
                Vec2(0f, (4 + index).toFloat()),
                label = "S$index"
            )
            circuit = updated
            sw
        }
        val (withMux, mux) = circuit.addComponent(
            ComponentKind.MULTIPLEXER,
            Vec2(3f, 2f),
            selectCount = 2
        )
        val (withLed, led) = withMux.addComponent(ComponentKind.LED, Vec2(6f, 2f), label = "Y")
        circuit = withLed
        dataSwitches.forEachIndexed { index, sw ->
            circuit = circuit.connect(
                circuit.getOutputPorts(sw.id).first().id,
                circuit.getInputPorts(mux.id)[index].id
            )
        }
        selectSwitches.forEachIndexed { index, sw ->
            circuit = circuit.connect(
                circuit.getOutputPorts(sw.id).first().id,
                circuit.getPortsByGroup(mux.id, "selects")[index].id
            )
        }
        circuit = circuit.connect(
            circuit.getOutputPorts(mux.id).first().id,
            circuit.getInputPorts(led.id).first().id
        )

        val analysis = CircuitLogicAnalyzer.analyze(circuit)
        val expression = analysis.outputs.first().expression

        assertNotNull(expression)
        assertEquals(64, analysis.rows.size)
        assertEquals(4, expression!!.split("|").size)

        val parsed = BooleanExpressionParser.parse(expression)
        for (row in analysis.rows) {
            val assignment = analysis.inputs.mapIndexed { i, input ->
                input.name to row.inputs[i]
            }.toMap()
            assertEquals(row.outputs.first(), BooleanExpressionParser.evaluate(parsed, assignment))
        }
    }
}
