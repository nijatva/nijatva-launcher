package com.nijatva.launcher.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/**
 * What the user changed, in one SharedPreferences file.
 *
 * Two ordered lists, because they are two different things: [favourites] is the home
 * grid, [dock] is the row that never scrolls. Both keep insertion order, so the order the
 * user built survives a restart. [hidden] is a Set, because order means nothing there.
 */
class LauncherPrefs(context: Context) {

    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var favourites by mutableStateOf(readList(KEY_FAVOURITES))
        private set

    var dock by mutableStateOf(readList(KEY_DOCK))
        private set

    var hidden by mutableStateOf(readSet(KEY_HIDDEN))
        private set

    var columns by mutableIntStateOf(prefs.getInt(KEY_COLUMNS, DEFAULT_COLUMNS).coerceIn(MIN_COLUMNS, MAX_COLUMNS))
        private set

    /** Off until the user turns it on: a search query must not leave the device by default. */
    var webSearch by mutableStateOf(prefs.getBoolean(KEY_WEB_SEARCH, false))
        private set

    fun isFavourite(key: String): Boolean = key in favourites

    fun isInDock(key: String): Boolean = key in dock

    fun isHidden(key: String): Boolean = key in hidden

    /** Returns false when the dock is full and nothing changed, so the caller can say so. */
    fun toggleDock(key: String): Boolean {
        if (key in dock) {
            dock = dock - key
        } else {
            if (dock.size >= DOCK_MAX) return false
            dock = dock + key
        }
        prefs.edit().putString(KEY_DOCK, dock.joinToString(SEPARATOR)).apply()
        return true
    }

    fun toggleFavourite(key: String) {
        favourites = if (key in favourites) favourites - key else favourites + key
        prefs.edit().putString(KEY_FAVOURITES, favourites.joinToString(SEPARATOR)).apply()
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

    fun setWebSearchEnabled(enabled: Boolean) {
        webSearch = enabled
        prefs.edit().putBoolean(KEY_WEB_SEARCH, enabled).apply()
    }

    /** The whole of the user's setup, as JSON, for the backup file. */
    fun toJson(): String = JSONObject()
        .put("schema", SCHEMA)
        .put("favourites", JSONArray(favourites))
        .put("dock", JSONArray(dock))
        .put("hidden", JSONArray(hidden.toList()))
        .put("columns", columns)
        .put("webSearch", webSearch)
        .toString(2)

    /**
     * Replaces the setup from a backup file.
     *
     * Returns false and changes nothing when the file is not one of ours: a restore that
     * half-applies a broken file is worse than one that refuses it. A schema 1 file — the
     * first release, where the home grid and the dock shared one list — is read with that
     * list as the favourites and an empty dock.
     */
    fun restore(json: String): Boolean {
        val root = try {
            JSONObject(json)
        } catch (invalid: org.json.JSONException) {
            return false
        }
        val schema = root.optInt("schema", -1)
        val newFavourites = when (schema) {
            SCHEMA -> root.optJSONArray("favourites").toStringList() ?: return false
            1 -> root.optJSONArray("pinned").toStringList() ?: return false
            else -> return false
        }
        val newDock = if (schema == SCHEMA) {
            root.optJSONArray("dock").toStringList() ?: return false
        } else {
            emptyList()
        }
        val newHidden = root.optJSONArray("hidden").toStringList() ?: return false
        val newColumns = root.optInt("columns", DEFAULT_COLUMNS).coerceIn(MIN_COLUMNS, MAX_COLUMNS)
        val newWebSearch = root.optBoolean("webSearch", false)

        favourites = newFavourites
        dock = newDock.take(DOCK_MAX)
        hidden = newHidden.toSet()
        columns = newColumns
        webSearch = newWebSearch
        prefs.edit()
            .putString(KEY_FAVOURITES, favourites.joinToString(SEPARATOR))
            .putString(KEY_DOCK, dock.joinToString(SEPARATOR))
            .putStringSet(KEY_HIDDEN, hidden)
            .putInt(KEY_COLUMNS, columns)
            .putBoolean(KEY_WEB_SEARCH, webSearch)
            .apply()
        return true
    }

    private fun JSONArray?.toStringList(): List<String>? {
        if (this == null) return null
        return (0 until length()).mapNotNull { index ->
            optString(index).takeIf { it.isNotBlank() }
        }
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
        private const val KEY_FAVOURITES = "favourites"
        private const val KEY_DOCK = "dock"
        private const val KEY_HIDDEN = "hidden"
        private const val KEY_COLUMNS = "columns"
        private const val KEY_WEB_SEARCH = "webSearch"
        private const val SEPARATOR = "\n"

        /** Bumped only when the shape changes; a restore of a newer file is refused. */
        const val SCHEMA = 2

        const val DEFAULT_COLUMNS = 4
        const val MIN_COLUMNS = 3
        const val MAX_COLUMNS = 6

        /** Five icons across a phone is the most that stays a dock and not a second grid. */
        const val DOCK_MAX = 5
    }
}
