package com.gatelab.core.circuit

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * World-space geometry for every component kind, mirroring the port/stem layout of
 * GateLab' assemblers. Components are anchored at their center so rotation is exact.
 */
object ComponentGeometry {

    const val PORT_STEM_LENGTH = 0.5f
    const val WIRE_CONTROL_DISTANCE = 0.7f
    const val GATE_INPUT_SPACING = 0.5f

    data class PortAnchor(val origin: Vec2, val target: Vec2, val direction: Vec2)

    data class SnapGuide(val vertical: Boolean, val position: Float)

    data class SnapResult(
        val positions: Map<String, Vec2>,
        val guides: List<SnapGuide>
    )

    fun size(component: DigitalComponent): Vec2 {
        val kind = component.kind
        val n = ComponentCatalog.effectiveInputCount(component)
        // Keep gate inputs at least 0.5 world units apart (matches GateLab'
        // ConstantSpacing) so pin stems and wires never crowd each other.
        val gateHeight = max(1.0f, (n - 1) * GATE_INPUT_SPACING + 0.5f)
        return when (kind) {
            ComponentKind.SWITCH -> Vec2(1.24f, 1.54f)
            ComponentKind.BUTTON -> Vec2(1.0f, 1.0f)
            ComponentKind.CLOCK -> Vec2(1.2f, 0.84f)
            ComponentKind.CONSTANT_HIGH, ComponentKind.CONSTANT_LOW -> Vec2(0.9f, 0.9f)
            ComponentKind.CONSTANT_NUMBER -> Vec2(1.2f, 1.2f)
            ComponentKind.INPUT_PIN, ComponentKind.OUTPUT_PIN -> Vec2(1.1f, 0.75f)

            ComponentKind.IC -> ICPinLayout.bodySize(
                inputLabels = component.icInputLabels,
                outputLabels = component.icOutputLabels,
                inputSides = component.icInputSides,
                outputSides = component.icOutputSides
            )

            ComponentKind.BUF, ComponentKind.NOT,
            ComponentKind.AND, ComponentKind.NAND -> Vec2(1.0f, gateHeight)

            ComponentKind.OR, ComponentKind.NOR,
            ComponentKind.XOR, ComponentKind.XNOR -> Vec2(1.2f, gateHeight)

            ComponentKind.D_LATCH, ComponentKind.SR_LATCH -> {
                val inputs = ComponentCatalog.portSpecs(component).count { it.direction == PortDirection.INPUT }
                Vec2(1.7f, max(1.8f, inputs * 0.34f + 0.5f))
            }

            ComponentKind.D_FLIP_FLOP, ComponentKind.SR_FLIP_FLOP,
            ComponentKind.JK_FLIP_FLOP, ComponentKind.T_FLIP_FLOP -> {
                val inputs = ComponentCatalog.portSpecs(component).count { it.direction == PortDirection.INPUT }
                Vec2(1.8f, max(2.1f, inputs * 0.30f + 0.6f))
            }

            ComponentKind.MULTIPLEXER -> {
                val selects = ComponentCatalog.effectiveSelectCount(component)
                val dataInputs = 1 shl selects
                Vec2(1.8f, max(2.2f, max(dataInputs, selects) * 0.30f + 0.6f))
            }

            ComponentKind.DEMULTIPLEXER -> {
                val selects = ComponentCatalog.effectiveSelectCount(component)
                val outputs = 1 shl selects
                Vec2(1.9f, max(2.2f, max(outputs, selects) * 0.30f + 0.6f))
            }

            ComponentKind.ENCODER, ComponentKind.DECODER -> {
                val n = ComponentCatalog.effectiveSelectCount(component)
                val ports = max(1 shl n, n)
                Vec2(1.8f, max(2.0f, ports * 0.28f + 0.6f))
            }

            ComponentKind.COMPARATOR -> {
                val bits = ComponentCatalog.effectiveBitWidth(component)
                Vec2(1.9f, max(2.2f, bits * 2 * 0.28f + 0.6f))
            }

            ComponentKind.LED -> Vec2(1.0f, 1.0f)
            ComponentKind.SEGMENT_DISPLAY -> Vec2(2.4f, 3.4f)
            ComponentKind.BCD_DISPLAY -> Vec2(1.6f, 2.2f)
            ComponentKind.ASCII_DISPLAY -> Vec2(2.4f, 2.0f)
            ComponentKind.OSCILLOSCOPE -> Vec2(3.2f, 2.0f)
            ComponentKind.LABEL, ComponentKind.LABEL_HEADING, ComponentKind.LABEL_NOTE,
            ComponentKind.LABEL_BADGE, ComponentKind.LABEL_CODE -> LabelCatalog.effectiveSize(component)
            ComponentKind.WIRE_NODE -> Vec2(0.28f, 0.28f)
        }
    }

    /** Body tip/bubble offsets for gate output stems. */
    fun gateOutputLocalX(component: DigitalComponent): Float {
        val halfWidth = size(component).x / 2f
        val inverted = component.kind in setOf(
            ComponentKind.NOT, ComponentKind.NAND, ComponentKind.NOR, ComponentKind.XNOR
        )
        return if (inverted) halfWidth + 0.18f else halfWidth
    }

    fun inversionBubble(component: DigitalComponent): Triple<Vec2, Float, Boolean>? {
        val inverted = component.kind in setOf(
            ComponentKind.NOT, ComponentKind.NAND, ComponentKind.NOR, ComponentKind.XNOR
        )
        if (!inverted) return null
        val halfWidth = size(component).x / 2f
        return Triple(Vec2(halfWidth + 0.09f, 0f), 0.09f, true)
    }

    /** Quadratic back-edge x for OR-style gates, matching GateLab' QuadCurveAtPos. */
    fun orBackX(component: DigitalComponent, localY: Float): Float {
        val h = size(component).y
        val w = h * 0.94f
        val safeY = localY.coerceIn(-w / 2f, w / 2f)
        // Derived from QuadCurve(p1=(-0.55,-W/2), p2=(-0.55,W/2), c=(-0.15,0)).
        return -0.8f * safeY * safeY / (w * w) - 0.35f
    }

    fun localPortAnchor(component: DigitalComponent, port: Port): PortAnchor {
        val size = size(component)
        val halfW = size.x / 2f
        val halfH = size.y / 2f
        val kind = component.kind
        val isInput = port.direction == PortDirection.INPUT
        val stem = PORT_STEM_LENGTH

        fun left(y: Float, originX: Float = -halfW): PortAnchor =
            PortAnchor(Vec2(originX, y), Vec2(originX - stem, y), Vec2(-1f, 0f))

        fun right(y: Float = 0f, originX: Float = halfW): PortAnchor =
            PortAnchor(Vec2(originX, y), Vec2(originX + stem, y), Vec2(1f, 0f))

        fun bottom(x: Float): PortAnchor =
            PortAnchor(Vec2(x, halfH), Vec2(x, halfH + stem), Vec2(0f, 1f))

        if (kind == ComponentKind.WIRE_NODE) {
            return if (isInput) {
                PortAnchor(Vec2(-0.02f, 0f), Vec2(-0.14f, 0f), Vec2(-1f, 0f))
            } else {
                PortAnchor(Vec2(0.02f, 0f), Vec2(0.14f, 0f), Vec2(1f, 0f))
            }
        }

        if (kind.isLabelKind) {
            return left(0f)
        }

        // Gates
        if (kind in ComponentCatalog.gateKinds) {
            if (isInput) {
                val total = max(1, ComponentCatalog.effectiveInputCount(component).let {
                    if (kind == ComponentKind.BUF || kind == ComponentKind.NOT) 1 else it
                })
                val y = if (total == 1) 0f else (port.index - (total - 1) / 2f) * GATE_INPUT_SPACING
                if (kind in setOf(ComponentKind.OR, ComponentKind.NOR, ComponentKind.XOR, ComponentKind.XNOR)) {
                    val x = orBackX(component, y) - 0.005f
                    return PortAnchor(Vec2(x, y), Vec2(x - stem, y), Vec2(-1f, 0f))
                }
                val x = if (kind == ComponentKind.BUF || kind == ComponentKind.NOT) -0.48f else -halfW
                return PortAnchor(Vec2(x, y), Vec2(x - stem, y), Vec2(-1f, 0f))
            }
            val x = gateOutputLocalX(component)
            return PortAnchor(Vec2(x, 0f), Vec2(x + stem, 0f), Vec2(1f, 0f))
        }

        // Simple inputs / outputs
        return when (kind) {
            ComponentKind.SWITCH, ComponentKind.BUTTON, ComponentKind.CLOCK,
            ComponentKind.CONSTANT_HIGH, ComponentKind.CONSTANT_LOW,
            ComponentKind.INPUT_PIN -> right()

            ComponentKind.OUTPUT_PIN -> left(0f)

            ComponentKind.IC -> {
                val pin = ICPinLayout.pins(
                    inputLabels = component.icInputLabels,
                    outputLabels = component.icOutputLabels,
                    inputSides = component.icInputSides,
                    outputSides = component.icOutputSides
                ).firstOrNull { it.direction == port.direction && it.index == port.index }
                pin?.anchor ?: if (isInput) left(0f) else right()
            }

            ComponentKind.CONSTANT_NUMBER -> {
                val outputs = ComponentCatalog.portSpecs(component).filter {
                    it.direction == PortDirection.OUTPUT
                }
                val index = outputs.indexOfFirst { it.index == port.index }
                right(spreadY(index, outputs.size, halfH))
            }

            ComponentKind.LED -> {
                if (isInput) {
                    PortAnchor(Vec2(0f, halfH), Vec2(0f, halfH + stem), Vec2(0f, 1f))
                } else {
                    right()
                }
            }

            ComponentKind.D_LATCH, ComponentKind.SR_LATCH -> {
                val inputs = ComponentCatalog.portSpecs(component).filter { it.direction == PortDirection.INPUT }
                val outputs = ComponentCatalog.portSpecs(component).filter { it.direction == PortDirection.OUTPUT }
                if (isInput) {
                    val idx = inputs.indexOfFirst { it.index == port.index }
                    left(spreadY(idx, inputs.size, halfH))
                } else {
                    val idx = outputs.indexOfFirst { it.index == port.index }
                    right(spreadY(idx, outputs.size, halfH))
                }
            }

            ComponentKind.D_FLIP_FLOP, ComponentKind.SR_FLIP_FLOP,
            ComponentKind.JK_FLIP_FLOP, ComponentKind.T_FLIP_FLOP -> {
                val inputs = ComponentCatalog.portSpecs(component).filter { it.direction == PortDirection.INPUT }
                val outputs = ComponentCatalog.portSpecs(component).filter { it.direction == PortDirection.OUTPUT }
                if (isInput) {
                    val idx = inputs.indexOfFirst { it.index == port.index }
                    left(spreadY(idx, inputs.size, halfH))
                } else {
                    val idx = outputs.indexOfFirst { it.index == port.index }
                    right(spreadY(idx, outputs.size, halfH))
                }
            }

            ComponentKind.MULTIPLEXER -> {
                val selects = ComponentCatalog.effectiveSelectCount(component)
                val dataCount = 1 shl selects
                val inputPorts = ComponentCatalog.portSpecs(component).filter { it.direction == PortDirection.INPUT }
                if (isInput) {
                    val spec = inputPorts.firstOrNull { it.index == port.index }
                    if (spec?.group == "selects") {
                        val selectIdx = inputPorts.filter { it.group == "selects" }.indexOfFirst { it.index == port.index }
                        bottom(spreadX(selectIdx, selects, halfW * 0.72f))
                    } else {
                        val dataIdx = inputPorts.filter { it.group == "inputs" }.indexOfFirst { it.index == port.index }
                        left(spreadY(dataIdx, dataCount, halfH * 0.86f))
                    }
                } else {
                    right()
                }
            }

            ComponentKind.DEMULTIPLEXER -> {
                val selects = ComponentCatalog.effectiveSelectCount(component)
                val outputCount = 1 shl selects
                val inputPorts = ComponentCatalog.portSpecs(component).filter { it.direction == PortDirection.INPUT }
                val outputPorts = ComponentCatalog.portSpecs(component).filter { it.direction == PortDirection.OUTPUT }
                if (isInput) {
                    val spec = inputPorts.firstOrNull { it.index == port.index }
                    if (spec?.group == "selects") {
                        val selectIdx = inputPorts.filter { it.group == "selects" }.indexOfFirst { it.index == port.index }
                        bottom(spreadX(selectIdx, selects, halfW * 0.72f))
                    } else {
                        left(0f)
                    }
                } else {
                    val idx = outputPorts.indexOfFirst { it.index == port.index }
                    right(spreadY(idx, outputCount, halfH * 0.86f))
                }
            }

            ComponentKind.ENCODER -> {
                val inputPorts = ComponentCatalog.portSpecs(component).filter { it.direction == PortDirection.INPUT }
                val outputPorts = ComponentCatalog.portSpecs(component).filter { it.direction == PortDirection.OUTPUT }
                if (isInput) {
                    left(spreadY(inputPorts.indexOfFirst { it.index == port.index }, inputPorts.size, halfH * 0.86f))
                } else {
                    right(spreadY(outputPorts.indexOfFirst { it.index == port.index }, outputPorts.size, halfH * 0.72f))
                }
            }

            ComponentKind.DECODER -> {
                val inputPorts = ComponentCatalog.portSpecs(component).filter { it.direction == PortDirection.INPUT }
                val outputPorts = ComponentCatalog.portSpecs(component).filter { it.direction == PortDirection.OUTPUT }
                if (isInput) {
                    left(spreadY(inputPorts.indexOfFirst { it.index == port.index }, inputPorts.size, halfH * 0.72f))
                } else {
                    right(spreadY(outputPorts.indexOfFirst { it.index == port.index }, outputPorts.size, halfH * 0.86f))
                }
            }

            ComponentKind.COMPARATOR -> {
                val bits = ComponentCatalog.effectiveBitWidth(component)
                val inputPorts = ComponentCatalog.portSpecs(component).filter { it.direction == PortDirection.INPUT }
                val outputPorts = ComponentCatalog.portSpecs(component).filter { it.direction == PortDirection.OUTPUT }
                if (isInput) {
                    val spec = inputPorts.firstOrNull { it.index == port.index }
                    val groupPorts = inputPorts.filter { it.group == spec?.group }
                    val idx = groupPorts.indexOfFirst { it.index == port.index }
                    val groupOffset = if (spec?.group == "inputsB") halfH * 0.42f else -halfH * 0.42f
                    left(groupOffset + spreadY(idx, bits, halfH * 0.38f))
                } else {
                    val idx = outputPorts.indexOfFirst { it.index == port.index }
                    right(spreadY(idx, 3, halfH * 0.62f))
                }
            }

            ComponentKind.SEGMENT_DISPLAY, ComponentKind.BCD_DISPLAY,
            ComponentKind.ASCII_DISPLAY, ComponentKind.OSCILLOSCOPE -> {
                val inputPorts = ComponentCatalog.portSpecs(component).filter { it.direction == PortDirection.INPUT }
                if (isInput) {
                    val idx = inputPorts.indexOfFirst { it.index == port.index }
                    left(spreadY(idx, inputPorts.size, halfH * 0.82f))
                } else {
                    right()
                }
            }

            else -> if (isInput) left(0f) else right()
        }
    }

    fun worldPortAnchor(component: DigitalComponent, port: Port): PortAnchor {
        val local = localPortAnchor(component, port)
        return PortAnchor(
            origin = component.position + local.origin.rotate90(component.normalizedRotation),
            target = component.position + local.target.rotate90(component.normalizedRotation),
            direction = local.direction.rotate90(component.normalizedRotation)
        )
    }

    fun portOriginWorld(circuit: DigitalCircuit, portId: String): Vec2? {
        val port = circuit.ports[portId] ?: return null
        val comp = circuit.components[port.componentId] ?: return null
        return worldPortAnchor(comp, port).origin
    }

    fun portTargetWorld(circuit: DigitalCircuit, portId: String): Vec2? {
        val port = circuit.ports[portId] ?: return null
        val comp = circuit.components[port.componentId] ?: return null
        return worldPortAnchor(comp, port).target
    }

    fun portDirectionWorld(circuit: DigitalCircuit, portId: String): Vec2? {
        val port = circuit.ports[portId] ?: return null
        val comp = circuit.components[port.componentId] ?: return null
        return worldPortAnchor(comp, port).direction
    }

    fun toLocal(component: DigitalComponent, world: Vec2): Vec2 =
        (world - component.position).rotate90(4 - component.normalizedRotation)

    fun toWorld(component: DigitalComponent, local: Vec2): Vec2 =
        component.position + local.rotate90(component.normalizedRotation)

    fun contains(component: DigitalComponent, world: Vec2, padding: Float = 0.04f): Boolean {
        if (component.kind == ComponentKind.WIRE_NODE) {
            return world.distanceTo(component.position) <= 0.26f
        }
        val local = toLocal(component, world)
        val half = size(component)
        return abs(local.x) <= half.x / 2f + padding && abs(local.y) <= half.y / 2f + padding
    }

    fun bounds(component: DigitalComponent, padding: Float = 0f): Bounds {
        val half = size(component) / 2f
        val corners = listOf(
            Vec2(-half.x, -half.y),
            Vec2(half.x, -half.y),
            Vec2(half.x, half.y),
            Vec2(-half.x, half.y)
        ).map { toWorld(component, it) }
        return Bounds(
            corners.minOf { it.x } - padding,
            corners.minOf { it.y } - padding,
            corners.maxOf { it.x } + padding,
            corners.maxOf { it.y } + padding
        )
    }

    fun circuitBounds(circuit: DigitalCircuit, padding: Float = 0.6f): Bounds? {
        if (circuit.components.isEmpty()) return null
        var result: Bounds? = null
        for (comp in circuit.components.values) {
            val b = bounds(comp, padding)
            result = result?.union(b) ?: b
        }
        return result
    }

    fun displaysPortLabel(component: DigitalComponent): Boolean = when (component.kind) {
        ComponentKind.D_LATCH, ComponentKind.SR_LATCH,
        ComponentKind.D_FLIP_FLOP, ComponentKind.SR_FLIP_FLOP,
        ComponentKind.JK_FLIP_FLOP, ComponentKind.T_FLIP_FLOP,
        ComponentKind.MULTIPLEXER, ComponentKind.DEMULTIPLEXER,
        ComponentKind.ENCODER, ComponentKind.DECODER,
        ComponentKind.COMPARATOR, ComponentKind.SEGMENT_DISPLAY,
        ComponentKind.BCD_DISPLAY, ComponentKind.ASCII_DISPLAY,
        ComponentKind.OSCILLOSCOPE, ComponentKind.IC -> true
        else -> false
    }

    /**
     * Applies grid + connection snapping to a group move and returns alignment guides.
     * The whole group moves rigidly; alignment is chosen from the most constrained axis.
     */
    fun snapMove(
        circuit: DigitalCircuit,
        movingIds: Set<String>,
        proposed: Map<String, Vec2>,
        gridStep: Float = 0.5f,
        connectionThreshold: Float = 0.2f,
        snapToGrid: Boolean = true,
        snapToConnections: Boolean = true
    ): SnapResult {
        val positions = proposed.toMutableMap()
        if (positions.isEmpty()) return SnapResult(positions, emptyList())

        val firstId = movingIds.firstOrNull { positions.containsKey(it) } ?: positions.keys.first()
        val firstPos = positions.getValue(firstId)

        var delta = Vec2.Zero
        if (snapToGrid) {
            val comp = circuit.components[firstId]
            val step = comp?.let { DigitalCircuit.snapStep(it) } ?: gridStep
            delta = firstPos.snapped(step) - firstPos
        }

        val guides = mutableListOf<SnapGuide>()
        if (snapToConnections && circuit.components.isNotEmpty()) {
            val movingPortTargets = mutableListOf<Vec2>()
            for (id in movingIds) {
                val comp = circuit.components[id] ?: continue
                val pos = (positions[id] ?: comp.position) + delta
                for (port in circuit.ports.values.filter { it.componentId == id }) {
                    val anchor = localPortAnchor(comp, port)
                    movingPortTargets += pos + anchor.target.rotate90(comp.normalizedRotation)
                }
            }
            val stationaryTargets = mutableListOf<Vec2>()
            for (comp in circuit.components.values) {
                if (comp.id in movingIds) continue
                for (port in circuit.ports.values.filter { it.componentId == comp.id }) {
                    stationaryTargets += worldPortAnchor(comp, port).target
                }
            }

            var bestDx = 0f
            var bestDy = 0f
            var bestDist = connectionThreshold + 1f
            var guideX: Float? = null
            var guideY: Float? = null
            for (moving in movingPortTargets) {
                for (stationary in stationaryTargets) {
                    val dx = stationary.x - moving.x
                    val dy = stationary.y - moving.y
                    if (abs(dx) <= connectionThreshold && abs(dy) <= connectionThreshold) {
                        val dist = abs(dx) + abs(dy)
                        if (dist < bestDist) {
                            bestDist = dist
                            bestDx = if (abs(dx) <= connectionThreshold) dx else 0f
                            bestDy = if (abs(dy) <= connectionThreshold) dy else 0f
                            guideX = if (bestDx != 0f) stationary.x else null
                            guideY = if (bestDy != 0f) stationary.y else null
                        }
                    }
                }
            }
            if (bestDx != 0f || bestDy != 0f) {
                delta += Vec2(bestDx, bestDy)
                guideX?.let { guides += SnapGuide(vertical = true, position = it) }
                guideY?.let { guides += SnapGuide(vertical = false, position = it) }
            }
        }

        if (delta != Vec2.Zero) {
            for ((id, pos) in positions) positions[id] = pos + delta
        }
        return SnapResult(positions, guides)
    }

    private fun spreadY(index: Int, total: Int, halfHeight: Float): Float {
        if (total <= 1) return 0f
        val usable = min(halfHeight * 1.35f, (total - 1) * 0.30f) / 2f
        return if (usable <= 0f) 0f else -usable + (2f * usable) * index / (total - 1)
    }

    private fun spreadX(index: Int, total: Int, halfWidth: Float): Float {
        if (total <= 1) return 0f
        return -halfWidth + (2f * halfWidth) * index / (total - 1)
    }
}
