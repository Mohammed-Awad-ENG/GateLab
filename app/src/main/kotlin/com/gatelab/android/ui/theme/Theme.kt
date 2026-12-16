package com.gatelab.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Live schematic palette. Every getter reads the selected theme's snapshot state, so
 * changing themes from Settings repaints the canvas and all controls immediately.
 */
object CircuitColors {

    private val palette: CircuitPalette
        get() = AppSettings.theme.palette

    val CanvasBackground: Color get() = palette.canvasBackground
    val GridMinor: Color get() = palette.gridMinor
    val GridMajor: Color get() = palette.gridMajor
    val ComponentFill: Color get() = palette.componentFill
    val ComponentFillAlt: Color get() = palette.componentFillAlt
    val ComponentBorder: Color get() = palette.componentBorder
    val ComponentSelectedBorder: Color get() = palette.componentSelectedBorder
    val ComponentText: Color get() = palette.componentText
    val MutedText: Color get() = palette.mutedText
    val FaceBackground: Color get() = palette.faceBackground
    val SegmentOff: Color get() = palette.segmentOff

    val SignalOn: Color get() = palette.signalOn
    val SignalOff: Color get() = palette.signalOff
    val SignalMetastable: Color get() = palette.signalMetastable
    val WireDefault: Color get() = palette.wireDefault
    val PendingWire: Color get() = palette.pendingWire
    val SnapHighlight: Color get() = palette.snapHighlight
    val AlignmentGuide: Color get() = palette.alignmentGuide
    val SelectionBox: Color get() = palette.selectionBox

    val LedRed: Color get() = palette.ledRed
    val LedGreen: Color get() = palette.ledGreen
    val LedBlue: Color get() = palette.ledBlue
    val LedYellow: Color get() = palette.ledYellow
    val LedWhite: Color get() = palette.ledWhite

    val ScopeChannels: List<Color> get() = palette.scopeChannels
}

@Composable
fun GateLabTheme(content: @Composable () -> Unit) {
    val theme = AppSettings.theme
    MaterialTheme(
        colorScheme = theme.colorScheme,
        content = content
    )
}
