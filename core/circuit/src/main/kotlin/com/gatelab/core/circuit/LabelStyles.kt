package com.gatelab.core.circuit

/** Font families offered by the label editor. */
enum class LabelFont(val displayName: String) {
    SANS("Sans"),
    SERIF("Serif"),
    MONO("Mono"),
    CURSIVE("Hand")
}

/** Optional slant applied to label text. */
enum class LabelStyle(val displayName: String) {
    NORMAL("Normal"),
    ITALIC("Italic")
}

/** Stroke thickness / font weight presets for label text. */
enum class LabelWeight(val displayName: String, val weight: Int) {
    LIGHT("Light", 300),
    REGULAR("Regular", 400),
    MEDIUM("Medium", 500),
    SEMIBOLD("Semi", 600),
    BOLD("Bold", 700),
    BLACK("Heavy", 900)
}

val ComponentKind.isLabelKind: Boolean
    get() = category == ComponentCategory.LABELS

/**
 * Shared defaults and limits for the annotation label family. Existing plain [ComponentKind.LABEL]
 * components keep their simple look while the other palette entries start with distinct type.
 */
object LabelCatalog {

    const val MIN_WIDTH = 0.8f
    const val MAX_WIDTH = 12f
    const val MIN_HEIGHT = 0.4f
    const val MAX_HEIGHT = 6f

    fun defaultText(kind: ComponentKind): String = when (kind) {
        ComponentKind.LABEL -> "Label"
        ComponentKind.LABEL_HEADING -> "Heading"
        ComponentKind.LABEL_NOTE -> "Note"
        ComponentKind.LABEL_BADGE -> "BADGE"
        ComponentKind.LABEL_CODE -> "code"
        else -> kind.shortName
    }

    fun paletteHint(kind: ComponentKind): String = when (kind) {
        ComponentKind.LABEL -> "Plain text"
        ComponentKind.LABEL_HEADING -> "Large title"
        ComponentKind.LABEL_NOTE -> "Tinted note"
        ComponentKind.LABEL_BADGE -> "Pill badge"
        ComponentKind.LABEL_CODE -> "Monospace code"
        else -> kind.shortName
    }

    fun defaultSize(kind: ComponentKind): Vec2 = when (kind) {
        ComponentKind.LABEL_HEADING -> Vec2(3.0f, 1.2f)
        ComponentKind.LABEL_NOTE -> Vec2(2.8f, 1.3f)
        ComponentKind.LABEL_BADGE -> Vec2(2.1f, 0.75f)
        ComponentKind.LABEL_CODE -> Vec2(2.6f, 0.8f)
        else -> Vec2(2.0f, 0.8f)
    }

    fun defaultFont(kind: ComponentKind): LabelFont = when (kind) {
        ComponentKind.LABEL_NOTE -> LabelFont.SERIF
        ComponentKind.LABEL_CODE -> LabelFont.MONO
        else -> LabelFont.SANS
    }

    fun defaultStyle(kind: ComponentKind): LabelStyle = LabelStyle.NORMAL

    fun defaultWeight(kind: ComponentKind): LabelWeight = when (kind) {
        ComponentKind.LABEL_HEADING, ComponentKind.LABEL_BADGE -> LabelWeight.BOLD
        ComponentKind.LABEL_NOTE, ComponentKind.LABEL_CODE -> LabelWeight.REGULAR
        ComponentKind.LABEL -> LabelWeight.SEMIBOLD
        else -> LabelWeight.SEMIBOLD
    }

    fun defaultBackground(kind: ComponentKind): Boolean = when (kind) {
        ComponentKind.LABEL_NOTE, ComponentKind.LABEL_BADGE, ComponentKind.LABEL_CODE -> true
        else -> false
    }

    fun defaultBackgroundColorHex(kind: ComponentKind): String? = when (kind) {
        ComponentKind.LABEL_NOTE -> "#FEF3C7"
        ComponentKind.LABEL_BADGE -> "#2563EB"
        ComponentKind.LABEL_CODE -> "#0F172A"
        else -> null
    }

    fun defaultTextColorHex(kind: ComponentKind): String? = when (kind) {
        ComponentKind.LABEL_NOTE -> "#3B2F1E"
        ComponentKind.LABEL_BADGE -> "#F8FAFC"
        ComponentKind.LABEL_CODE -> "#7DD3FC"
        else -> null
    }

    /** Base font size at zoom 1.0 for the type's default height. */
    fun baseFontSp(kind: ComponentKind): Float = when (kind) {
        ComponentKind.LABEL_HEADING -> 20f
        ComponentKind.LABEL_NOTE -> 13f
        ComponentKind.LABEL_BADGE -> 11f
        ComponentKind.LABEL_CODE -> 12f
        else -> 13f
    }

    fun effectiveSize(component: DigitalComponent): Vec2 {
        val fallback = defaultSize(component.kind)
        val width = if (component.labelWidth > 0f) {
            component.labelWidth.coerceIn(MIN_WIDTH, MAX_WIDTH)
        } else {
            fallback.x
        }
        val height = if (component.labelHeight > 0f) {
            component.labelHeight.coerceIn(MIN_HEIGHT, MAX_HEIGHT)
        } else {
            fallback.y
        }
        return Vec2(width, height)
    }
}
