package com.gatelab.android.ui

import android.app.Application
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gatelab.android.data.CircuitRepository
import com.gatelab.android.data.ICRepository
import com.gatelab.android.data.SavedCircuitSummary
import com.gatelab.android.data.SavedICSummary
import com.gatelab.android.ui.theme.AppSettings
import com.gatelab.core.circuit.BooleanExpressionParser
import com.gatelab.core.circuit.Bounds
import com.gatelab.core.circuit.CircuitSerializer
import com.gatelab.core.circuit.ComponentGeometry
import com.gatelab.core.circuit.ComponentKind
import com.gatelab.core.circuit.ComponentPlacement
import com.gatelab.core.circuit.DigitalCircuit
import com.gatelab.core.circuit.DigitalComponent
import com.gatelab.core.circuit.DigitalSimulator
import com.gatelab.core.circuit.HistoryManager
import com.gatelab.core.circuit.ICDefinition
import com.gatelab.core.circuit.ICPinSide
import com.gatelab.core.circuit.LabelCatalog
import com.gatelab.core.circuit.LabelFont
import com.gatelab.core.circuit.LabelStyle
import com.gatelab.core.circuit.LabelWeight
import com.gatelab.core.circuit.PortDirection
import com.gatelab.core.circuit.SampleCircuits
import com.gatelab.core.circuit.Signal
import com.gatelab.core.circuit.Vec2
import com.gatelab.core.circuit.isLabelKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class CircuitUiState(
    val circuit: DigitalCircuit = DigitalCircuit(name = "Untitled Circuit"),
    val signals: Map<String, Signal> = emptyMap(),
    val scopeHistory: Map<String, List<List<Signal>>> = emptyMap(),
    val selectedComponentIds: Set<String> = emptySet(),
    val selectedWireId: String? = null,
    val pendingWireFromPortId: String? = null,
    val viewport: Viewport = Viewport(),
    val isRunning: Boolean = false,
    val curTick: Long = 0L,
    val tickMs: Long = 650L,
    val snapToGrid: Boolean = true,
    val snapToConnections: Boolean = true,
    val boxSelectMode: Boolean = false,
    val cutWireMode: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val undoDescription: String? = null,
    val redoDescription: String? = null,
    val fitRequest: Int = 0,
    val savedCircuits: List<SavedCircuitSummary> = emptyList(),
    val savedICs: List<SavedICSummary> = emptyList(),
    val icDefinitions: List<ICDefinition> = emptyList(),
    val editingIC: ICDefinition? = null,
    val message: String? = null,
    val messageId: Long = 0L,
    val messageIsHelper: Boolean = true,
    val canvasWidth: Float = 0f,
    val canvasHeight: Float = 0f,
    val isDirty: Boolean = false
) {
    val selectedComponents: List<DigitalComponent>
        get() = selectedComponentIds.mapNotNull(circuit.components::get)

    val singleSelectedComponent: DigitalComponent?
        get() = selectedComponents.singleOrNull()

    val selectedWire: com.gatelab.core.circuit.Wire?
        get() = selectedWireId?.let(circuit.wires::get)

    val hasSelection: Boolean
        get() = selectedComponentIds.isNotEmpty() || selectedWireId != null
}

/**
 * Owns the circuit snapshot, simulator, history stack and persistence. Canvas gestures
 * call the live-edit methods for continuous drags so one undo entry covers a whole move.
 */
class CircuitViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = CircuitRepository(application)
    private val icRepository = ICRepository(application)
    private val simulator = DigitalSimulator()
    private val history = HistoryManager()

    private val _uiState = MutableStateFlow(CircuitUiState())
    val uiState: StateFlow<CircuitUiState> = _uiState.asStateFlow()

    private var clockJob: Job? = null
    private var autosaveJob: Job? = null
    private var transactionBefore: DigitalCircuit? = null
    private var icDefinitions: Map<String, ICDefinition> = emptyMap()
    private var chipEditReturnCircuit: DigitalCircuit? = null

    init {
        val initial = repository.loadSession() ?: SampleCircuits.halfAdder()
        icDefinitions = icRepository.loadAll()
        simulator.setDefinitions(icDefinitions)
        history.reset(initial)
        simulator.loadCircuit(initial)
        _uiState.value = CircuitUiState(
            circuit = initial,
            signals = simulator.getAllSignals(),
            scopeHistory = simulator.getAllOscilloscopeHistory(),
            curTick = simulator.curTick,
            fitRequest = 1,
            snapToGrid = AppSettings.snapToGrid,
            snapToConnections = AppSettings.snapToConnections,
            savedCircuits = repository.listSaved(),
            savedICs = icRepository.listSaved(),
            icDefinitions = sortedDefinitions(icDefinitions)
        )
    }

    // ---------------------------------------------------------------- publishing

    private fun publishCircuit(
        circuit: DigitalCircuit,
        changedComponentIds: Set<String> = emptySet()
    ) {
        simulator.updateCircuit(circuit, changedComponentIds)
        _uiState.update { state ->
            state.copy(
                circuit = circuit,
                signals = simulator.getAllSignals(),
                scopeHistory = simulator.getAllOscilloscopeHistory(),
                curTick = simulator.curTick,
                selectedComponentIds = state.selectedComponentIds.filterTo(mutableSetOf()) {
                    it in circuit.components
                },
                selectedWireId = state.selectedWireId?.takeIf { it in circuit.wires },
                pendingWireFromPortId = state.pendingWireFromPortId?.takeIf { it in circuit.ports },
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                undoDescription = history.undoDescription,
                redoDescription = history.redoDescription
            )
        }
    }

    private fun publishSignals() {
        _uiState.update {
            it.copy(
                signals = simulator.getAllSignals(),
                scopeHistory = simulator.getAllOscilloscopeHistory(),
                curTick = simulator.curTick
            )
        }
    }

    private fun syncHistoryFlags() {
        _uiState.update {
            it.copy(
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                undoDescription = history.undoDescription,
                redoDescription = history.redoDescription
            )
        }
    }

    private fun commitChange(
        circuit: DigitalCircuit,
        description: String,
        changedComponentIds: Set<String> = emptySet()
    ) {
        if (circuit == _uiState.value.circuit) return
        transactionBefore = null
        history.push(circuit, description)
        publishCircuit(circuit, changedComponentIds)
        _uiState.update { it.copy(isDirty = true) }
        scheduleAutosave()
    }

    private fun scheduleAutosave() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(700)
            if (_uiState.value.editingIC != null) return@launch
            val circuit = _uiState.value.circuit
            withContext(Dispatchers.IO) { repository.saveSession(circuit) }
        }
    }

    private fun showMessage(text: String, helper: Boolean = true) {
        _uiState.update {
            it.copy(
                message = text,
                messageId = it.messageId + 1,
                messageIsHelper = helper
            )
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(message = null) }
    }

    // ------------------------------------------------------------------- adding

    fun addComponentAtCenter(kind: ComponentKind) {
        val probe = DigitalComponent(
            id = "placement-probe",
            kind = kind,
            label = kind.shortName,
            inputCount = kind.defaultInputCount
        )
        val position = ComponentPlacement.findFreePosition(
            circuit = _uiState.value.circuit,
            candidate = probe,
            preferred = viewportCenter()
        )
        addComponent(kind, position)
    }

    fun addICAtCenter(definition: ICDefinition) {
        val probe = DigitalComponent(
            id = "placement-probe",
            kind = ComponentKind.IC,
            label = definition.name,
            icId = definition.id,
            icName = definition.name,
            icInputLabels = definition.inputs.map { it.name },
            icOutputLabels = definition.outputs.map { it.name },
            icInputSides = definition.inputs.map { it.side },
            icOutputSides = definition.outputs.map { it.side }
        )
        val position = ComponentPlacement.findFreePosition(
            circuit = _uiState.value.circuit,
            candidate = probe,
            preferred = viewportCenter()
        )
        val (after, component) = _uiState.value.circuit.addICComponent(
            definition = definition,
            position = position
        )
        commitChange(after, "Add chip ${definition.name}", setOf(component.id))
        _uiState.update {
            it.copy(
                selectedComponentIds = setOf(component.id),
                selectedWireId = null,
                pendingWireFromPortId = null
            )
        }
    }

    private fun viewportCenter(): Vec2 {
        val state = _uiState.value
        return if (state.canvasWidth > 1f && state.canvasHeight > 1f) {
            Vec2(
                x = (state.canvasWidth / 2f - state.viewport.pan.x) / state.viewport.scale,
                y = (state.canvasHeight / 2f - state.viewport.pan.y) / state.viewport.scale
            )
        } else {
            Vec2.Zero
        }
    }

    fun addComponent(kind: ComponentKind, position: Vec2) {
        if (kind == ComponentKind.WIRE_NODE) return
        val (after, component) = _uiState.value.circuit.addComponent(
            kind = kind,
            position = position.snapped(0.5f)
        )
        commitChange(after, "Add ${kind.displayName}")
        _uiState.update {
            it.copy(
                selectedComponentIds = setOf(component.id),
                selectedWireId = null,
                pendingWireFromPortId = null
            )
        }
    }

    // -------------------------------------------------------------- live editing

    fun beginLiveEdit() {
        if (transactionBefore == null) transactionBefore = _uiState.value.circuit
    }

    fun updateLivePositions(positions: Map<String, Vec2>) {
        if (positions.isEmpty()) return
        beginLiveEdit()
        publishCircuit(_uiState.value.circuit.moveComponents(positions))
        _uiState.update { it.copy(isDirty = true) }
    }

    fun commitLiveEdit(description: String) {
        val before = transactionBefore ?: return
        transactionBefore = null
        val after = _uiState.value.circuit
        if (history.commit(before, after, description)) {
            scheduleAutosave()
        }
        syncHistoryFlags()
        _uiState.update { it.copy(isDirty = true) }
    }

    fun cancelLiveEdit() {
        val before = transactionBefore ?: return
        transactionBefore = null
        publishCircuit(before)
    }

    fun updateSelectedComponentLive(transform: (DigitalComponent) -> DigitalComponent) {
        val state = _uiState.value
        if (state.selectedComponentIds.isEmpty()) return
        beginLiveEdit()
        var after = state.circuit
        for (id in state.selectedComponentIds) {
            val component = after.components[id] ?: continue
            after = after.updateComponent(transform(component))
        }
        publishCircuit(after, state.selectedComponentIds)
    }

    // ------------------------------------------------------------------ gestures

    fun setButtonPressed(componentId: String, pressed: Boolean) {
        val current = _uiState.value.circuit
        val component = current.components[componentId] ?: return
        if (component.kind != ComponentKind.BUTTON) return
        val after = current.setComponentActive(componentId, pressed)
        if (after != current) publishCircuit(after, setOf(componentId))
    }

    fun toggleSwitch(componentId: String) {
        val current = _uiState.value.circuit
        val component = current.components[componentId] ?: return
        if (component.kind != ComponentKind.SWITCH && component.kind != ComponentKind.INPUT_PIN) return
        val after = current.toggleComponent(componentId)
        commitChange(after, "Toggle ${component.label.ifBlank { component.kind.displayName }}", setOf(componentId))
    }

    fun selectComponent(componentId: String, additive: Boolean = false) {
        if (componentId !in _uiState.value.circuit.components) return
        _uiState.update { state ->
            val ids = if (additive) {
                if (componentId in state.selectedComponentIds) {
                    state.selectedComponentIds - componentId
                } else {
                    state.selectedComponentIds + componentId
                }
            } else {
                setOf(componentId)
            }
            state.copy(
                selectedComponentIds = ids,
                selectedWireId = null,
                pendingWireFromPortId = null
            )
        }
    }

    fun selectWire(wireId: String) {
        if (wireId !in _uiState.value.circuit.wires) return
        _uiState.update {
            it.copy(
                selectedWireId = wireId,
                selectedComponentIds = emptySet(),
                pendingWireFromPortId = null
            )
        }
    }

    fun clearSelection() {
        _uiState.update {
            it.copy(
                selectedComponentIds = emptySet(),
                selectedWireId = null,
                pendingWireFromPortId = null
            )
        }
    }

    fun selectInBounds(bounds: Bounds, additive: Boolean = false) {
        val circuit = _uiState.value.circuit
        val enclosed = circuit.components.values.filter { component ->
            val b = com.gatelab.core.circuit.ComponentGeometry.bounds(component)
            b.minX >= bounds.minX && b.maxX <= bounds.maxX &&
                b.minY >= bounds.minY && b.maxY <= bounds.maxY
        }.mapTo(mutableSetOf()) { it.id }
        _uiState.update { state ->
            val ids = if (additive) state.selectedComponentIds + enclosed else enclosed
            state.copy(
                selectedComponentIds = ids,
                selectedWireId = null,
                pendingWireFromPortId = null
            )
        }
    }

    fun onPortTapped(portId: String) {
        val circuit = _uiState.value.circuit
        val port = circuit.ports[portId] ?: return
        val pending = _uiState.value.pendingWireFromPortId

        if (pending == null) {
            val available = port.direction == PortDirection.OUTPUT || !circuit.isInputOccupied(portId)
            if (!available) {
                showMessage("That input already has a wire")
                return
            }
            _uiState.update {
                it.copy(
                    pendingWireFromPortId = portId,
                    selectedComponentIds = emptySet(),
                    selectedWireId = null
                )
            }
            return
        }

        if (pending == portId) {
            cancelPendingWire()
            return
        }

        if (circuit.canConnect(pending, portId)) {
            val after = circuit.connect(pending, portId)
            history.push(after, "Connect wire")
            publishCircuit(after)
            _uiState.update { it.copy(pendingWireFromPortId = null) }
            _uiState.update { it.copy(isDirty = true) }
            scheduleAutosave()
            notifyIfFeedback(circuit, pending, portId)
            return
        }

        val canStartNew = port.direction == PortDirection.OUTPUT || !circuit.isInputOccupied(portId)
        if (canStartNew) {
            _uiState.update { it.copy(pendingWireFromPortId = portId) }
        } else {
            showMessage("That input already has a wire")
        }
    }

    fun connectPorts(portAId: String, portBId: String) {
        val circuit = _uiState.value.circuit
        if (!circuit.canConnect(portAId, portBId)) {
            showMessage("Invalid connection")
            return
        }
        val after = circuit.connect(portAId, portBId)
        if (after == circuit) return
        history.push(after, "Connect wire")
        publishCircuit(after)
        _uiState.update { it.copy(pendingWireFromPortId = null, isDirty = true) }
        scheduleAutosave()
        notifyIfFeedback(circuit, portAId, portBId)
    }

    private fun notifyIfFeedback(circuit: DigitalCircuit, portAId: String, portBId: String) {
        val fromComponent = circuit.ports[portAId]?.componentId
        val toComponent = circuit.ports[portBId]?.componentId
        if (fromComponent != null && fromComponent == toComponent) {
            showMessage("Feedback loop added around this component")
        }
    }

    fun cancelPendingWire() {
        _uiState.update { it.copy(pendingWireFromPortId = null) }
    }

    fun splitWireAndSelect(wireId: String, at: Vec2): String? {
        if (transactionBefore != null) commitLiveEdit("Move selection")
        val result = _uiState.value.circuit.splitWire(wireId, at.snapped(0.25f)) ?: return null
        history.push(result.first, "Split wire")
        publishCircuit(result.first)
        _uiState.update {
            it.copy(
                selectedComponentIds = setOf(result.second.id),
                selectedWireId = null,
                pendingWireFromPortId = null,
                isDirty = true
            )
        }
        scheduleAutosave()
        return result.second.id
    }

    // ------------------------------------------------------------------- editing

    fun deleteSelection() {
        val state = _uiState.value
        var after = state.circuit
        val componentCount = state.selectedComponentIds.size
        if (componentCount > 0) after = after.removeComponents(state.selectedComponentIds)
        state.selectedWireId?.let { after = after.cutWires(setOf(it)) }
        if (after == state.circuit) return
        commitChange(
            after,
            if (componentCount > 0) "Delete selection" else "Cut wire"
        )
        _uiState.update {
            it.copy(selectedComponentIds = emptySet(), selectedWireId = null)
        }
    }

    fun cutWires(wireIds: Set<String>) {
        val state = _uiState.value
        val existing = wireIds.filterTo(mutableSetOf()) { it in state.circuit.wires }
        if (existing.isEmpty()) return
        val after = state.circuit.cutWires(existing)
        if (after == state.circuit) return
        commitChange(after, if (existing.size == 1) "Cut wire" else "Cut ${existing.size} wires")
        _uiState.update {
            it.copy(
                selectedComponentIds = emptySet(),
                selectedWireId = null,
                pendingWireFromPortId = null,
                cutWireMode = false
            )
        }
    }

    fun duplicateSelection() {
        val state = _uiState.value
        if (state.selectedComponentIds.isEmpty()) return
        val (after, newIds) = state.circuit.duplicateComponents(state.selectedComponentIds)
        if (newIds.isEmpty()) return
        commitChange(after, "Duplicate selection")
        _uiState.update {
            it.copy(
                selectedComponentIds = newIds,
                selectedWireId = null,
                pendingWireFromPortId = null
            )
        }
    }

    fun rotateSelection(deltaSteps: Int = 1) {
        val state = _uiState.value
        if (state.selectedComponentIds.isEmpty()) return
        var after = state.circuit
        for (id in state.selectedComponentIds) {
            val component = after.components[id] ?: continue
            after = after.updateComponent(
                component.copy(rotationSteps = ((component.rotationSteps + deltaSteps) % 4 + 4) % 4)
            )
        }
        if (after != state.circuit) {
            commitChange(after, if (state.selectedComponentIds.size == 1) "Rotate component" else "Rotate selection")
        }
    }

    fun updateSelectedComponent(description: String, transform: (DigitalComponent) -> DigitalComponent) {
        val state = _uiState.value
        if (state.selectedComponentIds.isEmpty()) return
        var after = state.circuit
        for (id in state.selectedComponentIds) {
            val component = after.components[id] ?: continue
            after = after.updateComponent(transform(component))
        }
        if (after != state.circuit) commitChange(after, description, state.selectedComponentIds)
    }

    fun setLabel(label: String) =
        updateSelectedComponent("Rename component") { it.copy(label = label) }

    fun setText(text: String) =
        updateSelectedComponent("Edit label") { it.copy(text = text) }

    fun setLabelFont(font: LabelFont) =
        updateSelectedComponent("Change label font") {
            if (it.kind.isLabelKind) it.copy(labelFont = font) else it
        }

    fun setLabelStyle(style: LabelStyle) =
        updateSelectedComponent("Change label style") {
            if (it.kind.isLabelKind) it.copy(labelStyle = style) else it
        }

    fun setLabelWeight(weight: LabelWeight) =
        updateSelectedComponent("Change label thickness") {
            if (it.kind.isLabelKind) it.copy(labelWeight = weight) else it
        }

    fun setLabelBackground(enabled: Boolean) =
        updateSelectedComponent(if (enabled) "Show label background" else "Hide label background") {
            if (it.kind.isLabelKind) it.copy(labelBackground = enabled) else it
        }

    fun setLabelBackgroundColor(colorHex: String?) =
        updateSelectedComponent("Change label background color") {
            if (it.kind.isLabelKind) it.copy(labelBackgroundColorHex = colorHex) else it
        }

    fun setLabelWidth(width: Float) =
        updateSelectedComponent("Resize label") {
            if (it.kind.isLabelKind) {
                it.copy(labelWidth = width.coerceIn(LabelCatalog.MIN_WIDTH, LabelCatalog.MAX_WIDTH))
            } else {
                it
            }
        }

    fun setLabelHeight(height: Float) =
        updateSelectedComponent("Resize label") {
            if (it.kind.isLabelKind) {
                it.copy(labelHeight = height.coerceIn(LabelCatalog.MIN_HEIGHT, LabelCatalog.MAX_HEIGHT))
            } else {
                it
            }
        }

    fun resizeLabelLive(componentId: String, position: Vec2, width: Float, height: Float) {
        val current = _uiState.value
        val component = current.circuit.components[componentId] ?: return
        if (!component.kind.isLabelKind) return
        if (transactionBefore == null) beginLiveEdit()
        val clampedW = width.coerceIn(LabelCatalog.MIN_WIDTH, LabelCatalog.MAX_WIDTH)
        val clampedH = height.coerceIn(LabelCatalog.MIN_HEIGHT, LabelCatalog.MAX_HEIGHT)
        val after = current.circuit.updateComponent(
            component.copy(
                position = position,
                labelWidth = clampedW,
                labelHeight = clampedH
            )
        )
        publishCircuit(after, setOf(componentId))
        _uiState.update { it.copy(isDirty = true) }
    }

    fun setRotation(steps: Int) =
        updateSelectedComponent("Rotate component") { it.copy(rotationSteps = steps) }

    fun setInputCount(count: Int) =
        updateSelectedComponent("Change input count") { it.copy(inputCount = count) }

    fun setSelectCount(count: Int) =
        updateSelectedComponent("Change select count") { it.copy(selectCount = count) }

    fun setBitWidth(bits: Int) =
        updateSelectedComponent("Change bit width") { it.copy(bitWidth = bits) }

    fun setConstantValue(value: Int) =
        updateSelectedComponent("Change constant value") { it.copy(value = value) }

    fun setColor(colorHex: String?) =
        updateSelectedComponent("Change color") { it.copy(colorHex = colorHex) }

    fun setDelayTicks(delay: Int) =
        updateSelectedComponent("Change clock delay") { it.copy(delayTicks = delay) }

    fun setPaused(paused: Boolean) =
        updateSelectedComponent(if (paused) "Pause clock" else "Resume clock") { it.copy(paused = paused) }

    fun setChannels(channels: Int) =
        updateSelectedComponent("Change channel count") { it.copy(channels = channels) }

    fun setSamples(samples: Int) =
        updateSelectedComponent("Change scope samples") { it.copy(samples = samples) }

    fun setWireColor(colorHex: String?) {
        val state = _uiState.value
        val wireId = state.selectedWireId ?: return
        val after = state.circuit.setWireColor(wireId, colorHex)
        if (after != state.circuit) commitChange(after, "Change wire color")
    }

    // ---------------------------------------------------------------- undo/redo

    fun undo() {
        transactionBefore = null
        val restored = history.undo() ?: return
        restoreHistoryCircuit(restored)
        showMessage("Undo")
    }

    fun redo() {
        transactionBefore = null
        val restored = history.redo() ?: return
        restoreHistoryCircuit(restored)
        showMessage("Redo")
    }

    private fun restoreHistoryCircuit(circuit: DigitalCircuit) {
        simulator.updateCircuit(circuit)
        _uiState.update { state ->
            state.copy(
                circuit = circuit,
                signals = simulator.getAllSignals(),
                scopeHistory = simulator.getAllOscilloscopeHistory(),
                selectedComponentIds = state.selectedComponentIds.filterTo(mutableSetOf()) {
                    it in circuit.components
                },
                selectedWireId = state.selectedWireId?.takeIf { it in circuit.wires },
                pendingWireFromPortId = null,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                undoDescription = history.undoDescription,
                redoDescription = history.redoDescription,
                isDirty = true
            )
        }
        scheduleAutosave()
    }

    // ------------------------------------------------------------------- clocks

    fun togglePlayPause() {
        if (_uiState.value.isRunning) {
            stopClock()
        } else {
            _uiState.update { it.copy(isRunning = true) }
            clockJob?.cancel()
            clockJob = viewModelScope.launch {
                while (isActive) {
                    delay(_uiState.value.tickMs)
                    simulator.tickClock()
                    publishSignals()
                }
            }
        }
    }

    private fun stopClock() {
        clockJob?.cancel()
        clockJob = null
        _uiState.update { it.copy(isRunning = false) }
    }

    fun stepClock() {
        simulator.tickClock()
        publishSignals()
    }

    fun resetSimulation() {
        simulator.reset()
        publishSignals()
        showMessage("Simulation reset")
    }

    fun setTickMs(value: Long) {
        _uiState.update { it.copy(tickMs = value.coerceIn(100L, 3000L)) }
    }

    // ----------------------------------------------------------------- viewport

    fun onViewportChanged(viewport: Viewport) {
        _uiState.update { it.copy(viewport = viewport) }
    }

    fun onCanvasSizeChanged(width: Float, height: Float) {
        if (width <= 0f || height <= 0f) return
        _uiState.update { state ->
            if (state.canvasWidth == width && state.canvasHeight == height) state
            else state.copy(canvasWidth = width, canvasHeight = height)
        }
    }

    fun requestFit() {
        _uiState.update { it.copy(fitRequest = it.fitRequest + 1) }
    }

    fun toggleSnapToGrid() {
        setSnapToGrid(!_uiState.value.snapToGrid)
    }

    fun setSnapToGrid(enabled: Boolean) {
        _uiState.update { it.copy(snapToGrid = enabled) }
        AppSettings.updateSnapToGrid(enabled)
    }

    fun toggleSnapToConnections() {
        setSnapToConnections(!_uiState.value.snapToConnections)
    }

    fun setSnapToConnections(enabled: Boolean) {
        _uiState.update { it.copy(snapToConnections = enabled) }
        AppSettings.updateSnapToConnections(enabled)
    }

    fun toggleBoxSelectMode() {
        _uiState.update {
            it.copy(boxSelectMode = !it.boxSelectMode, cutWireMode = false)
        }
    }

    fun toggleCutWireMode() {
        val enable = !_uiState.value.cutWireMode
        _uiState.update {
            it.copy(
                cutWireMode = enable,
                boxSelectMode = if (enable) false else it.boxSelectMode,
                pendingWireFromPortId = null
            )
        }
    }

    // ---------------------------------------------------------------- persistence

    fun refreshSavedCircuits() {
        _uiState.update { it.copy(savedCircuits = repository.listSaved()) }
    }

    fun newCircuit() {
        loadCircuit(DigitalCircuit(name = "Untitled Circuit"), "New circuit")
    }

    fun loadSample(index: Int) {
        val sample = SampleCircuits.all().getOrNull(index) ?: return
        loadCircuit(sample, "Loaded \"${sample.name}\"")
    }

    fun loadSaved(summary: SavedCircuitSummary) {
        val circuit = repository.load(summary)
        if (circuit == null) {
            showMessage("Could not open that circuit", helper = false)
            return
        }
        loadCircuit(circuit, "Opened \"${circuit.name}\"")
    }

    fun deleteSaved(summary: SavedCircuitSummary) {
        if (repository.delete(summary)) {
            refreshSavedCircuits()
            showMessage("Deleted \"${summary.name}\"")
        } else {
            showMessage("Could not delete circuit", helper = false)
        }
    }

    fun duplicateSaved(summary: SavedCircuitSummary) {
        val circuit = repository.load(summary) ?: return
        val copy = circuit.copy(
            id = UUID.randomUUID().toString(),
            name = "${circuit.name} copy"
        )
        if (repository.save(copy) != null) {
            refreshSavedCircuits()
            showMessage("Duplicated \"${summary.name}\"")
        }
    }

    // ------------------------------------------------------------------- chips

    fun packageCurrentAsIC(
        name: String,
        sides: Map<String, ICPinSide> = emptyMap()
    ): Boolean {
        val circuit = _uiState.value.circuit
        val definition = ICDefinition.create(circuit, name, sides)
        if (definition == null) {
            showMessage("Add at least one Input Pin and one Output Pin first", helper = false)
            return false
        }
        val saved = icRepository.save(definition)
        if (saved == null) {
            showMessage("Could not save chip", helper = false)
            return false
        }
        applyDefinitions(icDefinitions + (definition.id to definition))
        showMessage(
            "Saved chip \"${definition.name}\" · " +
                "${definition.inputCount} in / ${definition.outputCount} out"
        )
        return true
    }

    /**
     * Opens an existing chip's internal circuit for editing. The current workspace is
     * kept in memory and restored when the user finishes editing.
     */
    fun editIC(summary: SavedICSummary) {
        val definition = icRepository.load(summary)
        if (definition == null) {
            showMessage("Could not open that chip", helper = false)
            return
        }
        val returnCircuit = chipEditReturnCircuit ?: _uiState.value.circuit
        loadCircuit(
            circuit = definition.circuit,
            description = "Editing chip \"${definition.name}\"",
            persistSession = false
        )
        chipEditReturnCircuit = returnCircuit
        _uiState.update { it.copy(editingIC = definition) }
    }

    /** Saves changes to the chip currently open in the editor, keeping its identity. */
    fun updateIC(
        name: String,
        sides: Map<String, ICPinSide> = emptyMap()
    ): Boolean {
        val editing = _uiState.value.editingIC
        if (editing == null) {
            showMessage("Open a chip to edit first", helper = false)
            return false
        }
        val definition = ICDefinition.create(
            circuit = _uiState.value.circuit,
            name = name,
            sideOverrides = sides,
            id = editing.id,
            createdAt = editing.createdAt
        )
        if (definition == null) {
            showMessage("Add at least one Input Pin and one Output Pin first", helper = false)
            return false
        }
        if (icRepository.save(definition) == null) {
            showMessage("Could not update chip", helper = false)
            return false
        }
        applyDefinitions(icDefinitions + (definition.id to definition))
        _uiState.update {
            it.copy(
                circuit = it.circuit.copy(name = definition.name),
                editingIC = definition,
                isDirty = false
            )
        }
        showMessage(
            "Updated chip \"${definition.name}\" · " +
                "${definition.inputCount} in / ${definition.outputCount} out"
        )
        return true
    }

    /** Leaves chip editing and restores the circuit that was open before. */
    fun finishEditingIC() {
        val returnCircuit = chipEditReturnCircuit
        if (returnCircuit == null) {
            _uiState.update { it.copy(editingIC = null, isDirty = false) }
            return
        }
        loadCircuit(returnCircuit, "Finished editing chip")
    }

    fun deleteIC(summary: SavedICSummary) {
        if (!icRepository.delete(summary)) {
            showMessage("Could not delete chip", helper = false)
            return
        }
        applyDefinitions(icDefinitions - summary.id)
        val used = _uiState.value.circuit.components.values.any {
            it.kind == ComponentKind.IC && it.icId == summary.id
        }
        showMessage(
            if (used) {
                "Deleted \"${summary.name}\" · instances on the canvas are now unresolved"
            } else {
                "Deleted chip \"${summary.name}\""
            }
        )
    }

    private fun applyDefinitions(newDefinitions: Map<String, ICDefinition>) {
        icDefinitions = newDefinitions
        simulator.setDefinitions(newDefinitions)
        _uiState.update {
            it.copy(
                savedICs = icRepository.listSaved(),
                icDefinitions = sortedDefinitions(newDefinitions),
                signals = simulator.getAllSignals(),
                scopeHistory = simulator.getAllOscilloscopeHistory(),
                curTick = simulator.curTick
            )
        }
    }

    private fun sortedDefinitions(definitions: Map<String, ICDefinition>): List<ICDefinition> =
        definitions.values.sortedWith(
            compareBy<ICDefinition> { it.name.lowercase() }.thenBy { it.id }
        )

    fun saveCircuit(name: String) {
        if (_uiState.value.editingIC != null) {
            showMessage("Update or finish editing this chip first", helper = false)
            return
        }
        val trimmed = name.trim().ifBlank { "Untitled Circuit" }
        val state = _uiState.value
        if (state.circuit.name != trimmed) {
            history.push(state.circuit.copy(name = trimmed), "Rename circuit")
            publishCircuit(state.circuit.copy(name = trimmed))
        }
        val active = _uiState.value.circuit.copy(name = trimmed)
        val saved = repository.save(active)
        if (saved == null) {
            showMessage("Could not save circuit", helper = false)
            return
        }
        repository.saveSession(active)
        _uiState.update { it.copy(isDirty = false, savedCircuits = repository.listSaved()) }
        showMessage("Saved \"$trimmed\"")
    }

    fun importCircuit(uri: Uri) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver
                        .openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
            val file = repository.decodeFile(text)
            val circuit = file?.let(CircuitSerializer::fromFile)
            if (file == null || circuit == null) {
                showMessage("That file is not a valid circuit", helper = false)
            } else {
                val restored = restoreEmbeddedChips(file)
                loadCircuit(circuit, "Import circuit")
                showMessage(
                    when (restored) {
                        0 -> "Imported \"${circuit.name}\""
                        1 -> "Imported \"${circuit.name}\" · restored 1 chip"
                        else -> "Imported \"${circuit.name}\" · restored $restored chips"
                    }
                )
            }
        }
    }

    /** Installs chip templates carried by an exported circuit when they are not local. */
    private fun restoreEmbeddedChips(file: CircuitSerializer.CircuitFile): Int {
        val embedded = CircuitSerializer.embeddedDefinitions(file)
        if (embedded.isEmpty()) return 0
        var definitions = icDefinitions
        var restored = 0
        for (definition in embedded) {
            if (definitions.containsKey(definition.id)) continue
            if (icRepository.save(definition) != null) {
                definitions = definitions + (definition.id to definition)
                restored++
            }
        }
        if (restored > 0) applyDefinitions(definitions)
        return restored
    }

    fun exportCircuit(uri: Uri) {
        val text = repository.encode(_uiState.value.circuit, icDefinitions)
        val name = _uiState.value.circuit.name
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver
                        .openOutputStream(uri)?.bufferedWriter()?.use { it.write(text) }
                }.isSuccess
            }
            if (ok) {
                showMessage("Exported \"$name\"")
            } else {
                showMessage("Could not export circuit", helper = false)
            }
        }
    }

    fun generateFromExpression(expression: String, useChipPins: Boolean = false) {
        val trimmed = expression.trim()
        if (trimmed.isEmpty()) {
            showMessage("Enter a Boolean expression", helper = false)
            return
        }
        val circuit = runCatching {
            BooleanExpressionParser.buildCircuit(
                trimmed,
                name = trimmed.take(32).ifBlank { "Expression Circuit" },
                useChipPins = useChipPins
            )
        }.getOrElse { error ->
            showMessage(error.message ?: "Could not parse expression", helper = false)
            return
        }
        loadCircuit(circuit, "Generate expression")
        showMessage(
            if (useChipPins) {
                "Generated chip-ready circuit (${circuit.components.size} components)"
            } else {
                "Generated ${circuit.components.size} components"
            }
        )
    }

    private fun loadCircuit(
        circuit: DigitalCircuit,
        description: String,
        persistSession: Boolean = true
    ) {
        stopClock()
        autosaveJob?.cancel()
        transactionBefore = null
        chipEditReturnCircuit = null
        history.reset(circuit)
        simulator.loadCircuit(circuit)
        _uiState.update { state ->
            state.copy(
                circuit = circuit,
                signals = simulator.getAllSignals(),
                scopeHistory = simulator.getAllOscilloscopeHistory(),
                curTick = simulator.curTick,
                selectedComponentIds = emptySet(),
                selectedWireId = null,
                pendingWireFromPortId = null,
                cutWireMode = false,
                fitRequest = state.fitRequest + 1,
                canUndo = false,
                canRedo = false,
                undoDescription = null,
                redoDescription = null,
                isDirty = false,
                editingIC = null,
                message = description,
                messageIsHelper = true
            )
        }
        _uiState.update { it.copy(messageId = it.messageId + 1) }
        if (persistSession) repository.saveSession(circuit)
    }

    fun onAppPause() {
        stopClock()
        autosaveJob?.cancel()
        if (_uiState.value.editingIC == null) {
            repository.saveSession(_uiState.value.circuit)
        }
    }

    override fun onCleared() {
        super.onCleared()
        clockJob?.cancel()
        autosaveJob?.cancel()
        if (_uiState.value.editingIC == null) {
            repository.saveSession(_uiState.value.circuit)
        }
    }
}
