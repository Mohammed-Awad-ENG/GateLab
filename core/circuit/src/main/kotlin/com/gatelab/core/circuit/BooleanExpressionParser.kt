package com.gatelab.core.circuit

/**
 * Boolean expression parser + schematic generator.
 *
 * Grammar (standard precedence): `!`/`~` > `&` > `^` > `|`.
 * Supports parentheses, multi-character identifiers, the usual alternative spellings
 * (`&&`, `||`, `+`, `*`) and literal `0` / `1`.
 */
object BooleanExpressionParser {

    sealed class Expr {
        data class Var(val name: String) : Expr()
        data class Literal(val value: Boolean) : Expr()
        data class Not(val child: Expr) : Expr()
        data class Binary(val op: Op, val left: Expr, val right: Expr) : Expr()
    }

    enum class Op(val symbol: String, val gate: ComponentKind) {
        AND("&", ComponentKind.AND),
        XOR("^", ComponentKind.XOR),
        OR("|", ComponentKind.OR)
    }

    class ParseException(message: String) : IllegalArgumentException(message)

    private sealed class Token {
        data class Identifier(val name: String) : Token()
        data class Symbol(val char: Char) : Token()
        object End : Token()
    }

    fun parse(input: String): Expr {
        val tokens = tokenize(input)
        val parser = Parser(tokens)
        val expr = parser.parseOr()
        if (!parser.atEnd()) throw ParseException("Unexpected token at position ${parser.position()}")
        return expr
    }

    fun tryParse(input: String): Expr? = runCatching { parse(input) }.getOrNull()

    fun variables(expr: Expr): List<String> {
        val found = linkedSetOf<String>()
        fun visit(node: Expr) {
            when (node) {
                is Expr.Var -> found += node.name
                is Expr.Literal -> Unit
                is Expr.Not -> visit(node.child)
                is Expr.Binary -> {
                    visit(node.left)
                    visit(node.right)
                }
            }
        }
        visit(expr)
        return found.toList()
    }

    fun evaluate(expr: Expr, assignment: Map<String, Boolean>): Boolean = when (expr) {
        is Expr.Var -> assignment[expr.name] ?: false
        is Expr.Literal -> expr.value
        is Expr.Not -> !evaluate(expr.child, assignment)
        is Expr.Binary -> when (expr.op) {
            Op.AND -> evaluate(expr.left, assignment) && evaluate(expr.right, assignment)
            Op.OR -> evaluate(expr.left, assignment) || evaluate(expr.right, assignment)
            Op.XOR -> evaluate(expr.left, assignment) xor evaluate(expr.right, assignment)
        }
    }

    fun evaluateAll(expr: Expr): List<Pair<Map<String, Boolean>, Boolean>> {
        val vars = variables(expr)
        if (vars.size > 12) throw ParseException("Too many variables (limit 12)")
        val results = mutableListOf<Pair<Map<String, Boolean>, Boolean>>()
        for (mask in 0 until (1 shl vars.size)) {
            val assignment = vars.mapIndexed { index, name ->
                name to ((mask shr index) and 1 == 1)
            }.toMap()
            results += assignment to evaluate(expr, assignment)
        }
        return results
    }

    /**
     * Builds a laid out schematic: one source per variable, gates by depth, one output.
     * By default the sources are switches and the output is an LED for interactive testing.
     * Pass [useChipPins] to use Input Pin / Output Pin components instead, so the result
     * can be packaged directly as a reusable chip.
     *
     * The layout is level based. Each level is spread apart vertically after its gates
     * have been positioned, so wide expressions cannot collapse several gates onto the
     * same row. Source rows are spaced far enough apart to leave room for their labels.
     */
    fun buildCircuit(
        input: String,
        name: String = "Expression",
        useChipPins: Boolean = false
    ): DigitalCircuit {
        val expr = parse(input)
        val vars = variables(expr)
        val literalCount = countLiterals(expr)
        val rowCount = vars.size + literalCount
        val rowOffset = (rowCount - 1) / 2f
        val sourceRowStep = 2.6f
        val varRows = vars.mapIndexed { index, variable ->
            variable to (index - rowOffset) * sourceRowStep
        }.toMap()
        var literalIndex = 0

        fun layout(node: Expr): LayoutNode = when (node) {
            is Expr.Var -> LayoutNode.Variable(node.name, varRows.getValue(node.name))
            is Expr.Literal -> {
                val y = (vars.size + literalIndex - rowOffset) * sourceRowStep
                literalIndex++
                LayoutNode.Literal(node.value, y)
            }
            is Expr.Not -> {
                val child = layout(node.child)
                LayoutNode.Gate(ComponentKind.NOT, listOf(child), child.depth + 1, child.y)
            }
            is Expr.Binary -> {
                val left = layout(node.left)
                val right = layout(node.right)
                val depth = maxOf(left.depth, right.depth) + 1
                LayoutNode.Gate(node.op.gate, listOf(left, right), depth, (left.y + right.y) / 2f)
            }
        }

        val root = layout(expr)
        assignLayoutPositions(root)

        var circuit = DigitalCircuit(name = name)
        val switchOutputs = mutableMapOf<String, String>()

        fun emit(node: LayoutNode): Pair<String, Float> = when (node) {
            is LayoutNode.Variable -> {
                val existing = switchOutputs[node.name]
                if (existing != null) {
                    existing to node.y
                } else {
                    val (updated, sw) = circuit.addComponent(
                        kind = if (useChipPins) ComponentKind.INPUT_PIN else ComponentKind.SWITCH,
                        position = Vec2(node.x, node.y),
                        label = node.name
                    )
                    circuit = updated
                    val out = circuit.getOutputPorts(sw.id).first().id
                    switchOutputs[node.name] = out
                    out to node.y
                }
            }

            is LayoutNode.Literal -> {
                val (updated, comp) = circuit.addComponent(
                    kind = if (node.value) ComponentKind.CONSTANT_HIGH else ComponentKind.CONSTANT_LOW,
                    position = Vec2(node.x, node.y),
                    label = if (node.value) "1" else "0"
                )
                circuit = updated
                circuit.getOutputPorts(comp.id).first().id to node.y
            }

            is LayoutNode.Gate -> {
                val childOutputs = node.children.map { emit(it) }
                val (updated, gate) = circuit.addComponent(
                    kind = node.kind,
                    position = Vec2(node.x, node.y),
                    label = node.kind.shortName,
                    inputCount = node.children.size.coerceAtLeast(1)
                )
                circuit = updated
                val gateInputs = circuit.getInputPorts(gate.id)
                for ((index, child) in childOutputs.withIndex()) {
                    val input = gateInputs.getOrNull(index) ?: continue
                    circuit = circuit.connect(child.first, input.id)
                }
                circuit.getOutputPorts(gate.id).first().id to node.y
            }
        }

        val (outputPortId, outputY) = emit(root)
        val outputX = root.x + COLUMN_STEP
        val (withOutput, output) = circuit.addComponent(
            kind = if (useChipPins) ComponentKind.OUTPUT_PIN else ComponentKind.LED,
            position = Vec2(outputX, outputY),
            label = "OUT"
        )
        circuit = withOutput.connect(outputPortId, withOutput.getInputPorts(output.id).first().id)
        return circuit
    }

    private const val COLUMN_STEP = 2.6f
    private const val GATE_ROW_STEP = 2.4f

    private fun countLiterals(expr: Expr): Int = when (expr) {
        is Expr.Literal -> 1
        is Expr.Var -> 0
        is Expr.Not -> countLiterals(expr.child)
        is Expr.Binary -> countLiterals(expr.left) + countLiterals(expr.right)
    }

    /**
     * Places gates by depth and then spreads every level vertically. Children are laid
     * out first, so a parent sits at the average of its already-spread children. This
     * prevents the common wide-expression failure where many gates share one row.
     */
    private fun assignLayoutPositions(root: LayoutNode) {
        val gatesByDepth = mutableMapOf<Int, MutableList<LayoutNode.Gate>>()

        fun collect(node: LayoutNode) {
            when (node) {
                is LayoutNode.Gate -> {
                    node.x = COLUMN_OFFSET + node.depth * COLUMN_STEP
                    gatesByDepth.getOrPut(node.depth) { mutableListOf() } += node
                    node.children.forEach(::collect)
                }
                else -> node.x = 0f
            }
        }
        collect(root)

        val maxDepth = gatesByDepth.keys.maxOrNull() ?: return
        for (depth in 1..maxDepth) {
            val gates = gatesByDepth[depth] ?: continue
            gates.forEach { gate ->
                gate.y = gate.children.map { it.y }.average().toFloat()
            }
            val originalCenter = gates.map { it.y }.average().toFloat()
            gates.sortBy { it.y }
            var cursor = gates.first().y
            for (gate in gates) {
                if (gate.y < cursor) gate.y = cursor
                cursor = gate.y + GATE_ROW_STEP
            }
            val newCenter = (gates.first().y + gates.last().y) / 2f
            val shift = originalCenter - newCenter
            if (shift != 0f) gates.forEach { it.y += shift }
        }
    }

    private const val COLUMN_OFFSET = 2.0f

    private sealed class LayoutNode {
        abstract val depth: Int
        abstract var y: Float
        abstract var x: Float

        data class Variable(val name: String, override var y: Float, override var x: Float = 0f) :
            LayoutNode() {
            override val depth: Int = 0
        }

        data class Literal(val value: Boolean, override var y: Float = 0f, override var x: Float = 0f) :
            LayoutNode() {
            override val depth: Int = 0
        }

        data class Gate(
            val kind: ComponentKind,
            val children: List<LayoutNode>,
            override val depth: Int,
            override var y: Float,
            override var x: Float = 0f
        ) : LayoutNode()
    }

    private fun tokenize(input: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var index = 0
        while (index < input.length) {
            val c = input[index]
            when {
                c.isWhitespace() -> index++
                c.isLetter() || c == '_' -> {
                    val start = index
                    index++
                    while (index < input.length && (input[index].isLetterOrDigit() || input[index] == '_')) {
                        index++
                    }
                    val word = input.substring(start, index)
                    when (word.lowercase()) {
                        "and" -> tokens += Token.Symbol('&')
                        "or" -> tokens += Token.Symbol('|')
                        "xor" -> tokens += Token.Symbol('^')
                        "not" -> tokens += Token.Symbol('!')
                        "true" -> tokens += Token.Symbol('1')
                        "false" -> tokens += Token.Symbol('0')
                        else -> tokens += Token.Identifier(word)
                    }
                }
                c in "!~&|^()*+" -> {
                    if ((c == '&' || c == '|') && index + 1 < input.length && input[index + 1] == c) {
                        tokens += Token.Symbol(c)
                        index += 2
                    } else {
                        tokens += Token.Symbol(c)
                        index++
                    }
                }
                c == '0' || c == '1' -> {
                    tokens += Token.Symbol(c)
                    index++
                }
                else -> throw ParseException("Unexpected character '$c' at position $index")
            }
        }
        tokens += Token.End
        return tokens
    }

    private class Parser(private val tokens: List<Token>) {
        private var index = 0

        fun position(): Int = index

        fun atEnd(): Boolean = tokens.getOrNull(index) is Token.End

        private fun peek(): Token = tokens.getOrElse(index) { Token.End }

        private fun consume(): Token = tokens.getOrElse(index++) { Token.End }

        private fun matchSymbol(vararg symbols: Char): Char? {
            val token = peek()
            if (token is Token.Symbol && token.char in symbols) {
                index++
                return token.char
            }
            return null
        }

        fun parseOr(): Expr {
            var left = parseXor()
            while (true) {
                val op = matchSymbol('|', '+')
                if (op == null) break
                left = Expr.Binary(Op.OR, left, parseXor())
            }
            return left
        }

        private fun parseXor(): Expr {
            var left = parseAnd()
            while (true) {
                val op = matchSymbol('^')
                if (op == null) break
                left = Expr.Binary(Op.XOR, left, parseAnd())
            }
            return left
        }

        private fun parseAnd(): Expr {
            var left = parseUnary()
            while (true) {
                val op = matchSymbol('&', '*')
                if (op == null) break
                left = Expr.Binary(Op.AND, left, parseUnary())
            }
            return left
        }

        private fun parseUnary(): Expr {
            if (matchSymbol('!', '~') != null) return Expr.Not(parseUnary())
            return parsePrimary()
        }

        private fun parsePrimary(): Expr {
            when (val token = consume()) {
                is Token.Identifier -> return Expr.Var(token.name)
                is Token.Symbol -> when (token.char) {
                    '(' -> {
                        val expr = parseOr()
                        if (matchSymbol(')') == null) throw ParseException("Expected ')'")
                        return expr
                    }
                    '0' -> return Expr.Literal(false)
                    '1' -> return Expr.Literal(true)
                    else -> throw ParseException("Unexpected operator '${token.char}'")
                }
                Token.End -> throw ParseException("Unexpected end of expression")
            }
        }
    }

}
