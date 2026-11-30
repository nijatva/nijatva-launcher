package com.nijatva.launcher.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * What the user changed, in one SharedPreferences file.
 *
 * Pinned keys are kept in insertion order because the dock shows them in the order
 * they were pinned; a Set would shuffle them. Hidden keys are a Set, because order
 * means nothing there.
 */
class LauncherPrefs(context: Context) {

    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var pinned by mutableStateOf(readList(KEY_PINNED))
        private set

    var hidden by mutableStateOf(readSet(KEY_HIDDEN))
        private set

    var columns by mutableIntStateOf(prefs.getInt(KEY_COLUMNS, DEFAULT_COLUMNS).coerceIn(MIN_COLUMNS, MAX_COLUMNS))
        private set

    fun isPinned(key: String): Boolean = key in pinned

    fun isHidden(key: String): Boolean = key in hidden

    fun togglePinned(key: String) {
        pinned = if (key in pinned) pinned - key else pinned + key
        prefs.edit().putString(KEY_PINNED, pinned.joinToString(SEPARATOR)).apply()
    }

    fun toggleHidden(key: String) {
        hidden = if (key in hidden) hidden - key else hidden + key
        prefs.edit().putStringSet(KEY_HIDDEN, hidden.toSet()).apply()
    }

    fun show(key: String) {
        if (key !in hidden) return
        hidden = hidden - key
        prefs.edit().putStringSet(KEY_HIDDEN, hidden.toSet()).apply()
    }

    fun setColumnCount(value: Int) {
        columns = value.coerceIn(MIN_COLUMNS, MAX_COLUMNS)
        prefs.edit().putInt(KEY_COLUMNS, columns).apply()
    }

    private fun readList(key: String): List<String> =
        prefs.getString(key, null)
            ?.split(SEPARATOR)
            ?.filter { it.isNotBlank() }
            ?: emptyList()

    private fun readSet(key: String): Set<String> =
        prefs.getStringSet(key, null)?.toSet() ?: emptySet()

    companion object {
        private const val FILE = "nijatva_launcher"
        private const val KEY_PINNED = "pinned"
        private const val KEY_HIDDEN = "hidden"
        private const val KEY_COLUMNS = "columns"
        private const val SEPARATOR = "\n"

        const val DEFAULT_COLUMNS = 4
        const val MIN_COLUMNS = 3
        const val MAX_COLUMNS = 6
    }
}
