package com.gatelab.android.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.gatelab.android.ui.render.ComponentRenderer
import com.gatelab.android.ui.render.GridRenderer
import com.gatelab.android.ui.render.WireRenderer
import com.gatelab.android.ui.theme.AppSettings
import com.gatelab.android.ui.theme.CircuitColors
import com.gatelab.core.circuit.Bounds
import com.gatelab.core.circuit.ComponentGeometry
import com.gatelab.core.circuit.DigitalCircuit
import com.gatelab.core.circuit.DigitalComponent
import com.gatelab.core.circuit.LabelCatalog
import com.gatelab.core.circuit.Port
import com.gatelab.core.circuit.PortDirection
import com.gatelab.core.circuit.Signal
import com.gatelab.core.circuit.Vec2
import com.gatelab.core.circuit.Wire
import com.gatelab.core.circuit.WireGeometry
import com.gatelab.core.circuit.isLabelKind
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private data class WireDragPreview(
    val fromPortId: String,
    val freeWorld: Vec2,
    val targetPortId: String?
)

private sealed interface GestureMode {
    data class PortPress(val port: Port) : GestureMode
    data class ComponentPress(val component: DigitalComponent) : GestureMode
    data class WirePress(val wire: Wire) : GestureMode
    data class LabelResize(val component: DigitalComponent) : GestureMode
    data object CutPress : GestureMode
    data object CanvasPress : GestureMode
}

/**
 * The schematic canvas. One `awaitEachGesture` loop handles every interaction so
 * panning, pinch zoom, component drags, wire drags and box selection never fight each
 * other for pointer input.
 */
@Composable
fun CircuitCanvas(
    uiState: CircuitUiState,
    onViewportChanged: (Viewport) -> Unit,
    onCanvasSizeChanged: (Float, Float) -> Unit,
    onSelectComponent: (String, Boolean) -> Unit,
    onToggleSwitch: (String) -> Unit,
    onButtonPressed: (String, Boolean) -> Unit,
    onSelectWire: (String) -> Unit,
    onPortTapped: (String) -> Unit,
    onConnectPorts: (String, String) -> Unit,
    onSplitWire: (String, Vec2) -> String?,
    onCutWires: (Set<String>) -> Unit,
    onBeginLiveEdit: () -> Unit,
    onMoveLive: (Map<String, Vec2>) -> Unit,
    onResizeLabelLive: (String, Vec2, Float, Float) -> Unit,
    onCommitLiveEdit: (String) -> Unit,
    onCancelLiveEdit: () -> Unit,
    onSelectInBounds: (Bounds) -> Unit,
    onTapEmpty: () -> Unit
) {
    val latestState = rememberUpdatedState(uiState)
    val viewportState = remember { mutableStateOf(uiState.viewport) }
    val textMeasurer = rememberTextMeasurer()
    val hapticFeedback = rememberUpdatedState(LocalHapticFeedback.current)
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    var previewState by remember { mutableStateOf<WireDragPreview?>(null) }
    var snapTargetId by remember { mutableStateOf<String?>(null) }
    var guides by remember { mutableStateOf<List<ComponentGeometry.SnapGuide>>(emptyList()) }
    var marquee by remember { mutableStateOf<Pair<Offset, Offset>?>(null) }

    LaunchedEffect(uiState.fitRequest, canvasSize) {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return@LaunchedEffect
        val width = canvasSize.width.toFloat()
        val height = canvasSize.height.toFloat()
        val bounds = ComponentGeometry.circuitBounds(uiState.circuit, padding = 0.8f)
        val viewport = if (bounds == null) {
            Viewport(Offset(width / 2f, height / 2f), 64f)
        } else {
            val scale = min(
                width / (bounds.width + 2.4f),
                height / (bounds.height + 2.4f)
            ).coerceIn(22f, 150f) * 0.94f
            Viewport(
                pan = Offset(
                    width / 2f - bounds.center.x * scale,
                    height / 2f - bounds.center.y * scale
                ),
                scale = scale
            )
        }
        viewportState.value = viewport
        onViewportChanged(viewport)
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(CircuitColors.CanvasBackground)
            .onSizeChanged {
                canvasSize = it
                onCanvasSizeChanged(it.width.toFloat(), it.height.toFloat())
            }
            .pointerInput(Unit) {
                val portHitPx = 15.dp.toPx()
                val wireHitPx = 16.dp.toPx()
                val bodyPaddingPx = 5.dp.toPx()
                val cutHitPx = 24.dp.toPx()

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startScreen = down.position
                    var lastScreen = startScreen
                    val state0 = latestState.value
                    val viewport0 = viewportState.value
                    val startWorld = viewport0.toWorld(startScreen)
                    val touchSlop = viewConfiguration.touchSlop

                    // Keep touch targets roughly constant on screen instead of growing or
                    // shrinking with the zoom level.
                    val portRadius = (portHitPx / viewport0.scale).coerceIn(0.28f, 0.45f)
                    val wireRadius = (wireHitPx / viewport0.scale).coerceIn(0.16f, 0.50f)
                    val componentPadding = (bodyPaddingPx / viewport0.scale).coerceIn(0.04f, 0.18f)
                    val cutRadius = (cutHitPx / viewport0.scale).coerceIn(0.22f, 0.80f)

                    // A selected annotation label gets a corner handle for resizing.
                    val selectedLabel = state0.singleSelectedComponent
                        ?.takeIf { it.kind.isLabelKind && !state0.cutWireMode }
                    val resizeHandleScreen = selectedLabel?.let { label ->
                        val labelSize = ComponentGeometry.size(label)
                        viewport0.toScreen(
                            ComponentGeometry.toWorld(label, Vec2(labelSize.x / 2f, labelSize.y / 2f))
                        )
                    }
                    val resizeHit = resizeHandleScreen != null &&
                        (startScreen - resizeHandleScreen).getDistance() <= 26.dp.toPx()

                    // A press on the body always moves/selects; only presses outside the
                    // body can grab a port or a wire. This keeps small gates draggable.
                    val componentHit = findComponentAt(state0.circuit, startWorld, componentPadding)
                    val portHit = if (componentHit == null) {
                        findPortAt(state0.circuit, startWorld, portRadius)
                    } else {
                        null
                    }
                    val wireHit = if (componentHit == null && portHit == null) {
                        findWireAt(state0.circuit, startWorld, wireRadius)
                    } else {
                        null
                    }
                    val cutHit = if (state0.cutWireMode) {
                        findWireAt(state0.circuit, startWorld, cutRadius)
                    } else {
                        null
                    }

                    val mode: GestureMode = when {
                        state0.cutWireMode -> GestureMode.CutPress
                        resizeHit -> GestureMode.LabelResize(selectedLabel!!)
                        componentHit != null -> GestureMode.ComponentPress(componentHit)
                        portHit != null -> GestureMode.PortPress(portHit)
                        wireHit != null -> GestureMode.WirePress(wireHit)
                        else -> GestureMode.CanvasPress
                    }

                    val cutIds = mutableSetOf<String>()
                    if (state0.cutWireMode && cutHit != null) cutIds += cutHit.id
                    var lastCutScreen = startScreen

                    var movingIds: Set<String> = emptySet()
                    var startPositions: Map<String, Vec2> = emptyMap()
                    if (mode is GestureMode.ComponentPress) {
                        val selected = state0.selectedComponentIds
                        movingIds = if (mode.component.id in selected) selected else setOf(mode.component.id)
                        startPositions = movingIds.mapNotNull { id ->
                            state0.circuit.components[id]?.let { id to it.position }
                        }.toMap()
                        if (mode.component.id !in selected) {
                            onSelectComponent(mode.component.id, false)
                        }
                        if (mode.component.kind == com.gatelab.core.circuit.ComponentKind.BUTTON) {
                            onButtonPressed(mode.component.id, true)
                        }
                    }

                    var resizeAnchorWorld = Vec2.Zero
                    var resizeRotation = 0
                    var resizeStartWidth = 0f
                    var resizeStartHeight = 0f
                    var resizeStartLocal = Vec2.Zero
                    if (mode is GestureMode.LabelResize) {
                        val labelSize = ComponentGeometry.size(mode.component)
                        resizeRotation = mode.component.normalizedRotation
                        resizeStartWidth = labelSize.x
                        resizeStartHeight = labelSize.y
                        resizeAnchorWorld = ComponentGeometry.toWorld(
                            mode.component,
                            Vec2(-labelSize.x / 2f, -labelSize.y / 2f)
                        )
                        resizeStartLocal = (startWorld - resizeAnchorWorld)
                            .rotate90(4 - resizeRotation)
                    }

                    var transforming = false
                    var previousPointers: Map<PointerId, Offset> = emptyMap()
                    var maxMovement = 0f
                    var dragStarted = false
                    var nodeId: String? = null
                    var buttonPressed = mode is GestureMode.ComponentPress &&
                        mode.component.kind == com.gatelab.core.circuit.ComponentKind.BUTTON

                    fun applyViewport(viewport: Viewport) {
                        viewportState.value = viewport
                        onViewportChanged(viewport)
                    }

                    fun transformViewport(panDelta: Offset, zoomFactor: Float, anchor: Offset) {
                        val old = viewportState.value
                        val newScale = (old.scale * zoomFactor).coerceIn(22f, 240f)
                        val ratio = newScale / old.scale
                        val newPan = anchor + (old.pan - anchor) * ratio + panDelta
                        applyViewport(Viewport(newPan, newScale))
                    }

                    fun clearInteractionState() {
                        previewState = null
                        snapTargetId = null
                        guides = emptyList()
                        marquee = null
                    }

                    var event = awaitPointerEvent()
                    gesture@ while (true) {
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break@gesture

                        if (pressed.size >= 2) {
                            if (!transforming) {
                                transforming = true
                                when (mode) {
                                    is GestureMode.ComponentPress -> {
                                        if (buttonPressed) {
                                            onButtonPressed(mode.component.id, false)
                                            buttonPressed = false
                                        }
                                        if (dragStarted) onCancelLiveEdit()
                                    }
                                    is GestureMode.WirePress -> {
                                        if (dragStarted) onCancelLiveEdit()
                                    }
                                    is GestureMode.LabelResize -> {
                                        if (dragStarted) onCancelLiveEdit()
                                    }
                                    is GestureMode.CutPress -> cutIds.clear()
                                    else -> Unit
                                }
                                clearInteractionState()
                                dragStarted = false
                                previousPointers = pressed.associate { it.id to it.position }
                            } else {
                                val current = pressed.associate { it.id to it.position }
                                val common = previousPointers.keys.intersect(current.keys)
                                if (common.isNotEmpty()) {
                                    val previousCentroid = centroidOf(previousPointers, common)
                                    val currentCentroid = centroidOf(current, common)
                                    val panDelta = currentCentroid - previousCentroid
                                    val zoom = if (common.size >= 2) {
                                        val ids = common.take(2)
                                        val previousDistance =
                                            (previousPointers.getValue(ids[0]) - previousPointers.getValue(ids[1])).getDistance()
                                        val currentDistance =
                                            (current.getValue(ids[0]) - current.getValue(ids[1])).getDistance()
                                        if (previousDistance > 8f) {
                                            (currentDistance / previousDistance).coerceIn(0.6f, 1.7f)
                                        } else {
                                            1f
                                        }
                                    } else {
                                        1f
                                    }
                                    if (panDelta != Offset.Zero || zoom != 1f) {
                                        transformViewport(panDelta, zoom, currentCentroid)
                                    }
                                }
                                previousPointers = current
                            }
                            event.changes.forEach { it.consume() }
                            event = awaitPointerEvent()
                            continue@gesture
                        }

                        if (transforming) {
                            val change = pressed.first()
                            val previous = previousPointers[change.id]
                            if (previous != null) {
                                val delta = change.position - previous
                                if (delta != Offset.Zero) {
                                    transformViewport(delta, 1f, change.position)
                                }
                            }
                            previousPointers = pressed.associate { it.id to it.position }
                            change.consume()
                            event = awaitPointerEvent()
                            continue@gesture
                        }

                        val change = pressed.first()
                        lastScreen = change.position
                        maxMovement = max(maxMovement, (change.position - startScreen).getDistance())

                        when (mode) {
                            is GestureMode.PortPress -> {
                                if (maxMovement > touchSlop) dragStarted = true
                                if (dragStarted) {
                                    val world = viewportState.value.toWorld(change.position)
                                    val target = findCompatibleTarget(
                                        latestState.value.circuit,
                                        mode.port.id,
                                        world,
                                        0.62f
                                    )
                                    snapTargetId = target?.id
                                    previewState = WireDragPreview(
                                        fromPortId = mode.port.id,
                                        freeWorld = world,
                                        targetPortId = target?.id
                                    )
                                }
                            }

                            is GestureMode.ComponentPress -> {
                                if (maxMovement > touchSlop && !dragStarted) {
                                    dragStarted = true
                                    onBeginLiveEdit()
                                }
                                if (dragStarted) {
                                    val world = viewportState.value.toWorld(change.position)
                                    val worldDelta = world - startWorld
                                    val proposed = startPositions.mapValues { it.value + worldDelta }
                                    val snap = ComponentGeometry.snapMove(
                                        circuit = state0.circuit,
                                        movingIds = movingIds,
                                        proposed = proposed,
                                        snapToGrid = latestState.value.snapToGrid,
                                        snapToConnections = latestState.value.snapToConnections
                                    )
                                    guides = snap.guides
                                    onMoveLive(snap.positions)
                                }
                            }

                            is GestureMode.WirePress -> {
                                if (maxMovement > touchSlop && !dragStarted) {
                                    dragStarted = true
                                    nodeId = onSplitWire(mode.wire.id, startWorld)
                                    if (nodeId != null) {
                                        onBeginLiveEdit()
                                    } else {
                                        dragStarted = false
                                    }
                                }
                                val activeNodeId = nodeId
                                if (dragStarted && activeNodeId != null) {
                                    val world = viewportState.value.toWorld(change.position)
                                    val proposed = mapOf(activeNodeId to world)
                                    val snap = ComponentGeometry.snapMove(
                                        circuit = latestState.value.circuit,
                                        movingIds = setOf(activeNodeId),
                                        proposed = proposed,
                                        snapToGrid = latestState.value.snapToGrid,
                                        snapToConnections = latestState.value.snapToConnections
                                    )
                                    guides = snap.guides
                                    onMoveLive(snap.positions)
                                }
                            }

                            is GestureMode.LabelResize -> {
                                if (maxMovement > touchSlop && !dragStarted) {
                                    dragStarted = true
                                    onBeginLiveEdit()
                                }
                                if (dragStarted) {
                                    val world = viewportState.value.toWorld(change.position)
                                    val local = (world - resizeAnchorWorld).rotate90(4 - resizeRotation)
                                    fun snapQuarter(value: Float): Float = (value * 4f).roundToInt() / 4f
                                    val width = snapQuarter(
                                        resizeStartWidth + (local.x - resizeStartLocal.x)
                                    ).coerceIn(LabelCatalog.MIN_WIDTH, LabelCatalog.MAX_WIDTH)
                                    val height = snapQuarter(
                                        resizeStartHeight + (local.y - resizeStartLocal.y)
                                    ).coerceIn(LabelCatalog.MIN_HEIGHT, LabelCatalog.MAX_HEIGHT)
                                    val newCenter = resizeAnchorWorld +
                                        Vec2(width / 2f, height / 2f).rotate90(resizeRotation)
                                    onResizeLabelLive(mode.component.id, newCenter, width, height)
                                }
                            }

                            GestureMode.CutPress -> {
                                // Snip every wire the finger passes over, not just the
                                // one under the final position.
                                val current = change.position
                                val segment = current - lastCutScreen
                                val steps = ((segment.getDistance() / 6f).toInt() + 1).coerceAtLeast(1)
                                for (step in 1..steps) {
                                    val point = lastCutScreen + segment * (step / steps.toFloat())
                                    val world = viewportState.value.toWorld(point)
                                    findWireAt(latestState.value.circuit, world, cutRadius)?.let {
                                        cutIds += it.id
                                    }
                                }
                                lastCutScreen = current
                            }

                            GestureMode.CanvasPress -> {
                                if (state0.boxSelectMode) {
                                    if (maxMovement > 3f) {
                                        marquee = startScreen to change.position
                                    }
                                } else if (maxMovement > touchSlop) {
                                    val pan = viewport0.pan + (change.position - startScreen)
                                    applyViewport(Viewport(pan, viewport0.scale))
                                }
                            }
                        }

                        change.consume()
                        event = awaitPointerEvent()
                    }

                    when (mode) {
                        is GestureMode.PortPress -> {
                            if (dragStarted) {
                                val target = snapTargetId
                                if (target != null) {
                                    onConnectPorts(mode.port.id, target)
                                    if (AppSettings.hapticsEnabled) {
                                        hapticFeedback.value.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                }
                            } else {
                                onPortTapped(mode.port.id)
                            }
                        }

                        is GestureMode.ComponentPress -> {
                            if (buttonPressed) onButtonPressed(mode.component.id, false)
                            when {
                                dragStarted -> onCommitLiveEdit(
                                    if (movingIds.size == 1) {
                                        "Move ${mode.component.label.ifBlank { mode.component.kind.shortName }}"
                                    } else {
                                        "Move selection"
                                    }
                                )
                                mode.component.kind == com.gatelab.core.circuit.ComponentKind.SWITCH ||
                                    mode.component.kind == com.gatelab.core.circuit.ComponentKind.INPUT_PIN -> {
                                    onToggleSwitch(mode.component.id)
                                }
                            }
                        }

                        is GestureMode.WirePress -> {
                            when {
                                dragStarted && nodeId != null -> onCommitLiveEdit("Move junction")
                                !dragStarted -> onSelectWire(mode.wire.id)
                            }
                        }

                        is GestureMode.LabelResize -> {
                            if (dragStarted) onCommitLiveEdit("Resize label")
                        }

                        GestureMode.CutPress -> {
                            if (cutIds.isNotEmpty()) {
                                onCutWires(cutIds)
                                if (AppSettings.hapticsEnabled) {
                                    hapticFeedback.value.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            }
                        }

                        GestureMode.CanvasPress -> {
                            if (state0.boxSelectMode && maxMovement > touchSlop) {
                                val startWorldBox = viewportState.value.toWorld(startScreen)
                                val endWorldBox = viewportState.value.toWorld(lastScreen)
                                onSelectInBounds(
                                    Bounds(
                                        minX = min(startWorldBox.x, endWorldBox.x),
                                        minY = min(startWorldBox.y, endWorldBox.y),
                                        maxX = max(startWorldBox.x, endWorldBox.x),
                                        maxY = max(startWorldBox.y, endWorldBox.y)
                                    )
                                )
                            } else if (maxMovement <= touchSlop) {
                                onTapEmpty()
                            }
                        }
                    }

                    previewState = null
                    snapTargetId = null
                    guides = emptyList()
                    marquee = null
                }
            }
    ) {
        val viewport = viewportState.value
        val circuit = uiState.circuit

        if (AppSettings.showGrid) {
            with(GridRenderer) { drawGrid(viewport) }
        }
        with(GridRenderer) { drawAlignmentGuides(viewport, guides) }

        for (wire in circuit.wires.values) {
            val signal = uiState.signals[wire.fromPortId]
                ?: uiState.signals[wire.toPortId]
                ?: Signal.OFF
            with(WireRenderer) {
                drawWire(
                    viewport = viewport,
                    circuit = circuit,
                    wire = wire,
                    signal = signal,
                    selected = wire.id == uiState.selectedWireId
                )
            }
        }

        for (component in circuit.components.values) {
            with(ComponentRenderer) {
                drawComponent(
                    circuit = circuit,
                    component = component,
                    signals = uiState.signals,
                    viewport = viewport,
                    selected = component.id in uiState.selectedComponentIds,
                    textMeasurer = textMeasurer,
                    scopeHistory = uiState.scopeHistory[component.id].orEmpty()
                )
            }
        }

        val selectedLabel = uiState.singleSelectedComponent?.takeIf { it.kind.isLabelKind }
        if (selectedLabel != null && uiState.pendingWireFromPortId == null) {
            val size = ComponentGeometry.size(selectedLabel)
            val handleScreen = viewport.toScreen(
                ComponentGeometry.toWorld(
                    selectedLabel,
                    Vec2(size.x / 2f, size.y / 2f)
                )
            )
            val handleRadius = 9.dp.toPx()
            drawCircle(
                color = Color.White,
                radius = handleRadius,
                center = handleScreen
            )
            drawCircle(
                color = CircuitColors.ComponentSelectedBorder,
                radius = handleRadius,
                center = handleScreen,
                style = Stroke(width = 3.dp.toPx())
            )
            drawCircle(
                color = CircuitColors.ComponentSelectedBorder,
                radius = handleRadius * 0.38f,
                center = handleScreen
            )
        }

        uiState.pendingWireFromPortId?.let { portId ->
            ComponentGeometry.portTargetWorld(circuit, portId)?.let { world ->
                with(WireRenderer) { drawSnapRing(viewport, world) }
            }
        }

        val preview = previewState
        if (preview != null) {
            val fromPort = circuit.ports[preview.fromPortId]
            val fromComponent = fromPort?.let { circuit.components[it.componentId] }
            if (fromPort != null && fromComponent != null) {
                val fromAnchor = ComponentGeometry.worldPortAnchor(fromComponent, fromPort)
                val targetPort = preview.targetPortId?.let { circuit.ports[it] }
                val targetComponent = targetPort?.let { circuit.components[it.componentId] }
                val targetAnchor = if (targetPort != null && targetComponent != null) {
                    ComponentGeometry.worldPortAnchor(targetComponent, targetPort)
                } else {
                    null
                }
                val end = targetAnchor?.target ?: preview.freeWorld
                val cubic = WireGeometry.preview(
                    fromPos = fromAnchor.target,
                    fromDir = fromAnchor.direction,
                    toPos = end,
                    toDir = targetAnchor?.direction
                )
                with(WireRenderer) {
                    drawPreview(viewport, cubic, snapped = targetAnchor != null)
                }
                if (targetAnchor != null) {
                    with(WireRenderer) { drawSnapRing(viewport, targetAnchor.target) }
                }
            }
        }

        val selectionBox = marquee
        if (selectionBox != null && selectionBox.first != selectionBox.second) {
            with(GridRenderer) { drawSelectionBox(selectionBox.first, selectionBox.second) }
        }
    }
}

// --------------------------------------------------------------------- hit tests

private fun findPortAt(circuit: DigitalCircuit, world: Vec2, radius: Float): Port? {
    var best: Port? = null
    var bestDistance = radius
    for (port in circuit.ports.values) {
        val target = ComponentGeometry.portTargetWorld(circuit, port.id) ?: continue
        val origin = ComponentGeometry.portOriginWorld(circuit, port.id) ?: target
        // Junction nodes are tiny; keep their pins from swallowing the whole drag target.
        val effectiveRadius = if (
            circuit.components[port.componentId]?.kind == com.gatelab.core.circuit.ComponentKind.WIRE_NODE
        ) {
            0.13f
        } else {
            radius
        }
        val distance = minOf(target.distanceTo(world), origin.distanceTo(world))
        if (distance <= effectiveRadius && distance <= bestDistance) {
            bestDistance = distance
            best = port
        }
    }
    return best
}

private fun findComponentAt(
    circuit: DigitalCircuit,
    world: Vec2,
    padding: Float = 0.04f
): DigitalComponent? {
    val components = circuit.components.values.toList()
    for (index in components.indices.reversed()) {
        val component = components[index]
        val hit = if (component.kind == com.gatelab.core.circuit.ComponentKind.WIRE_NODE) {
            world.distanceTo(component.position) <= 0.26f + padding
        } else {
            ComponentGeometry.contains(component, world, padding)
        }
        if (hit) return component
    }
    return null
}

private fun findWireAt(circuit: DigitalCircuit, world: Vec2, threshold: Float): Wire? {
    var best: Wire? = null
    var bestDistance = threshold
    for (wire in circuit.wires.values) {
        val loop = WireGeometry.selfFeedbackLoop(circuit, wire)
        val distance = if (loop != null) {
            WireGeometry.distanceToPolyline(world, loop)
        } else {
            WireGeometry.forWire(circuit, wire)?.distanceTo(world) ?: continue
        }
        if (distance <= bestDistance) {
            bestDistance = distance
            best = wire
        }
    }
    return best
}

private fun findCompatibleTarget(
    circuit: DigitalCircuit,
    fromPortId: String,
    world: Vec2,
    radius: Float
): Port? {
    var best: Port? = null
    var bestDistance = radius
    for (port in circuit.ports.values) {
        if (port.id == fromPortId) continue
        if (!circuit.canConnect(fromPortId, port.id)) continue
        val target = ComponentGeometry.portTargetWorld(circuit, port.id) ?: continue
        val distance = target.distanceTo(world)
        if (distance <= bestDistance) {
            bestDistance = distance
            best = port
        }
    }
    return best
}

private fun centroidOf(
    positions: Map<PointerId, Offset>,
    ids: Set<PointerId>
): Offset {
    if (ids.isEmpty()) return Offset.Zero
    var x = 0f
    var y = 0f
    var count = 0
    for (id in ids) {
        val position = positions[id] ?: continue
        x += position.x
        y += position.y
        count++
    }
    return if (count == 0) Offset.Zero else Offset(x / count, y / count)
}
