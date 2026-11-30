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
 * [layout] is the home screen itself — pages, folders, order. [dock] is the row that never
 * scrolls, and stays a plain ordered list because a dock is not a page. Both keep insertion
 * order, so the arrangement the user built survives a restart and an app update.
 */
class LauncherPrefs(context: Context) {

    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var layout by mutableStateOf(loadLayout())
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

    // ---------------------------------------------------------------- home layout

    /** Every layout change goes through here, so nothing half-applied is ever stored. */
    fun updateLayout(next: HomeLayout) {
        layout = next.normalised()
        prefs.edit().putString(KEY_LAYOUT, layout.toJson().toString()).apply()
    }

    fun isOnHome(key: String): Boolean = layout.contains(key)

    fun addToHome(key: String, pageIndex: Int = 0) {
        if (layout.contains(key)) return
        updateLayout(layout.withAppAdded(pageIndex.coerceIn(0, layout.pages.size - 1), key))
    }

    fun removeFromHome(key: String) = updateLayout(layout.withItemRemoved(key))

    // ---------------------------------------------------------------- dock, hidden, settings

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

    // ---------------------------------------------------------------- backup

    /** The whole of the user's setup, as JSON, for the backup file. */
    fun toJson(): String = JSONObject()
        .put("schema", SCHEMA)
        .put("layout", layout.toJson())
        .put("dock", JSONArray(dock))
        .put("hidden", JSONArray(hidden.toList()))
        .put("columns", columns)
        .put("webSearch", webSearch)
        .toString(2)

    /**
     * Replaces the setup from a backup file.
     *
     * Returns false and changes nothing when the file is not one of ours: a restore that
     * half-applies a broken file is worse than one that refuses it. Older files are read
     * with their single list of apps as page one.
     */
    fun restore(json: String): Boolean {
        val root = try {
            JSONObject(json)
        } catch (invalid: org.json.JSONException) {
            return false
        }
        val schema = root.optInt("schema", -1)
        val nextLayout = when (schema) {
            SCHEMA -> HomeLayout.fromJson(root.optJSONObject("layout")) ?: return false
            2 -> HomeLayout.fromKeys(root.optJSONArray("favourites").toStringList() ?: return false)
            1 -> HomeLayout.fromKeys(root.optJSONArray("pinned").toStringList() ?: return false)
            else -> return false
        }
        val nextDock = if (schema >= 2) {
            root.optJSONArray("dock").toStringList() ?: return false
        } else {
            emptyList()
        }
        val nextHidden = root.optJSONArray("hidden").toStringList() ?: return false
        val nextColumns = root.optInt("columns", DEFAULT_COLUMNS).coerceIn(MIN_COLUMNS, MAX_COLUMNS)
        val nextWebSearch = root.optBoolean("webSearch", false)

        layout = nextLayout.normalised()
        dock = nextDock.take(DOCK_MAX)
        hidden = nextHidden.toSet()
        columns = nextColumns
        webSearch = nextWebSearch
        prefs.edit()
            .putString(KEY_LAYOUT, layout.toJson().toString())
            .putString(KEY_DOCK, dock.joinToString(SEPARATOR))
            .putStringSet(KEY_HIDDEN, hidden)
            .putInt(KEY_COLUMNS, columns)
            .putBoolean(KEY_WEB_SEARCH, webSearch)
            .apply()
        return true
    }

    // ---------------------------------------------------------------- storage

    /**
     * Reads the stored layout, or builds one from the single list that versions 0.1 and
     * 0.2 stored. Nothing is dropped on the way in: an app that was on the old grid is on
     * page one of the new one.
     */
    private fun loadLayout(): HomeLayout {
        prefs.getString(KEY_LAYOUT, null)?.let { stored ->
            val parsed = try {
                HomeLayout.fromJson(JSONObject(stored))
            } catch (invalid: org.json.JSONException) {
                null
            }
            if (parsed != null) return parsed.normalised()
        }
        val legacy = readList(KEY_LEGACY_FAVOURITES)
        return HomeLayout.fromKeys(legacy).normalised()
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
        private const val KEY_LAYOUT = "layout"
        private const val KEY_LEGACY_FAVOURITES = "favourites"
        private const val KEY_DOCK = "dock"
        private const val KEY_HIDDEN = "hidden"
        private const val KEY_COLUMNS = "columns"
        private const val KEY_WEB_SEARCH = "webSearch"
        private const val SEPARATOR = "\n"

        /** Bumped only when the shape changes; a restore of a newer file is refused. */
        const val SCHEMA = 3

        const val DEFAULT_COLUMNS = 4
        const val MIN_COLUMNS = 3
        const val MAX_COLUMNS = 6

        /** Five icons across a phone is the most that stays a dock and not a second grid. */
        const val DOCK_MAX = 5
    }
}
