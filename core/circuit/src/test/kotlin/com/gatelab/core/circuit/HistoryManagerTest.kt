package com.gatelab.core.circuit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryManagerTest {

    private fun circuitWithSwitch(label: String = "SW"): DigitalCircuit {
        val (c, _) = DigitalCircuit(name = "Test").addComponent(ComponentKind.SWITCH, label = label)
        return c
    }

    @Test
    fun `push undo and redo walk snapshots`() {
        val a = circuitWithSwitch("A")
        val b = a.setComponentActive(a.components.keys.first(), true)
        val history = HistoryManager(a)

        assertFalse(history.canUndo)
        assertTrue(history.push(b, "Toggle switch"))
        assertTrue(history.canUndo)
        assertEquals("Toggle switch", history.undoDescription)

        assertEquals(a, history.undo())
        assertTrue(history.canRedo)
        assertEquals(b, history.redo())
        assertEquals(b, history.current)
    }

    @Test
    fun `pushing after undo truncates redo branch`() {
        val a = circuitWithSwitch("A")
        val b = a.setComponentActive(a.components.keys.first(), true)
        val c = b.setComponentActive(b.components.keys.first(), false)
        val history = HistoryManager(a)
        history.push(b, "On")
        history.push(c, "Off")
        history.undo()
        assertTrue(history.canRedo)

        val d = a.moveComponent(a.components.keys.first(), Vec2(4f, 0f))
        history.push(d, "Move again")
        assertFalse(history.canRedo)
        assertNull(history.redo())
    }

    @Test
    fun `transaction commit coalesces a drag into one entry`() {
        val a = circuitWithSwitch("A")
        val compId = a.components.keys.first()
        val history = HistoryManager(a)
        val final = a.moveComponent(compId, Vec2(3f, 0f))
        history.commit(a, final, "Move SW")

        assertEquals(1, history.undoCount)
        assertEquals(a, history.undo())
        assertEquals(final, history.redo())
    }

    @Test
    fun `max entries truncates oldest history`() {
        val a = circuitWithSwitch("A")
        val compId = a.components.keys.first()
        val history = HistoryManager(a, maxEntries = 2)
        history.push(a.moveComponent(compId, Vec2(1f, 0f)), "Move 1")
        history.push(a.moveComponent(compId, Vec2(2f, 0f)), "Move 2")
        history.push(a.moveComponent(compId, Vec2(3f, 0f)), "Move 3")
        assertEquals(2, history.undoCount)
        history.undo()
        history.undo()
        assertFalse(history.canUndo)
    }

    @Test
    fun `pushing identical circuit is ignored`() {
        val a = circuitWithSwitch("A")
        val history = HistoryManager(a)
        assertFalse(history.push(a, "No-op"))
        assertFalse(history.canUndo)
    }

    @Test
    fun `reset clears both stacks`() {
        val a = circuitWithSwitch("A")
        val history = HistoryManager(a)
        history.push(a.setComponentActive(a.components.keys.first(), true), "On")
        history.undo()
        val fresh = circuitWithSwitch("B")
        history.reset(fresh)
        assertSame(fresh, history.current)
        assertFalse(history.canUndo)
        assertFalse(history.canRedo)
    }
}
