package com.nijatva.launcher.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The widget IDs this launcher has allocated, in the order they were added.
 *
 * An ID is the only handle the system gives back for a bound widget: it must survive a
 * restart, or the widget is orphaned and the launcher leaks it. Removing one releases it.
 */
class WidgetStore(context: Context) {

    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var ids by mutableStateOf(read())
        private set

    /**
     * How tall each widget is drawn: 1 small, 2 medium, 3 large.
     *
     * The system gives a widget its own height, and the host view is happy to be told to be
     * taller or shorter than that — which is the one resize a stacked strip can honestly
     * offer. Width is the page width, so it is not a thing to set.
     */
    var heights by mutableStateOf(readHeights())
        private set

    fun heightOf(id: Int): Int = heights[id] ?: 1

    fun setHeight(id: Int, level: Int) {
        val clamped = level.coerceIn(1, 3)
        heights = heights + (id to clamped)
        write()
    }

    fun add(id: Int) {
        if (id in ids) return
        ids = ids + id
        write()
    }

    fun remove(id: Int) {
        if (id !in ids) return
        ids = ids - id
        heights = heights - id
        write()
    }

    private fun write() {
        val encoded = heights.entries.joinToString(";") { "${it.key}:${it.value}" }
        prefs.edit()
            .putString(KEY_IDS, ids.joinToString(SEPARATOR))
            .putString(KEY_HEIGHTS, encoded)
            .apply()
    }

    private fun readHeights(): Map<Int, Int> =
        prefs.getString(KEY_HEIGHTS, null)
            ?.split(";")
            ?.mapNotNull { pair ->
                val id = pair.substringBefore(":").trim().toIntOrNull() ?: return@mapNotNull null
                val level = pair.substringAfter(":", "1").trim().toIntOrNull() ?: 1
                id to level.coerceIn(1, 3)
            }
            ?.toMap()
            ?: emptyMap()

    private fun read(): List<Int> =
        prefs.getString(KEY_IDS, null)
            ?.split(SEPARATOR)
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?: emptyList()

    companion object {
        private const val FILE = "nijatva_launcher_widgets"
        private const val KEY_IDS = "ids"
        private const val KEY_HEIGHTS = "heights"
        private const val SEPARATOR = ","
    }
}
