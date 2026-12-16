package com.gatelab.core.circuit

import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.min

/** Which edge of a packaged chip a pin is drawn on. */
@Serializable
enum class ICPinSide {
    AUTO,
    LEFT,
    TOP,
    RIGHT,
    BOTTOM;

    /** AUTO preserves the classic layout: inputs on the left, outputs on the right. */
    fun resolve(direction: PortDirection): ICPinSide = when (this) {
        AUTO -> if (direction == PortDirection.INPUT) LEFT else RIGHT
        else -> this
    }

    val displayName: String
        get() = when (this) {
            AUTO -> "Auto"
            LEFT -> "Left"
            TOP -> "Top"
            RIGHT -> "Right"
            BOTTOM -> "Bottom"
        }
}

/** A pin positioned by [ICPinLayout], including its local stem geometry. */
data class ICLayoutPin(
    val direction: PortDirection,
    val index: Int,
    val label: String,
    val side: ICPinSide,
    val anchor: ComponentGeometry.PortAnchor
)

/**
 * Shared body sizing and pin placement for packaged ICs. The same math is used by the
 * canvas hit tester, renderer, and the Save-as-chip layout preview.
 */
object ICPinLayout {

    private const val STEM = ComponentGeometry.PORT_STEM_LENGTH
    private const val MIN_SIDE_SPACING = 0.44f
    private const val LABEL_WIDTH = 0.075f

    private data class RawPin(
        val direction: PortDirection,
        val index: Int,
        val label: String,
        val side: ICPinSide
    )

    private fun rawPins(
        inputLabels: List<String>,
        outputLabels: List<String>,
        inputSides: List<ICPinSide>,
        outputSides: List<ICPinSide>
    ): List<RawPin> = buildList {
        inputLabels.forEachIndexed { index, label ->
            val side = (inputSides.getOrNull(index) ?: ICPinSide.AUTO)
                .resolve(PortDirection.INPUT)
            add(RawPin(PortDirection.INPUT, index, label, side))
        }
        outputLabels.forEachIndexed { index, label ->
            val side = (outputSides.getOrNull(index) ?: ICPinSide.AUTO)
                .resolve(PortDirection.OUTPUT)
            add(RawPin(PortDirection.OUTPUT, index, label, side))
        }
    }

    fun bodySize(
        inputLabels: List<String>,
        outputLabels: List<String>,
        inputSides: List<ICPinSide> = emptyList(),
        outputSides: List<ICPinSide> = emptyList()
    ): Vec2 {
        val pins = rawPins(inputLabels, outputLabels, inputSides, outputSides)
        val vertical = pins.groupingBy { it.side }.eachCount()
        val left = vertical[ICPinSide.LEFT] ?: 0
        val right = vertical[ICPinSide.RIGHT] ?: 0
        val top = vertical[ICPinSide.TOP] ?: 0
        val bottom = vertical[ICPinSide.BOTTOM] ?: 0
        val verticalPins = max(left, right)
        val horizontalPins = max(top, bottom)

        val horizontalLabel = pins
            .filter { it.side == ICPinSide.TOP || it.side == ICPinSide.BOTTOM }
            .maxOfOrNull { it.label.length } ?: 0
        val horizontalSpacing = max(
            MIN_SIDE_SPACING,
            horizontalLabel * LABEL_WIDTH + 0.13f
        )
        val leftLabel = pins.filter { it.side == ICPinSide.LEFT }.maxOfOrNull { it.label.length } ?: 0
        val rightLabel = pins.filter { it.side == ICPinSide.RIGHT }.maxOfOrNull { it.label.length } ?: 0
        val insideLabelWidth = 2.0f + (leftLabel + rightLabel) * LABEL_WIDTH

        val width = max(
            2.8f,
            max(
                horizontalPins * horizontalSpacing + 1.4f,
                insideLabelWidth
            )
        )
        val height = max(2.0f, verticalPins * 0.32f + 1.1f)
        return Vec2(width, height)
    }

    fun pins(
        inputLabels: List<String>,
        outputLabels: List<String>,
        inputSides: List<ICPinSide> = emptyList(),
        outputSides: List<ICPinSide> = emptyList()
    ): List<ICLayoutPin> {
        val raw = rawPins(inputLabels, outputLabels, inputSides, outputSides)
        if (raw.isEmpty()) return emptyList()

        val body = bodySize(inputLabels, outputLabels, inputSides, outputSides)
        val halfW = body.x / 2f
        val halfH = body.y / 2f
        val anchors = mutableMapOf<Pair<PortDirection, Int>, ComponentGeometry.PortAnchor>()

        for ((side, sidePins) in raw.groupBy { it.side }) {
            // Inputs appear above/left of outputs when two kinds share an edge.
            val ordered = sidePins.sortedWith(
                compareBy<RawPin> { it.direction.ordinal }.thenBy { it.index }
            )
            ordered.forEachIndexed { position, pin ->
                val xOrY = spread(position, ordered.size, halfW, halfH, side)
                anchors[pin.direction to pin.index] = when (side) {
                    ICPinSide.LEFT -> ComponentGeometry.PortAnchor(
                        origin = Vec2(-halfW, xOrY),
                        target = Vec2(-halfW - STEM, xOrY),
                        direction = Vec2(-1f, 0f)
                    )
                    ICPinSide.RIGHT -> ComponentGeometry.PortAnchor(
                        origin = Vec2(halfW, xOrY),
                        target = Vec2(halfW + STEM, xOrY),
                        direction = Vec2(1f, 0f)
                    )
                    ICPinSide.TOP -> ComponentGeometry.PortAnchor(
                        origin = Vec2(xOrY, -halfH),
                        target = Vec2(xOrY, -halfH - STEM),
                        direction = Vec2(0f, -1f)
                    )
                    ICPinSide.BOTTOM -> ComponentGeometry.PortAnchor(
                        origin = Vec2(xOrY, halfH),
                        target = Vec2(xOrY, halfH + STEM),
                        direction = Vec2(0f, 1f)
                    )
                    ICPinSide.AUTO -> error("AUTO is resolved before placement")
                }
            }
        }

        return raw.map { pin ->
            ICLayoutPin(
                direction = pin.direction,
                index = pin.index,
                label = pin.label,
                side = pin.side,
                anchor = anchors.getValue(pin.direction to pin.index)
            )
        }
    }

    private fun spread(
        index: Int,
        total: Int,
        halfWidth: Float,
        halfHeight: Float,
        side: ICPinSide
    ): Float {
        if (total <= 1) return 0f
        return if (side == ICPinSide.LEFT || side == ICPinSide.RIGHT) {
            val usable = min(halfHeight * 1.35f, (total - 1) * MIN_SIDE_SPACING) / 2f
            if (usable <= 0f) 0f else -usable + (2f * usable) * index / (total - 1)
        } else {
            val usable = halfWidth * 0.78f
            if (usable <= 0f) 0f else -usable + (2f * usable) * index / (total - 1)
        }
    }
}
