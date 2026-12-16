package com.gatelab.core.circuit

private const val MAX_IC_DEPTH = 12

/**
 * Event-driven digital logic simulator modelled after GateLab' DigitalSim.
 *
 * Signals are 3-valued (Off / On / Metastable), fan-out is free, fan-in is illegal at
 * the graph level, and combinational loops settle to Metastable instead of hanging.
 */
class DigitalSimulator(
    private var circuit: DigitalCircuit = DigitalCircuit(),
    private var definitions: Map<String, ICDefinition> = emptyMap(),
    private val depth: Int = 0
) {
    private val portSignals = mutableMapOf<String, Signal>()
    private val compStates = mutableMapOf<String, IntArray>()
    private val clockCounters = mutableMapOf<String, Int>()
    private val scopeHistory = mutableMapOf<String, MutableList<List<Signal>>>()
    private val queue = ArrayDeque<String>()
    private val queuedSet = mutableSetOf<String>()
    private val icSimulators = mutableMapOf<String, DigitalSimulator>()
    private val externalInputSignals = mutableMapOf<String, Signal>()

    var curTick: Long = 0L
        private set

    fun getCircuit(): DigitalCircuit = circuit

    /** Replaces the available IC templates and resets all embedded sub-simulations. */
    fun setDefinitions(newDefinitions: Map<String, ICDefinition>) {
        definitions = newDefinitions
        icSimulators.clear()
        for (comp in circuit.components.values) {
            if (comp.kind == ComponentKind.IC) enqueue(comp.id)
        }
        settle()
    }

    /**
     * Drives [ComponentKind.INPUT_PIN] components. IC sub-simulators use this to receive
     * their parent instance's input values; top-level tests can use it directly.
     */
    fun setExternalInputs(inputs: Map<String, Signal>) {
        var changed = false
        for ((componentId, signal) in inputs) {
            if (circuit.components[componentId]?.kind != ComponentKind.INPUT_PIN) continue
            if (externalInputSignals[componentId] != signal) {
                externalInputSignals[componentId] = signal
                enqueue(componentId)
                changed = true
            }
        }
        if (changed) settle()
    }

    /**
     * Drives [ComponentKind.CLOCK] components directly and settles the circuit.
     * Used by logic analysis to evaluate clocked circuits across clock states.
     */
    fun setClockSignals(signals: Map<String, Signal>) {
        var changed = false
        for ((componentId, signal) in signals) {
            if (circuit.components[componentId]?.kind != ComponentKind.CLOCK) continue
            val prev = compStates[componentId]?.firstOrNull() ?: Signal.OFF.ordinal
            if (prev != signal.ordinal) {
                compStates[componentId] = intArrayOf(signal.ordinal)
                enqueue(componentId)
                changed = true
            }
        }
        if (changed) settle()
    }

    fun getSignal(portId: String): Signal = portSignals[portId] ?: Signal.OFF

    fun getAllSignals(): Map<String, Signal> = portSignals.toMap()

    fun getOscilloscopeHistory(componentId: String): List<List<Signal>> =
        scopeHistory[componentId]?.map { it.toList() } ?: emptyList()

    fun getAllOscilloscopeHistory(): Map<String, List<List<Signal>>> =
        scopeHistory.mapValues { entry -> entry.value.map { it.toList() } }

    fun isComponentLit(componentId: String): Boolean {
        val comp = circuit.components[componentId] ?: return false
        return when (comp.kind) {
            ComponentKind.LED -> {
                val inputPort = circuit.getInputPorts(componentId).firstOrNull() ?: return false
                getSignal(inputPort.id).isOn
            }
            ComponentKind.SWITCH, ComponentKind.BUTTON -> comp.isActive
            ComponentKind.INPUT_PIN -> externalInputSignals[componentId]?.isOn ?: comp.isActive
            ComponentKind.CLOCK -> {
                val outPort = circuit.getOutputPorts(componentId).firstOrNull() ?: return false
                getSignal(outPort.id).isOn
            }
            ComponentKind.CONSTANT_HIGH -> true
            ComponentKind.CONSTANT_LOW -> false
            ComponentKind.BCD_DISPLAY, ComponentKind.SEGMENT_DISPLAY,
            ComponentKind.ASCII_DISPLAY -> circuit.getInputPorts(componentId).any { getSignal(it.id).isOn }
            else -> false
        }
    }

    fun loadCircuit(newCircuit: DigitalCircuit) {
        circuit = newCircuit
        reset()
    }

    fun updateCircuit(newCircuit: DigitalCircuit, changedComponentIds: Set<String> = emptySet()) {
        circuit = newCircuit

        portSignals.keys.retainAll(circuit.ports.keys)
        compStates.keys.retainAll(circuit.components.keys)
        clockCounters.keys.retainAll(circuit.components.keys)
        scopeHistory.keys.retainAll(circuit.components.keys)
        externalInputSignals.keys.retainAll(
            circuit.components.values
                .filter { it.kind == ComponentKind.INPUT_PIN }
                .mapTo(mutableSetOf()) { it.id }
        )
        icSimulators.keys.retainAll(
            circuit.components.values
                .filter { it.kind == ComponentKind.IC }
                .mapTo(mutableSetOf()) { it.id }
        )

        // Inputs without a driver read Off.
        val drivenInputs = circuit.wires.values.mapTo(mutableSetOf()) { it.toPortId }
        for (port in circuit.ports.values) {
            if (port.direction == PortDirection.INPUT && port.id !in drivenInputs) {
                portSignals[port.id] = Signal.OFF
            }
        }

        // Re-propagate all wire signals to catch re-routes and removed wires.
        for (wire in circuit.wires.values) {
            val sig = portSignals[wire.fromPortId] ?: Signal.OFF
            if (portSignals[wire.toPortId] != sig) {
                portSignals[wire.toPortId] = sig
                circuit.ports[wire.toPortId]?.let { enqueue(it.componentId) }
            }
        }

        for (id in circuit.components.keys) enqueue(id)
        for (id in changedComponentIds) enqueue(id)
        settle()
    }

    fun reset() {
        portSignals.clear()
        compStates.clear()
        clockCounters.clear()
        scopeHistory.clear()
        queue.clear()
        queuedSet.clear()
        icSimulators.clear()
        externalInputSignals.clear()
        curTick = 0L

        for (comp in circuit.components.values) {
            when (comp.kind) {
                ComponentKind.CLOCK -> compStates[comp.id] = intArrayOf(Signal.OFF.ordinal)
                else -> Unit
            }
        }
        for (id in circuit.components.keys) enqueue(id)
        settle()
        recordScopes()
    }

    fun tickClock() {
        curTick++
        for (comp in circuit.components.values) {
            if (comp.kind != ComponentKind.CLOCK || comp.paused) continue
            val delay = comp.delayTicks.coerceAtLeast(1)
            val counter = (clockCounters[comp.id] ?: 0) + 1
            if (counter >= delay) {
                clockCounters[comp.id] = 0
                val prev = compStates[comp.id]?.firstOrNull() ?: Signal.OFF.ordinal
                compStates[comp.id] = intArrayOf(Signal.entries[prev].invert().ordinal)
                enqueue(comp.id)
            } else {
                clockCounters[comp.id] = counter
            }
        }
        for (child in icSimulators.values) child.tickClock()
        for (comp in circuit.components.values) {
            if (comp.kind == ComponentKind.IC) enqueue(comp.id)
        }
        settle()
        recordScopes()
    }

    private fun recordScopes() {
        for (comp in circuit.components.values) {
            if (comp.kind != ComponentKind.OSCILLOSCOPE) continue
            val inputs = circuit.getInputPorts(comp.id).map { getSignal(it.id) }
            val history = scopeHistory.getOrPut(comp.id) { mutableListOf() }
            history += inputs
            val maxSamples = comp.samples.coerceAtLeast(2)
            while (history.size > maxSamples) history.removeAt(0)
        }
    }

    fun step(): Boolean {
        if (queue.isEmpty()) return false
        val batchSize = queue.size
        repeat(batchSize) {
            val compId = queue.removeFirst()
            queuedSet.remove(compId)
            evaluateComponent(compId)
        }
        return queue.isNotEmpty()
    }

    fun settle(maxSteps: Int = 512): Boolean {
        var steps = 0
        while (queue.isNotEmpty() && steps < maxSteps) {
            step()
            steps++
        }
        if (queue.isNotEmpty()) {
            val remaining = queue.toList()
            queue.clear()
            queuedSet.clear()
            for (compId in remaining) {
                for (outPort in circuit.getOutputPorts(compId)) {
                    setOutputSignal(outPort.id, Signal.METASTABLE)
                }
            }
            return false
        }
        return true
    }

    private fun enqueue(componentId: String) {
        if (componentId in circuit.components && queuedSet.add(componentId)) {
            queue.addLast(componentId)
        }
    }

    private fun inputsFor(componentId: String, group: String): List<Signal> =
        circuit.getPortsByGroup(componentId, group).map { getSignal(it.id) }

    private fun evaluateComponent(componentId: String) {
        val comp = circuit.components[componentId] ?: return
        val outputs = circuit.getOutputPorts(componentId)
        if (outputs.isEmpty()) return

        val result: List<Signal> = when (comp.kind) {
            ComponentKind.SWITCH, ComponentKind.BUTTON ->
                listOf(Signal.fromBoolean(comp.isActive))

            ComponentKind.INPUT_PIN -> listOf(
                externalInputSignals[comp.id] ?: Signal.fromBoolean(comp.isActive)
            )

            ComponentKind.CLOCK -> {
                val state = compStates[compIdOf(comp)] ?: intArrayOf(Signal.OFF.ordinal)
                listOf(Signal.entries[state.firstOrNull() ?: 0])
            }

            ComponentKind.CONSTANT_HIGH -> listOf(Signal.ON)
            ComponentKind.CONSTANT_LOW -> listOf(Signal.OFF)
            ComponentKind.CONSTANT_NUMBER -> DisplayMath.encodeBits(comp.value.coerceIn(0, 15), 4)

            ComponentKind.BUF -> listOf(inputsFor(componentId, "inputs").firstOrNull() ?: Signal.OFF)
            ComponentKind.NOT -> listOf(
                (inputsFor(componentId, "inputs").firstOrNull() ?: Signal.OFF).invert()
            )

            ComponentKind.AND -> listOf(evalAnd(inputsFor(componentId, "inputs")))
            ComponentKind.NAND -> listOf(evalAnd(inputsFor(componentId, "inputs")).invert())
            ComponentKind.OR -> listOf(evalOr(inputsFor(componentId, "inputs")))
            ComponentKind.NOR -> listOf(evalOr(inputsFor(componentId, "inputs")).invert())
            ComponentKind.XOR -> listOf(evalXor(inputsFor(componentId, "inputs")))
            ComponentKind.XNOR -> listOf(evalXor(inputsFor(componentId, "inputs")).invert())

            ComponentKind.D_LATCH -> evalDLatch(componentId)
            ComponentKind.SR_LATCH -> evalSRLatch(componentId)
            ComponentKind.D_FLIP_FLOP -> evalDFlipFlop(componentId)
            ComponentKind.SR_FLIP_FLOP -> evalSRFlipFlop(componentId)
            ComponentKind.JK_FLIP_FLOP -> evalJKFlipFlop(componentId)
            ComponentKind.T_FLIP_FLOP -> evalTFlipFlop(componentId)

            ComponentKind.MULTIPLEXER -> evalMultiplexer(componentId)
            ComponentKind.DEMULTIPLEXER -> evalDemultiplexer(componentId)
            ComponentKind.ENCODER -> evalEncoder(componentId)
            ComponentKind.DECODER -> evalDecoder(componentId)
            ComponentKind.COMPARATOR -> evalComparator(componentId)

            ComponentKind.WIRE_NODE -> listOf(
                inputsFor(componentId, "inputs").firstOrNull() ?: Signal.OFF
            )

            ComponentKind.IC -> evalIC(componentId)

            ComponentKind.LED, ComponentKind.SEGMENT_DISPLAY, ComponentKind.BCD_DISPLAY,
            ComponentKind.ASCII_DISPLAY, ComponentKind.OSCILLOSCOPE,
            ComponentKind.LABEL, ComponentKind.LABEL_HEADING, ComponentKind.LABEL_NOTE,
            ComponentKind.LABEL_BADGE, ComponentKind.LABEL_CODE,
            ComponentKind.OUTPUT_PIN -> emptyList()
        }

        outputs.forEachIndexed { index, port ->
            val signal = result.getOrElse(index) { Signal.OFF }
            setOutputSignal(port.id, signal)
        }
    }

    private fun compIdOf(comp: DigitalComponent): String = comp.id

    private fun evalIC(componentId: String): List<Signal> {
        val outputCount = circuit.getOutputPorts(componentId).size
        val definition = circuit.components[componentId]?.icId
            ?.let(definitions::get)
            ?: return List(outputCount) { Signal.OFF }
        if (depth >= MAX_IC_DEPTH) return List(outputCount) { Signal.OFF }

        val child = icSimulators.getOrPut(componentId) {
            DigitalSimulator(definition.circuit, definitions, depth + 1).also { it.reset() }
        }

        val parentInputs = circuit.getInputPorts(componentId)
        val childInputs = HashMap<String, Signal>(definition.inputCount)
        definition.inputs.forEachIndexed { index, pin ->
            val signal = parentInputs.getOrNull(index)?.let { getSignal(it.id) } ?: Signal.OFF
            childInputs[pin.componentId] = signal
        }
        child.setExternalInputs(childInputs)

        return definition.outputs.mapIndexed { index, _ ->
            definition.internalOutputPortId(index)?.let(child::getSignal) ?: Signal.OFF
        }
    }

    private fun setOutputSignal(portId: String, signal: Signal) {
        val prev = portSignals[portId]
        if (prev == signal) return
        portSignals[portId] = signal

        for (wire in circuit.getWiresFromPort(portId)) {
            if (portSignals[wire.toPortId] != signal) {
                portSignals[wire.toPortId] = signal
                circuit.ports[wire.toPortId]?.let { enqueue(it.componentId) }
            }
        }
    }

    private fun evalAnd(inputs: List<Signal>): Signal = when {
        inputs.isEmpty() -> Signal.OFF
        inputs.any { it.isOff } -> Signal.OFF
        inputs.any { it.isMetastable } -> Signal.METASTABLE
        else -> Signal.ON
    }

    private fun evalOr(inputs: List<Signal>): Signal = when {
        inputs.isEmpty() -> Signal.OFF
        inputs.any { it.isOn } -> Signal.ON
        inputs.any { it.isMetastable } -> Signal.METASTABLE
        else -> Signal.OFF
    }

    private fun evalXor(inputs: List<Signal>): Signal = when {
        inputs.isEmpty() -> Signal.OFF
        inputs.any { it.isMetastable } -> Signal.METASTABLE
        inputs.count { it.isOn } % 2 == 1 -> Signal.ON
        else -> Signal.OFF
    }

    private fun evalDLatch(componentId: String): List<Signal> {
        val d = inputsFor(componentId, "D").firstOrNull() ?: Signal.OFF
        val e = inputsFor(componentId, "E").firstOrNull() ?: Signal.OFF
        val prevQ = stateSignal(componentId, 0)
        val nextQ = if (e.isOff) prevQ else d
        compStates[componentId] = intArrayOf(nextQ.ordinal)
        return listOf(nextQ, nextQ.invert())
    }

    private fun evalSRLatch(componentId: String): List<Signal> {
        val s = inputsFor(componentId, "S").firstOrNull() ?: Signal.OFF
        val r = inputsFor(componentId, "R").firstOrNull() ?: Signal.OFF
        val e = inputsFor(componentId, "E").firstOrNull() ?: Signal.OFF
        val prevQ = stateSignal(componentId, 0)
        val nextQ = if (e.isOff) {
            prevQ
        } else when {
            !s.isOff && !r.isOff -> Signal.METASTABLE
            !s.isOff -> Signal.ON
            !r.isOff -> Signal.OFF
            else -> prevQ
        }
        compStates[componentId] = intArrayOf(nextQ.ordinal)
        return listOf(nextQ, nextQ.invert())
    }

    private fun evalDFlipFlop(componentId: String): List<Signal> =
        evalFlipFlop(componentId) { _, up -> onRisingEdge(componentId, up) }

    private fun evalSRFlipFlop(componentId: String): List<Signal> =
        evalFlipFlop(componentId) { _, up ->
            if (!up) return@evalFlipFlop stateSignal(componentId, 0)
            val s = inputsFor(componentId, "S").firstOrNull() ?: Signal.OFF
            val r = inputsFor(componentId, "R").firstOrNull() ?: Signal.OFF
            when {
                !s.isOff && !r.isOff -> Signal.METASTABLE
                !s.isOff -> Signal.ON
                !r.isOff -> Signal.OFF
                else -> stateSignal(componentId, 0)
            }
        }

    private fun evalJKFlipFlop(componentId: String): List<Signal> =
        evalFlipFlop(componentId) { _, up ->
            if (!up) return@evalFlipFlop stateSignal(componentId, 0)
            val j = inputsFor(componentId, "J").firstOrNull() ?: Signal.OFF
            val k = inputsFor(componentId, "K").firstOrNull() ?: Signal.OFF
            when {
                !j.isOff && !k.isOff -> stateSignal(componentId, 0).invert()
                !j.isOff -> Signal.ON
                !k.isOff -> Signal.OFF
                else -> stateSignal(componentId, 0)
            }
        }

    private fun evalTFlipFlop(componentId: String): List<Signal> =
        evalFlipFlop(componentId) { _, up ->
            val t = inputsFor(componentId, "T").firstOrNull() ?: Signal.OFF
            if (up && !t.isOff) stateSignal(componentId, 0).invert() else stateSignal(componentId, 0)
        }

    private inline fun evalFlipFlop(
        componentId: String,
        compute: (DigitalComponent, Boolean) -> Signal
    ): List<Signal> {
        val comp = circuit.components[componentId] ?: return listOf(Signal.OFF, Signal.ON)
        val clk = inputsFor(componentId, "clk").firstOrNull() ?: Signal.OFF
        val pre = inputsFor(componentId, "pre").firstOrNull() ?: Signal.OFF
        val clr = inputsFor(componentId, "clr").firstOrNull() ?: Signal.OFF
        val state = compStates[componentId] ?: intArrayOf(Signal.OFF.ordinal, Signal.OFF.ordinal)
        val prevQ = Signal.entries[state.getOrElse(0) { Signal.OFF.ordinal }]
        val prevClk = Signal.entries[state.getOrElse(1) { Signal.OFF.ordinal }]
        val up = prevClk.isOff && !clk.isOff

        val nextQ = when {
            !pre.isOff && !clr.isOff -> Signal.METASTABLE
            !pre.isOff -> Signal.ON
            !clr.isOff -> Signal.OFF
            else -> compute(comp, up)
        }
        compStates[componentId] = intArrayOf(nextQ.ordinal, clk.ordinal)
        return listOf(nextQ, nextQ.invert())
    }

    private fun onRisingEdge(componentId: String, up: Boolean): Signal {
        if (!up) return stateSignal(componentId, 0)
        return inputsFor(componentId, "D").firstOrNull() ?: Signal.OFF
    }

    private fun evalMultiplexer(componentId: String): List<Signal> {
        val selects = inputsFor(componentId, "selects")
        if (selects.any { it.isMetastable }) return listOf(Signal.METASTABLE)
        val data = inputsFor(componentId, "inputs")
        val index = bcdToDecimal(selects)
        return listOf(data.getOrElse(index) { Signal.OFF })
    }

    private fun evalDemultiplexer(componentId: String): List<Signal> {
        val selects = inputsFor(componentId, "selects")
        val outCount = circuit.getOutputPorts(componentId).size
        if (selects.any { it.isMetastable }) return List(outCount) { Signal.METASTABLE }
        val input = inputsFor(componentId, "inputs").firstOrNull() ?: Signal.OFF
        val index = bcdToDecimal(selects)
        return List(outCount) { if (it == index) input else Signal.OFF }
    }

    private fun evalEncoder(componentId: String): List<Signal> {
        val inputs = inputsFor(componentId, "inputs")
        val outCount = circuit.getOutputPorts(componentId).size
        val onCount = inputs.count { it.isOn }
        val hasMetastable = inputs.any { it.isMetastable }
        if (hasMetastable || onCount != 1) return List(outCount) { Signal.METASTABLE }
        return DisplayMath.encodeBits(inputs.indexOfFirst { it.isOn }, outCount)
    }

    private fun evalDecoder(componentId: String): List<Signal> {
        val inputs = inputsFor(componentId, "inputs")
        val outCount = circuit.getOutputPorts(componentId).size
        if (inputs.any { it.isMetastable }) return List(outCount) { Signal.METASTABLE }
        val index = bcdToDecimal(inputs)
        return List(outCount) { if (it == index) Signal.ON else Signal.OFF }
    }

    private fun evalComparator(componentId: String): List<Signal> {
        val aBits = inputsFor(componentId, "inputsA")
        val bBits = inputsFor(componentId, "inputsB")
        if (aBits.any { it.isMetastable } || bBits.any { it.isMetastable }) {
            return listOf(Signal.METASTABLE, Signal.METASTABLE, Signal.METASTABLE)
        }
        val a = bcdToDecimal(aBits)
        val b = bcdToDecimal(bBits)
        return listOf(
            Signal.fromBoolean(a < b),
            Signal.fromBoolean(a == b),
            Signal.fromBoolean(a > b)
        )
    }

    private fun bcdToDecimal(bits: List<Signal>): Int {
        var value = 0
        bits.forEachIndexed { index, signal ->
            if (signal.isOn && index < 31) value = value or (1 shl index)
        }
        return value
    }

    private fun stateSignal(componentId: String, index: Int): Signal {
        val state = compStates[componentId] ?: return Signal.OFF
        return Signal.entries[state.getOrElse(index) { Signal.OFF.ordinal }]
    }
}
