package com.gatelab.core.circuit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DigitalSimulatorExtendedTest {

    private class Rig(initial: DigitalCircuit = DigitalCircuit()) {
        var circuit: DigitalCircuit = initial
        val sim: DigitalSimulator = DigitalSimulator(initial).also { it.reset() }

        fun add(
            kind: ComponentKind,
            selectCount: Int = kind.defaultSelectCount,
            bitWidth: Int = 4,
            value: Int = 0,
            channels: Int = 1,
            samples: Int = 64
        ): DigitalComponent {
            val (updated, comp) = circuit.addComponent(
                kind = kind,
                selectCount = selectCount,
                bitWidth = bitWidth,
                value = value,
                channels = channels,
                samples = samples
            )
            circuit = updated
            sim.updateCircuit(circuit, setOf(comp.id))
            return comp
        }

        fun connect(fromPortId: String, toPortId: String) {
            circuit = circuit.connect(fromPortId, toPortId)
            sim.updateCircuit(circuit)
        }

        fun connectComponentOutput(source: DigitalComponent, target: DigitalComponent) {
            connect(
                circuit.getOutputPorts(source.id).first().id,
                circuit.getInputPorts(target.id).first().id
            )
        }

        fun connectGroup(source: DigitalComponent, target: DigitalComponent, group: String) {
            connect(
                circuit.getOutputPorts(source.id).first().id,
                circuit.getPortsByGroup(target.id, group).first().id
            )
        }

        fun set(component: DigitalComponent, active: Boolean) {
            circuit = circuit.setComponentActive(component.id, active)
            sim.updateCircuit(circuit, setOf(component.id))
        }

        fun output(component: DigitalComponent, group: String = "Q"): Signal {
            val port = circuit.getOutputsByGroup(component.id, group).firstOrNull()
                ?: circuit.getOutputPorts(component.id).first()
            return sim.getSignal(port.id)
        }

        fun tick() = sim.tickClock()
    }

    private fun pulse(rig: Rig, clock: DigitalComponent) {
        rig.set(clock, false)
        rig.set(clock, true)
    }

    @Test
    fun `jk flip flop set toggle hold and reset`() {
        val rig = Rig()
        val j = rig.add(ComponentKind.SWITCH)
        val k = rig.add(ComponentKind.SWITCH)
        val clk = rig.add(ComponentKind.SWITCH)
        val ff = rig.add(ComponentKind.JK_FLIP_FLOP)
        rig.connectGroup(j, ff, "J")
        rig.connectGroup(k, ff, "K")
        rig.connectGroup(clk, ff, "clk")

        rig.set(j, true)
        rig.set(k, false)
        pulse(rig, clk)
        assertEquals(Signal.ON, rig.output(ff))

        rig.set(clk, false)
        rig.set(j, true)
        rig.set(k, true)
        rig.set(clk, true)
        assertEquals(Signal.OFF, rig.output(ff))

        rig.set(clk, false)
        rig.set(j, false)
        rig.set(k, true)
        rig.set(clk, true)
        assertEquals(Signal.OFF, rig.output(ff))

        rig.set(clk, false)
        rig.set(j, true)
        rig.set(k, false)
        rig.set(clk, true)
        assertEquals(Signal.ON, rig.output(ff))
    }

    @Test
    fun `d flip flop async preset and clear override the clock`() {
        val rig = Rig()
        val d = rig.add(ComponentKind.SWITCH)
        val clk = rig.add(ComponentKind.SWITCH)
        val pre = rig.add(ComponentKind.SWITCH)
        val clr = rig.add(ComponentKind.SWITCH)
        val ff = rig.add(ComponentKind.D_FLIP_FLOP)
        rig.connectGroup(d, ff, "D")
        rig.connectGroup(clk, ff, "clk")
        rig.connectGroup(pre, ff, "pre")
        rig.connectGroup(clr, ff, "clr")

        rig.set(pre, true)
        assertEquals(Signal.ON, rig.output(ff))
        rig.set(pre, false)
        rig.set(clr, true)
        assertEquals(Signal.OFF, rig.output(ff))
        rig.set(clr, false)
        rig.set(pre, true)
        rig.set(clr, true)
        assertEquals(Signal.METASTABLE, rig.output(ff))
    }

    @Test
    fun `t flip flop toggles only on rising edges`() {
        val rig = Rig()
        val t = rig.add(ComponentKind.SWITCH)
        val clk = rig.add(ComponentKind.SWITCH)
        val ff = rig.add(ComponentKind.T_FLIP_FLOP)
        rig.connectGroup(t, ff, "T")
        rig.connectGroup(clk, ff, "clk")

        rig.set(t, true)
        pulse(rig, clk)
        assertEquals(Signal.ON, rig.output(ff))
        rig.set(clk, false)
        assertEquals(Signal.ON, rig.output(ff))
        pulse(rig, clk)
        assertEquals(Signal.OFF, rig.output(ff))
    }

    @Test
    fun `sr latch holds set reset and metastable states`() {
        val rig = Rig()
        val s = rig.add(ComponentKind.SWITCH)
        val r = rig.add(ComponentKind.SWITCH)
        val e = rig.add(ComponentKind.CONSTANT_HIGH)
        val latch = rig.add(ComponentKind.SR_LATCH)
        rig.connectGroup(s, latch, "S")
        rig.connectGroup(r, latch, "R")
        rig.connectGroup(e, latch, "E")

        rig.set(s, true)
        assertEquals(Signal.ON, rig.output(latch))
        rig.set(s, false)
        assertEquals(Signal.ON, rig.output(latch))
        rig.set(r, true)
        assertEquals(Signal.OFF, rig.output(latch))
        rig.set(s, true)
        assertEquals(Signal.METASTABLE, rig.output(latch))
        assertEquals(Signal.METASTABLE, rig.output(latch, "Qinv"))
    }

    @Test
    fun `multiplexer routes selected data input`() {
        val rig = Rig()
        val data = List(4) { rig.add(ComponentKind.SWITCH) }
        val s0 = rig.add(ComponentKind.SWITCH)
        val s1 = rig.add(ComponentKind.SWITCH)
        val mux = rig.add(ComponentKind.MULTIPLEXER, selectCount = 2)
        val led = rig.add(ComponentKind.LED)

        val dataPorts = rig.circuit.getInputPorts(mux.id).filter { it.group == "inputs" }
        val selectPorts = rig.circuit.getInputPorts(mux.id).filter { it.group == "selects" }
        data.forEachIndexed { index, sw ->
            rig.connect(rig.circuit.getOutputPorts(sw.id).first().id, dataPorts[index].id)
        }
        rig.connect(rig.circuit.getOutputPorts(s0.id).first().id, selectPorts[0].id)
        rig.connect(rig.circuit.getOutputPorts(s1.id).first().id, selectPorts[1].id)
        rig.connectComponentOutput(mux, led)

        rig.set(data[2], true)
        rig.set(s1, true)
        assertTrue(rig.sim.isComponentLit(led.id))

        rig.set(data[2], false)
        rig.set(data[1], true)
        rig.set(s1, false)
        rig.set(s0, true)
        assertTrue(rig.sim.isComponentLit(led.id))
    }

    @Test
    fun `demultiplexer drives exactly one output`() {
        val rig = Rig()
        val input = rig.add(ComponentKind.SWITCH)
        val s0 = rig.add(ComponentKind.SWITCH)
        val s1 = rig.add(ComponentKind.SWITCH)
        val demux = rig.add(ComponentKind.DEMULTIPLEXER, selectCount = 2)
        val leds = List(4) { rig.add(ComponentKind.LED) }

        val inputPorts = rig.circuit.getInputPorts(demux.id)
        val dataPort = inputPorts.first { it.group == "inputs" }
        val selectPorts = inputPorts.filter { it.group == "selects" }
        rig.connect(rig.circuit.getOutputPorts(input.id).first().id, dataPort.id)
        rig.connect(rig.circuit.getOutputPorts(s0.id).first().id, selectPorts[0].id)
        rig.connect(rig.circuit.getOutputPorts(s1.id).first().id, selectPorts[1].id)
        rig.circuit.getOutputPorts(demux.id).forEachIndexed { index, port ->
            rig.connect(port.id, rig.circuit.getInputPorts(leds[index].id).first().id)
        }

        rig.set(input, true)
        rig.set(s0, true)
        rig.set(s1, true)
        assertTrue(rig.sim.isComponentLit(leds[3].id))
        assertFalse(rig.sim.isComponentLit(leds[0].id))
        assertFalse(rig.sim.isComponentLit(leds[1].id))
        assertFalse(rig.sim.isComponentLit(leds[2].id))
    }

    @Test
    fun `encoder produces binary index and metastable for invalid one hot`() {
        val rig = Rig()
        val inputs = List(4) { rig.add(ComponentKind.SWITCH) }
        val encoder = rig.add(ComponentKind.ENCODER, selectCount = 2)

        val inPorts = rig.circuit.getInputPorts(encoder.id)
        inputs.forEachIndexed { index, sw ->
            rig.connect(rig.circuit.getOutputPorts(sw.id).first().id, inPorts[index].id)
        }
        val outs = rig.circuit.getOutputPorts(encoder.id)

        rig.set(inputs[2], true)
        assertEquals(Signal.OFF, rig.sim.getSignal(outs[0].id))
        assertEquals(Signal.ON, rig.sim.getSignal(outs[1].id))

        rig.set(inputs[1], true)
        assertEquals(Signal.METASTABLE, rig.sim.getSignal(outs[0].id))
        assertEquals(Signal.METASTABLE, rig.sim.getSignal(outs[1].id))
    }

    @Test
    fun `decoder produces one hot outputs`() {
        val rig = Rig()
        val i0 = rig.add(ComponentKind.SWITCH)
        val i1 = rig.add(ComponentKind.SWITCH)
        val decoder = rig.add(ComponentKind.DECODER, selectCount = 2)
        val inPorts = rig.circuit.getInputPorts(decoder.id)
        rig.connect(rig.circuit.getOutputPorts(i0.id).first().id, inPorts[0].id)
        rig.connect(rig.circuit.getOutputPorts(i1.id).first().id, inPorts[1].id)

        val outs = rig.circuit.getOutputPorts(decoder.id)
        rig.set(i0, true)
        assertEquals(Signal.ON, rig.sim.getSignal(outs[1].id))
        assertEquals(Signal.OFF, rig.sim.getSignal(outs[0].id))

        rig.set(i0, false)
        rig.set(i1, true)
        assertEquals(Signal.ON, rig.sim.getSignal(outs[2].id))
        assertEquals(Signal.OFF, rig.sim.getSignal(outs[1].id))
    }

    @Test
    fun `comparator compares two bit buses`() {
        val rig = Rig()
        val a0 = rig.add(ComponentKind.SWITCH)
        val a1 = rig.add(ComponentKind.SWITCH)
        val b0 = rig.add(ComponentKind.SWITCH)
        val b1 = rig.add(ComponentKind.SWITCH)
        val cmp = rig.add(ComponentKind.COMPARATOR, bitWidth = 2)

        val aPorts = rig.circuit.getPortsByGroup(cmp.id, "inputsA")
        val bPorts = rig.circuit.getPortsByGroup(cmp.id, "inputsB")
        rig.connect(rig.circuit.getOutputPorts(a0.id).first().id, aPorts[0].id)
        rig.connect(rig.circuit.getOutputPorts(a1.id).first().id, aPorts[1].id)
        rig.connect(rig.circuit.getOutputPorts(b0.id).first().id, bPorts[0].id)
        rig.connect(rig.circuit.getOutputPorts(b1.id).first().id, bPorts[1].id)

        val gt = rig.circuit.getOutputsByGroup(cmp.id, "gt").first().id
        val eq = rig.circuit.getOutputsByGroup(cmp.id, "eq").first().id
        val lt = rig.circuit.getOutputsByGroup(cmp.id, "lt").first().id

        rig.set(a0, true)
        rig.set(a1, true)
        rig.set(b0, true)
        assertEquals(Signal.ON, rig.sim.getSignal(gt))
        assertEquals(Signal.OFF, rig.sim.getSignal(eq))
        assertEquals(Signal.OFF, rig.sim.getSignal(lt))

        rig.set(b1, true)
        assertEquals(Signal.ON, rig.sim.getSignal(eq))
        assertEquals(Signal.OFF, rig.sim.getSignal(gt))
    }

    @Test
    fun `constant number emits four bit value`() {
        val rig = Rig()
        val num = rig.add(ComponentKind.CONSTANT_NUMBER, value = 9)
        val outs = rig.circuit.getOutputPorts(num.id)
        assertEquals(Signal.ON, rig.sim.getSignal(outs[0].id))
        assertEquals(Signal.OFF, rig.sim.getSignal(outs[1].id))
        assertEquals(Signal.OFF, rig.sim.getSignal(outs[2].id))
        assertEquals(Signal.ON, rig.sim.getSignal(outs[3].id))
    }

    @Test
    fun `oscilloscope records a rolling window of samples`() {
        val rig = Rig()
        val sw = rig.add(ComponentKind.SWITCH)
        val scope = rig.add(ComponentKind.OSCILLOSCOPE, channels = 2, samples = 4)
        rig.connect(
            rig.circuit.getOutputPorts(sw.id).first().id,
            rig.circuit.getInputPorts(scope.id).first().id
        )
        rig.set(sw, true)
        repeat(6) { rig.tick() }
        val history = rig.sim.getOscilloscopeHistory(scope.id)
        assertEquals(4, history.size)
        assertTrue(history.all { it.size == 2 })
        assertTrue(history.last()[0].isOn)
        assertFalse(history.last()[1].isOn)
    }

    @Test
    fun `four bit ripple counter counts on the clock`() {
        val circuit = SampleCircuits.fourBitCounter()
        val sim = DigitalSimulator(circuit)
        sim.reset()
        val stages = circuit.components.values
            .filter { it.kind == ComponentKind.D_FLIP_FLOP }
            .sortedBy { it.position.x }

        fun value(): Int = stages.mapIndexed { index, dff ->
            val q = circuit.getOutputsByGroup(dff.id, "Q").first().id
            if (sim.getSignal(q).isOn) 1 shl index else 0
        }.sum()

        sim.tickClock()
        assertEquals(1, value())
        sim.tickClock()
        sim.tickClock()
        assertEquals(2, value())
        sim.tickClock()
        sim.tickClock()
        assertEquals(3, value())
    }
}
