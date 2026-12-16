package com.gatelab.core.circuit

/** Central definition of port layouts and per-kind configuration rules. */
object ComponentCatalog {

    val gateKinds: Set<ComponentKind> = setOf(
        ComponentKind.BUF, ComponentKind.NOT,
        ComponentKind.AND, ComponentKind.NAND,
        ComponentKind.OR, ComponentKind.NOR,
        ComponentKind.XOR, ComponentKind.XNOR
    )

    val flipFlopKinds: Set<ComponentKind> = setOf(
        ComponentKind.D_FLIP_FLOP,
        ComponentKind.SR_FLIP_FLOP,
        ComponentKind.JK_FLIP_FLOP,
        ComponentKind.T_FLIP_FLOP
    )

    val latchKinds: Set<ComponentKind> = setOf(
        ComponentKind.D_LATCH,
        ComponentKind.SR_LATCH
    )

    fun effectiveInputCount(component: DigitalComponent): Int {
        val kind = component.kind
        val requested = if (component.inputCount <= 0) kind.defaultInputCount else component.inputCount
        return when (kind) {
            ComponentKind.SEGMENT_DISPLAY -> when {
                requested >= 16 -> 16
                requested >= 14 -> 14
                requested >= 9 -> 9
                else -> 7
            }
            else -> requested.coerceIn(kind.minInputCount, kind.maxInputCount)
        }
    }

    fun effectiveSelectCount(component: DigitalComponent): Int =
        component.selectCount.coerceIn(
            component.kind.minSelectCount.coerceAtMost(component.kind.maxSelectCount),
            component.kind.maxSelectCount
        )

    fun effectiveBitWidth(component: DigitalComponent): Int = component.bitWidth.coerceIn(1, 4)

    fun effectiveChannels(component: DigitalComponent): Int = component.channels.coerceIn(1, 8)

    fun buildPorts(component: DigitalComponent): Map<String, Port> {
        val specs = portSpecs(component)
        return specs.associate { spec ->
            val prefix = if (spec.direction == PortDirection.INPUT) "_in_" else "_out_"
            val id = "${component.id}$prefix${spec.index}"
            id to Port(
                id = id,
                componentId = component.id,
                name = spec.name,
                group = spec.group,
                direction = spec.direction,
                index = spec.index
            )
        }
    }

    fun portSpecs(component: DigitalComponent): List<PortSpec> {
        val specs = mutableListOf<PortSpec>()
        var inputIndex = 0
        var outputIndex = 0
        fun input(name: String, group: String = "inputs") {
            specs += PortSpec(name, group, PortDirection.INPUT, inputIndex++)
        }
        fun output(name: String, group: String = "outputs") {
            specs += PortSpec(name, group, PortDirection.OUTPUT, outputIndex++)
        }

        when (component.kind) {
            ComponentKind.SWITCH, ComponentKind.BUTTON, ComponentKind.CLOCK,
            ComponentKind.CONSTANT_HIGH, ComponentKind.CONSTANT_LOW -> output("out")

            ComponentKind.INPUT_PIN -> output("out")

            ComponentKind.CONSTANT_NUMBER -> repeat(4) { output("b$it") }

            ComponentKind.BUF, ComponentKind.NOT -> {
                input("in")
                output("out")
            }

            ComponentKind.AND, ComponentKind.NAND,
            ComponentKind.OR, ComponentKind.NOR,
            ComponentKind.XOR, ComponentKind.XNOR -> {
                repeat(effectiveInputCount(component)) { input("in$it") }
                output("out")
            }

            ComponentKind.D_LATCH -> {
                input("D", "D")
                input("E", "E")
                output("Q", "Q")
                output("Q'", "Qinv")
            }

            ComponentKind.SR_LATCH -> {
                input("S", "S")
                input("R", "R")
                input("E", "E")
                output("Q", "Q")
                output("Q'", "Qinv")
            }

            ComponentKind.D_FLIP_FLOP -> {
                input("D", "D")
                input(">", "clk")
                input("PRE", "pre")
                input("CLR", "clr")
                output("Q", "Q")
                output("Q'", "Qinv")
            }

            ComponentKind.SR_FLIP_FLOP -> {
                input("S", "S")
                input("R", "R")
                input(">", "clk")
                input("PRE", "pre")
                input("CLR", "clr")
                output("Q", "Q")
                output("Q'", "Qinv")
            }

            ComponentKind.JK_FLIP_FLOP -> {
                input("J", "J")
                input("K", "K")
                input(">", "clk")
                input("PRE", "pre")
                input("CLR", "clr")
                output("Q", "Q")
                output("Q'", "Qinv")
            }

            ComponentKind.T_FLIP_FLOP -> {
                input("T", "T")
                input(">", "clk")
                input("PRE", "pre")
                input("CLR", "clr")
                output("Q", "Q")
                output("Q'", "Qinv")
            }

            ComponentKind.MULTIPLEXER -> {
                val selects = effectiveSelectCount(component)
                repeat(1 shl selects) { input("I$it") }
                repeat(selects) { input("S$it", "selects") }
                output("O")
            }

            ComponentKind.DEMULTIPLEXER -> {
                val selects = effectiveSelectCount(component)
                input("I")
                repeat(selects) { input("S$it", "selects") }
                repeat(1 shl selects) { output("O$it") }
            }

            ComponentKind.ENCODER -> {
                val outputs = effectiveSelectCount(component)
                repeat(1 shl outputs) { input("I$it") }
                repeat(outputs) { output("O$it") }
            }

            ComponentKind.DECODER -> {
                val inputs = effectiveSelectCount(component)
                repeat(inputs) { input("I$it") }
                repeat(1 shl inputs) { output("O$it") }
            }

            ComponentKind.COMPARATOR -> {
                val bits = effectiveBitWidth(component)
                repeat(bits) { input("a$it", "inputsA") }
                repeat(bits) { input("b$it", "inputsB") }
                output("<", "lt")
                output("=", "eq")
                output(">", "gt")
            }

            ComponentKind.SEGMENT_DISPLAY -> {
                repeat(effectiveInputCount(component)) { input("s$it", "inputs") }
            }

            ComponentKind.BCD_DISPLAY -> repeat(4) { input("b$it", "inputs") }
            ComponentKind.ASCII_DISPLAY -> repeat(7) { input("b$it", "inputs") }

            ComponentKind.OSCILLOSCOPE -> {
                repeat(effectiveChannels(component)) { input("ch$it", "inputs") }
            }

            ComponentKind.LED -> input("in")
            ComponentKind.LABEL, ComponentKind.LABEL_HEADING, ComponentKind.LABEL_NOTE,
            ComponentKind.LABEL_BADGE, ComponentKind.LABEL_CODE -> Unit
            ComponentKind.OUTPUT_PIN -> input("in")

            ComponentKind.IC -> {
                component.icInputLabels.forEachIndexed { index, name ->
                    input(name.ifBlank { "IN${index + 1}" })
                }
                component.icOutputLabels.forEachIndexed { index, name ->
                    output(name.ifBlank { "OUT${index + 1}" })
                }
            }

            ComponentKind.WIRE_NODE -> {
                input("in")
                output("out")
            }
        }

        return specs
    }

    fun supportsLabelEditing(kind: ComponentKind): Boolean = kind != ComponentKind.WIRE_NODE

    fun defaultLabel(kind: ComponentKind): String = kind.shortName
}

/** Shared display decoding math used by the simulator and the Compose renderer. */
object DisplayMath {

    /** Decodes LSB-first binary signals. Returns null when any bit is metastable. */
    fun decodeBits(bits: List<Signal>): Int? {
        if (bits.any { it.isMetastable }) return null
        var value = 0
        bits.forEachIndexed { index, signal ->
            if (signal.isOn && index < 31) value = value or (1 shl index)
        }
        return value
    }

    fun encodeBits(value: Int, count: Int): List<Signal> =
        List(count) { index -> Signal.fromBoolean((value shr index) and 1 == 1) }

    fun hexChar(value: Int): Char {
        val v = value and 0xF
        return "0123456789ABCDEF"[v]
    }

    /** Seven-segment bit patterns indexed by hex digit. Bit order A B C D E F G. */
    private val sevenSegmentHex = intArrayOf(
        0b1111110, // 0: A B C D E F
        0b0110000, // 1: B C
        0b1101101, // 2: A B D E G
        0b1111001, // 3: A B C D G
        0b0110011, // 4: B C F G
        0b1011011, // 5: A C D F G
        0b1011111, // 6: A C D E F G
        0b1110000, // 7: A B C
        0b1111111, // 8
        0b1111011, // 9
        0b1110111, // A
        0b0011111, // B (lower-case style)
        0b1001110, // C
        0b0111101, // D
        0b1001111, // E
        0b1000111  // F
    )

    fun sevenSegmentPatternForHex(value: Int): Set<Int> {
        val mask = sevenSegmentHex[value and 0xF]
        return (0 until 7).filterTo(mutableSetOf()) { (mask shr (6 - it)) and 1 == 1 }
    }

    fun sevenSegmentPatternForBcd(bits: List<Signal>): Set<Int>? {
        val value = decodeBits(bits) ?: return null
        return sevenSegmentPatternForHex(value)
    }

    fun asciiCharacter(bits: List<Signal>): Char? {
        val value = decodeBits(bits) ?: return null
        if (value == 0) return null
        return value.toChar().takeIf { it.isLetterOrDigit() || it in " .,:;!?+-*/=()[]<>#@%&\"'".toSet() }
    }
}
