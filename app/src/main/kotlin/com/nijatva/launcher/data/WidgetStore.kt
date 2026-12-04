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

    fun add(id: Int) {
        if (id in ids) return
        ids = ids + id
        write()
    }

    fun remove(id: Int) {
        if (id !in ids) return
        ids = ids - id
        write()
    }

    private fun write() {
        prefs.edit().putString(KEY_IDS, ids.joinToString(SEPARATOR)).apply()
    }

    private fun read(): List<Int> =
        prefs.getString(KEY_IDS, null)
            ?.split(SEPARATOR)
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?: emptyList()

    companion object {
        private const val FILE = "nijatva_launcher_widgets"
        private const val KEY_IDS = "ids"
        private const val SEPARATOR = ","
    }
}
