package com.gatelab.core.circuit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ComponentPlacementTest {

    @Test
    fun `empty circuit keeps the preferred centre`() {
        val circuit = DigitalCircuit()
        val probe = DigitalComponent(
            id = "probe",
            kind = ComponentKind.AND,
            position = Vec2.Zero
        )
        assertEquals(
            Vec2(1.5f, -2f),
            ComponentPlacement.findFreePosition(circuit, probe, Vec2(1.5f, -2f))
        )
    }

    @Test
    fun `occupied centre moves the new component to free space`() {
        var circuit = DigitalCircuit()
        val (withAnd, _) = circuit.addComponent(
            kind = ComponentKind.AND,
            position = Vec2.Zero
        )
        circuit = withAnd
        val probe = DigitalComponent(
            id = "probe",
            kind = ComponentKind.OR,
            position = Vec2.Zero
        )

        val position = ComponentPlacement.findFreePosition(
            circuit = circuit,
            candidate = probe,
            preferred = Vec2.Zero
        )
        val placed = probe.copy(position = position)
        val placedBounds = ComponentGeometry.bounds(placed)

        for (existing in circuit.components.values) {
            val bounds = ComponentGeometry.bounds(existing)
            val overlap = placedBounds.minX < bounds.maxX &&
                bounds.minX < placedBounds.maxX &&
                placedBounds.minY < bounds.maxY &&
                bounds.minY < placedBounds.maxY
            assertFalse("New ${placed.kind} overlaps existing ${existing.kind}", overlap)
        }
    }
}
