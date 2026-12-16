package com.gatelab.core.circuit

/** One signal source that can be toggled when exploring a circuit's truth table. */
data class LogicInput(
    val componentId: String,
    val name: String,
    val kind: ComponentKind
)

/** One sink whose value is described by an expression and a truth-table column. */
data class LogicOutput(
    val componentId: String,
    val name: String,
    val expression: String?
)

/** A truth-table row. A null output means the signal settled to an unknown state. */
data class LogicRow(
    val inputs: List<Boolean>,
    val outputs: List<Boolean?>
)

data class LogicAnalysis(
    val inputs: List<LogicInput>,
    val outputs: List<LogicOutput>,
    val rows: List<LogicRow>,
    val warnings: List<String>
) {
    val hasTruthTable: Boolean get() = rows.isNotEmpty()
}

/**
 * Extracts a Boolean expression and truth table from a schematic.
 *
 * The expression is built from the actual gate network where possible. Circuits with
 * MSI, memory, or custom-IC parts fall back to a sum-of-products expression generated
 * from the evaluated truth table. The table itself is obtained by running the regular
 * simulator once per input assignment, so every supported component behaves exactly as
 * it does on the canvas.
 */
object CircuitLogicAnalyzer {

    const val MAX_TRUTH_TABLE_INPUTS = 6
    private const val MAX_SOP_TERMS = 24

    private val inputKinds = setOf(
        ComponentKind.SWITCH,
        ComponentKind.BUTTON,
        ComponentKind.CLOCK,
        ComponentKind.INPUT_PIN
    )
    private val outputKinds = setOf(
        ComponentKind.LED,
        ComponentKind.OUTPUT_PIN
    )
    private val statefulKinds = setOf(
        ComponentKind.D_LATCH,
        ComponentKind.SR_LATCH,
        ComponentKind.D_FLIP_FLOP,
        ComponentKind.SR_FLIP_FLOP,
        ComponentKind.JK_FLIP_FLOP,
        ComponentKind.T_FLIP_FLOP
    )
    private val gateKinds = setOf(
        ComponentKind.BUF,
        ComponentKind.NOT,
        ComponentKind.AND,
        ComponentKind.NAND,
        ComponentKind.OR,
        ComponentKind.NOR,
        ComponentKind.XOR,
        ComponentKind.XNOR
    )
    private val structuralKinds = gateKinds + inputKinds + setOf(
        ComponentKind.CONSTANT_HIGH,
        ComponentKind.CONSTANT_LOW,
        ComponentKind.WIRE_NODE
    )

    fun analyze(
        circuit: DigitalCircuit,
        definitions: Map<String, ICDefinition> = emptyMap()
    ): LogicAnalysis {
        val warnings = mutableListOf<String>()

        val inputComponents = circuit.components.values
            .filter { it.kind in inputKinds }
            .sortedWith(compareBy<DigitalComponent>({ it.position.y }, { it.position.x }))
        val outputComponents = circuit.components.values
            .filter { it.kind in outputKinds }
            .sortedWith(compareBy<DigitalComponent>({ it.position.x }, { it.position.y }))

        val inputNames = uniqueNames(inputComponents, fallback = "IN", avoidLiterals = true)
        val outputNames = uniqueNames(outputComponents, fallback = "OUT", avoidLiterals = false)

        val inputs = inputComponents.map { component ->
            LogicInput(
                componentId = component.id,
                name = inputNames.getValue(component.id),
                kind = component.kind
            )
        }

        if (outputComponents.isEmpty()) {
            warnings += "Add an LED or Output Pin to see a truth table."
        }
        if (inputComponents.size > MAX_TRUTH_TABLE_INPUTS) {
            warnings += "Truth table hidden: ${inputComponents.size} inputs (limit " +
                "$MAX_TRUTH_TABLE_INPUTS)."
        }
        if (circuit.components.values.any { it.kind in statefulKinds }) {
            warnings += "Sequential parts are evaluated from a fresh reset for each row."
        }

        val rows = if (outputComponents.isNotEmpty() &&
            inputComponents.size <= MAX_TRUTH_TABLE_INPUTS
        ) {
            evaluateRows(circuit, definitions, inputComponents, outputComponents)
        } else {
            emptyList()
        }

        val outputs = outputComponents.mapIndexed { index, component ->
            val structural = structuralExpression(
                circuit = circuit,
                outputComponent = component,
                inputNames = inputNames
            )
            val expression = structural ?: if (rows.isNotEmpty()) {
                sumOfProducts(
                    inputNames = inputs.map { it.name },
                    rows = rows,
                    outputIndex = index
                )
            } else {
                null
            }
            LogicOutput(
                componentId = component.id,
                name = outputNames.getValue(component.id),
                expression = expression?.let(::render)
            )
        }

        if (outputs.isNotEmpty() && outputs.all { it.expression == null }) {
            warnings += "Expression unavailable for this circuit."
        }

        return LogicAnalysis(
            inputs = inputs,
            outputs = outputs,
            rows = rows,
            warnings = warnings
        )
    }

    private fun evaluateRows(
        circuit: DigitalCircuit,
        definitions: Map<String, ICDefinition>,
        inputs: List<DigitalComponent>,
        outputs: List<DigitalComponent>
    ): List<LogicRow> {
        val simulator = DigitalSimulator(circuit, definitions)
        val rowCount = 1 shl inputs.size
        val rows = ArrayList<LogicRow>(rowCount)

        for (mask in 0 until rowCount) {
            val values = inputs.indices.map { index -> (mask shr index) and 1 == 1 }
            val drivenCircuit = driveInputs(circuit, inputs, values)
            simulator.loadCircuit(drivenCircuit)

            val externalInputs = inputs.mapIndexedNotNull { index, component ->
                if (component.kind == ComponentKind.INPUT_PIN) {
                    component.id to Signal.fromBoolean(values[index])
                } else {
                    null
                }
            }.toMap()
            if (externalInputs.isNotEmpty()) {
                simulator.setExternalInputs(externalInputs)
            }

            // Transition clocked inputs after combinational inputs have settled so
            // rising-edge flip-flops observe the row's input values cleanly.
            val clockSignals = inputs.mapIndexedNotNull { index, component ->
                if (component.kind == ComponentKind.CLOCK && values[index]) {
                    component.id to Signal.ON
                } else {
                    null
                }
            }.toMap()
            if (clockSignals.isNotEmpty()) {
                simulator.setClockSignals(clockSignals)
            }

            val outputValues = outputs.map { output ->
                readOutput(simulator, circuit, output.id)
            }
            rows += LogicRow(inputs = values, outputs = outputValues)
        }
        return rows
    }

    private fun driveInputs(
        circuit: DigitalCircuit,
        inputs: List<DigitalComponent>,
        values: List<Boolean>
    ): DigitalCircuit {
        val driven = inputs.mapIndexedNotNull { index, component ->
            when (component.kind) {
                ComponentKind.SWITCH, ComponentKind.BUTTON, ComponentKind.INPUT_PIN ->
                    component.id to values[index]
                else -> null
            }
        }.toMap()
        if (driven.isEmpty()) return circuit

        val components = circuit.components.mapValues { (id, component) ->
            val value = driven[id] ?: return@mapValues component
            component.copy(isActive = value)
        }
        return circuit.copy(components = components)
    }

    private fun readOutput(
        simulator: DigitalSimulator,
        circuit: DigitalCircuit,
        outputComponentId: String
    ): Boolean? {
        val port = circuit.getInputPorts(outputComponentId).firstOrNull() ?: return null
        return when (val signal = simulator.getSignal(port.id)) {
            Signal.ON -> true
            Signal.OFF -> false
            Signal.METASTABLE -> null
        }
    }

    private fun structuralExpression(
        circuit: DigitalCircuit,
        outputComponent: DigitalComponent,
        inputNames: Map<String, String>
    ): BooleanExpressionParser.Expr? {
        val inputPort = circuit.getInputPorts(outputComponent.id).firstOrNull()
            ?: return BooleanExpressionParser.Expr.Literal(false)
        return driverExpression(
            circuit = circuit,
            inputPortId = inputPort.id,
            inputNames = inputNames,
            visiting = mutableSetOf()
        )
    }

    private fun driverExpression(
        circuit: DigitalCircuit,
        inputPortId: String,
        inputNames: Map<String, String>,
        visiting: MutableSet<String>
    ): BooleanExpressionParser.Expr? {
        val wire = circuit.getWireToPort(inputPortId) ?: return BooleanExpressionParser.Expr.Literal(false)
        val sourcePort = circuit.getPort(wire.fromPortId) ?: return BooleanExpressionParser.Expr.Literal(false)
        return componentExpression(
            circuit = circuit,
            componentId = sourcePort.componentId,
            inputNames = inputNames,
            visiting = visiting
        )
    }

    private fun componentExpression(
        circuit: DigitalCircuit,
        componentId: String,
        inputNames: Map<String, String>,
        visiting: MutableSet<String>
    ): BooleanExpressionParser.Expr? {
        val component = circuit.components[componentId] ?: return null
        if (component.kind !in structuralKinds) return null
        if (!visiting.add(componentId)) return null

        try {
            fun inputAt(index: Int): BooleanExpressionParser.Expr? {
                val port = circuit.getInputPorts(componentId).getOrNull(index)
                    ?: return BooleanExpressionParser.Expr.Literal(false)
                return driverExpression(circuit, port.id, inputNames, visiting)
            }

            fun allInputs(): List<BooleanExpressionParser.Expr?> =
                circuit.getInputPorts(componentId).map { port ->
                    driverExpression(circuit, port.id, inputNames, visiting)
                }

            return when (component.kind) {
                ComponentKind.SWITCH, ComponentKind.BUTTON, ComponentKind.CLOCK, ComponentKind.INPUT_PIN ->
                    inputNames[componentId]?.let { BooleanExpressionParser.Expr.Var(it) }

                ComponentKind.CONSTANT_HIGH -> BooleanExpressionParser.Expr.Literal(true)
                ComponentKind.CONSTANT_LOW -> BooleanExpressionParser.Expr.Literal(false)

                ComponentKind.WIRE_NODE, ComponentKind.BUF -> inputAt(0)

                ComponentKind.NOT -> inputAt(0)?.let { BooleanExpressionParser.Expr.Not(it) }

                ComponentKind.AND -> foldInputs(
                    allInputs(),
                    BooleanExpressionParser.Op.AND
                )

                ComponentKind.NAND -> foldInputs(
                    allInputs(),
                    BooleanExpressionParser.Op.AND
                )?.let { BooleanExpressionParser.Expr.Not(it) }

                ComponentKind.OR -> foldInputs(
                    allInputs(),
                    BooleanExpressionParser.Op.OR
                )

                ComponentKind.NOR -> foldInputs(
                    allInputs(),
                    BooleanExpressionParser.Op.OR
                )?.let { BooleanExpressionParser.Expr.Not(it) }

                ComponentKind.XOR -> foldInputs(
                    allInputs(),
                    BooleanExpressionParser.Op.XOR
                )

                ComponentKind.XNOR -> foldInputs(
                    allInputs(),
                    BooleanExpressionParser.Op.XOR
                )?.let { BooleanExpressionParser.Expr.Not(it) }

                else -> null
            }
        } finally {
            visiting.remove(componentId)
        }
    }

    private fun foldInputs(
        inputs: List<BooleanExpressionParser.Expr?>,
        op: BooleanExpressionParser.Op
    ): BooleanExpressionParser.Expr? {
        val terms = inputs.map { it ?: return null }
        if (terms.isEmpty()) return BooleanExpressionParser.Expr.Literal(false)
        return terms.reduce { left, right ->
            BooleanExpressionParser.Expr.Binary(op, left, right)
        }
    }

    /**
     * Fallback for circuits that cannot be reduced structurally. Builds a minimized
     * sum-of-products expression (via Quine-McCluskey) from the evaluated rows, capped
     * so the result stays readable in the sheet.
     */
    private fun sumOfProducts(
        inputNames: List<String>,
        rows: List<LogicRow>,
        outputIndex: Int
    ): BooleanExpressionParser.Expr? {
        val values = rows.map { row -> row.outputs.getOrNull(outputIndex) }
        if (values.any { it == null }) return null

        val trueRows = values.indices.filter { values[it] == true }
        if (trueRows.isEmpty()) return BooleanExpressionParser.Expr.Literal(false)
        if (trueRows.size == rows.size) return BooleanExpressionParser.Expr.Literal(true)

        val implicants = minimizeMinterms(inputCount = inputNames.size, minterms = trueRows)
        if (implicants.size > MAX_SOP_TERMS) return null

        val terms = implicants.map { implicant ->
            val literals = (0 until inputNames.size).mapNotNull { index ->
                if (((implicant.mask shr index) and 1) == 0) return@mapNotNull null
                val variable = BooleanExpressionParser.Expr.Var(inputNames[index])
                if (((implicant.bits shr index) and 1) == 1) {
                    variable
                } else {
                    BooleanExpressionParser.Expr.Not(variable)
                }
            }
            literals.reduceOrNull { left, right ->
                BooleanExpressionParser.Expr.Binary(
                    BooleanExpressionParser.Op.AND,
                    left,
                    right
                )
            } ?: BooleanExpressionParser.Expr.Literal(true)
        }
        return terms.reduce { left, right ->
            BooleanExpressionParser.Expr.Binary(BooleanExpressionParser.Op.OR, left, right)
        }
    }

    private data class Implicant(val bits: Int, val mask: Int) {
        fun covers(minterm: Int): Boolean = (minterm and mask) == bits
    }

    private fun minimizeMinterms(inputCount: Int, minterms: List<Int>): List<Implicant> {
        val fullMask = (1 shl inputCount) - 1
        var current = minterms.map { Implicant(bits = it, mask = fullMask) }.distinct()
        val primes = linkedSetOf<Implicant>()

        while (current.isNotEmpty()) {
            val combined = linkedSetOf<Implicant>()
            val used = BooleanArray(current.size)
            for (i in current.indices) {
                val a = current[i]
                for (j in i + 1 until current.size) {
                    val b = current[j]
                    if (a.mask != b.mask) continue
                    val diff = a.bits xor b.bits
                    if (diff.countOneBits() == 1) {
                        used[i] = true
                        used[j] = true
                        combined += Implicant(bits = a.bits and b.bits, mask = a.mask xor diff)
                    }
                }
            }
            for (i in current.indices) {
                if (!used[i]) primes += current[i]
            }
            current = combined.toList()
        }

        val primeList = primes.toList()
        val uncovered = minterms.toMutableSet()
        val selected = linkedSetOf<Implicant>()

        // Pick essential prime implicants first.
        for (minterm in minterms) {
            val covers = primeList.filter { it.covers(minterm) }
            if (covers.size == 1) {
                val essential = covers.first()
                if (selected.add(essential)) {
                    uncovered.removeAll { essential.covers(it) }
                }
            }
        }

        // Greedily cover any remaining minterms, preferring fewer literals on ties.
        while (uncovered.isNotEmpty()) {
            val best = primeList
                .filter { it !in selected }
                .maxWithOrNull(
                    compareBy<Implicant>(
                        { p -> uncovered.count { p.covers(it) } },
                        { p -> -p.mask.countOneBits() }
                    )
                ) ?: break
            selected += best
            uncovered.removeAll { best.covers(it) }
        }

        return selected.toList()
    }

    private fun render(expr: BooleanExpressionParser.Expr): String = render(expr, 0)

    private fun render(expr: BooleanExpressionParser.Expr, parentPrecedence: Int): String {
        return when (expr) {
            is BooleanExpressionParser.Expr.Var -> expr.name
            is BooleanExpressionParser.Expr.Literal -> if (expr.value) "1" else "0"

            is BooleanExpressionParser.Expr.Not -> {
                when (val child = expr.child) {
                    is BooleanExpressionParser.Expr.Binary -> "!(${render(child, 0)})"
                    else -> "!${render(child, 3)}"
                }
            }

            is BooleanExpressionParser.Expr.Binary -> {
                val precedence = when (expr.op) {
                    BooleanExpressionParser.Op.AND -> 2
                    BooleanExpressionParser.Op.XOR -> 1
                    BooleanExpressionParser.Op.OR -> 0
                }
                val text = "${render(expr.left, precedence)} ${expr.op.symbol} " +
                    render(expr.right, precedence + 1)
                if (precedence < parentPrecedence) "($text)" else text
            }
        }
    }

    private fun uniqueNames(
        components: List<DigitalComponent>,
        fallback: String,
        avoidLiterals: Boolean
    ): Map<String, String> {
        val used = mutableSetOf<String>()
        val names = LinkedHashMap<String, String>(components.size)
        for (component in components) {
            val defaultName = when (component.kind) {
                ComponentKind.CLOCK -> "CLK"
                else -> fallback
            }
            val base = sanitizeName(component.label).ifBlank { defaultName }
                .let { if (avoidLiterals && it in setOf("0", "1")) "X$it" else it }
            var candidate = base
            var suffix = 2
            while (!used.add(candidate)) {
                candidate = "$base$suffix"
                suffix++
            }
            names[component.id] = candidate
        }
        return names
    }

    private fun sanitizeName(raw: String): String {
        val cleaned = buildString {
            for (character in raw.trim()) {
                when {
                    character.isLetterOrDigit() || character == '_' -> append(character)
                    character.isWhitespace() -> append('_')
                }
            }
        }
        return if (cleaned.firstOrNull()?.isDigit() == true) "X$cleaned" else cleaned
    }
}
