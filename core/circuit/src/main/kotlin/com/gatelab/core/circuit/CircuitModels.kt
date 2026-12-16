package com.gatelab.core.circuit

import java.util.UUID
import kotlin.math.abs
import kotlin.math.hypot

/** Geometry in schematic world units. 1.0 world unit == one major grid square. */
data class Vec2(val x: Float = 0f, val y: Float = 0f) {
    operator fun plus(other: Vec2): Vec2 = Vec2(x + other.x, y + other.y)
    operator fun minus(other: Vec2): Vec2 = Vec2(x - other.x, y - other.y)
    operator fun times(scalar: Float): Vec2 = Vec2(x * scalar, y * scalar)
    operator fun div(scalar: Float): Vec2 = Vec2(x / scalar, y / scalar)
    operator fun unaryMinus(): Vec2 = Vec2(-x, -y)

    fun length(): Float = hypot(x, y)
    fun distanceTo(other: Vec2): Float = hypot(x - other.x, y - other.y)

    fun normalized(): Vec2 {
        val len = length()
        return if (len <= 1e-6f) Vec2() else Vec2(x / len, y / len)
    }

    fun withX(value: Float): Vec2 = Vec2(value, y)
    fun withY(value: Float): Vec2 = Vec2(x, value)

    /** Rotates [steps] * 90 degrees clockwise (screen coordinates, +y down). */
    fun rotate90(steps: Int): Vec2 {
        return when (((steps % 4) + 4) % 4) {
            1 -> Vec2(-y, x)
            2 -> Vec2(-x, -y)
            3 -> Vec2(y, -x)
            else -> this
        }
    }

    fun snapped(step: Float): Vec2 =
        if (step <= 0f) this else Vec2(kotlin.math.round(x / step) * step, kotlin.math.round(y / step) * step)

    companion object {
        val Zero = Vec2(0f, 0f)
    }
}

data class Bounds(val minX: Float, val minY: Float, val maxX: Float, val maxY: Float) {
    val width: Float get() = maxX - minX
    val height: Float get() = maxY - minY
    val center: Vec2 get() = Vec2((minX + maxX) / 2f, (minY + maxY) / 2f)

    fun contains(point: Vec2): Boolean =
        point.x in minX..maxX && point.y in minY..maxY

    fun union(other: Bounds): Bounds = Bounds(
        minOf(minX, other.minX),
        minOf(minY, other.minY),
        maxOf(maxX, other.maxX),
        maxOf(maxY, other.maxY)
    )
}

enum class PortDirection {
    INPUT,
    OUTPUT
}

enum class ComponentCategory(val displayName: String) {
    INPUTS("Inputs"),
    LABELS("Labels"),
    GATES("Logic"),
    MEMORY("Memory"),
    MSI("MSI"),
    OUTPUTS("Outputs"),
    CHIPS("Chips")
}

/**
 * Catalog entry for a schematic component. The numeric configuration is stored on
 * [DigitalComponent] so serialized circuits remain forward-compatible.
 */
enum class ComponentKind(
    val displayName: String,
    val shortName: String,
    val category: ComponentCategory,
    val defaultInputCount: Int = 1,
    val minInputCount: Int = 1,
    val maxInputCount: Int = 1,
    val configurableInputs: Boolean = false,
    val defaultSelectCount: Int = 2,
    val minSelectCount: Int = 1,
    val maxSelectCount: Int = 3,
    val configurableSelects: Boolean = false,
    val configurableBits: Boolean = false
) {
    // Inputs
    SWITCH("Switch", "SW", ComponentCategory.INPUTS),
    BUTTON("Button", "BTN", ComponentCategory.INPUTS),
    CLOCK("Clock", "CLK", ComponentCategory.INPUTS),
    CONSTANT_HIGH("High (1)", "1", ComponentCategory.INPUTS),
    CONSTANT_LOW("Low (0)", "0", ComponentCategory.INPUTS),
    CONSTANT_NUMBER("Constant Number", "NUM", ComponentCategory.INPUTS),
    INPUT_PIN("Input Pin", "IN", ComponentCategory.INPUTS),

    // Gates
    BUF("Buffer", "BUF", ComponentCategory.GATES),
    NOT("NOT Gate", "NOT", ComponentCategory.GATES),
    AND("AND Gate", "AND", ComponentCategory.GATES, 2, 2, 8, true),
    NAND("NAND Gate", "NAND", ComponentCategory.GATES, 2, 2, 8, true),
    OR("OR Gate", "OR", ComponentCategory.GATES, 2, 2, 8, true),
    NOR("NOR Gate", "NOR", ComponentCategory.GATES, 2, 2, 8, true),
    XOR("XOR Gate", "XOR", ComponentCategory.GATES, 2, 2, 8, true),
    XNOR("XNOR Gate", "XNOR", ComponentCategory.GATES, 2, 2, 8, true),

    // Memory
    D_LATCH("D Latch", "D-L", ComponentCategory.MEMORY),
    SR_LATCH("SR Latch", "SR-L", ComponentCategory.MEMORY),
    D_FLIP_FLOP("D Flip-Flop", "DFF", ComponentCategory.MEMORY),
    SR_FLIP_FLOP("SR Flip-Flop", "SRFF", ComponentCategory.MEMORY),
    JK_FLIP_FLOP("JK Flip-Flop", "JKFF", ComponentCategory.MEMORY),
    T_FLIP_FLOP("T Flip-Flop", "TFF", ComponentCategory.MEMORY),

    // MSI
    MULTIPLEXER(
        "Multiplexer", "MUX", ComponentCategory.MSI,
        defaultSelectCount = 2, minSelectCount = 1, maxSelectCount = 3, configurableSelects = true
    ),
    DEMULTIPLEXER(
        "Demultiplexer", "DMUX", ComponentCategory.MSI,
        defaultSelectCount = 2, minSelectCount = 1, maxSelectCount = 3, configurableSelects = true
    ),
    ENCODER(
        "Encoder", "ENC", ComponentCategory.MSI,
        defaultSelectCount = 2, minSelectCount = 1, maxSelectCount = 3, configurableSelects = true
    ),
    DECODER(
        "Decoder", "DEC", ComponentCategory.MSI,
        defaultSelectCount = 2, minSelectCount = 1, maxSelectCount = 3, configurableSelects = true
    ),
    COMPARATOR("Comparator", "CMP", ComponentCategory.MSI, configurableBits = true),

    // Outputs / peripherals
    LED("LED", "LED", ComponentCategory.OUTPUTS),
    SEGMENT_DISPLAY(
        "7-Segment Display", "7SEG", ComponentCategory.OUTPUTS,
        defaultInputCount = 7, minInputCount = 7, maxInputCount = 16, configurableInputs = true
    ),
    BCD_DISPLAY("BCD Display", "BCD", ComponentCategory.OUTPUTS, 4, 4, 4),
    ASCII_DISPLAY("ASCII Display", "ASCII", ComponentCategory.OUTPUTS, 7, 7, 7),
    OSCILLOSCOPE("Oscilloscope", "SCOPE", ComponentCategory.OUTPUTS),
    OUTPUT_PIN("Output Pin", "OUT", ComponentCategory.OUTPUTS),

    // Labels
    LABEL("Text", "LABEL", ComponentCategory.LABELS),
    LABEL_HEADING("Heading", "H", ComponentCategory.LABELS),
    LABEL_NOTE("Note", "NOTE", ComponentCategory.LABELS),
    LABEL_BADGE("Badge", "BADGE", ComponentCategory.LABELS),
    LABEL_CODE("Code", "CODE", ComponentCategory.LABELS),

    // Packaged integrated circuits
    IC("Integrated Circuit", "IC", ComponentCategory.CHIPS),

    // Internal
    WIRE_NODE("Wire Node", "", ComponentCategory.OUTPUTS)
}

/** Port geometry layout hint used by the renderer and hit tester. */
data class PortSpec(
    val name: String,
    val group: String,
    val direction: PortDirection,
    val index: Int
)

data class Port(
    val id: String,
    val componentId: String,
    val name: String,
    val group: String,
    val direction: PortDirection,
    val index: Int
)

/**
 * A component instance. All mutable properties that affect geometry or simulation
 * live here so the circuit can be treated as an immutable snapshot.
 */
data class DigitalComponent(
    val id: String,
    val kind: ComponentKind,
    val label: String = kind.shortName,
    val position: Vec2 = Vec2(),
    val isActive: Boolean = false,
    val rotationSteps: Int = 0,
    val inputCount: Int = kind.defaultInputCount,
    val selectCount: Int = kind.defaultSelectCount,
    val bitWidth: Int = 4,
    val value: Int = 0,
    val colorHex: String? = null,
    val delayTicks: Int = 1,
    val paused: Boolean = false,
    val channels: Int = 1,
    val samples: Int = 64,
    val text: String = "",
    val icId: String? = null,
    val icName: String = "",
    val icInputLabels: List<String> = emptyList(),
    val icOutputLabels: List<String> = emptyList(),
    val icInputSides: List<ICPinSide> = emptyList(),
    val icOutputSides: List<ICPinSide> = emptyList(),
    val labelFont: LabelFont = LabelFont.SANS,
    val labelStyle: LabelStyle = LabelStyle.NORMAL,
    val labelWeight: LabelWeight = LabelWeight.SEMIBOLD,
    val labelBackground: Boolean = false,
    val labelBackgroundColorHex: String? = null,
    val labelWidth: Float = 0f,
    val labelHeight: Float = 0f
) {
    val normalizedRotation: Int get() = ((rotationSteps % 4) + 4) % 4
}

data class Wire(
    val id: String,
    val fromPortId: String,
    val toPortId: String,
    val colorHex: String? = null
)

/**
 * Immutable snapshot of a digital circuit graph.
 *
 * Wires are always stored output -> input. Inputs may only have a single driver
 * (fan-in is illegal) while outputs may fan out freely.
 */
data class DigitalCircuit(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Untitled Circuit",
    val components: Map<String, DigitalComponent> = emptyMap(),
    val ports: Map<String, Port> = emptyMap(),
    val wires: Map<String, Wire> = emptyMap()
) {
    fun getPort(portId: String): Port? = ports[portId]

    fun getPortsForComponent(componentId: String): List<Port> =
        ports.values.filter { it.componentId == componentId }.sortedWith(
            compareBy<Port> { it.direction.ordinal }.thenBy { it.index }
        )

    fun getInputPorts(componentId: String): List<Port> =
        ports.values
            .filter { it.componentId == componentId && it.direction == PortDirection.INPUT }
            .sortedBy { it.index }

    fun getOutputPorts(componentId: String): List<Port> =
        ports.values
            .filter { it.componentId == componentId && it.direction == PortDirection.OUTPUT }
            .sortedBy { it.index }

    fun getPortsByGroup(componentId: String, group: String): List<Port> =
        ports.values
            .filter { it.componentId == componentId && it.group == group && it.direction == PortDirection.INPUT }
            .sortedBy { it.index }

    fun getOutputsByGroup(componentId: String, group: String): List<Port> =
        ports.values
            .filter { it.componentId == componentId && it.group == group && it.direction == PortDirection.OUTPUT }
            .sortedBy { it.index }

    fun getWiresFromPort(portId: String): List<Wire> =
        wires.values.filter { it.fromPortId == portId }

    fun getWireToPort(portId: String): Wire? =
        wires.values.firstOrNull { it.toPortId == portId }

    fun getWiresForComponent(componentId: String): List<Wire> {
        val ids = ports.values.filter { it.componentId == componentId }.mapTo(mutableSetOf()) { it.id }
        return wires.values.filter { it.fromPortId in ids || it.toPortId in ids }
    }

    fun isInputOccupied(portId: String): Boolean = getWireToPort(portId) != null

    fun isPortCompatibleWith(portA: String, portB: String): Boolean {
        val a = ports[portA] ?: return false
        val b = ports[portB] ?: return false
        val (from, to) = when {
            a.direction == PortDirection.OUTPUT && b.direction == PortDirection.INPUT -> a to b
            b.direction == PortDirection.OUTPUT && a.direction == PortDirection.INPUT -> b to a
            else -> return false
        }
        return !isInputOccupied(to.id) && wires.values.none {
            it.fromPortId == from.id && it.toPortId == to.id
        }
    }

    fun addComponent(
        kind: ComponentKind,
        position: Vec2 = Vec2(),
        label: String = kind.shortName,
        isActive: Boolean = false,
        rotationSteps: Int = 0,
        inputCount: Int = kind.defaultInputCount,
        selectCount: Int = kind.defaultSelectCount,
        bitWidth: Int = 4,
        value: Int = 0,
        colorHex: String? = null,
        delayTicks: Int = 1,
        paused: Boolean = false,
        channels: Int = 1,
        samples: Int = 64,
        text: String = "",
        icId: String? = null,
        icName: String = "",
        icInputLabels: List<String> = emptyList(),
        icOutputLabels: List<String> = emptyList(),
        icInputSides: List<ICPinSide> = emptyList(),
        icOutputSides: List<ICPinSide> = emptyList(),
        labelFont: LabelFont = LabelCatalog.defaultFont(kind),
        labelStyle: LabelStyle = LabelCatalog.defaultStyle(kind),
        labelWeight: LabelWeight = LabelCatalog.defaultWeight(kind),
        labelBackground: Boolean = LabelCatalog.defaultBackground(kind),
        labelBackgroundColorHex: String? = LabelCatalog.defaultBackgroundColorHex(kind),
        labelWidth: Float = 0f,
        labelHeight: Float = 0f,
        id: String = UUID.randomUUID().toString()
    ): Pair<DigitalCircuit, DigitalComponent> {
        val component = DigitalComponent(
            id = id,
            kind = kind,
            label = label,
            position = position,
            isActive = isActive,
            rotationSteps = rotationSteps,
            inputCount = inputCount,
            selectCount = selectCount,
            bitWidth = bitWidth,
            value = value,
            colorHex = colorHex,
            delayTicks = delayTicks,
            paused = paused,
            channels = channels,
            samples = samples,
            text = if (text.isBlank() && kind.isLabelKind) LabelCatalog.defaultText(kind) else text,
            icId = icId,
            icName = icName,
            icInputLabels = icInputLabels,
            icOutputLabels = icOutputLabels,
            icInputSides = icInputSides,
            icOutputSides = icOutputSides,
            labelFont = if (kind.isLabelKind) labelFont else LabelFont.SANS,
            labelStyle = if (kind.isLabelKind) labelStyle else LabelStyle.NORMAL,
            labelWeight = if (kind.isLabelKind) labelWeight else LabelWeight.SEMIBOLD,
            labelBackground = kind.isLabelKind && labelBackground,
            labelBackgroundColorHex = if (kind.isLabelKind) labelBackgroundColorHex else null,
            labelWidth = if (kind.isLabelKind) labelWidth else 0f,
            labelHeight = if (kind.isLabelKind) labelHeight else 0f
        )
        val newPorts = ports + ComponentCatalog.buildPorts(component)
        return copy(
            components = components + (id to component),
            ports = newPorts
        ) to component
    }

    /** Places one instance of an IC template, preserving its external pin labels. */
    fun addICComponent(
        definition: ICDefinition,
        position: Vec2 = Vec2(),
        label: String = definition.name,
        rotationSteps: Int = 0,
        id: String = UUID.randomUUID().toString()
    ): Pair<DigitalCircuit, DigitalComponent> = addComponent(
        kind = ComponentKind.IC,
        position = position,
        label = label,
        rotationSteps = rotationSteps,
        icId = definition.id,
        icName = definition.name,
        icInputLabels = definition.inputs.map { it.name },
        icOutputLabels = definition.outputs.map { it.name },
        icInputSides = definition.inputs.map { it.side },
        icOutputSides = definition.outputs.map { it.side },
        id = id
    )

    fun updateComponent(component: DigitalComponent): DigitalCircuit {
        if (!components.containsKey(component.id)) return this
        val regeneratedPorts = ComponentCatalog.buildPorts(component)
        val mergedPorts = ports.filterValues { it.componentId != component.id } + regeneratedPorts

        val prunedWires = wires.filterValues { wire ->
            val from = mergedPorts[wire.fromPortId]
            val to = mergedPorts[wire.toPortId]
            from != null && to != null &&
                from.direction == PortDirection.OUTPUT &&
                to.direction == PortDirection.INPUT
        }

        // Configuration changes can never create duplicate drivers, but guard anyway.
        val seenInputs = mutableSetOf<String>()
        val validWires = prunedWires.filterValues { seenInputs.add(it.toPortId) }

        return copy(
            components = components + (component.id to component),
            ports = mergedPorts,
            wires = validWires
        )
    }

    fun removeComponent(componentId: String): DigitalCircuit {
        val compPortIds = ports.values.filter { it.componentId == componentId }.map { it.id }.toSet()
        return copy(
            components = components - componentId,
            ports = ports.filterKeys { it !in compPortIds },
            wires = wires.filterValues { it.fromPortId !in compPortIds && it.toPortId !in compPortIds }
        )
    }

    fun removeComponents(componentIds: Set<String>): DigitalCircuit {
        var result = this
        for (id in componentIds) result = result.removeComponent(id)
        return result
    }

    fun moveComponent(componentId: String, position: Vec2): DigitalCircuit {
        val comp = components[componentId] ?: return this
        return copy(components = components + (componentId to comp.copy(position = position)))
    }

    fun moveComponents(positions: Map<String, Vec2>): DigitalCircuit {
        if (positions.isEmpty()) return this
        var updated = components
        for ((id, pos) in positions) {
            val comp = updated[id] ?: continue
            updated = updated + (id to comp.copy(position = pos))
        }
        return copy(components = updated)
    }

    fun setComponentActive(componentId: String, active: Boolean): DigitalCircuit {
        val comp = components[componentId] ?: return this
        return copy(components = components + (componentId to comp.copy(isActive = active)))
    }

    fun toggleComponent(componentId: String): DigitalCircuit {
        val comp = components[componentId] ?: return this
        return setComponentActive(componentId, !comp.isActive)
    }

    fun rotateComponent(componentId: String, deltaSteps: Int = 1): DigitalCircuit {
        val comp = components[componentId] ?: return this
        return updateComponent(comp.copy(rotationSteps = ((comp.rotationSteps + deltaSteps) % 4 + 4) % 4))
    }

    /**
     * Connects a pair of ports. Accepts either ordering (out->in or in->out).
     * Invalid connections (fan-in, input-input, output-output, same component) are ignored.
     */
    fun connect(portAId: String, portBId: String): DigitalCircuit {
        if (!isPortCompatibleWith(portAId, portBId)) return this
        val a = ports.getValue(portAId)
        val b = ports.getValue(portBId)
        val from = if (a.direction == PortDirection.OUTPUT) a else b
        val to = if (a.direction == PortDirection.OUTPUT) b else a
        val wireId = UUID.randomUUID().toString()
        return copy(
            wires = wires + (wireId to Wire(wireId, from.id, to.id))
        )
    }

    fun canConnect(portAId: String, portBId: String): Boolean = isPortCompatibleWith(portAId, portBId)

    fun disconnectWire(wireId: String): DigitalCircuit = copy(wires = wires - wireId)

    /**
     * Removes the given wires and cleans up any split junctions that are left dangling.
     * A junction only makes sense while it bridges two wire segments; removing one
     * segment therefore removes the orphaned stub as well, producing a clean cut.
     */
    fun cutWires(wireIds: Set<String>): DigitalCircuit {
        if (wireIds.isEmpty()) return this
        var result = this
        for (id in wireIds) result = result.disconnectWire(id)

        var changed = true
        while (changed) {
            changed = false
            val danglingNodeIds = result.components.values
                .filter { it.kind == ComponentKind.WIRE_NODE }
                .filter { node ->
                    val nodePortIds = result.ports.values
                        .filter { it.componentId == node.id }
                        .mapTo(mutableSetOf()) { it.id }
                    result.wires.values.count {
                        it.fromPortId in nodePortIds || it.toPortId in nodePortIds
                    } < 2
                }
                .map { it.id }
                .toSet()
            if (danglingNodeIds.isNotEmpty()) {
                result = result.removeComponents(danglingNodeIds)
                changed = true
            }
        }
        return result
    }

    fun disconnectPort(portId: String): DigitalCircuit {
        val port = ports[portId] ?: return this
        return if (port.direction == PortDirection.INPUT) {
            copy(wires = wires.filterValues { it.toPortId != portId })
        } else {
            copy(wires = wires.filterValues { it.fromPortId != portId })
        }
    }

    fun setWireColor(wireId: String, colorHex: String?): DigitalCircuit {
        val wire = wires[wireId] ?: return this
        return copy(wires = wires + (wireId to wire.copy(colorHex = colorHex)))
    }

    /**
     * Splits a wire into `source -> DigitalNode -> destination`. The returned node can
     * then be dragged freely while preserving signal connectivity.
     */
    fun splitWire(wireId: String, at: Vec2): Pair<DigitalCircuit, DigitalComponent>? {
        val wire = wires[wireId] ?: return null
        val from = ports[wire.fromPortId] ?: return null
        val to = ports[wire.toPortId] ?: return null
        if (from.direction != PortDirection.OUTPUT || to.direction != PortDirection.INPUT) return null

        val withoutWire = disconnectWire(wireId)
        val (withNode, node) = withoutWire.addComponent(
            kind = ComponentKind.WIRE_NODE,
            position = at,
            label = ""
        )
        val nodeIn = withNode.getInputPorts(node.id).firstOrNull() ?: return null
        val nodeOut = withNode.getOutputPorts(node.id).firstOrNull() ?: return null

        val connected = withNode
            .connect(from.id, nodeIn.id)
            .connect(nodeOut.id, to.id)
        if (connected.getWireToPort(nodeIn.id) == null || connected.getWireToPort(to.id) == null) {
            // Extremely defensive: restore the original wire rather than corrupt the graph.
            return null
        }
        return connected to node
    }

    /**
     * Creates copies of the selected components and any wires that live entirely inside
     * the selection. Returns the new circuit and the created component ids.
     */
    fun duplicateComponents(
        componentIds: Set<String>,
        offset: Vec2 = Vec2(0.5f, 0.5f)
    ): Pair<DigitalCircuit, Set<String>> {
        if (componentIds.isEmpty()) return this to emptySet()

        val selected = components.filterKeys { it in componentIds }
        if (selected.isEmpty()) return this to emptySet()

        var result = this
        val componentMap = mutableMapOf<String, DigitalComponent>()
        val newIds = mutableSetOf<String>()
        val portIdMap = mutableMapOf<String, String>()

        for ((oldId, oldComp) in selected) {
            val newId = UUID.randomUUID().toString()
            val copy = oldComp.copy(
                id = newId,
                position = oldComp.position + offset
            )
            result = result.copy(
                components = result.components + (newId to copy),
                ports = result.ports + ComponentCatalog.buildPorts(copy)
            )
            componentMap[oldId] = copy
            newIds += newId
        }

        for ((oldId, newComp) in componentMap) {
            val oldPorts = ports.values.filter { it.componentId == oldId }
            val newPorts = result.ports.values.filter { it.componentId == newComp.id }
            for (oldPort in oldPorts) {
                val match = newPorts.firstOrNull {
                    it.direction == oldPort.direction && it.index == oldPort.index
                }
                if (match != null) portIdMap[oldPort.id] = match.id
            }
        }

        val selectedPortIds = ports.values.filter { it.componentId in componentIds }.mapTo(mutableSetOf()) { it.id }
        for (wire in wires.values) {
            if (wire.fromPortId !in selectedPortIds || wire.toPortId !in selectedPortIds) continue
            val newFrom = portIdMap[wire.fromPortId] ?: continue
            val newTo = portIdMap[wire.toPortId] ?: continue
            val newWireId = UUID.randomUUID().toString()
            result = result.copy(
                wires = result.wires + (
                    newWireId to Wire(newWireId, newFrom, newTo, wire.colorHex)
                    )
            )
        }

        return result to newIds
    }

    fun isEmpty(): Boolean = components.isEmpty()

    companion object {
        fun snapStep(comp: DigitalComponent): Float = when (comp.kind) {
            ComponentKind.WIRE_NODE -> 0.25f
            else -> 0.5f
        }

        fun nearlyEqual(a: Float, b: Float, epsilon: Float = 0.001f): Boolean = abs(a - b) <= epsilon
    }
}
