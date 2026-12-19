package com.gatelab.android.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gatelab.android.export.CircuitImageExporter
import com.gatelab.android.export.ImageExportOptions
import com.gatelab.android.export.ImageFormat
import com.gatelab.android.export.LogicIncludeMode
import com.gatelab.android.ui.dialogs.CircuitLibrarySheet
import com.gatelab.android.ui.dialogs.CircuitLogicSheet
import com.gatelab.android.ui.dialogs.ExportImageDialog
import com.gatelab.android.ui.dialogs.ExpressionToCircuitDialog
import com.gatelab.android.ui.dialogs.SaveICDialog
import com.gatelab.android.ui.inspector.PropertiesSheet
import com.gatelab.android.ui.onboarding.GuidedTourOverlay
import com.gatelab.android.ui.onboarding.OnboardingOverlay
import com.gatelab.android.ui.onboarding.TourTargets
import com.gatelab.android.ui.palette.ComponentPaletteSheet
import com.gatelab.android.ui.settings.SettingsScreen
import com.gatelab.android.ui.theme.AppSettings
import com.gatelab.android.ui.theme.CircuitColors
import com.gatelab.android.ui.theme.LauncherIconManager
import com.gatelab.core.circuit.CircuitLogicAnalyzer
import com.gatelab.core.circuit.ComponentCategory
import com.gatelab.core.circuit.ComponentKind
import com.gatelab.core.circuit.ICDefinition
import com.gatelab.core.circuit.SampleCircuits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CircuitEditorScreen(
    viewModel: CircuitViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val sampleNames = remember { SampleCircuits.all().map { it.name } }

    var showPalette by remember { mutableStateOf(false) }
    var showProperties by remember { mutableStateOf(false) }
    var showLibrary by remember { mutableStateOf(false) }
    var showExpression by remember { mutableStateOf(false) }
    var showLogic by remember { mutableStateOf(false) }
    var showExportImage by remember { mutableStateOf(false) }
    var showSaveIC by remember { mutableStateOf(false) }
    var showFinishChipConfirm by remember { mutableStateOf(false) }
    var showOverflow by remember { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var pendingImageExport by remember { mutableStateOf<ImageExportOptions?>(null) }
    var pendingSeparateLogicExport by remember { mutableStateOf<ImageExportOptions?>(null) }
    var selectedCategory by remember { mutableStateOf(ComponentCategory.GATES) }
    var showOnboarding by remember { mutableStateOf(!AppSettings.onboardingCompleted) }
    var showTour by remember {
        mutableStateOf(AppSettings.onboardingCompleted && !AppSettings.tourCompleted)
    }
    val tourBounds = remember { mutableStateMapOf<String, Rect>() }
    val toolScroll = rememberScrollState()
    var toolFocus by rememberSaveable { mutableStateOf<Int?>(null) }
    val density = LocalDensity.current
    val screenWidthPx = with(density) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    val toolStepWidthPx = with(density) { 52.dp.toPx() }
    val toolCenterOffsetPx = with(density) { 33.dp.toPx() }
    val toolTourIndex = remember {
        mapOf(
            TourTargets.Add to 0,
            TourTargets.Logic to 1,
            TourTargets.Run to 2,
            TourTargets.Step to 3,
            TourTargets.Reset to 4,
            TourTargets.Fit to 5,
            TourTargets.Select to 6,
            TourTargets.Cut to 7,
            TourTargets.Snap to 8,
            TourTargets.Align to 9,
            TourTargets.Edit to 10
        )
    }

    LaunchedEffect(toolFocus) {
        val index = toolFocus ?: return@LaunchedEffect
        val wanted = (
            index * toolStepWidthPx -
                screenWidthPx / 2f +
                toolCenterOffsetPx
            ).roundToInt().coerceAtLeast(0)
        toolScroll.animateScrollTo(wanted)
    }

    LaunchedEffect(showTour) {
        if (!showTour) toolScroll.animateScrollTo(0)
    }

    fun tourTarget(key: String): Modifier = Modifier.onGloballyPositioned { position ->
        val bounds = position.boundsInRoot()
        if (tourBounds[key] != bounds) {
            tourBounds[key] = bounds
        }
    }

    val context = LocalContext.current
    val textMeasurer = rememberTextMeasurer()
    val coroutineScope = rememberCoroutineScope()

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importCircuit(uri)
    }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportCircuit(uri)
    }

    lateinit var launchSaveLogicFile: (ImageExportOptions) -> Unit

    fun handleSaveUri(uri: android.net.Uri) {
        val mainOptions = pendingImageExport
        val logicOptions = pendingSeparateLogicExport
        pendingImageExport = null
        pendingSeparateLogicExport = null

        val options = mainOptions ?: logicOptions ?: return
        val isSeparateLogicPass = mainOptions == null

        coroutineScope.launch {
            val definitions = uiState.icDefinitions.associateBy { it.id }
            val analysis = if (options.wantsAnyLogic) {
                withContext(Dispatchers.Default) {
                    CircuitLogicAnalyzer.analyze(uiState.circuit, definitions)
                }
            } else {
                null
            }
            val bytes: ByteArray = withContext(Dispatchers.Default) {
                when (options.format) {
                    ImageFormat.PNG -> {
                        if (isSeparateLogicPass && analysis != null) {
                            CircuitImageExporter.renderLogicPng(
                                circuitName = uiState.circuit.name,
                                analysis = analysis,
                                includeExpression = options.includeExpression,
                                includeTruthTable = options.includeTruthTable,
                                textMeasurer = textMeasurer,
                                density = density
                            )
                        } else {
                            CircuitImageExporter.renderCircuitPng(
                                circuit = uiState.circuit,
                                signals = uiState.signals,
                                scopeHistory = uiState.scopeHistory,
                                textMeasurer = textMeasurer,
                                density = density,
                                analysis = analysis,
                                includeExpression = options.includeExpression && options.logicMode == LogicIncludeMode.SAME_IMAGE,
                                includeTruthTable = options.includeTruthTable && options.logicMode == LogicIncludeMode.SAME_IMAGE
                            )
                        }
                    }

                    ImageFormat.SVG -> {
                        val svg = if (isSeparateLogicPass && analysis != null) {
                            CircuitImageExporter.renderLogicSvg(
                                circuitName = uiState.circuit.name,
                                analysis = analysis,
                                includeExpression = options.includeExpression,
                                includeTruthTable = options.includeTruthTable
                            )
                        } else {
                            CircuitImageExporter.renderCircuitSvg(
                                circuit = uiState.circuit,
                                signals = uiState.signals,
                                analysis = analysis,
                                includeExpression = options.includeExpression && options.logicMode == LogicIncludeMode.SAME_IMAGE,
                                includeTruthTable = options.includeTruthTable && options.logicMode == LogicIncludeMode.SAME_IMAGE
                            )
                        }
                        svg.toByteArray(Charsets.UTF_8)
                    }
                }
            }

            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(bytes)
                    } ?: error("Cannot open output stream")
                }.isSuccess
            }

            if (saved) {
                if (!isSeparateLogicPass && options.logicMode == LogicIncludeMode.SEPARATE && options.wantsAnyLogic) {
                    launchSaveLogicFile(options)
                } else {
                    snackbarHostState.showSnackbar("Saved ${options.format.label} image")
                }
            } else {
                snackbarHostState.showSnackbar("Could not save image")
            }
        }
    }

    val savePngLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            handleSaveUri(uri)
        } else {
            pendingImageExport = null
            pendingSeparateLogicExport = null
        }
    }

    val saveSvgLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/svg+xml")
    ) { uri ->
        if (uri != null) {
            handleSaveUri(uri)
        } else {
            pendingImageExport = null
            pendingSeparateLogicExport = null
        }
    }

    launchSaveLogicFile = { options ->
        pendingSeparateLogicExport = options
        val fileName = exportImageFileName("${uiState.circuit.name}-logic", options.format.extension)
        when (options.format) {
            ImageFormat.PNG -> savePngLauncher.launch(fileName)
            ImageFormat.SVG -> saveSvgLauncher.launch(fileName)
        }
    }

    fun startSaveImage(options: ImageExportOptions) {
        pendingImageExport = options
        val fileName = exportImageFileName(uiState.circuit.name, options.format.extension)
        when (options.format) {
            ImageFormat.PNG -> savePngLauncher.launch(fileName)
            ImageFormat.SVG -> saveSvgLauncher.launch(fileName)
        }
    }

    fun startShareImage(options: ImageExportOptions) {
        coroutineScope.launch {
            val definitions = uiState.icDefinitions.associateBy { it.id }
            val analysis = if (options.wantsAnyLogic) {
                withContext(Dispatchers.Default) {
                    CircuitLogicAnalyzer.analyze(uiState.circuit, definitions)
                }
            } else {
                null
            }

            val sameImage = options.logicMode == LogicIncludeMode.SAME_IMAGE
            val circuitBytes = withContext(Dispatchers.Default) {
                when (options.format) {
                    ImageFormat.PNG -> CircuitImageExporter.renderCircuitPng(
                        circuit = uiState.circuit,
                        signals = uiState.signals,
                        scopeHistory = uiState.scopeHistory,
                        textMeasurer = textMeasurer,
                        density = density,
                        analysis = analysis,
                        includeExpression = options.includeExpression && sameImage,
                        includeTruthTable = options.includeTruthTable && sameImage
                    )
                    ImageFormat.SVG -> CircuitImageExporter.renderCircuitSvg(
                        circuit = uiState.circuit,
                        signals = uiState.signals,
                        analysis = analysis,
                        includeExpression = options.includeExpression && sameImage,
                        includeTruthTable = options.includeTruthTable && sameImage
                    ).toByteArray(Charsets.UTF_8)
                }
            }

            val logicBytes = if (options.logicMode == LogicIncludeMode.SEPARATE && options.wantsAnyLogic && analysis != null) {
                withContext(Dispatchers.Default) {
                    when (options.format) {
                        ImageFormat.PNG -> CircuitImageExporter.renderLogicPng(
                            circuitName = uiState.circuit.name,
                            analysis = analysis,
                            includeExpression = options.includeExpression,
                            includeTruthTable = options.includeTruthTable,
                            textMeasurer = textMeasurer,
                            density = density
                        )
                        ImageFormat.SVG -> CircuitImageExporter.renderLogicSvg(
                            circuitName = uiState.circuit.name,
                            analysis = analysis,
                            includeExpression = options.includeExpression,
                            includeTruthTable = options.includeTruthTable
                        ).toByteArray(Charsets.UTF_8)
                    }
                }
            } else {
                null
            }

            val shareResult = withContext(Dispatchers.IO) {
                runCatching {
                    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                    val authority = "${context.packageName}.fileprovider"
                    val circuitFile = File(
                        exportDir,
                        exportImageFileName(uiState.circuit.name, options.format.extension)
                    )
                    circuitFile.writeBytes(circuitBytes)
                    val circuitUri = FileProvider.getUriForFile(context, authority, circuitFile)

                    val uris = arrayListOf(circuitUri)
                    if (logicBytes != null) {
                        val logicFile = File(
                            exportDir,
                            exportImageFileName("${uiState.circuit.name}-logic", options.format.extension)
                        )
                        logicFile.writeBytes(logicBytes)
                        uris += FileProvider.getUriForFile(context, authority, logicFile)
                    }
                    uris
                }
            }

            val uris = shareResult.getOrNull()
            if (uris == null) {
                snackbarHostState.showSnackbar("Could not prepare image for sharing")
                return@launch
            }

            val intent = if (uris.size > 1) {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = options.format.mimeType
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    if (analysis != null) {
                        putExtra(
                            Intent.EXTRA_TEXT,
                            CircuitImageExporter.formatLogicText(
                                circuitName = uiState.circuit.name,
                                analysis = analysis,
                                includeExpression = options.includeExpression,
                                includeTruthTable = options.includeTruthTable
                            )
                        )
                    }
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                Intent(Intent.ACTION_SEND).apply {
                    type = options.format.mimeType
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            context.startActivity(Intent.createChooser(intent, "Share circuit image"))
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) viewModel.onAppPause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.messageId) {
        val message = uiState.message ?: return@LaunchedEffect
        if (!uiState.messageIsHelper || AppSettings.helperMessagesEnabled) {
            snackbarHostState.currentSnackbarData?.dismiss()
            launch { snackbarHostState.showSnackbar(message) }
            delay(2000)
            snackbarHostState.currentSnackbarData?.dismiss()
        }
        viewModel.consumeMessage()
    }

    fun closeSheets() {
        showPalette = false
        showProperties = false
        showLibrary = false
        showExpression = false
        showLogic = false
        showExportImage = false
    }

    if (showSettings) {
        SettingsScreen(
            snapToGrid = uiState.snapToGrid,
            snapToConnections = uiState.snapToConnections,
            onSnapToGridChange = viewModel::setSnapToGrid,
            onSnapToConnectionsChange = viewModel::setSnapToConnections,
            onReset = {
                AppSettings.resetAll()
                LauncherIconManager.apply(context, AppSettings.launcherIcon)
                viewModel.setSnapToGrid(AppSettings.snapToGrid)
                viewModel.setSnapToConnections(AppSettings.snapToConnections)
            },
            onReplayTutorial = {
                AppSettings.resetOnboarding()
                showSettings = false
                showOnboarding = true
                showTour = false
            },
            onBack = { showSettings = false }
        )
        return
    }

    val canHandleChipBack = uiState.editingIC != null &&
        !showOverflow &&
        !showPalette &&
        !showProperties &&
        !showLibrary &&
        !showExpression &&
        !showLogic &&
        !showExportImage &&
        !showSaveIC &&
        !showFinishChipConfirm
    BackHandler(enabled = canHandleChipBack) {
        if (uiState.isDirty) {
            showFinishChipConfirm = true
        } else {
            viewModel.finishEditingIC()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    if (uiState.editingIC != null) {
                        IconButton(
                            onClick = {
                                if (uiState.isDirty) {
                                    showFinishChipConfirm = true
                                } else {
                                    viewModel.finishEditingIC()
                                }
                            }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Cancel chip editing"
                            )
                        }
                    }
                },
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = uiState.circuit.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 150.dp)
                            )
                            if (uiState.isDirty) {
                                Spacer(Modifier.width(7.dp))
                                Box(
                                    Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(CircuitColors.SignalMetastable)
                                )
                            }
                        }
                        Text(
                            text = if (uiState.editingIC != null) {
                                "Editing chip · ${uiState.circuit.components.size} components"
                            } else {
                                "${uiState.circuit.components.size} components · tick ${uiState.curTick}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.editingIC != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = viewModel::undo,
                        enabled = uiState.canUndo,
                        modifier = tourTarget(TourTargets.Undo)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = uiState.undoDescription?.let { "Undo $it" } ?: "Undo"
                        )
                    }
                    IconButton(
                        onClick = viewModel::redo,
                        enabled = uiState.canRedo,
                        modifier = tourTarget(TourTargets.Redo)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Redo,
                            contentDescription = uiState.redoDescription?.let { "Redo $it" } ?: "Redo"
                        )
                    }
                    IconButton(
                        onClick = {
                            showOverflow = false
                            showSettings = true
                        },
                        modifier = tourTarget(TourTargets.Settings)
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflow = true },
                            modifier = tourTarget(TourTargets.More)
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More actions")
                        }
                        DropdownMenu(
                            expanded = showOverflow,
                            onDismissRequest = { showOverflow = false }
                        ) {
                            if (uiState.editingIC == null) {
                                MenuItem(
                                    icon = Icons.Default.Save,
                                    label = "Save circuit"
                                ) {
                                    showOverflow = false
                                    viewModel.saveCircuit(uiState.circuit.name)
                                }
                            }
                            MenuItem(
                                icon = Icons.Default.Memory,
                                label = if (uiState.editingIC != null) "Update chip" else "Save as IC"
                            ) {
                                showOverflow = false
                                closeSheets()
                                showSaveIC = true
                            }
                            MenuItem(
                                icon = Icons.Default.FolderOpen,
                                label = "Circuit library"
                            ) {
                                showOverflow = false
                                closeSheets()
                                showLibrary = true
                            }
                            MenuItem(
                                icon = Icons.Default.Code,
                                label = "Expression → circuit"
                            ) {
                                showOverflow = false
                                closeSheets()
                                showExpression = true
                            }
                            MenuItem(
                                icon = Icons.Default.Tune,
                                label = "Properties",
                                enabled = uiState.hasSelection
                            ) {
                                showOverflow = false
                                closeSheets()
                                showProperties = true
                            }
                            MenuItem(
                                icon = Icons.Default.ContentCut,
                                label = if (uiState.cutWireMode) "Stop cutting wires" else "Cut wires"
                            ) {
                                showOverflow = false
                                closeSheets()
                                viewModel.toggleCutWireMode()
                            }
                            HorizontalDivider(Modifier.padding(vertical = 4.dp))
                            MenuItem(
                                icon = Icons.Default.Add,
                                label = "New circuit"
                            ) {
                                showOverflow = false
                                viewModel.newCircuit()
                            }
                            MenuItem(
                                icon = Icons.Default.Upload,
                                label = "Import JSON"
                            ) {
                                showOverflow = false
                                importLauncher.launch(arrayOf("*/*"))
                            }
                            MenuItem(
                                icon = Icons.Default.Download,
                                label = "Export JSON"
                            ) {
                                showOverflow = false
                                exportLauncher.launch(exportFileName(uiState.circuit.name))
                            }
                            MenuItem(
                                icon = Icons.Default.Image,
                                label = "Export image"
                            ) {
                                showOverflow = false
                                showExportImage = true
                            }
                            MenuItem(
                                icon = Icons.Default.ZoomOutMap,
                                label = "Fit to screen"
                            ) {
                                showOverflow = false
                                viewModel.requestFit()
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(toolScroll)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        ToolButton(
                            icon = Icons.Default.Add,
                            label = "Add",
                            highlighted = true,
                            modifier = tourTarget(TourTargets.Add),
                            onClick = {
                                closeSheets()
                                showPalette = true
                            }
                        )
                        ToolButton(
                            icon = Icons.Default.Functions,
                            label = "Logic",
                            modifier = tourTarget(TourTargets.Logic),
                            onClick = {
                                closeSheets()
                                showLogic = true
                            }
                        )
                        ToolButton(
                            icon = if (uiState.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                            label = if (uiState.isRunning) "Pause" else "Run",
                            active = uiState.isRunning,
                            modifier = tourTarget(TourTargets.Run),
                            onClick = viewModel::togglePlayPause
                        )
                        ToolButton(
                            icon = Icons.Default.SkipNext,
                            label = "Step",
                            modifier = tourTarget(TourTargets.Step),
                            onClick = viewModel::stepClock
                        )
                        ToolButton(
                            icon = Icons.Default.Refresh,
                            label = "Reset",
                            modifier = tourTarget(TourTargets.Reset),
                            onClick = viewModel::resetSimulation
                        )
                        ToolButton(
                            icon = Icons.Default.ZoomOutMap,
                            label = "Fit",
                            modifier = tourTarget(TourTargets.Fit),
                            onClick = viewModel::requestFit
                        )
                        ToolButton(
                            icon = Icons.Default.CropFree,
                            label = "Select",
                            active = uiState.boxSelectMode,
                            modifier = tourTarget(TourTargets.Select),
                            onClick = {
                                viewModel.toggleBoxSelectMode()
                                viewModel.clearSelection()
                            }
                        )
                        ToolButton(
                            icon = Icons.Default.ContentCut,
                            label = "Cut",
                            active = uiState.cutWireMode,
                            modifier = tourTarget(TourTargets.Cut),
                            onClick = {
                                viewModel.toggleCutWireMode()
                                viewModel.clearSelection()
                            }
                        )
                        ToolButton(
                            icon = Icons.Default.GridOn,
                            label = "Snap",
                            active = uiState.snapToGrid,
                            modifier = tourTarget(TourTargets.Snap),
                            onClick = viewModel::toggleSnapToGrid
                        )
                        ToolButton(
                            icon = Icons.Default.Straighten,
                            label = "Align",
                            active = uiState.snapToConnections,
                            modifier = tourTarget(TourTargets.Align),
                            onClick = viewModel::toggleSnapToConnections
                        )
                        ToolButton(
                            icon = Icons.Default.Tune,
                            label = "Edit",
                            enabled = uiState.hasSelection,
                            modifier = tourTarget(TourTargets.Edit),
                            onClick = {
                                closeSheets()
                                showProperties = true
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            CircuitCanvas(
                uiState = uiState,
                onViewportChanged = viewModel::onViewportChanged,
                onCanvasSizeChanged = viewModel::onCanvasSizeChanged,
                onSelectComponent = viewModel::selectComponent,
                onToggleSwitch = viewModel::toggleSwitch,
                onButtonPressed = viewModel::setButtonPressed,
                onSelectWire = viewModel::selectWire,
                onPortTapped = viewModel::onPortTapped,
                onConnectPorts = viewModel::connectPorts,
                onSplitWire = viewModel::splitWireAndSelect,
                onCutWires = viewModel::cutWires,
                onBeginLiveEdit = viewModel::beginLiveEdit,
                onMoveLive = viewModel::updateLivePositions,
                onResizeLabelLive = viewModel::resizeLabelLive,
                onCommitLiveEdit = viewModel::commitLiveEdit,
                onCancelLiveEdit = viewModel::cancelLiveEdit,
                onSelectInBounds = { bounds -> viewModel.selectInBounds(bounds) },
                onTapEmpty = viewModel::clearSelection
            )

            AnimatedVisibility(
                visible = uiState.hasSelection,
                enter = fadeIn() + slideInVertically(initialOffsetY = { it / 3 }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 3 }),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                SelectionStrip(
                    uiState = uiState,
                    onRotate = { viewModel.rotateSelection() },
                    onDuplicate = viewModel::duplicateSelection,
                    onProperties = {
                        closeSheets()
                        showProperties = true
                    },
                    onDelete = viewModel::deleteSelection
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp)
                    .widthIn(max = 440.dp)
            ) { data ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 4.dp,
                    shadowElevation = 8.dp,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    )
                ) {
                    Text(
                        text = data.visuals.message,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }

            if (uiState.pendingWireFromPortId != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(18.dp),
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(
                            top = if (snackbarHostState.currentSnackbarData != null) 76.dp else 10.dp
                        )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                    ) {
                        Icon(
                            Icons.Default.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Tap a compatible port to connect",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        IconButton(
                            onClick = viewModel::cancelPendingWire,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Cancel wire",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

        if (showOnboarding) {
            OnboardingOverlay(
                onSkip = {
                    AppSettings.completeOnboarding()
                    AppSettings.completeTour()
                    showOnboarding = false
                    showTour = false
                },
                onStartTour = {
                    AppSettings.completeOnboarding()
                    showOnboarding = false
                    showTour = true
                }
            )
        }

        AnimatedVisibility(
            visible = showTour,
            enter = fadeIn(animationSpec = tween(250)),
            exit = fadeOut(animationSpec = tween(200))
        ) {
            GuidedTourOverlay(
                bounds = tourBounds,
                onFinish = {
                    AppSettings.completeTour()
                    toolFocus = null
                    showTour = false
                },
                onStepChanged = { step ->
                    toolFocus = toolTourIndex[step.target]
                }
            )
        }
    }

    if (showPalette) {
        ComponentPaletteSheet(
            selectedCategory = selectedCategory,
            onSelectCategory = { selectedCategory = it },
            onAdd = { kind ->
                viewModel.addComponentAtCenter(kind)
                showPalette = false
            },
            icDefinitions = uiState.icDefinitions,
            onAddIC = { definition ->
                viewModel.addICAtCenter(definition)
                showPalette = false
            },
            onDismiss = { showPalette = false }
        )
    }

    if (showLogic) {
        CircuitLogicSheet(
            uiState = uiState,
            onDismiss = { showLogic = false }
        )
    }

    if (showExportImage) {
        val definitions = remember(uiState.icDefinitions) {
            uiState.icDefinitions.associateBy { it.id }
        }
        val analysis = remember(uiState.circuit, definitions) {
            CircuitLogicAnalyzer.analyze(uiState.circuit, definitions)
        }
        ExportImageDialog(
            analysis = analysis,
            onDismiss = { showExportImage = false },
            onSave = ::startSaveImage,
            onShare = ::startShareImage
        )
    }

    if (showProperties) {
        PropertiesSheet(
            uiState = uiState,
            onDismiss = { showProperties = false },
            onLabel = viewModel::setLabel,
            onText = viewModel::setText,
            onRotation = viewModel::setRotation,
            onInputCount = viewModel::setInputCount,
            onSelectCount = viewModel::setSelectCount,
            onBitWidth = viewModel::setBitWidth,
            onConstantValue = viewModel::setConstantValue,
            onColor = viewModel::setColor,
            onLabelFont = viewModel::setLabelFont,
            onLabelStyle = viewModel::setLabelStyle,
            onLabelWeight = viewModel::setLabelWeight,
            onLabelBackground = viewModel::setLabelBackground,
            onLabelBackgroundColor = viewModel::setLabelBackgroundColor,
            onLabelWidth = viewModel::setLabelWidth,
            onLabelHeight = viewModel::setLabelHeight,
            onDelay = viewModel::setDelayTicks,
            onPaused = viewModel::setPaused,
            onChannels = viewModel::setChannels,
            onSamples = viewModel::setSamples,
            onWireColor = viewModel::setWireColor,
            onDuplicate = viewModel::duplicateSelection,
            onDelete = viewModel::deleteSelection
        )
    }

    if (showLibrary) {
        CircuitLibrarySheet(
            uiState = uiState,
            sampleNames = sampleNames,
            onDismiss = { showLibrary = false },
            onSave = viewModel::saveCircuit,
            onLoad = viewModel::loadSaved,
            onDelete = viewModel::deleteSaved,
            onDuplicate = viewModel::duplicateSaved,
            onNew = viewModel::newCircuit,
            onLoadSample = viewModel::loadSample,
            onImport = { importLauncher.launch(arrayOf("*/*")) },
            onExport = { exportLauncher.launch(exportFileName(uiState.circuit.name)) },
            onPackageIC = {
                showLibrary = false
                showSaveIC = true
            },
            onEditIC = { chip ->
                showLibrary = false
                viewModel.editIC(chip)
            },
            onDeleteIC = viewModel::deleteIC
        )
    }

    if (showExpression) {
        ExpressionToCircuitDialog(
            onDismiss = { showExpression = false },
            onGenerate = { expression, useChipPins ->
                viewModel.generateFromExpression(expression, useChipPins)
                showExpression = false
            }
        )
    }

    if (showSaveIC) {
        val editingDefinition = uiState.editingIC
        SaveICDialog(
            defaultName = editingDefinition?.name ?: uiState.circuit.name,
            pins = ICDefinition.packagePins(
                circuit = uiState.circuit,
                sideOverrides = editingDefinition?.let { definition ->
                    (definition.inputs + definition.outputs)
                        .associate { it.componentId to it.side }
                }.orEmpty()
            ),
            editing = editingDefinition != null,
            onDismiss = { showSaveIC = false },
            onConfirm = { name, sides ->
                val saved = if (editingDefinition != null) {
                    viewModel.updateIC(name, sides)
                } else {
                    viewModel.packageCurrentAsIC(name, sides)
                }
                if (saved) showSaveIC = false
            }
        )
    }

    if (showFinishChipConfirm) {
        AlertDialog(
            onDismissRequest = { showFinishChipConfirm = false },
            title = { Text("Discard chip changes?") },
            text = {
                Text(
                    "Your changes to \"${uiState.editingIC?.name ?: "this chip"}\" " +
                        "have not been saved yet."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showFinishChipConfirm = false
                        viewModel.finishEditingIC()
                    }
                ) {
                    Text("Discard")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFinishChipConfirm = false }) {
                    Text("Keep editing")
                }
            }
        )
    }
}

@Composable
private fun SelectionStrip(
    uiState: CircuitUiState,
    onRotate: () -> Unit,
    onDuplicate: () -> Unit,
    onProperties: () -> Unit,
    onDelete: () -> Unit
) {
    val label = when {
        uiState.selectedComponentIds.size == 1 ->
            uiState.singleSelectedComponent?.label?.ifBlank { "1 component" } ?: "1 component"
        uiState.selectedComponentIds.size > 1 -> "${uiState.selectedComponentIds.size} selected"
        uiState.selectedWireId != null -> "Wire selected"
        else -> ""
    }
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        tonalElevation = 6.dp,
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            if (uiState.selectedComponentIds.isNotEmpty()) {
                AssistChip(
                    onClick = onRotate,
                    label = { Text("Rotate") },
                    leadingIcon = {
                        Icon(Icons.Default.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )
                AssistChip(
                    onClick = onDuplicate,
                    label = { Text("Duplicate") },
                    leadingIcon = {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )
            }
            AssistChip(
                onClick = onProperties,
                label = { Text("Properties") },
                leadingIcon = {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            )
            AssistChip(
                onClick = onDelete,
                label = { Text(if (uiState.selectedWireId != null) "Cut wire" else "Delete") },
                leadingIcon = {
                    Icon(
                        if (uiState.selectedWireId != null) Icons.Default.ContentCut else Icons.Default.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
        }
    }
}

@Composable
private fun ToolButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    active: Boolean = false,
    highlighted: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val tint = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
        active || highlighted -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(50.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.surface
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 5.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(21.dp))
        Spacer(Modifier.size(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
private fun MenuItem(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        enabled = enabled,
        onClick = onClick
    )
}

private fun exportFileName(name: String): String {
    val safe = name.trim()
        .replace(Regex("[^A-Za-z0-9._-]+"), "_")
        .trim('_', '.')
        .ifBlank { "circuit" }
    return if (safe.endsWith(".oc.json")) safe else "$safe.oc.json"
}

private fun exportImageFileName(name: String, extension: String): String {
    val safe = name.trim()
        .replace(Regex("[^A-Za-z0-9._-]+"), "_")
        .trim('_', '.')
        .ifBlank { "circuit" }
    return "$safe.$extension"
}
