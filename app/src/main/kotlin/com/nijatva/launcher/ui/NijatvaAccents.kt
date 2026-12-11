package com.nijatva.launcher.ui

import android.content.Context
import androidx.compose.ui.graphics.Color

/**
 * The four Nijatva accents, with a darker twin for light surfaces.
 *
 * The dark values were chosen for AMOLED (#000) and the light values for white: every
 * pair clears 4.5:1, which is why "Haldi" is #E5A93C on black but #8A5A00 on white.
 * The launcher's older list (Coastal, Alpine, Trendy…) is Google's palette by another
 * name; these four are ours.
 */
object NijatvaAccents {

    data class Accent(
        val id: String,
        val label: String,
        val dark: Int,
        val light: Int,
    )

    val ALL = listOf(
        Accent("terracotta", "Terracotta", 0xFFC2664B.toInt(), 0xFFA8492F.toInt()),
        Accent("haldi", "Haldi", 0xFFE5A93C.toInt(), 0xFF8A5A00.toInt()),
        Accent("indigo", "Indigo", 0xFF6C86FF.toInt(), 0xFF3B54C4.toInt()),
        Accent("forest", "Forest", 0xFF45B376.toInt(), 0xFF1F7A4C.toInt()),
    )

    fun byId(id: String): Accent = ALL.firstOrNull { it.id == id } ?: ALL.first()

    /** Colour for the current surface, so contrast holds in both themes. */
    fun color(id: String, dark: Boolean): Int =
        byId(id).let { if (dark) it.dark else it.light }

    fun color(id: String, dark: Boolean, context: Context): Color =
        Color(color(id, dark))

    /** Contrast ratio of the accent against the surface it sits on, for the audit. */
    fun contrastOnWhite(id: String): Double = ratio(byId(id).light, 0xFFFFFF)
    fun contrastOnBlack(id: String): Double = ratio(byId(id).dark, 0x000000)

    private fun ratio(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun luminance(c: Int): Double {
        fun channel(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        val r = channel((c shr 16) and 0xFF)
        val g = channel((c shr 8) and 0xFF)
        val b = channel(c and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }
}
