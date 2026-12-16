package com.gatelab.android.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gatelab.android.ui.Viewport
import com.gatelab.android.ui.render.ComponentRenderer
import com.gatelab.android.ui.render.WireRenderer
import com.gatelab.android.ui.theme.CircuitColors
import com.gatelab.core.circuit.ComponentGeometry
import com.gatelab.core.circuit.ComponentKind
import com.gatelab.core.circuit.DigitalCircuit
import com.gatelab.core.circuit.DigitalSimulator
import com.gatelab.core.circuit.SampleCircuits
import com.gatelab.core.circuit.Signal
import com.gatelab.core.circuit.Vec2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object TourTargets {
    const val Undo = "tour_undo"
    const val Redo = "tour_redo"
    const val Add = "tour_add"
    const val Logic = "tour_logic"
    const val Run = "tour_run"
    const val Step = "tour_step"
    const val Reset = "tour_reset"
    const val Fit = "tour_fit"
    const val Select = "tour_select"
    const val Cut = "tour_cut"
    const val Snap = "tour_snap"
    const val Align = "tour_align"
    const val Edit = "tour_edit"
    const val Settings = "tour_settings"
    const val More = "tour_more"
}

data class TourStep(
    val target: String,
    val title: String,
    val body: String,
    val menuIndex: Int? = null
)

data class TourMenuOption(
    val label: String,
    val icon: ImageVector,
    val description: String
)

val TourMenuOptions = listOf(
    TourMenuOption(
        label = "Save circuit",
        icon = Icons.Default.Save,
        description = "Save the current circuit to your library so you can come back to it later."
    ),
    TourMenuOption(
        label = "Save as IC",
        icon = Icons.Default.Memory,
        description = "Package this circuit as a reusable chip that appears in the Inputs palette."
    ),
    TourMenuOption(
        label = "Circuit library",
        icon = Icons.Default.FolderOpen,
        description = "Open saved circuits and sample projects from your library."
    ),
    TourMenuOption(
        label = "Expression → circuit",
        icon = Icons.Default.Code,
        description = "Type a Boolean expression and generate a matching logic circuit."
    ),
    TourMenuOption(
        label = "Properties",
        icon = Icons.Default.Tune,
        description = "Edit the selected component's label, inputs, color, or timing."
    ),
    TourMenuOption(
        label = "Cut wires",
        icon = Icons.Default.ContentCut,
        description = "Turn on wire-cutting mode, then tap a wire to remove it."
    ),
    TourMenuOption(
        label = "New circuit",
        icon = Icons.Default.Add,
        description = "Start over with a blank canvas."
    ),
    TourMenuOption(
        label = "Import JSON",
        icon = Icons.Default.Upload,
        description = "Open a circuit file from another app or device."
    ),
    TourMenuOption(
        label = "Export JSON",
        icon = Icons.Default.Download,
        description = "Share this circuit as a JSON file."
    ),
    TourMenuOption(
        label = "Export image",
        icon = Icons.Default.Image,
        description = "Save or share your circuit as a PNG or SVG, with optional expression and truth table."
    ),
    TourMenuOption(
        label = "Fit to screen",
        icon = Icons.Default.ZoomOutMap,
        description = "Fit the whole circuit into view at a comfortable zoom."
    )
)

private val MainTourSteps = listOf(
    TourStep(
        target = TourTargets.Add,
        title = "Add components",
        body = "Open the component library. Pick gates, inputs, outputs, and more."
    ),
    TourStep(
        target = TourTargets.Logic,
        title = "Circuit logic",
        body = "See the Boolean expression and truth table for the circuit you built."
    ),
    TourStep(
        target = TourTargets.Run,
        title = "Run the simulation",
        body = "Start the clock and watch signals update live. Tap Pause to stop."
    ),
    TourStep(
        target = TourTargets.Step,
        title = "Step one tick",
        body = "Advance the clock one tick at a time to inspect exactly what changes."
    ),
    TourStep(
        target = TourTargets.Reset,
        title = "Reset the simulation",
        body = "Return the clock and every signal to their starting state."
    ),
    TourStep(
        target = TourTargets.Fit,
        title = "Find your circuit",
        body = "Bring the whole circuit back into view at a comfortable zoom."
    ),
    TourStep(
        target = TourTargets.Select,
        title = "Box select",
        body = "Drag a selection box on the canvas to select several components at once."
    ),
    TourStep(
        target = TourTargets.Cut,
        title = "Cut wires",
        body = "Turn on cut mode, then tap a wire to remove it."
    ),
    TourStep(
        target = TourTargets.Snap,
        title = "Snap to grid",
        body = "Toggle grid snapping while you move and place components."
    ),
    TourStep(
        target = TourTargets.Align,
        title = "Align ports",
        body = "Toggle alignment guides that help ports line up for clean connections."
    ),
    TourStep(
        target = TourTargets.Edit,
        title = "Edit properties",
        body = "Select a component, then edit its label and behavior here."
    ),
    TourStep(
        target = TourTargets.Undo,
        title = "Undo an edit",
        body = "Step back through recent changes. It activates after your first edit."
    ),
    TourStep(
        target = TourTargets.Redo,
        title = "Redo an edit",
        body = "Restore an edit you just stepped back from."
    ),
    TourStep(
        target = TourTargets.Settings,
        title = "Make it yours",
        body = "Switch themes, tune the grid, and adjust editor behavior."
    ),
    TourStep(
        target = TourTargets.More,
        title = "More actions",
        body = "Save, load, import, export, and more. We'll cover every option next."
    )
)

val DefaultTourSteps: List<TourStep> = MainTourSteps + TourMenuOptions.mapIndexed { index, option ->
    TourStep(
        target = TourTargets.More,
        title = option.label,
        body = option.description,
        menuIndex = index
    )
}

private fun tourStepIcon(step: TourStep): ImageVector {
    step.menuIndex?.let { index ->
        TourMenuOptions.getOrNull(index)?.let { return it.icon }
    }
    return when (step.target) {
        TourTargets.Add -> Icons.Default.Add
        TourTargets.Logic -> Icons.Default.Functions
        TourTargets.Run -> Icons.Default.PlayArrow
        TourTargets.Step -> Icons.Default.SkipNext
        TourTargets.Reset -> Icons.Default.Refresh
        TourTargets.Fit -> Icons.Default.ZoomOutMap
        TourTargets.Select -> Icons.Default.CropFree
        TourTargets.Cut -> Icons.Default.ContentCut
        TourTargets.Snap -> Icons.Default.GridOn
        TourTargets.Align -> Icons.Default.Straighten
        TourTargets.Edit -> Icons.Default.Tune
        TourTargets.Undo -> Icons.AutoMirrored.Filled.Undo
        TourTargets.Redo -> Icons.AutoMirrored.Filled.Redo
        TourTargets.Settings -> Icons.Default.Settings
        TourTargets.More -> Icons.Default.MoreVert
        else -> Icons.Default.Add
    }
}

private data class OnboardingPage(
    val title: String,
    val body: String
)

private val OnboardingPages = listOf(
    OnboardingPage(
        title = "Build circuits by touch",
        body = "Drop gates, inputs and outputs, then tap ports to wire them. The canvas snaps and aligns as you go."
    ),
    OnboardingPage(
        title = "Inspect and edit anything",
        body = "Select a component to change its label, inputs, color or timing, then rotate, duplicate or delete it."
    ),
    OnboardingPage(
        title = "Expression → circuit",
        body = "Type a Boolean expression and generate a wired circuit instantly, then refine it like any other circuit."
    ),
    OnboardingPage(
        title = "Circuit → logic",
        body = "Tap Logic to read the circuit back as a Boolean expression and inspect its full truth table."
    ),
    OnboardingPage(
        title = "Simulate as you build",
        body = "Run the clock, step one tick at a time, and tap switches or buttons to watch every signal change."
    ),
    OnboardingPage(
        title = "Save, reuse and share",
        body = "Keep circuits in your library, package them as custom ICs, or export them as JSON, PNG or SVG images."
    ),
    OnboardingPage(
        title = "Make the editor yours",
        body = "Pick a theme, tune the grid, and keep your favorite tools within easy reach."
    )
)

@Composable
fun OnboardingOverlay(
    onSkip: () -> Unit,
    onStartTour: () -> Unit
) {
    var page by rememberSaveable { mutableStateOf(0) }
    val lastPage = OnboardingPages.lastIndex
    val swipeThreshold = with(LocalDensity.current) { 56.dp.toPx() }

    BackHandler {
        // Do not treat a back gesture on the first page as "skip"; edge swipes should
        // not unexpectedly dismiss onboarding. Use the visible Skip button instead.
        if (page > 0) page--
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val step = 34.dp.toPx()
            var x = 0f
            var column = 0
            while (x <= size.width) {
                drawLine(
                    color = CircuitColors.GridMinor.copy(alpha = 0.22f),
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1.dp.toPx()
                )
                x += step
                column++
            }
            var y = 0f
            var row = 0
            while (y <= size.height) {
                drawLine(
                    color = if (row % 3 == 0) {
                        CircuitColors.GridMajor.copy(alpha = 0.18f)
                    } else {
                        CircuitColors.GridMinor.copy(alpha = 0.16f)
                    },
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
                y += step
                row++
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .pointerInput(page, swipeThreshold) {
                    var totalDrag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { totalDrag = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            totalDrag += dragAmount
                            change.consume()
                        },
                        onDragEnd = {
                            if (totalDrag <= -swipeThreshold && page < lastPage) {
                                page++
                            } else if (totalDrag >= swipeThreshold && page > 0) {
                                page--
                            }
                            totalDrag = 0f
                        },
                        onDragCancel = { totalDrag = 0f }
                    )
                }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "GateLab",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onSkip,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Text("Skip")
                }
            }

            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 520.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Crossfade(
                        targetState = page,
                        animationSpec = tween(220)
                    ) { activePage ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            OnboardingArt(activePage)
                            Spacer(Modifier.height(26.dp))
                            Text(
                                text = OnboardingPages[activePage].title,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = OnboardingPages[activePage].body,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    OnboardingPages.indices.forEach { index ->
                        Box(
                            Modifier
                                .height(6.dp)
                                .width(if (index == page) 22.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (index == page) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                    }
                                )
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (page > 0) {
                    TextButton(
                        onClick = { page-- },
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Back")
                    }
                    Spacer(Modifier.width(4.dp))
                }
                Button(
                    onClick = {
                        if (page == lastPage) onStartTour() else page++
                    },
                    shape = RoundedCornerShape(50.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(if (page == lastPage) "Start tour" else "Next")
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingArt(page: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(226.dp),
        contentAlignment = Alignment.Center
    ) {
        when (page) {
            0 -> BuildArt()
            1 -> InspectArt()
            2 -> ExpressionArt()
            3 -> LogicArt()
            4 -> SimulationArt()
            5 -> SaveArt()
            else -> CustomizeArt()
        }
    }
}

private data class OnboardingDemo(
    val circuit: DigitalCircuit,
    val selectedComponentId: String? = null
)

private val BuildDemo: OnboardingDemo by lazy {
    var circuit = DigitalCircuit(name = "Build demo")
    val (withButton, button) = circuit.addComponent(
        kind = ComponentKind.BUTTON,
        position = Vec2(-3f, 0f),
        label = "BTN",
        isActive = true
    )
    val (withNot, not) = withButton.addComponent(
        kind = ComponentKind.NOT,
        position = Vec2(0f, 0f),
        label = "NOT"
    )
    val (withLed, led) = withNot.addComponent(
        kind = ComponentKind.LED,
        position = Vec2(3f, 0f),
        label = "LED"
    )
    circuit = withLed
        .connect(
            withLed.getOutputPorts(button.id).first().id,
            withLed.getInputPorts(not.id).first().id
        )
        .connect(
            withLed.getOutputPorts(not.id).first().id,
            withLed.getInputPorts(led.id).first().id
        )
    OnboardingDemo(circuit)
}

private val InspectDemo: OnboardingDemo by lazy {
    var circuit = DigitalCircuit(name = "Inspect demo")
    val (withA, a) = circuit.addComponent(
        kind = ComponentKind.SWITCH,
        position = Vec2(-4f, -1.2f),
        label = "A",
        isActive = true
    )
    val (withB, b) = withA.addComponent(
        kind = ComponentKind.SWITCH,
        position = Vec2(-4f, 1.2f),
        label = "B",
        isActive = true
    )
    val (withAnd, and) = withB.addComponent(
        kind = ComponentKind.AND,
        position = Vec2(0f, 0f),
        label = "AND"
    )
    val (withLed, led) = withAnd.addComponent(
        kind = ComponentKind.LED,
        position = Vec2(4f, 0f),
        label = "LED"
    )
    val andInputs = withLed.getInputPorts(and.id)
    circuit = withLed
        .connect(withLed.getOutputPorts(a.id).first().id, andInputs[0].id)
        .connect(withLed.getOutputPorts(b.id).first().id, andInputs[1].id)
        .connect(
            withLed.getOutputPorts(and.id).first().id,
            withLed.getInputPorts(led.id).first().id
        )
    OnboardingDemo(circuit, selectedComponentId = and.id)
}

private val ExpressionDemo: OnboardingDemo by lazy {
    var circuit = DigitalCircuit(name = "Expression demo")
    val (withA, a) = circuit.addComponent(
        kind = ComponentKind.SWITCH,
        position = Vec2(-5f, -2.6f),
        label = "A",
        isActive = true
    )
    val (withB, b) = withA.addComponent(
        kind = ComponentKind.SWITCH,
        position = Vec2(-5f, 0f),
        label = "B",
        isActive = true
    )
    val (withC, c) = withB.addComponent(
        kind = ComponentKind.SWITCH,
        position = Vec2(-5f, 2.6f),
        label = "C"
    )
    val (withAnd, and) = withC.addComponent(
        kind = ComponentKind.AND,
        position = Vec2(-1.5f, -1.3f),
        label = "AND"
    )
    val (withNot, not) = withAnd.addComponent(
        kind = ComponentKind.NOT,
        position = Vec2(-1.5f, 1.6f),
        label = "NOT"
    )
    val (withOr, or) = withNot.addComponent(
        kind = ComponentKind.OR,
        position = Vec2(2f, 0f),
        label = "OR"
    )
    val (withLed, led) = withOr.addComponent(
        kind = ComponentKind.LED,
        position = Vec2(5f, 0f),
        label = "OUT"
    )
    val andInputs = withLed.getInputPorts(and.id)
    val orInputs = withLed.getInputPorts(or.id)
    circuit = withLed
        .connect(withLed.getOutputPorts(a.id).first().id, andInputs[0].id)
        .connect(withLed.getOutputPorts(b.id).first().id, andInputs[1].id)
        .connect(
            withLed.getOutputPorts(c.id).first().id,
            withLed.getInputPorts(not.id).first().id
        )
        .connect(withLed.getOutputPorts(and.id).first().id, orInputs[0].id)
        .connect(withLed.getOutputPorts(not.id).first().id, orInputs[1].id)
        .connect(
            withLed.getOutputPorts(or.id).first().id,
            withLed.getInputPorts(led.id).first().id
        )
    OnboardingDemo(circuit)
}

private val LogicDemo: OnboardingDemo by lazy {
    var circuit = DigitalCircuit(name = "Logic demo")
    val (withA, a) = circuit.addComponent(
        kind = ComponentKind.SWITCH,
        position = Vec2(-4f, -1.3f),
        label = "A",
        isActive = true
    )
    val (withB, b) = withA.addComponent(
        kind = ComponentKind.SWITCH,
        position = Vec2(-4f, 1.3f),
        label = "B",
        isActive = true
    )
    val (withAnd, and) = withB.addComponent(
        kind = ComponentKind.AND,
        position = Vec2(0f, 0f),
        label = "AND"
    )
    val (withLed, led) = withAnd.addComponent(
        kind = ComponentKind.LED,
        position = Vec2(4f, 0f),
        label = "OUT"
    )
    val andInputs = withLed.getInputPorts(and.id)
    circuit = withLed
        .connect(withLed.getOutputPorts(a.id).first().id, andInputs[0].id)
        .connect(withLed.getOutputPorts(b.id).first().id, andInputs[1].id)
        .connect(
            withLed.getOutputPorts(and.id).first().id,
            withLed.getInputPorts(led.id).first().id
        )
    OnboardingDemo(circuit)
}

private val SaveDemo: OnboardingDemo by lazy {
    val base = SampleCircuits.halfAdder()
    val active = base.components.values
        .filter { it.kind == ComponentKind.SWITCH }
        .fold(base) { current, switch ->
            current.setComponentActive(switch.id, true)
        }
    OnboardingDemo(active)
}

private val ClockDemo: OnboardingDemo by lazy {
    OnboardingDemo(SampleCircuits.clockToggle())
}

@Composable
private fun BuildArt() {
    LiveCircuitArt(
        demo = BuildDemo,
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun InspectArt() {
    Box(Modifier.fillMaxSize()) {
        LiveCircuitArt(
            demo = InspectDemo,
            modifier = Modifier.fillMaxSize()
        )
        Icon(
            Icons.Default.Tune,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .size(20.dp)
        )
    }
}

@Composable
private fun ExpressionArt() {
    val primary = MaterialTheme.colorScheme.primary
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "(A · B) + ¬C",
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(2.dp))
        Icon(
            Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = primary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = "GENERATED CIRCUIT",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = primary
        )
        LiveCircuitArt(
            demo = ExpressionDemo,
            modifier = Modifier
                .fillMaxWidth()
                .height(146.dp)
        )
    }
}

@Composable
private fun LogicArt() {
    val primary = MaterialTheme.colorScheme.primary
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.Functions,
                contentDescription = null,
                tint = primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = "CIRCUIT → LOGIC",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = primary
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .widthIn(max = 430.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1.15f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "CIRCUIT",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LiveCircuitArt(
                    demo = LogicDemo,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(122.dp)
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = primary,
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .size(20.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "LOGIC",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = primary
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "OUT = A & B",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(5.dp))
                LogicTableRow(
                    cells = listOf("A", "B", "OUT"),
                    header = true
                )
                val examples = listOf(
                    listOf("0", "0", "0"),
                    listOf("0", "1", "0"),
                    listOf("1", "0", "0"),
                    listOf("1", "1", "1")
                )
                examples.forEach { cells ->
                    LogicTableRow(cells = cells, header = false)
                }
            }
        }
    }
}

@Composable
private fun LogicTableRow(cells: List<String>, header: Boolean) {
    val cellWidth = 32.dp
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center
    ) {
        cells.forEachIndexed { index, value ->
            val isOutput = index == cells.lastIndex
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (header || isOutput) FontWeight.Bold else FontWeight.Normal
                ),
                color = when {
                    header -> MaterialTheme.colorScheme.primary
                    isOutput && value == "1" -> CircuitColors.SignalOn
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center,
                modifier = Modifier.width(cellWidth)
            )
        }
    }
}

@Composable
private fun LiveCircuitArt(
    demo: OnboardingDemo,
    modifier: Modifier = Modifier,
    ticks: Int = 0
) {
    val textMeasurer = rememberTextMeasurer()
    val signals = remember(demo.circuit, ticks) {
        DigitalSimulator(demo.circuit).apply {
            reset()
            repeat(ticks) { tickClock() }
        }.getAllSignals()
    }
    Canvas(modifier) {
        val bounds = ComponentGeometry.circuitBounds(demo.circuit, padding = 0.6f) ?: return@Canvas
        val scale = min(
            size.width / (bounds.width + 0.8f),
            size.height / (bounds.height + 0.8f)
        )
        val viewport = Viewport(
            pan = Offset(
                size.width / 2f - bounds.center.x * scale,
                size.height / 2f - bounds.center.y * scale
            ),
            scale = scale
        )

        for (wire in demo.circuit.wires.values) {
            val signal = signals[wire.fromPortId]
                ?: signals[wire.toPortId]
                ?: Signal.OFF
            with(WireRenderer) {
                drawWire(
                    viewport = viewport,
                    circuit = demo.circuit,
                    wire = wire,
                    signal = signal,
                    selected = false
                )
            }
        }

        for (component in demo.circuit.components.values) {
            with(ComponentRenderer) {
                drawComponent(
                    circuit = demo.circuit,
                    component = component,
                    signals = signals,
                    viewport = viewport,
                    selected = component.id == demo.selectedComponentId,
                    textMeasurer = textMeasurer
                )
            }
        }
    }
}
@Composable
private fun SimulationArt() {
    val primary = MaterialTheme.colorScheme.primary
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "LIVE SIMULATION",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = primary
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "CLK  ·  Q",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
            )
        }
        Spacer(Modifier.height(4.dp))
        LiveCircuitArt(
            demo = ClockDemo,
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp),
            ticks = 3
        )
        Spacer(Modifier.height(5.dp))
        SimulationScope()
    }
}

@Composable
private fun SimulationScope() {
    val signal = CircuitColors.SignalOn
    val accent = MaterialTheme.colorScheme.primary
    val grid = CircuitColors.GridMinor
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.68f))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Column(
            modifier = Modifier
                .width(36.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            Text(
                text = "CLK",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = signal
            )
            Text(
                text = "Q",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = accent
            )
        }
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            val laneOne = size.height * 0.26f
            val laneTwo = size.height * 0.74f
            val amplitude = 6.dp.toPx()
            val segment = size.width / 8f

            for (index in 0..4) {
                val x = segment * index * 2f
                drawLine(
                    color = grid.copy(alpha = 0.26f),
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
            drawLine(
                color = grid.copy(alpha = 0.18f),
                start = Offset(0f, laneOne),
                end = Offset(size.width, laneOne),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = grid.copy(alpha = 0.18f),
                start = Offset(0f, laneTwo),
                end = Offset(size.width, laneTwo),
                strokeWidth = 1.dp.toPx()
            )

            fun wavePath(lane: Float, levels: List<Boolean>): Path {
                val path = Path()
                levels.forEachIndexed { index, high ->
                    val from = segment * index
                    val to = segment * (index + 1)
                    val y = lane + if (high) -amplitude else amplitude
                    if (index == 0) {
                        path.moveTo(from, y)
                    } else {
                        val previousY = lane + if (levels[index - 1]) -amplitude else amplitude
                        if (previousY != y) path.lineTo(from, y)
                    }
                    path.lineTo(to, y)
                }
                return path
            }

            val clockPath = wavePath(laneOne, List(8) { it % 2 == 0 })
            val qPath = wavePath(laneTwo, List(8) { (it / 2) % 2 == 0 })

            drawPath(
                path = clockPath,
                color = signal.copy(alpha = 0.16f),
                style = Stroke(width = 8.dp.toPx())
            )
            drawPath(
                path = clockPath,
                color = signal,
                style = Stroke(width = 2.4.dp.toPx())
            )
            drawPath(
                path = qPath,
                color = accent.copy(alpha = 0.16f),
                style = Stroke(width = 8.dp.toPx())
            )
            drawPath(
                path = qPath,
                color = accent,
                style = Stroke(width = 2.4.dp.toPx())
            )
        }
    }
}

@Composable
private fun SaveArt() {
    Box(Modifier.fillMaxSize()) {
        LiveCircuitArt(
            demo = SaveDemo,
            modifier = Modifier.fillMaxSize()
        )
        Icon(
            Icons.Default.Save,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .size(20.dp)
        )
    }
}

@Composable
private fun CustomizeArt() {
    val primary = MaterialTheme.colorScheme.primary
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(92.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(
                    color = primary.copy(alpha = 0.12f),
                    radius = size.minDimension * 0.48f,
                    center = center
                )
                drawCircle(
                    color = primary.copy(alpha = 0.08f),
                    radius = size.minDimension * 0.36f,
                    center = center
                )
            }
            Icon(
                Icons.Default.Tune,
                contentDescription = null,
                tint = primary,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ThemeDot(CircuitColors.CanvasBackground, "Canvas")
            ThemeDot(CircuitColors.ComponentFill, "Fill")
            ThemeDot(CircuitColors.SignalOn, "Signal")
            ThemeDot(CircuitColors.ComponentSelectedBorder, "Accent")
        }
    }
}

@Composable
private fun ThemeDot(color: Color, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(color)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.24f),
                    CircleShape
                )
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
@Composable
fun GuidedTourOverlay(
    bounds: Map<String, Rect>,
    onFinish: () -> Unit,
    steps: List<TourStep> = DefaultTourSteps,
    onStepChanged: (TourStep) -> Unit = {}
) {
    var stepIndex by rememberSaveable { mutableStateOf(0) }
    val safeIndex = stepIndex.coerceIn(0, steps.lastIndex)
    val step = steps[safeIndex]
    val density = LocalDensity.current
    var rootSize by remember { mutableStateOf(IntSize.Zero) }

    val primary = MaterialTheme.colorScheme.primary
    val scrim = lerp(primary, Color.Black, 0.55f).copy(alpha = 0.90f)
    val target = bounds[step.target]?.takeIf { it.width > 0f && it.height > 0f }
    val targetCenter = target?.center ?: Offset(rootSize.width / 2f, rootSize.height / 2f)

    val animatedCenter by animateIntOffsetAsState(
        targetValue = IntOffset(targetCenter.x.roundToInt(), targetCenter.y.roundToInt()),
        animationSpec = tween(350),
        label = "tourTargetCenter"
    )
    val targetSizePx by animateFloatAsState(
        targetValue = target?.let { max(it.width, it.height) } ?: with(density) { 48.dp.toPx() },
        animationSpec = tween(350),
        label = "tourTargetSize"
    )
    val minCirclePx = with(density) { 64.dp.toPx() }
    val maxCirclePx = with(density) { 72.dp.toPx() }
    val circlePx = (targetSizePx + with(density) { 16.dp.toPx() })
        .coerceIn(minCirclePx, maxCirclePx)
    val circleDiameter = with(density) { circlePx.toDp() }
    val innerDiameter = circleDiameter * 1.6f
    val outerDiameter = circleDiameter * 2.2f
    val outerPx = with(density) { outerDiameter.toPx() }
    val clearancePx = outerPx * 1.08f / 2f + with(density) { 24.dp.toPx() }

    val pulse = rememberInfiniteTransition(label = "tourPulse")
    val pulseScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tourPulseScale"
    )
    val pulseAlpha by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tourPulseAlpha"
    )

    LaunchedEffect(safeIndex) {
        onStepChanged(step)
    }

    BackHandler {
        if (stepIndex > 0) stepIndex-- else onFinish()
    }

    val textBottomPadding = if (
        rootSize.height > 0 &&
        target != null &&
        targetCenter.y > rootSize.height * 0.55f
    ) {
        with(density) {
            (rootSize.height - (targetCenter.y - clearancePx))
                .coerceAtLeast(0f)
                .toDp()
        }
    } else {
        150.dp
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scrim)
            .onSizeChanged { rootSize = it }
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .pointerInput(Unit) {
                    detectTapGestures(onTap = {})
                }
        )

        if (target != null) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (animatedCenter.x - outerPx / 2f).roundToInt(),
                            (animatedCenter.y - outerPx / 2f).roundToInt()
                        )
                    }
                    .size(outerDiameter)
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                        alpha = pulseAlpha
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(outerDiameter)
                        .clip(CircleShape)
                        .background(primary.copy(alpha = 0.16f))
                )
                Box(
                    Modifier
                        .size(innerDiameter)
                        .clip(CircleShape)
                        .background(primary.copy(alpha = 0.28f))
                )
            }

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (animatedCenter.x - circlePx / 2f).roundToInt(),
                            (animatedCenter.y - circlePx / 2f).roundToInt()
                        )
                    }
                    .size(circleDiameter)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Continue tour"
                    ) {
                        if (safeIndex == steps.lastIndex) onFinish() else stepIndex++
                    }
                    .semantics {
                        contentDescription = step.title
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = tourStepIcon(step),
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(circleDiameter * 0.38f)
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = textBottomPadding)
        ) {
            Crossfade(
                targetState = safeIndex,
                animationSpec = tween(durationMillis = 220),
                label = "tourText"
            ) { index ->
                val activeStep = steps[index.coerceIn(0, steps.lastIndex)]
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        text = activeStep.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Start,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = activeStep.body,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.90f),
                        textAlign = TextAlign.Start,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        IconButton(
            onClick = onFinish,
            modifier = Modifier
                .align(Alignment.TopStart)
                .systemBarsPadding()
                .padding(start = 12.dp, top = 4.dp)
                .size(48.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close tour",
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
