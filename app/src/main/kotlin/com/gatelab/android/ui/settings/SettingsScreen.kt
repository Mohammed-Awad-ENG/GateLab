package com.gatelab.android.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gatelab.android.R
import com.gatelab.android.ui.Viewport
import com.gatelab.android.ui.render.ComponentRenderer
import com.gatelab.android.ui.render.GridRenderer
import com.gatelab.android.ui.render.WireRenderer
import com.gatelab.android.ui.theme.AppSettings
import com.gatelab.android.ui.theme.CircuitTheme
import com.gatelab.android.ui.theme.LauncherIcon
import com.gatelab.android.ui.theme.LauncherIconManager
import com.gatelab.core.circuit.ComponentGeometry
import com.gatelab.core.circuit.ComponentKind
import com.gatelab.core.circuit.DigitalSimulator
import com.gatelab.core.circuit.SampleCircuits
import com.gatelab.core.circuit.Signal
import kotlin.math.min

private const val GITHUB_URL = "https://github.com/Mohammed-Awad-ENG"
private const val LINKEDIN_URL = "https://www.linkedin.com/in/mohammed-awd-18185537a/"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    snapToGrid: Boolean,
    snapToConnections: Boolean,
    onSnapToGridChange: (Boolean) -> Unit,
    onSnapToConnectionsChange: (Boolean) -> Unit,
    onReset: () -> Unit,
    onReplayTutorial: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val theme = AppSettings.theme
    var showThemeEditor by remember { mutableStateOf(false) }
    var editingTheme by remember { mutableStateOf<CircuitTheme?>(null) }
    var themeToDelete by remember { mutableStateOf<CircuitTheme?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            SectionHeader(
                title = "Appearance",
                description = "Pick a palette for the editor. The preview and the whole app update immediately."
            )

            ThemePreview(theme = theme)
            Spacer(Modifier.height(8.dp))
            Text(
                text = theme.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = theme.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))

            AppSettings.availableThemes.chunked(2).forEach { rowThemes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowThemes.forEach { candidate ->
                        ThemeCard(
                            theme = candidate,
                            selected = candidate.id == theme.id,
                            onClick = { AppSettings.setTheme(candidate.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowThemes.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            if (theme.isCustom) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(
                        onClick = {
                            editingTheme = theme
                            showThemeEditor = true
                        }
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Edit theme")
                    }
                    TextButton(
                        onClick = { themeToDelete = theme },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Delete")
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    editingTheme = null
                    showThemeEditor = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    Icons.Default.Palette,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Create custom theme")
            }

            HorizontalDivider(Modifier.padding(vertical = 10.dp))
            SectionHeader(
                title = "App icon",
                description = "Choose the icon shown on your home screen. Your launcher may take a moment to refresh."
            )

            LauncherIcon.entries.chunked(2).forEach { rowIcons ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowIcons.forEach { icon ->
                        LauncherIconCard(
                            icon = icon,
                            selected = icon.id == AppSettings.launcherIconId,
                            onClick = {
                                AppSettings.updateLauncherIcon(icon.id)
                                LauncherIconManager.apply(context, icon)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowIcons.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            HorizontalDivider(Modifier.padding(vertical = 10.dp))
            SectionHeader(
                title = "Canvas",
                description = "Tune how the schematic is drawn and how it responds to touch."
            )

            SettingSwitchRow(
                icon = Icons.Default.GridOn,
                title = "Show grid",
                description = "Display the drafting grid behind the circuit.",
                checked = AppSettings.showGrid,
                onCheckedChange = AppSettings::updateShowGrid
            )
            SettingSwitchRow(
                icon = Icons.Default.TextFields,
                title = "Component labels",
                description = "Show names beside inputs, outputs and other components.",
                checked = AppSettings.showComponentLabels,
                onCheckedChange = AppSettings::updateShowComponentLabels
            )
            SettingSwitchRow(
                icon = Icons.Default.TextFields,
                title = "Hide default part labels",
                description = "Hide labels like AND, OR and XOR. Inputs, chips and custom labels stay visible.",
                checked = AppSettings.hideDefaultComponentLabels,
                onCheckedChange = AppSettings::updateHideDefaultComponentLabels
            )
            SettingSwitchRow(
                icon = Icons.Default.GridOn,
                title = "Snap to grid",
                description = "Align moved components and junctions to the grid.",
                checked = snapToGrid,
                onCheckedChange = onSnapToGridChange
            )
            SettingSwitchRow(
                icon = Icons.Default.Link,
                title = "Snap to connections",
                description = "Show alignment guides when ports line up.",
                checked = snapToConnections,
                onCheckedChange = onSnapToConnectionsChange
            )
            SettingSwitchRow(
                icon = Icons.Default.Brightness6,
                title = "Keep screen on",
                description = "Prevent the display from sleeping while editing.",
                checked = AppSettings.keepScreenOn,
                onCheckedChange = AppSettings::updateKeepScreenOn
            )
            SettingSwitchRow(
                icon = Icons.Default.Vibration,
                title = "Haptic feedback",
                description = "Vibrate briefly when a wire connects or is cut.",
                checked = AppSettings.hapticsEnabled,
                onCheckedChange = AppSettings::updateHapticsEnabled
            )
            SettingSwitchRow(
                icon = Icons.Default.Info,
                title = "Helper messages",
                description = "Show brief tips and confirmations above the bottom toolbar.",
                checked = AppSettings.helperMessagesEnabled,
                onCheckedChange = AppSettings::updateHelperMessagesEnabled
            )

            HorizontalDivider(Modifier.padding(vertical = 10.dp))
            SectionHeader(title = "Developer")
            DeveloperCard()

            Spacer(Modifier.height(14.dp))
            OutlinedButton(
                onClick = onReplayTutorial,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    Icons.Default.Replay,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Replay onboarding and tour")
            }

            Spacer(Modifier.height(16.dp))
            TextButton(
                onClick = onReset,
                modifier = Modifier.align(Alignment.Start)
            ) {
                Text("Reset all settings")
            }
            Text(
                text = "This only resets app preferences. Your circuits are not affected.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 24.dp)
            )
        }
    }

    if (showThemeEditor) {
        CustomThemeEditorDialog(
            existing = editingTheme,
            onDismiss = {
                showThemeEditor = false
                editingTheme = null
            },
            onSave = { spec ->
                AppSettings.saveCustomTheme(spec)
                showThemeEditor = false
                editingTheme = null
            },
            onDelete = editingTheme?.takeIf { it.isCustom }?.let { existing ->
                {
                    themeToDelete = existing
                    showThemeEditor = false
                    editingTheme = null
                }
            }
        )
    }

    themeToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { themeToDelete = null },
            title = { Text("Delete custom theme?") },
            text = { Text("\"${target.name}\" will be removed from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        AppSettings.deleteCustomTheme(target.id)
                        themeToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { themeToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String, description: String? = null) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground
    )
    if (description != null) {
        Spacer(Modifier.height(3.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun ThemePreview(theme: CircuitTheme) {
    val palette = theme.palette
    val textMeasurer = rememberTextMeasurer()
    val shape = RoundedCornerShape(14.dp)

    val previewCircuit = remember {
        val base = SampleCircuits.halfAdder()
        base.components.values
            .filter { it.kind == ComponentKind.SWITCH }
            .fold(base) { circuit, switch -> circuit.setComponentActive(switch.id, true) }
    }
    val previewSignals = remember(previewCircuit) {
        DigitalSimulator(previewCircuit).apply { reset() }.getAllSignals()
    }
    val selectedComponentId = remember(previewCircuit) {
        previewCircuit.components.values
            .firstOrNull { it.kind == ComponentKind.AND }
            ?.id
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .clip(shape)
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline), shape)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(palette.canvasBackground)

            val bounds = ComponentGeometry.circuitBounds(previewCircuit, padding = 0.6f)
                ?: return@Canvas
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

            with(GridRenderer) { drawGrid(viewport) }

            for (wire in previewCircuit.wires.values) {
                val signal = previewSignals[wire.fromPortId]
                    ?: previewSignals[wire.toPortId]
                    ?: Signal.OFF
                with(WireRenderer) {
                    drawWire(
                        viewport = viewport,
                        circuit = previewCircuit,
                        wire = wire,
                        signal = signal,
                        selected = false
                    )
                }
            }

            for (component in previewCircuit.components.values) {
                with(ComponentRenderer) {
                    drawComponent(
                        circuit = previewCircuit,
                        component = component,
                        signals = previewSignals,
                        viewport = viewport,
                        selected = component.id == selectedComponentId,
                        textMeasurer = textMeasurer
                    )
                }
            }
        }

        Text(
            text = "Live preview",
            style = MaterialTheme.typography.labelSmall,
            color = palette.mutedText,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
        )
    }
}

@Composable
private fun ThemeCard(
    theme: CircuitTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        )
    ) {
        Column(Modifier.padding(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                ThemeSwatch(theme.palette.canvasBackground)
                ThemeSwatch(theme.palette.componentFill)
                ThemeSwatch(theme.palette.signalOn)
                ThemeSwatch(theme.palette.componentSelectedBorder)
            }
            Spacer(Modifier.height(9.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = theme.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (selected) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Selected theme",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = if (theme.isCustom) {
                    "Custom · ${if (theme.isDark) "Dark" else "Light"}"
                } else {
                    if (theme.isDark) "Dark" else "Light"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LauncherIconCard(
    icon: LauncherIcon,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        )
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Image(
                    painter = painterResource(icon.previewRes),
                    contentDescription = "${icon.label} app icon",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "Selected app icon",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = icon.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ThemeSwatch(color: androidx.compose.ui.graphics.Color) {
    Box(
        Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), CircleShape)
    )
}

@Composable
private fun SettingSwitchRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun DeveloperCard() {
    val uriHandler = LocalUriHandler.current

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.user_mohammed),
                contentDescription = "Portrait of Mohammed Awad",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .border(
                        BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                        CircleShape
                    )
            )
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    "Mohammed Awad",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Developer",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        SocialLinkRow(
            icon = painterResource(R.drawable.ic_github),
            label = "GitHub",
            handle = "@Mohammed-Awad-ENG",
            onClick = { uriHandler.openUri(GITHUB_URL) }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SocialLinkRow(
            icon = painterResource(R.drawable.ic_linkedin),
            label = "LinkedIn",
            handle = "Mohammed Awad",
            onClick = { uriHandler.openUri(LINKEDIN_URL) }
        )
    }
}

@Composable
private fun SocialLinkRow(
    icon: androidx.compose.ui.graphics.painter.Painter,
    label: String,
    handle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(
                handle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = "Open $label",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}
