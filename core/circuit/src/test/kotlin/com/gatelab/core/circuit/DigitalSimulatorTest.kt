package com.gatelab.core.circuit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DigitalSimulatorTest {

    @Test
    fun `half adder computes sum and carry for all input combinations`() {
        var circuit = SampleCircuits.halfAdder()
        val sim = DigitalSimulator(circuit)
        sim.reset()

        val swA = circuit.components.values.first { it.label == "A" }.id
        val swB = circuit.components.values.first { it.label == "B" }.id
        val ledSum = circuit.components.values.first { it.label == "SUM" }.id
        val ledCarry = circuit.components.values.first { it.label == "CARRY" }.id

        // 0 + 0 = 00
        assertFalse(sim.isComponentLit(ledSum))
        assertFalse(sim.isComponentLit(ledCarry))

        // 1 + 0 = 01
        circuit = circuit.setComponentActive(swA, true)
        sim.updateCircuit(circuit, setOf(swA))
        assertTrue(sim.isComponentLit(ledSum))
        assertFalse(sim.isComponentLit(ledCarry))

        // 1 + 1 = 10
        circuit = circuit.setComponentActive(swB, true)
        sim.updateCircuit(circuit, setOf(swB))
        assertFalse(sim.isComponentLit(ledSum))
        assertTrue(sim.isComponentLit(ledCarry))

        // 0 + 1 = 01
        circuit = circuit.setComponentActive(swA, false)
        sim.updateCircuit(circuit, setOf(swA))
        assertTrue(sim.isComponentLit(ledSum))
        assertFalse(sim.isComponentLit(ledCarry))
    }

    @Test
    fun `all basic logic gates produce expected truth tables`() {
        val gateCases = listOf(
            ComponentKind.AND to listOf(Signal.OFF, Signal.OFF, Signal.OFF, Signal.ON),
            ComponentKind.NAND to listOf(Signal.ON, Signal.ON, Signal.ON, Signal.OFF),
            ComponentKind.OR to listOf(Signal.OFF, Signal.ON, Signal.ON, Signal.ON),
            ComponentKind.NOR to listOf(Signal.ON, Signal.OFF, Signal.OFF, Signal.OFF),
            ComponentKind.XOR to listOf(Signal.OFF, Signal.ON, Signal.ON, Signal.OFF),
            ComponentKind.XNOR to listOf(Signal.ON, Signal.OFF, Signal.OFF, Signal.ON)
        )

        val combinations = listOf(
            false to false,
            false to true,
            true to false,
            true to true
        )

        for ((kind, expected) in gateCases) {
            var c = DigitalCircuit()
            val (c1, sw0) = c.addComponent(ComponentKind.SWITCH)
            val (c2, sw1) = c1.addComponent(ComponentKind.SWITCH)
            val (c3, gate) = c2.addComponent(kind)
            c = c3

            val sw0Out = c.getOutputPorts(sw0.id)[0].id
            val sw1Out = c.getOutputPorts(sw1.id)[0].id
            val gateIn = c.getInputPorts(gate.id)
            val gateOut = c.getOutputPorts(gate.id)[0].id
            c = c.connect(sw0Out, gateIn[0].id).connect(sw1Out, gateIn[1].id)

            val sim = DigitalSimulator(c)
            sim.reset()

            combinations.forEachIndexed { idx, (a, b) ->
                c = c.setComponentActive(sw0.id, a).setComponentActive(sw1.id, b)
                sim.updateCircuit(c, setOf(sw0.id, sw1.id))
                assertEquals("Gate $kind for ($a, $b)", expected[idx], sim.getSignal(gateOut))
            }
        }
    }

    @Test
    fun `d flip flop toggles on rising clock edges`() {
        val circuit = SampleCircuits.dFlipFlopToggle()
        val sim = DigitalSimulator(circuit)
        sim.reset()

        val ledQ = circuit.components.values.first { it.label == "Q" }.id
        assertFalse(sim.isComponentLit(ledQ))

        // Tick 1: clock goes ON (rising edge) -> Q becomes ON
        sim.tickClock()
        assertTrue(sim.isComponentLit(ledQ))

        // Tick 2: clock goes OFF (falling edge) -> Q stays ON
        sim.tickClock()
        assertTrue(sim.isComponentLit(ledQ))

        // Tick 3: clock goes ON (rising edge) -> Q becomes OFF
        sim.tickClock()
        assertFalse(sim.isComponentLit(ledQ))
    }

    @Test
    fun `oscillating not gate loop settles as metastable without infinite loop`() {
        var c = DigitalCircuit()
        val (c1, notGate) = c.addComponent(ComponentKind.NOT)
        val inPort = c1.getInputPorts(notGate.id)[0].id
        val outPort = c1.getOutputPorts(notGate.id)[0].id
        c = c1.connect(outPort, inPort)

        val sim = DigitalSimulator(c)
        sim.reset()
        assertEquals(Signal.METASTABLE, sim.getSignal(outPort))
    }
}
