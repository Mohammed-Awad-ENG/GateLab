package com.gatelab.core.circuit

/** Ready-made example circuits shown in the library. */
object SampleCircuits {

    fun halfAdder(): DigitalCircuit {
        var c = DigitalCircuit(name = "Half Adder")

        val (c1, swA) = c.addComponent(ComponentKind.SWITCH, Vec2(-5.5f, -1.4f), label = "A")
        val (c2, swB) = c1.addComponent(ComponentKind.SWITCH, Vec2(-5.5f, 1.4f), label = "B")
        val (c3, xor) = c2.addComponent(ComponentKind.XOR, Vec2(-2.0f, -1.2f), label = "XOR")
        val (c4, and) = c3.addComponent(ComponentKind.AND, Vec2(-2.0f, 1.2f), label = "AND")
        val (c5, ledSum) = c4.addComponent(ComponentKind.LED, Vec2(1.5f, -1.2f), label = "SUM")
        val (c6, ledCarry) = c5.addComponent(ComponentKind.LED, Vec2(1.5f, 1.2f), label = "CARRY")
        c = c6

        val aOut = c.getOutputPorts(swA.id).first().id
        val bOut = c.getOutputPorts(swB.id).first().id
        val xorIn = c.getInputPorts(xor.id)
        val andIn = c.getInputPorts(and.id)

        return c
            .connect(aOut, xorIn[0].id)
            .connect(bOut, xorIn[1].id)
            .connect(aOut, andIn[0].id)
            .connect(bOut, andIn[1].id)
            .connect(c.getOutputPorts(xor.id).first().id, c.getInputPorts(ledSum.id).first().id)
            .connect(c.getOutputPorts(and.id).first().id, c.getInputPorts(ledCarry.id).first().id)
    }

    fun fullAdder(): DigitalCircuit {
        var c = DigitalCircuit(name = "Full Adder")

        val (c1, swA) = c.addComponent(ComponentKind.SWITCH, Vec2(-8f, -2.2f), label = "A")
        val (c2, swB) = c1.addComponent(ComponentKind.SWITCH, Vec2(-8f, 0f), label = "B")
        val (c3, swC) = c2.addComponent(ComponentKind.SWITCH, Vec2(-8f, 2.2f), label = "CIN")

        val (c4, xor1) = c3.addComponent(ComponentKind.XOR, Vec2(-5f, -2.4f), label = "XOR1")
        val (c5, and1) = c4.addComponent(ComponentKind.AND, Vec2(-5f, 0.4f), label = "AND1")
        val (c6, xor2) = c5.addComponent(ComponentKind.XOR, Vec2(-2f, -0.6f), label = "XOR2")
        val (c7, and2) = c6.addComponent(ComponentKind.AND, Vec2(-2f, 2.2f), label = "AND2")
        val (c8, or) = c7.addComponent(ComponentKind.OR, Vec2(1f, 2.0f), label = "OR")
        val (c9, ledSum) = c8.addComponent(ComponentKind.LED, Vec2(2.2f, -0.6f), label = "SUM")
        val (c10, ledCarry) = c9.addComponent(ComponentKind.LED, Vec2(4.2f, 2.0f), label = "CARRY")
        c = c10

        val a = c.getOutputPorts(swA.id).first().id
        val b = c.getOutputPorts(swB.id).first().id
        val cin = c.getOutputPorts(swC.id).first().id

        c = c
            .connect(a, c.getInputPorts(xor1.id)[0].id)
            .connect(b, c.getInputPorts(xor1.id)[1].id)
            .connect(a, c.getInputPorts(and1.id)[0].id)
            .connect(b, c.getInputPorts(and1.id)[1].id)

        val xor1Out = c.getOutputPorts(xor1.id).first().id
        c = c
            .connect(xor1Out, c.getInputPorts(xor2.id)[0].id)
            .connect(cin, c.getInputPorts(xor2.id)[1].id)
            .connect(xor1Out, c.getInputPorts(and2.id)[0].id)
            .connect(cin, c.getInputPorts(and2.id)[1].id)

        c = c
            .connect(c.getOutputPorts(and1.id).first().id, c.getInputPorts(or.id)[0].id)
            .connect(c.getOutputPorts(and2.id).first().id, c.getInputPorts(or.id)[1].id)
            .connect(c.getOutputPorts(xor2.id).first().id, c.getInputPorts(ledSum.id).first().id)
            .connect(c.getOutputPorts(or.id).first().id, c.getInputPorts(ledCarry.id).first().id)
        return c
    }

    fun srLatch(): DigitalCircuit {
        var c = DigitalCircuit(name = "SR Latch")
        val (c1, swS) = c.addComponent(ComponentKind.SWITCH, Vec2(-5f, -1.8f), label = "S")
        val (c2, swR) = c1.addComponent(ComponentKind.SWITCH, Vec2(-5f, 1.8f), label = "R")
        val (c3, enable) = c2.addComponent(ComponentKind.CONSTANT_HIGH, Vec2(-5f, 4.2f), label = "EN")
        val (c4, latch) = c3.addComponent(ComponentKind.SR_LATCH, Vec2(-1f, 0f), label = "SR")
        val (c5, ledQ) = c4.addComponent(ComponentKind.LED, Vec2(3f, -1.2f), label = "Q")
        val (c6, ledQn) = c5.addComponent(ComponentKind.LED, Vec2(3f, 1.2f), label = "Q'")
        c = c6

        val latchInputs = c.getInputPorts(latch.id)
        val q = c.getOutputPorts(latch.id)[0].id
        val qn = c.getOutputPorts(latch.id)[1].id
        return c
            .connect(c.getOutputPorts(swS.id).first().id, latchInputs[0].id)
            .connect(c.getOutputPorts(swR.id).first().id, latchInputs[1].id)
            .connect(c.getOutputPorts(enable.id).first().id, latchInputs[2].id)
            .connect(q, c.getInputPorts(ledQ.id).first().id)
            .connect(qn, c.getInputPorts(ledQn.id).first().id)
    }

    fun clockToggle(): DigitalCircuit {
        var c = DigitalCircuit(name = "Clock Toggle (DFF)")
        val (c1, clk) = c.addComponent(ComponentKind.CLOCK, Vec2(-6f, 0f), label = "CLK")
        val (c2, dff) = c1.addComponent(ComponentKind.D_FLIP_FLOP, Vec2(-2f, 0f), label = "DFF")
        val (c3, ledQ) = c2.addComponent(ComponentKind.LED, Vec2(2f, -1.2f), label = "Q")
        val (c4, ledQn) = c3.addComponent(ComponentKind.LED, Vec2(2f, 1.2f), label = "Q'")
        c = c4

        val dffInputs = c.getInputPorts(dff.id)
        val q = c.getOutputPorts(dff.id)[0].id
        val qn = c.getOutputPorts(dff.id)[1].id
        return c
            .connect(c.getOutputPorts(clk.id).first().id, dffInputs[1].id) // CLK
            .connect(qn, dffInputs[0].id) // Q' -> D
            .connect(q, c.getInputPorts(ledQ.id).first().id)
            .connect(qn, c.getInputPorts(ledQn.id).first().id)
    }

    fun dFlipFlopToggle(): DigitalCircuit = clockToggle()

    fun fourBitCounter(): DigitalCircuit {
        var c = DigitalCircuit(name = "4-Bit Ripple Counter")
        val (c1, clk) = c.addComponent(ComponentKind.CLOCK, Vec2(-9f, 0f), label = "CLK")
        c = c1

        val stages = mutableListOf<DigitalComponent>()
        var x = -5.5f
        repeat(4) {
            val (updated, dff) = c.addComponent(ComponentKind.D_FLIP_FLOP, Vec2(x, 0f), label = "FF$it")
            c = updated
            stages += dff
            x += 3.4f
        }

        for ((index, dff) in stages.withIndex()) {
            val inputs = c.getInputPorts(dff.id)
            val q = c.getOutputPorts(dff.id)[0].id
            val qn = c.getOutputPorts(dff.id)[1].id
            c = c.connect(qn, inputs[0].id) // toggles on every rising edge
            val clockSource = if (index == 0) {
                c.getOutputPorts(clk.id).first().id
            } else {
                val prev = stages[index - 1]
                c.getOutputPorts(prev.id)[1].id
            }
            c = c.connect(clockSource, inputs[1].id)

            val (updated, led) = c.addComponent(ComponentKind.LED, Vec2(dff.position.x, 2.9f), label = "B$index")
            c = updated.connect(q, updated.getInputPorts(led.id).first().id)
        }
        return c
    }

    fun sevenSegmentCounter(): DigitalCircuit {
        var c = fourBitCounter()
        c = c.copy(name = "7-Segment Counter")
        val stages = c.components.values.filter { it.kind == ComponentKind.D_FLIP_FLOP }.sortedBy { it.position.x }
        val (withDisplay, display) = c.addComponent(
            ComponentKind.BCD_DISPLAY,
            Vec2(9.5f, 0f),
            label = "HEX"
        )
        c = withDisplay
        val displayInputs = c.getInputPorts(display.id)
        stages.forEachIndexed { index, dff ->
            val q = c.getOutputPorts(dff.id)[0].id
            c = c.connect(q, displayInputs[index].id)
        }
        return c
    }

    fun muxDemo(): DigitalCircuit {
        var c = DigitalCircuit(name = "2:1 Mux Demo")
        val (c1, swA) = c.addComponent(ComponentKind.SWITCH, Vec2(-6f, -1.5f), label = "A")
        val (c2, swB) = c1.addComponent(ComponentKind.SWITCH, Vec2(-6f, 1.5f), label = "B")
        val (c3, sel) = c2.addComponent(ComponentKind.SWITCH, Vec2(-3f, 3.8f), label = "SEL")
        val (c4, mux) = c3.addComponent(ComponentKind.MULTIPLEXER, Vec2(-1f, 0f), label = "MUX", selectCount = 1)
        val (c5, led) = c4.addComponent(ComponentKind.LED, Vec2(3f, 0f), label = "OUT")
        c = c5

        val inputs = c.getInputPorts(mux.id)
        val dataPorts = inputs.filter { it.group == "inputs" }
        val selectPorts = inputs.filter { it.group == "selects" }
        return c
            .connect(c.getOutputPorts(swA.id).first().id, dataPorts[0].id)
            .connect(c.getOutputPorts(swB.id).first().id, dataPorts[1].id)
            .connect(c.getOutputPorts(sel.id).first().id, selectPorts[0].id)
            .connect(c.getOutputPorts(mux.id).first().id, c.getInputPorts(led.id).first().id)
    }

    fun all(): List<DigitalCircuit> = listOf(
        halfAdder(),
        fullAdder(),
        srLatch(),
        clockToggle(),
        fourBitCounter(),
        sevenSegmentCounter(),
        muxDemo()
    )
}
