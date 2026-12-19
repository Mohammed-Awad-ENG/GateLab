package com.gatelab.core.circuit

import kotlinx.serialization.Serializable
import java.util.UUID

/** One externally visible pin of a packaged IC, linked to its internal pin component. */
@Serializable
data class ICPinData(
    val name: String,
    val componentId: String,
    val side: ICPinSide = ICPinSide.AUTO
)

/**
 * A pin shown in the Save-as-chip layout editor. [side] is the current edge choice;
 * inputs default to the left and outputs to the right.
 */
data class ICPackagePin(
    val componentId: String,
    val name: String,
    val direction: PortDirection,
    val side: ICPinSide
)

/**
 * Immutable, reusable subcircuit template. The internal [circuit] is a normal circuit
 * snapshot containing [ComponentKind.INPUT_PIN] and [ComponentKind.OUTPUT_PIN] components;
 * those pins define the external interface of the packaged chip.
 */
data class ICDefinition(
    val id: String,
    val name: String,
    val circuit: DigitalCircuit,
    val inputs: List<ICPinData>,
    val outputs: List<ICPinData>,
    val createdAt: Long = System.currentTimeMillis()
) {
    val inputCount: Int get() = inputs.size
    val outputCount: Int get() = outputs.size

    fun inputSide(index: Int): ICPinSide =
        inputs.getOrNull(index)?.side?.resolve(PortDirection.INPUT) ?: ICPinSide.LEFT

    fun outputSide(index: Int): ICPinSide =
        outputs.getOrNull(index)?.side?.resolve(PortDirection.OUTPUT) ?: ICPinSide.RIGHT

    fun internalInputPortId(index: Int): String? {
        val pin = inputs.getOrNull(index) ?: return null
        return circuit.getOutputPorts(pin.componentId).firstOrNull()?.id
    }

    fun internalOutputPortId(index: Int): String? {
        val pin = outputs.getOrNull(index) ?: return null
        return circuit.getInputPorts(pin.componentId).firstOrNull()?.id
    }

    companion object {
        fun create(
            circuit: DigitalCircuit,
            name: String,
            sideOverrides: Map<String, ICPinSide> = emptyMap(),
            id: String = UUID.randomUUID().toString(),
            createdAt: Long = System.currentTimeMillis()
        ): ICDefinition? {
            val pins = packagePins(circuit)
            val inputs = pins.filter { it.direction == PortDirection.INPUT }
            val outputs = pins.filter { it.direction == PortDirection.OUTPUT }
            if (inputs.isEmpty() || outputs.isEmpty()) return null

            val trimmedName = name.trim().ifBlank { "Untitled Chip" }
            return ICDefinition(
                id = id,
                name = trimmedName,
                circuit = circuit.copy(name = trimmedName),
                inputs = inputs.map { pin ->
                    ICPinData(
                        name = pin.name,
                        componentId = pin.componentId,
                        side = sideOverrides[pin.componentId]
                            ?.takeUnless { it == ICPinSide.AUTO }
                            ?: pin.side
                    )
                },
                outputs = outputs.map { pin ->
                    ICPinData(
                        name = pin.name,
                        componentId = pin.componentId,
                        side = sideOverrides[pin.componentId]
                            ?.takeUnless { it == ICPinSide.AUTO }
                            ?: pin.side
                    )
                },
                createdAt = createdAt
            )
        }

        /**
         * The ordered external pins for the layout editor. Input and output ordering
         * matches the packaged definition. Pass [sideOverrides] to keep an existing
         * chip's edge choices when editing it.
         */
        fun packagePins(
            circuit: DigitalCircuit,
            sideOverrides: Map<String, ICPinSide> = emptyMap()
        ): List<ICPackagePin> {
            val inputs = circuit.components.values
                .filter { it.kind == ComponentKind.INPUT_PIN }
                .sortedWith(compareBy({ it.position.y }, { it.position.x }))
            val outputs = circuit.components.values
                .filter { it.kind == ComponentKind.OUTPUT_PIN }
                .sortedWith(compareBy({ it.position.y }, { it.position.x }))
            val inputNames = externalNames(inputs, "IN", ComponentKind.INPUT_PIN)
            val outputNames = externalNames(outputs, "OUT", ComponentKind.OUTPUT_PIN)
            return inputs.mapIndexed { index, component ->
                ICPackagePin(
                    componentId = component.id,
                    name = inputNames[index],
                    direction = PortDirection.INPUT,
                    side = sideOverrides[component.id]
                        ?.takeUnless { it == ICPinSide.AUTO }
                        ?: ICPinSide.LEFT
                )
            } + outputs.mapIndexed { index, component ->
                ICPackagePin(
                    componentId = component.id,
                    name = outputNames[index],
                    direction = PortDirection.OUTPUT,
                    side = sideOverrides[component.id]
                        ?.takeUnless { it == ICPinSide.AUTO }
                        ?: ICPinSide.RIGHT
                )
            }
        }

        fun canPackage(circuit: DigitalCircuit): Boolean =
            circuit.components.values.any { it.kind == ComponentKind.INPUT_PIN } &&
                circuit.components.values.any { it.kind == ComponentKind.OUTPUT_PIN }

        fun referencedDefinitionIds(circuit: DigitalCircuit): Set<String> =
            circuit.components.values
                .asSequence()
                .filter { it.kind == ComponentKind.IC }
                .mapNotNull { it.icId }
                .toSet()

        private fun externalNames(
            components: List<DigitalComponent>,
            prefix: String,
            kind: ComponentKind
        ): List<String> {
            val used = mutableSetOf<String>()
            return components.mapIndexed { index, component ->
                val raw = component.label.trim()
                val isDefault = raw.isEmpty() ||
                    raw.equals(kind.shortName, ignoreCase = true) ||
                    raw.equals(kind.displayName, ignoreCase = true) ||
                    raw.equals(prefix, ignoreCase = true)
                val base = if (isDefault) "$prefix${index + 1}" else raw
                var candidate = base
                var suffix = 2
                while (!used.add(candidate)) {
                    candidate = "${base}_${suffix++}"
                }
                candidate
            }
        }
    }
}
