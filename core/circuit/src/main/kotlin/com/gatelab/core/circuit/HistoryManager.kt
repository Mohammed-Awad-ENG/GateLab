package com.gatelab.core.circuit

/**
 * Snapshot based undo/redo stack. Each entry stores the circuit as it was *before* the
 * action, together with a human readable description of that action.
 */
class HistoryManager(
    initialCircuit: DigitalCircuit = DigitalCircuit(),
    private val maxEntries: Int = 100
) {
    data class Entry(val circuit: DigitalCircuit, val description: String)

    private val undoStack = ArrayDeque<Entry>()
    private val redoStack = ArrayDeque<Entry>()

    var current: DigitalCircuit = initialCircuit
        private set

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val undoDescription: String? get() = undoStack.lastOrNull()?.description
    val redoDescription: String? get() = redoStack.lastOrNull()?.description
    val undoCount: Int get() = undoStack.size
    val redoCount: Int get() = redoStack.size

    /** Commits [circuit] as the new current state, pushing the old state on the undo stack. */
    fun push(circuit: DigitalCircuit, description: String): Boolean =
        commit(current, circuit, description)

    /**
     * Commits an externally tracked transaction (for example a whole component drag)
     * as a single history entry.
     */
    fun commit(before: DigitalCircuit, after: DigitalCircuit, description: String): Boolean {
        if (before == after) {
            current = after
            return false
        }
        undoStack.addLast(Entry(before, description))
        while (undoStack.size > maxEntries) undoStack.removeFirst()
        redoStack.clear()
        current = after
        return true
    }

    /** Updates the current snapshot without creating a history entry (live drag preview). */
    fun replaceCurrent(circuit: DigitalCircuit) {
        current = circuit
    }

    fun undo(): DigitalCircuit? {
        val entry = undoStack.removeLastOrNull() ?: return null
        redoStack.addLast(Entry(current, entry.description))
        current = entry.circuit
        return current
    }

    fun redo(): DigitalCircuit? {
        val entry = redoStack.removeLastOrNull() ?: return null
        undoStack.addLast(Entry(current, entry.description))
        current = entry.circuit
        return current
    }

    fun reset(circuit: DigitalCircuit) {
        undoStack.clear()
        redoStack.clear()
        current = circuit
    }
}
