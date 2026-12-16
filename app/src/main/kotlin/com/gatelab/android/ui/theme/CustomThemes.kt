package com.gatelab.android.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.util.UUID

/**
 * The four color choices that define a user-created theme. Everything else is derived
 * so a custom theme still has readable controls, legible wires and a coherent grid.
 */
data class CustomThemeSpec(
    val id: String,
    val name: String,
    val isDark: Boolean,
    val canvas: Long,
    val fill: Long,
    val accent: Long,
    val signalOn: Long
) {
    companion object {
        fun fresh(): CustomThemeSpec = CustomThemeSpec(
            id = "custom-${UUID.randomUUID()}",
            name = "My theme",
            isDark = true,
            canvas = 0xFF0B1017,
            fill = 0xFF17212D,
            accent = 0xFF38BDF8,
            signalOn = 0xFF22C55E
        )
    }
}

fun CustomThemeSpec.toTheme(): CircuitTheme {
    val canvasColor = Color(canvas)
    val fillColor = Color(fill)
    val accentColor = Color(accent)
    val signalColor = Color(signalOn)

    val text = if (isDark) Color(0xFFEAF0EE) else Color(0xFF17201D)
    val muted = tint(text, canvasColor, 0.56f)
    val surface = if (isDark) {
        tint(canvasColor, Color.White, 0.94f)
    } else {
        tint(canvasColor, Color.White, 0.55f)
    }
    val surfaceAlt = if (isDark) {
        tint(surface, Color.White, 0.92f)
    } else {
        tint(surface, Color.White, 0.65f)
    }
    val border = tint(text, canvasColor, 0.32f)
    val gridMinor = tint(text, canvasColor, 0.06f)
    val gridMajor = tint(text, canvasColor, 0.13f)
    val fillAlt = tint(text, fillColor, 0.06f)
    val face = if (isDark) {
        tint(canvasColor, Color.Black, 0.70f)
    } else {
        tint(canvasColor, Color.White, 0.45f)
    }
    val segmentOff = tint(muted, fillColor, 0.45f)
    val signalOff = tint(signalColor, canvasColor, 0.56f)
    val metastable = if (isDark) Color(0xFFF0B45A) else Color(0xFFA85F00)
    val wire = muted
    val snap = if (isDark) {
        tint(accentColor, Color.White, 0.70f)
    } else {
        tint(accentColor, Color.Black, 0.85f)
    }
    val alignment = tint(accentColor, muted, 0.55f)
    val ledRed = if (isDark) Color(0xFFE06C5A) else Color(0xFFB3261E)
    val ledGreen = signalColor
    val ledBlue = if (isDark) Color(0xFF77B7D6) else Color(0xFF2B5F8A)
    val ledYellow = if (isDark) Color(0xFFE8C45A) else Color(0xFFA87900)
    val ledWhite = if (isDark) Color(0xFFF5F7F4) else Color(0xFFFFFFFF)
    val secondary = signalColor
    val tertiary = metastable
    val error = ledRed
    val accentContainer = tint(accentColor, surface, 0.18f)

    val palette = CircuitPalette(
        canvasBackground = canvasColor,
        gridMinor = gridMinor,
        gridMajor = gridMajor,
        componentFill = fillColor,
        componentFillAlt = fillAlt,
        componentBorder = border,
        componentSelectedBorder = accentColor,
        componentText = text,
        mutedText = muted,
        faceBackground = face,
        segmentOff = segmentOff,
        signalOn = signalColor,
        signalOff = signalOff,
        signalMetastable = metastable,
        wireDefault = wire,
        pendingWire = accentColor,
        snapHighlight = snap,
        alignmentGuide = alignment,
        selectionBox = accentColor,
        ledRed = ledRed,
        ledGreen = ledGreen,
        ledBlue = ledBlue,
        ledYellow = ledYellow,
        ledWhite = ledWhite,
        scopeChannels = listOf(
            signalColor,
            accentColor,
            metastable,
            ledRed,
            tint(accentColor, signalColor, 0.50f),
            tint(accentColor, muted, 0.55f),
            ledBlue,
            ledYellow
        )
    )

    return CircuitTheme(
        id = id,
        name = name.ifBlank { "Custom theme" },
        description = "Your custom palette.",
        isDark = isDark,
        accent = accentColor,
        onAccent = contrastOn(accentColor),
        accentContainer = accentContainer,
        onAccentContainer = contrastOn(accentContainer),
        secondary = secondary,
        onSecondary = contrastOn(secondary),
        tertiary = tertiary,
        onTertiary = contrastOn(tertiary),
        error = error,
        onError = contrastOn(error),
        surface = surface,
        surfaceAlt = surfaceAlt,
        palette = palette,
        isCustom = true
    )
}

fun CircuitTheme.toCustomSpec(): CustomThemeSpec? {
    if (!isCustom) return null
    return CustomThemeSpec(
        id = id,
        name = name,
        isDark = isDark,
        canvas = palette.canvasBackground.toArgbLong(),
        fill = palette.componentFill.toArgbLong(),
        accent = accent.toArgbLong(),
        signalOn = palette.signalOn.toArgbLong()
    )
}

private fun Color.toArgbLong(): Long = toArgb().toLong() and 0xFFFFFFFFL

/** Mixes [a] into [b], with [amount] being the weight of [a]. */
private fun tint(a: Color, b: Color, amount: Float): Color = Color(
    red = a.red * amount + b.red * (1f - amount),
    green = a.green * amount + b.green * (1f - amount),
    blue = a.blue * amount + b.blue * (1f - amount),
    alpha = 1f
)

private fun contrastOn(color: Color): Color {
    val luminance = 0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue
    return if (luminance > 0.58f) Color(0xFF101512) else Color(0xFFF7FAF8)
}
