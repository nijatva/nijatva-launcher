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

    /** Rows of icons on a page; the grid is sized so exactly this many fit. */
    var rows by mutableIntStateOf(prefs.getInt(KEY_ROWS, DEFAULT_ROWS).coerceIn(MIN_ROWS, MAX_ROWS))
        private set

    /** App names under the icons. Off is the "clean" look. */
    var showLabels by mutableStateOf(prefs.getBoolean(KEY_SHOW_LABELS, true))
        private set

    /** True: home holds favourites and a separate drawer holds everything. False: one grid. */
    var separateDrawer by mutableStateOf(prefs.getBoolean(KEY_SEPARATE_DRAWER, true))
        private set

    /** Folders drawn as a 2x2 tile whose icons are tappable without opening the folder. */
    var enlargedFolders by mutableStateOf(prefs.getBoolean(KEY_ENLARGED_FOLDERS, true))
        private set

    /** Index into [TRANSITIONS]. */
    var transition by mutableIntStateOf(prefs.getInt(KEY_TRANSITION, 0).coerceIn(0, TRANSITIONS.size - 1))
        private set

    /** Raw package names under each row in the drawer. Off by default: they are noise. */
    var showPackageNames by mutableStateOf(prefs.getBoolean(KEY_PACKAGE_NAMES, false))
        private set

    /** Freezes the home grid: no drag, no edit. */
    var lockLayout by mutableStateOf(prefs.getBoolean(KEY_LOCK_LAYOUT, false))
        private set

    /** Icon scale on the home grid, percent. */
    var iconSize by mutableIntStateOf(prefs.getInt(KEY_ICON_SIZE, 100).coerceIn(MIN_ICON_SIZE, MAX_ICON_SIZE))
        private set

    /** The dots under the grid. Off leaves the row for the edit button only. */
    var showPageIndicator by mutableStateOf(prefs.getBoolean(KEY_PAGE_INDICATOR, true))
        private set

    var showDock by mutableStateOf(prefs.getBoolean(KEY_SHOW_DOCK, true))
        private set

    var dockCount by mutableIntStateOf(prefs.getInt(KEY_DOCK_COUNT, DOCK_MAX).coerceIn(MIN_DOCK, DOCK_MAX))
        private set

    /** Gesture actions: 0 nothing, 1 search, 2 drawer. */
    var doubleTapAction by mutableIntStateOf(prefs.getInt(KEY_DOUBLE_TAP, 1))
        private set

    var swipeUpAction by mutableIntStateOf(prefs.getInt(KEY_SWIPE_UP, 2))
        private set

    var swipeDownAction by mutableIntStateOf(prefs.getInt(KEY_SWIPE_DOWN, 1))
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

    fun setRowCount(value: Int) {
        rows = value.coerceIn(MIN_ROWS, MAX_ROWS)
        prefs.edit().putInt(KEY_ROWS, rows).apply()
    }

    fun setLabelsVisible(show: Boolean) {
        showLabels = show
        prefs.edit().putBoolean(KEY_SHOW_LABELS, show).apply()
    }

    fun setSeparateDrawerMode(separate: Boolean) {
        separateDrawer = separate
        prefs.edit().putBoolean(KEY_SEPARATE_DRAWER, separate).apply()
    }

    fun setLargeFolders(enlarged: Boolean) {
        enlargedFolders = enlarged
        prefs.edit().putBoolean(KEY_ENLARGED_FOLDERS, enlarged).apply()
    }

    fun setTransitionStyle(index: Int) {
        transition = index.coerceIn(0, TRANSITIONS.size - 1)
        prefs.edit().putInt(KEY_TRANSITION, transition).apply()
    }

    fun setPackageNamesVisible(show: Boolean) {
        showPackageNames = show
        prefs.edit().putBoolean(KEY_PACKAGE_NAMES, show).apply()
    }

    fun setLayoutLocked(lock: Boolean) {
        lockLayout = lock
        prefs.edit().putBoolean(KEY_LOCK_LAYOUT, lock).apply()
    }

    fun setIconScale(percent: Int) {
        iconSize = percent.coerceIn(MIN_ICON_SIZE, MAX_ICON_SIZE)
        prefs.edit().putInt(KEY_ICON_SIZE, iconSize).apply()
    }

    fun setPageIndicator(show: Boolean) {
        showPageIndicator = show
        prefs.edit().putBoolean(KEY_PAGE_INDICATOR, show).apply()
    }

    fun setDockVisible(show: Boolean) {
        showDock = show
        prefs.edit().putBoolean(KEY_SHOW_DOCK, show).apply()
    }

    fun setDockSize(count: Int) {
        dockCount = count.coerceIn(MIN_DOCK, DOCK_MAX)
        prefs.edit().putInt(KEY_DOCK_COUNT, dockCount).apply()
    }

    fun setDoubleTap(action: Int) {
        doubleTapAction = action
        prefs.edit().putInt(KEY_DOUBLE_TAP, action).apply()
    }

    fun setSwipeUp(action: Int) {
        swipeUpAction = action
        prefs.edit().putInt(KEY_SWIPE_UP, action).apply()
    }

    fun setSwipeDown(action: Int) {
        swipeDownAction = action
        prefs.edit().putInt(KEY_SWIPE_DOWN, action).apply()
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
        .put("rows", rows)
        .put("showLabels", showLabels)
        .put("separateDrawer", separateDrawer)
        .put("enlargedFolders", enlargedFolders)
        .put("transition", transition)
        .put("showPackageNames", showPackageNames)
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
        val nextRows = root.optInt("rows", DEFAULT_ROWS).coerceIn(MIN_ROWS, MAX_ROWS)
        val nextLabels = root.optBoolean("showLabels", true)
        val nextDrawer = root.optBoolean("separateDrawer", true)
        val nextEnlarged = root.optBoolean("enlargedFolders", true)
        val nextTransition = root.optInt("transition", 0).coerceIn(0, TRANSITIONS.size - 1)
        val nextPackageNames = root.optBoolean("showPackageNames", false)

        layout = nextLayout.normalised()
        dock = nextDock.take(DOCK_MAX)
        hidden = nextHidden.toSet()
        columns = nextColumns
        webSearch = nextWebSearch
        rows = nextRows
        showLabels = nextLabels
        separateDrawer = nextDrawer
        enlargedFolders = nextEnlarged
        transition = nextTransition
        showPackageNames = nextPackageNames
        prefs.edit()
            .putString(KEY_LAYOUT, layout.toJson().toString())
            .putString(KEY_DOCK, dock.joinToString(SEPARATOR))
            .putStringSet(KEY_HIDDEN, hidden)
            .putInt(KEY_COLUMNS, columns)
            .putBoolean(KEY_WEB_SEARCH, webSearch)
            .putInt(KEY_ROWS, rows)
            .putBoolean(KEY_SHOW_LABELS, showLabels)
            .putBoolean(KEY_SEPARATE_DRAWER, separateDrawer)
            .putBoolean(KEY_ENLARGED_FOLDERS, enlargedFolders)
            .putInt(KEY_TRANSITION, transition)
            .putBoolean(KEY_PACKAGE_NAMES, showPackageNames)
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
        private const val KEY_ROWS = "rows"
        private const val KEY_SHOW_LABELS = "showLabels"
        private const val KEY_SEPARATE_DRAWER = "separateDrawer"
        private const val KEY_ENLARGED_FOLDERS = "enlargedFolders"
        private const val KEY_TRANSITION = "transition"
        private const val KEY_PACKAGE_NAMES = "showPackageNames"
        private const val KEY_LOCK_LAYOUT = "lockLayout"
        private const val KEY_ICON_SIZE = "iconSize"
        private const val KEY_PAGE_INDICATOR = "pageIndicator"
        private const val KEY_SHOW_DOCK = "showDock"
        private const val KEY_DOCK_COUNT = "dockCount"
        private const val KEY_DOUBLE_TAP = "doubleTap"
        private const val KEY_SWIPE_UP = "swipeUp"
        private const val KEY_SWIPE_DOWN = "swipeDown"
        private const val SEPARATOR = "\n"

        /** Bumped only when the shape changes; a restore of a newer file is refused. */
        const val SCHEMA = 3

        const val DEFAULT_COLUMNS = 4
        const val MIN_COLUMNS = 3
        const val MAX_COLUMNS = 6

        const val DEFAULT_ROWS = 5
        const val MIN_ROWS = 4
        const val MAX_ROWS = 7

        /** Page transition names, in the order the settings screen shows them. */
        val TRANSITIONS = listOf("Slide", "Fade", "Card", "Cube", "Flip", "Tilt")

        /** Five icons across a phone is the most that stays a dock and not a second grid. */
        const val DOCK_MAX = 5
        const val MIN_DOCK = 3

        const val MIN_ICON_SIZE = 70
        const val MAX_ICON_SIZE = 130

        /** Gesture action ids, shared by the three gesture settings. */
        const val ACTION_NOTHING = 0
        const val ACTION_SEARCH = 1
        const val ACTION_DRAWER = 2
    }
}
