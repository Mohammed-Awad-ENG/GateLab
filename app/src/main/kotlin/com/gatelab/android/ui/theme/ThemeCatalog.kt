package com.gatelab.android.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Palette tokens used by the schematic renderer. Themes are deliberately built from
 * instrument, drafting and workshop references rather than the default gradient-heavy
 * palettes that generated UIs tend to converge on.
 */
data class CircuitPalette(
    val canvasBackground: Color,
    val gridMinor: Color,
    val gridMajor: Color,
    val componentFill: Color,
    val componentFillAlt: Color,
    val componentBorder: Color,
    val componentSelectedBorder: Color,
    val componentText: Color,
    val mutedText: Color,
    val faceBackground: Color,
    val segmentOff: Color,
    val signalOn: Color,
    val signalOff: Color,
    val signalMetastable: Color,
    val wireDefault: Color,
    val pendingWire: Color,
    val snapHighlight: Color,
    val alignmentGuide: Color,
    val selectionBox: Color,
    val ledRed: Color,
    val ledGreen: Color,
    val ledBlue: Color,
    val ledYellow: Color,
    val ledWhite: Color,
    val scopeChannels: List<Color>
)

data class CircuitTheme(
    val id: String,
    val name: String,
    val description: String,
    val isDark: Boolean,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val error: Color,
    val onError: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val palette: CircuitPalette,
    val isCustom: Boolean = false
) {
    val colorScheme: ColorScheme by lazy { buildColorScheme() }

    private fun buildColorScheme(): ColorScheme {
        val base = if (isDark) darkColorScheme() else lightColorScheme()
        return base.copy(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accentContainer,
            onPrimaryContainer = onAccentContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = blend(secondary, surface, 0.20f),
            onSecondaryContainer = palette.componentText,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = blend(tertiary, surface, 0.20f),
            onTertiaryContainer = palette.componentText,
            background = palette.canvasBackground,
            onBackground = palette.componentText,
            surface = surface,
            onSurface = palette.componentText,
            surfaceVariant = surfaceAlt,
            onSurfaceVariant = palette.mutedText,
            surfaceTint = accent,
            surfaceContainerLowest = if (isDark) palette.faceBackground else surfaceAlt,
            surfaceContainerLow = surface,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceAlt,
            surfaceContainerHighest = surfaceAlt,
            surfaceDim = surface,
            surfaceBright = surfaceAlt,
            outline = palette.componentBorder,
            outlineVariant = palette.gridMajor,
            error = error,
            onError = onError,
            errorContainer = blend(error, surface, if (isDark) 0.24f else 0.16f),
            onErrorContainer = palette.componentText,
            inverseSurface = palette.componentText,
            inverseOnSurface = palette.canvasBackground,
            inversePrimary = accent,
            scrim = Color.Black
        )
    }
}

private fun blend(top: Color, bottom: Color, amount: Float): Color = Color(
    red = top.red * amount + bottom.red * (1f - amount),
    green = top.green * amount + bottom.green * (1f - amount),
    blue = top.blue * amount + bottom.blue * (1f - amount),
    alpha = 1f
)

private fun palette(
    canvas: Long,
    gridMinor: Long,
    gridMajor: Long,
    fill: Long,
    fillAlt: Long,
    border: Long,
    selected: Long,
    text: Long,
    muted: Long,
    face: Long,
    segmentOff: Long,
    on: Long,
    off: Long,
    metastable: Long,
    wire: Long,
    pending: Long,
    snap: Long,
    alignment: Long,
    selection: Long,
    ledRed: Long,
    ledGreen: Long,
    ledBlue: Long,
    ledYellow: Long,
    ledWhite: Long,
    scope: List<Long>
) = CircuitPalette(
    canvasBackground = Color(canvas),
    gridMinor = Color(gridMinor),
    gridMajor = Color(gridMajor),
    componentFill = Color(fill),
    componentFillAlt = Color(fillAlt),
    componentBorder = Color(border),
    componentSelectedBorder = Color(selected),
    componentText = Color(text),
    mutedText = Color(muted),
    faceBackground = Color(face),
    segmentOff = Color(segmentOff),
    signalOn = Color(on),
    signalOff = Color(off),
    signalMetastable = Color(metastable),
    wireDefault = Color(wire),
    pendingWire = Color(pending),
    snapHighlight = Color(snap),
    alignmentGuide = Color(alignment),
    selectionBox = Color(selection),
    ledRed = Color(ledRed),
    ledGreen = Color(ledGreen),
    ledBlue = Color(ledBlue),
    ledYellow = Color(ledYellow),
    ledWhite = Color(ledWhite),
    scopeChannels = scope.map(::Color)
)

private val OriginalPalette = palette(
    canvas = 0xFF0B1017,
    gridMinor = 0xFF141C26,
    gridMajor = 0xFF1F2B3A,
    fill = 0xFF17212D,
    fillAlt = 0xFF1D2938,
    border = 0xFF465A72,
    selected = 0xFF38BDF8,
    text = 0xFFE2E8F0,
    muted = 0xFF94A3B8,
    face = 0xFF0A121B,
    segmentOff = 0xFF263342,
    on = 0xFF22C55E,
    off = 0xFF7C8FA6,
    metastable = 0xFFF59E0B,
    wire = 0xFF94A3B8,
    pending = 0xFF38BDF8,
    snap = 0xFF22D3EE,
    alignment = 0xFF22D3EE,
    selection = 0xFF38BDF8,
    ledRed = 0xFFEF4444,
    ledGreen = 0xFF22C55E,
    ledBlue = 0xFF3B82F6,
    ledYellow = 0xFFFACC15,
    ledWhite = 0xFFF8FAFC,
    scope = listOf(
        0xFF22C55E, 0xFF38BDF8, 0xFFF59E0B, 0xFFF472B6,
        0xFFA78BFA, 0xFF2DD4BF, 0xFFFB7185, 0xFFFACC15
    )
)

private val SlateLabPalette = palette(
    canvas = 0xFF0D1112,
    gridMinor = 0xFF161C1D,
    gridMajor = 0xFF242E30,
    fill = 0xFF1A2224,
    fillAlt = 0xFF222C2E,
    border = 0xFF53686A,
    selected = 0xFFD7A85A,
    text = 0xFFE6ECEA,
    muted = 0xFF9FB0AD,
    face = 0xFF0A0F10,
    segmentOff = 0xFF2B3637,
    on = 0xFF7FBF6A,
    off = 0xFF7D8D8A,
    metastable = 0xFFD9A441,
    wire = 0xFF92A3A0,
    pending = 0xFFC9A45C,
    snap = 0xFFE6C77A,
    alignment = 0xFF8FB3A8,
    selection = 0xFFD7A85A,
    ledRed = 0xFFD9534F,
    ledGreen = 0xFF6FBF73,
    ledBlue = 0xFF5B8DEF,
    ledYellow = 0xFFE3C14B,
    ledWhite = 0xFFF2F4F3,
    scope = listOf(
        0xFF7FBF6A, 0xFFD7A85A, 0xFF6FA8C7, 0xFFD97A6A,
        0xFFA9B86A, 0xFF6FBF9A, 0xFFD9A441, 0xFF92A3A0
    )
)

private val OscilloscopePalette = palette(
    canvas = 0xFF07110C,
    gridMinor = 0xFF0C1D14,
    gridMajor = 0xFF163828,
    fill = 0xFF0C1A12,
    fillAlt = 0xFF11251A,
    border = 0xFF2F6B49,
    selected = 0xFFC8B45C,
    text = 0xFFD9F2DF,
    muted = 0xFF87B79A,
    face = 0xFF050C08,
    segmentOff = 0xFF16301F,
    on = 0xFF82E39A,
    off = 0xFF5F8C72,
    metastable = 0xFFD9B95C,
    wire = 0xFF79B58C,
    pending = 0xFFE4D07A,
    snap = 0xFFF0E3A0,
    alignment = 0xFF5FAE7D,
    selection = 0xFFC8B45C,
    ledRed = 0xFFD86A5F,
    ledGreen = 0xFF82E39A,
    ledBlue = 0xFF77B7D6,
    ledYellow = 0xFFE2C75B,
    ledWhite = 0xFFE6F3E9,
    scope = listOf(
        0xFF82E39A, 0xFFD9B95C, 0xFF77B7D6, 0xFFD86A5F,
        0xFFA8C686, 0xFF7CC7B0, 0xFFE39B6A, 0xFFE2C75B
    )
)

private val BlueprintPalette = palette(
    canvas = 0xFF0C2340,
    gridMinor = 0xFF102B4B,
    gridMajor = 0xFF1B3F68,
    fill = 0xFF102C4F,
    fillAlt = 0xFF153A63,
    border = 0xFF4F7FA8,
    selected = 0xFFF0D27B,
    text = 0xFFE6F1F7,
    muted = 0xFFA9C2D4,
    face = 0xFF08182C,
    segmentOff = 0xFF1F3F5E,
    on = 0xFF8FD3A8,
    off = 0xFF8BA6B8,
    metastable = 0xFFE9B86A,
    wire = 0xFFB6CCD9,
    pending = 0xFFF0D27B,
    snap = 0xFFF5E1A4,
    alignment = 0xFF7CB2D9,
    selection = 0xFFF0D27B,
    ledRed = 0xFFE07A6A,
    ledGreen = 0xFF8FD3A8,
    ledBlue = 0xFF8AB8E6,
    ledYellow = 0xFFE8C96B,
    ledWhite = 0xFFEDF5FA,
    scope = listOf(
        0xFF8FD3A8, 0xFFF0D27B, 0xFF7CB2D9, 0xFFE07A6A,
        0xFFC9D6A2, 0xFF6FB7B0, 0xFFE9B86A, 0xFFB6CCD9
    )
)

private val SolderingPalette = palette(
    canvas = 0xFF15110F,
    gridMinor = 0xFF221C18,
    gridMajor = 0xFF362C25,
    fill = 0xFF211A16,
    fillAlt = 0xFF2A211B,
    border = 0xFF6B5748,
    selected = 0xFFE08B4A,
    text = 0xFFF0E6DC,
    muted = 0xFFB5A295,
    face = 0xFF100C0A,
    segmentOff = 0xFF3A2E26,
    on = 0xFF9BCB6B,
    off = 0xFF9A887B,
    metastable = 0xFFF0B45A,
    wire = 0xFFC0A993,
    pending = 0xFFE8A05D,
    snap = 0xFFF2C27F,
    alignment = 0xFFD5A06B,
    selection = 0xFFE08B4A,
    ledRed = 0xFFD96B5B,
    ledGreen = 0xFF9BCB6B,
    ledBlue = 0xFF7FA9CC,
    ledYellow = 0xFFE8BE62,
    ledWhite = 0xFFF5EEE7,
    scope = listOf(
        0xFF9BCB6B, 0xFFE08B4A, 0xFF7FA9CC, 0xFFD96B5B,
        0xFFD6B45C, 0xFF7FB7A1, 0xFFC88E6A, 0xFFC0A993
    )
)

private val DraftingPaperPalette = palette(
    canvas = 0xFFF3F5F2,
    gridMinor = 0xFFE6EAE4,
    gridMajor = 0xFFD3DAD1,
    fill = 0xFFFBFCFA,
    fillAlt = 0xFFEEF2EC,
    border = 0xFF7D8F8B,
    selected = 0xFF2F5F8A,
    text = 0xFF1E2A28,
    muted = 0xFF5C6C69,
    face = 0xFFEDF1EB,
    segmentOff = 0xFFC9D2C8,
    on = 0xFF2F7D4A,
    off = 0xFF6C7A78,
    metastable = 0xFFA85F00,
    wire = 0xFF4F6462,
    pending = 0xFF2F5F8A,
    snap = 0xFF1F6F8B,
    alignment = 0xFF4C7C9C,
    selection = 0xFF2F5F8A,
    ledRed = 0xFFB3261E,
    ledGreen = 0xFF2F7D4A,
    ledBlue = 0xFF2F5F8A,
    ledYellow = 0xFF8D6200,
    ledWhite = 0xFFF7F8F6,
    scope = listOf(
        0xFF2F7D4A, 0xFF2F5F8A, 0xFFB23A2E, 0xFFA85F00,
        0xFF4C7C9C, 0xFF1F6F8B, 0xFF6E7B3A, 0xFF7A5C3E
    )
)

private val HighVisPalette = palette(
    canvas = 0xFFE9EAE5,
    gridMinor = 0xFFDDDFD8,
    gridMajor = 0xFFC8CBC2,
    fill = 0xFFF8F9F5,
    fillAlt = 0xFFEEF0EA,
    border = 0xFF70786D,
    selected = 0xFF4F6100,
    text = 0xFF1C1F1B,
    muted = 0xFF5A6259,
    face = 0xFFEEF0EA,
    segmentOff = 0xFFC6CBC0,
    on = 0xFF2F7D4A,
    off = 0xFF6B7268,
    metastable = 0xFFA85F00,
    wire = 0xFF4F5A50,
    pending = 0xFF4F6100,
    snap = 0xFF6B7F00,
    alignment = 0xFF7C8A3A,
    selection = 0xFF4F6100,
    ledRed = 0xFFB3261E,
    ledGreen = 0xFF2F7D4A,
    ledBlue = 0xFF2B5F8A,
    ledYellow = 0xFFA87900,
    ledWhite = 0xFFFAFBF8,
    scope = listOf(
        0xFF2F7D4A, 0xFF4F6100, 0xFFB3261E, 0xFFA85F00,
        0xFF2B5F8A, 0xFF6B7F8A, 0xFF6E7B3A, 0xFF7A5A2E
    )
)

private val BakelitePalette = palette(
    canvas = 0xFF1B1411,
    gridMinor = 0xFF2A201B,
    gridMajor = 0xFF45352B,
    fill = 0xFF2A1F19,
    fillAlt = 0xFF352720,
    border = 0xFF7A5E4A,
    selected = 0xFFC9A227,
    text = 0xFFF1E8D8,
    muted = 0xFFBFAE97,
    face = 0xFF130E0B,
    segmentOff = 0xFF4A392D,
    on = 0xFFE0B44A,
    off = 0xFF9A8974,
    metastable = 0xFFB55239,
    wire = 0xFFD3B58C,
    pending = 0xFFD9B24C,
    snap = 0xFFE8CF83,
    alignment = 0xFFB89A6A,
    selection = 0xFFC9A227,
    ledRed = 0xFFB54832,
    ledGreen = 0xFFD8B24A,
    ledBlue = 0xFF6F9BBE,
    ledYellow = 0xFFE8C45A,
    ledWhite = 0xFFF5EFE3,
    scope = listOf(
        0xFFE0B44A, 0xFFB55239, 0xFF6F9BBE, 0xFF7FA65A,
        0xFFD3B58C, 0xFFC88E6A, 0xFFE8CF83, 0xFF9A8974
    )
)

private val PorcelainPalette = palette(
    canvas = 0xFFE7ECEE,
    gridMinor = 0xFFD7DEE1,
    gridMajor = 0xFFC1CCD1,
    fill = 0xFFF7FAFB,
    fillAlt = 0xFFEDF2F4,
    border = 0xFF8A9BA3,
    selected = 0xFF1D6FA3,
    text = 0xFF182327,
    muted = 0xFF55676E,
    face = 0xFFEEF3F5,
    segmentOff = 0xFFC5D0D5,
    on = 0xFF2E7D5B,
    off = 0xFF6E8188,
    metastable = 0xFFA65E00,
    wire = 0xFF4E6A75,
    pending = 0xFF1D6FA3,
    snap = 0xFF2D8FBF,
    alignment = 0xFF5D93AD,
    selection = 0xFF1D6FA3,
    ledRed = 0xFFB23A3A,
    ledGreen = 0xFF2E7D5B,
    ledBlue = 0xFF1D6FA3,
    ledYellow = 0xFFA97900,
    ledWhite = 0xFFF7FAFB,
    scope = listOf(
        0xFF2E7D5B, 0xFF1D6FA3, 0xFFB23A3A, 0xFFA65E00,
        0xFF2D8FBF, 0xFF5D93AD, 0xFF7A7B3A, 0xFF7A5A2E
    )
)

object ThemeCatalog {

    val original = CircuitTheme(
        id = "original",
        name = "Original",
        description = "The original steel-blue GateLab palette.",
        isDark = true,
        accent = Color(0xFF38BDF8),
        onAccent = Color(0xFF082032),
        accentContainer = Color(0xFF10344A),
        onAccentContainer = Color(0xFFBAE6FD),
        secondary = Color(0xFF22C55E),
        onSecondary = Color(0xFF052E16),
        tertiary = Color(0xFFF59E0B),
        onTertiary = Color(0xFF2A1A06),
        error = Color(0xFFEF4444),
        onError = Color(0xFF2B0D08),
        surface = Color(0xFF111923),
        surfaceAlt = Color(0xFF1B2634),
        palette = OriginalPalette
    )

    val slateLab = CircuitTheme(
        id = "slate-lab",
        name = "Slate Lab",
        description = "Graphite bench, brass controls, muted signals.",
        isDark = true,
        accent = Color(0xFFD7A85A),
        onAccent = Color(0xFF221A0A),
        accentContainer = Color(0xFF3B2F19),
        onAccentContainer = Color(0xFFF3D89B),
        secondary = Color(0xFF7FBF6A),
        onSecondary = Color(0xFF10200D),
        tertiary = Color(0xFFC97B6A),
        onTertiary = Color(0xFF24100C),
        error = Color(0xFFE06C5A),
        onError = Color(0xFF2B0D08),
        surface = Color(0xFF111719),
        surfaceAlt = Color(0xFF182022),
        palette = SlateLabPalette
    )

    val oscilloscope = CircuitTheme(
        id = "oscilloscope",
        name = "Oscilloscope",
        description = "Phosphor traces on a scope graticule.",
        isDark = true,
        accent = Color(0xFFC8B45C),
        onAccent = Color(0xFF1A1608),
        accentContainer = Color(0xFF353019),
        onAccentContainer = Color(0xFFEFE2B0),
        secondary = Color(0xFF82E39A),
        onSecondary = Color(0xFF062010),
        tertiary = Color(0xFFD9B95C),
        onTertiary = Color(0xFF221B08),
        error = Color(0xFFE07A6A),
        onError = Color(0xFF2B0D08),
        surface = Color(0xFF0A1710),
        surfaceAlt = Color(0xFF0E2117),
        palette = OscilloscopePalette
    )

    val blueprint = CircuitTheme(
        id = "blueprint",
        name = "Blueprint",
        description = "Drafting blue, chalk lines, yellow markup.",
        isDark = true,
        accent = Color(0xFFF0D27B),
        onAccent = Color(0xFF1E1808),
        accentContainer = Color(0xFF39331D),
        onAccentContainer = Color(0xFFF8E8B8),
        secondary = Color(0xFF8FD3A8),
        onSecondary = Color(0xFF082016),
        tertiary = Color(0xFF7CB2D9),
        onTertiary = Color(0xFF081B2A),
        error = Color(0xFFE2837A),
        onError = Color(0xFF2B0D08),
        surface = Color(0xFF102944),
        surfaceAlt = Color(0xFF163657),
        palette = BlueprintPalette
    )

    val soldering = CircuitTheme(
        id = "soldering",
        name = "Soldering Station",
        description = "Warm charcoal, copper, and flux.",
        isDark = true,
        accent = Color(0xFFE08B4A),
        onAccent = Color(0xFF261207),
        accentContainer = Color(0xFF3F2414),
        onAccentContainer = Color(0xFFF5CEAC),
        secondary = Color(0xFF9BCB6B),
        onSecondary = Color(0xFF13200A),
        tertiary = Color(0xFFF0B45A),
        onTertiary = Color(0xFF2A1A06),
        error = Color(0xFFD96B5B),
        onError = Color(0xFF2B0D08),
        surface = Color(0xFF1B1512),
        surfaceAlt = Color(0xFF241C17),
        palette = SolderingPalette
    )

    val draftingPaper = CircuitTheme(
        id = "drafting-paper",
        name = "Drafting Paper",
        description = "Cool paper, ink blue, red-pencil marks.",
        isDark = false,
        accent = Color(0xFF2F5F8A),
        onAccent = Color(0xFFFFFFFF),
        accentContainer = Color(0xFFD8E4EF),
        onAccentContainer = Color(0xFF163A59),
        secondary = Color(0xFF2F7D4A),
        onSecondary = Color(0xFFFFFFFF),
        tertiary = Color(0xFFB23A2E),
        onTertiary = Color(0xFFFFFFFF),
        error = Color(0xFFB3261E),
        onError = Color(0xFFFFFFFF),
        surface = Color(0xFFFAFBF9),
        surfaceAlt = Color(0xFFFFFFFF),
        palette = DraftingPaperPalette
    )

    val highVis = CircuitTheme(
        id = "high-vis",
        name = "High-Vis",
        description = "Concrete gray with lime safety markings.",
        isDark = false,
        accent = Color(0xFF4F6100),
        onAccent = Color(0xFFFFFFFF),
        accentContainer = Color(0xFFE4ECB8),
        onAccentContainer = Color(0xFF2D3A00),
        secondary = Color(0xFF2F7D4A),
        onSecondary = Color(0xFFFFFFFF),
        tertiary = Color(0xFFB25E00),
        onTertiary = Color(0xFFFFFFFF),
        error = Color(0xFFB3261E),
        onError = Color(0xFFFFFFFF),
        surface = Color(0xFFF5F6F2),
        surfaceAlt = Color(0xFFFFFFFF),
        palette = HighVisPalette
    )

    val bakelite = CircuitTheme(
        id = "bakelite",
        name = "Bakelite",
        description = "Walnut cabinet, ivory labels, brass trim.",
        isDark = true,
        accent = Color(0xFFC9A227),
        onAccent = Color(0xFF1F1808),
        accentContainer = Color(0xFF3A2E12),
        onAccentContainer = Color(0xFFF0DFAC),
        secondary = Color(0xFF7FA65A),
        onSecondary = Color(0xFF0D1A08),
        tertiary = Color(0xFFB55239),
        onTertiary = Color(0xFF2B0D08),
        error = Color(0xFFC05A3E),
        onError = Color(0xFF2B0D08),
        surface = Color(0xFF211813),
        surfaceAlt = Color(0xFF2C211A),
        palette = BakelitePalette
    )

    val porcelain = CircuitTheme(
        id = "porcelain",
        name = "Porcelain",
        description = "Glazed porcelain with cobalt and graphite.",
        isDark = false,
        accent = Color(0xFF1D6FA3),
        onAccent = Color(0xFFFFFFFF),
        accentContainer = Color(0xFFD3E5F0),
        onAccentContainer = Color(0xFF0F3E5C),
        secondary = Color(0xFF2E7D5B),
        onSecondary = Color(0xFFFFFFFF),
        tertiary = Color(0xFFA65E00),
        onTertiary = Color(0xFFFFFFFF),
        error = Color(0xFFB23A3A),
        onError = Color(0xFFFFFFFF),
        surface = Color(0xFFF2F6F7),
        surfaceAlt = Color(0xFFFFFFFF),
        palette = PorcelainPalette
    )

    val themes: List<CircuitTheme> = listOf(
        original,
        slateLab,
        oscilloscope,
        blueprint,
        soldering,
        draftingPaper,
        highVis,
        bakelite,
        porcelain
    )

    val default: CircuitTheme = original

    fun byId(id: String?): CircuitTheme = themes.firstOrNull { it.id == id } ?: default
}
