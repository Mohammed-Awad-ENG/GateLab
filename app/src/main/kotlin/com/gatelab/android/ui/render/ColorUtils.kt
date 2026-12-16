package com.gatelab.android.ui.render

import androidx.compose.ui.graphics.Color

object ColorUtils {
    fun parse(hex: String?): Color? {
        if (hex.isNullOrBlank()) return null
        val cleaned = hex.trim().removePrefix("#")
        return runCatching {
            when (cleaned.length) {
                6 -> Color(0xFF000000L or cleaned.toLong(16))
                8 -> Color(cleaned.toLong(16))
                else -> null
            }
        }.getOrNull()
    }

    fun toHex(color: Color): String {
        val argb = color.toArgbCompat()
        return "#" + argb.toString(16).padStart(8, '0').takeLast(6).uppercase()
    }

    private fun Color.toArgbCompat(): Long {
        val a = (alpha * 255).toInt().coerceIn(0, 255).toLong()
        val r = (red * 255).toInt().coerceIn(0, 255).toLong()
        val g = (green * 255).toInt().coerceIn(0, 255).toLong()
        val b = (blue * 255).toInt().coerceIn(0, 255).toLong()
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }
}
