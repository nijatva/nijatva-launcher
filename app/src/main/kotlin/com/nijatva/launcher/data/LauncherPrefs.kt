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

    /** Re-read every icon on each refresh instead of trusting the cache. */
    var alwaysReloadIcons by mutableStateOf(prefs.getBoolean(KEY_ALWAYS_RELOAD, false))
        private set

    fun setAlwaysReload(on: Boolean) {
        prefs.edit().putBoolean(KEY_ALWAYS_RELOAD, on).apply()
        alwaysReloadIcons = on
        if (on) IconPacks.clearCache()
    }

    /** A soft shadow behind each icon, for packs whose icons vanish on a dark wallpaper. */
    var iconShadow by mutableStateOf(prefs.getBoolean(KEY_ICON_SHADOW, false))
        private set

    fun toggleIconShadow(on: Boolean) {
        prefs.edit().putBoolean(KEY_ICON_SHADOW, on).apply()
        iconShadow = on
    }

    /** Give apps the pack does not cover a rounded background, so the grid stays even. */
    var reshapeUnthemed by mutableStateOf(prefs.getBoolean(KEY_RESHAPE, false))
        private set

    fun toggleReshapeUnthemed(on: Boolean) {
        prefs.edit().putBoolean(KEY_RESHAPE, on).apply()
        reshapeUnthemed = on
    }

    /** How light that background is, 0-100. */
    var unthemedLightness by mutableIntStateOf(prefs.getInt(KEY_UNTHEMED_LIGHT, 28))
        private set

    fun changeUnthemedLightness(value: Int) {
        val clamped = value.coerceIn(0, 100)
        prefs.edit().putInt(KEY_UNTHEMED_LIGHT, clamped).apply()
        unthemedLightness = clamped
    }

    /** The icon pack in use, as its package name; blank means the app's own icon. */
    // The pack change also invalidates the parsed filters and the converted bitmaps.
    private val iconPackPref = StringPref(
        key = KEY_ICON_PACK,
        defaultValue = "",
        prefs = prefs,
        onChange = {
            IconPacks.clearCache()
            com.nijatva.launcher.helper.IconBitmaps.clear()
        },
    )

    val iconPack: String get() = iconPackPref.get()

    /** Every Pref object, so a restore can make them all re-read. */
    private val prefObjects: List<Pref<*>>
        get() = listOf(
            iconPackPref, blurRadiusPref, folderRadiusPref, folderColourPref,
            twoFingerUpPref, twoFingerDownPref, gridPaddingPref, frequentlyUsedPref,
            smartFoldersPref, searchProviderPref, contactsInSearchPref, filesInSearchPref,
            minimalModePref, nijatvaTastePref,
        )

    /** Everything the user changed, as one JSON object, for a backup file. */
    fun exportJson(): String {
        val root = JSONObject()
        root.put("version", 1)
        for ((key, value) in prefs.all) {
            when (value) {
                is String, is Boolean, is Int, is Long, is Float -> root.put(key, value)
                is Set<*> -> root.put(key, JSONArray(value.toList()))
            }
        }
        return root.toString(2)
    }

    /**
     * Restores a backup.
     *
     * Unknown keys are ignored and a missing key simply keeps its current value, so a file
     * from an older version restores what it can instead of failing outright.
     */
    fun importJson(text: String): Boolean {
        val root = try {
            JSONObject(text)
        } catch (bad: Exception) {
            return false
        }
        // Both backup formats are accepted: "schema" files go to restore().
        if (root.has("schema")) return restore(text)
        if (!root.has("version")) return false
        val editor = prefs.edit()
        for (key in root.keys()) {
            if (key == "version") continue
            when (val value = root.get(key)) {
                is Boolean -> editor.putBoolean(key, value)
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is Double -> editor.putFloat(key, value.toFloat())
                is String -> editor.putString(key, value)
                is JSONArray -> {
                    val set = HashSet<String>()
                    for (index in 0 until value.length()) set.add(value.optString(index))
                    editor.putStringSet(key, set)
                }
            }
        }
        editor.apply()

        // The objects above cache their value; a restore has just replaced it on disk.
        prefObjects.forEach { it.invalidate() }

        // Re-read the in-memory copies so the UI reflects the restored file at once.
        layout = loadLayout()
        dock = readList(KEY_DOCK)
        hidden = readSet(KEY_HIDDEN)
        return true
    }

    fun chooseIconPack(packageName: String) = iconPackPref.set(packageName)

    /** App names under the icons. Off is the "clean" look. */
    var showLabels by mutableStateOf(prefs.getBoolean(KEY_SHOW_LABELS, true))
        private set

    /**
     * One page, no dock, no app bar: a home screen that only holds what you put on it.
     *
     * The idea is Olauncher's — a launcher that gets out of the way. The implementation is
     * ours: it does not switch to a separate screen, it simply stops drawing the parts that
     * distract, so every other setting keeps working underneath.
     */
    private val minimalModePref = BoolPref(KEY_MINIMAL, false, prefs)

    val minimalMode: Boolean get() = minimalModePref.get()

    fun toggleMinimalMode(on: Boolean) = minimalModePref.set(on)

    /**
     * Nijatva's own surface, instead of the Pixel-style one.
     *
     * The prototype carries both palettes: a cool blue-grey "Pixel" look and an AMOLED black
     * with emerald edges. This is the switch between them, and it is on by default — this is
     * Nijatva's launcher, and the taste is the point.
     */
    private val nijatvaTastePref = BoolPref(KEY_NIJATVA_TASTE, true, prefs)

    val nijatvaTaste: Boolean get() = nijatvaTastePref.get()

    fun toggleNijatvaTaste(on: Boolean) = nijatvaTastePref.set(on)

    /** Contacts in search. Off unless the user turned it on and granted the permission. */
    private val contactsInSearchPref = BoolPref(KEY_CONTACTS_SEARCH, false, prefs)

    val contactsInSearch: Boolean get() = contactsInSearchPref.get()

    fun setContactsInSearch(on: Boolean) = contactsInSearchPref.set(on)

    /** Photos and video in search. Off unless the user turned it on and granted the grant. */
    private val filesInSearchPref = BoolPref(KEY_FILES_SEARCH, false, prefs)

    val filesInSearch: Boolean get() = filesInSearchPref.get()

    fun setFilesInSearch(on: Boolean) = filesInSearchPref.set(on)

    /** Names under the dock icons, which most phones keep off. */
    var dockLabels by mutableStateOf(prefs.getBoolean(KEY_DOCK_LABELS, false))
        private set

    fun toggleDockLabels(on: Boolean) {
        prefs.edit().putBoolean(KEY_DOCK_LABELS, on).apply()
        dockLabels = on
    }

    /** How many icons wide a folder's preview grid is. */
    var folderColumns by mutableIntStateOf(prefs.getInt(KEY_FOLDER_COLS, 3).coerceIn(2, 4))
        private set

    fun changeFolderColumns(count: Int) {
        val clamped = count.coerceIn(2, 4)
        prefs.edit().putInt(KEY_FOLDER_COLS, clamped).apply()
        folderColumns = clamped
    }

    /** Draw the blurred wallpaper behind the drawer and folders. */
    var blurEnabled by mutableStateOf(prefs.getBoolean(KEY_BLUR, false))
        private set

    fun toggleBlur(on: Boolean) {
        prefs.edit().putBoolean(KEY_BLUR, on).apply()
        blurEnabled = on
        com.nijatva.launcher.helper.WallpaperBlur.clear()
    }

    /** How strong that blur is, 1-25. */
    // One object: key, default, range, value and the cache clear that belongs to it.
    private val blurRadiusPref = IntPref(
        key = KEY_BLUR_RADIUS,
        defaultValue = 12,
        prefs = prefs,
        range = 1..25,
        onChange = { com.nijatva.launcher.helper.WallpaperBlur.clear() },
    )

    val blurRadius: Int get() = blurRadiusPref.get()

    fun changeBlurRadius(value: Int) = blurRadiusPref.set(value)

    /** Reopen the drawer where it was left. */
    var keepScrollState by mutableStateOf(prefs.getBoolean(KEY_KEEP_SCROLL, true))
        private set

    fun toggleKeepScroll(on: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP_SCROLL, on).apply()
        keepScrollState = on
    }

    /** Where the drawer was left, so it can reopen there. */
    var drawerListIndex by mutableIntStateOf(prefs.getInt(KEY_DRAWER_LIST_INDEX, 0))
        private set

    var drawerGridIndex by mutableIntStateOf(prefs.getInt(KEY_DRAWER_GRID_INDEX, 0))
        private set

    fun rememberDrawerScroll(list: Int, grid: Int) {
        prefs.edit()
            .putInt(KEY_DRAWER_LIST_INDEX, list)
            .putInt(KEY_DRAWER_GRID_INDEX, grid)
            .apply()
        drawerListIndex = list
        drawerGridIndex = grid
    }

    /** The last home page leads back to the first instead of stopping. */
    var infiniteScroll by mutableStateOf(prefs.getBoolean(KEY_INFINITE, false))
        private set

    fun toggleInfiniteScroll(on: Boolean) {
        prefs.edit().putBoolean(KEY_INFINITE, on).apply()
        infiniteScroll = on
    }

    /** Corner radius of a folder tile, in dp. */
    private val folderRadiusPref = IntPref(
        key = KEY_FOLDER_RADIUS,
        defaultValue = 18,
        prefs = prefs,
        range = 0..32,
    )

    val folderRadius: Int get() = folderRadiusPref.get()

    fun changeFolderRadius(dp: Int) = folderRadiusPref.set(dp)

    /** Folder surface, as an ARGB colour. Zero means "the theme's own surface". */
    private val folderColourPref = IntPref(
        key = KEY_FOLDER_COLOUR,
        defaultValue = 0,
        prefs = prefs,
    )

    val folderColour: Int get() = folderColourPref.get()

    fun changeFolderColour(argb: Int) = folderColourPref.set(argb)

    /** Action for a two-finger swipe up, and for down. */
    private val twoFingerUpPref = IntPref(KEY_TWO_UP, ACTION_NOTHING, prefs)
    val twoFingerUp: Int get() = twoFingerUpPref.get()
    fun changeTwoFingerUp(action: Int) = twoFingerUpPref.set(action)

    private val twoFingerDownPref = IntPref(KEY_TWO_DOWN, ACTION_NOTHING, prefs)
    val twoFingerDown: Int get() = twoFingerDownPref.get()
    fun changeTwoFingerDown(action: Int) = twoFingerDownPref.set(action)

    /** Space between the grid and the screen edge, in dp. */
    private val gridPaddingPref = IntPref(KEY_GRID_PADDING, 12, prefs, range = 0..32)

    val gridPadding: Int get() = gridPaddingPref.get()

    fun changeGridPadding(dp: Int) = gridPaddingPref.set(dp)

    /** A row of the apps opened most often, above the grid. */
    private val frequentlyUsedPref = BoolPref(KEY_FREQUENT, true, prefs)

    val frequentlyUsed: Boolean get() = frequentlyUsedPref.get()

    fun toggleFrequentlyUsed(on: Boolean) = frequentlyUsedPref.set(on)

    /** Group the drawer by what an app is for, instead of one long list. */
    private val smartFoldersPref = BoolPref(KEY_SMART_FOLDERS, false, prefs)

    val smartFolders: Boolean get() = smartFoldersPref.get()

    fun toggleSmartFolders(on: Boolean) = smartFoldersPref.set(on)

    /** True: home holds favourites and a separate drawer holds everything. False: one grid. */
    var separateDrawer by mutableStateOf(prefs.getBoolean(KEY_SEPARATE_DRAWER, true))
        private set

    /** Folders drawn as a 2x2 tile whose icons are tappable without opening the folder. */
    var enlargedFolders by mutableStateOf(prefs.getBoolean(KEY_ENLARGED_FOLDERS, false))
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

    /** Icon corner radius, percent of half the size. 50 is a circle. */
    /** The icon mask by name; see IconShapes. */
    var iconShape by mutableStateOf(prefs.getString(KEY_ICON_SHAPE, "Rounded").orEmpty())
        private set

    fun chooseIconShape(name: String) {
        prefs.edit().putString(KEY_ICON_SHAPE, name).apply()
        iconShape = name
        com.nijatva.launcher.helper.IconBitmaps.clear()
    }

    var iconRadius by mutableIntStateOf(prefs.getInt(KEY_ICON_RADIUS, 22).coerceIn(0, 50))
        private set

    /** Accent palette: 0 follows the system, 1-8 are the presets. */
    var accentPalette by mutableIntStateOf(prefs.getInt(KEY_ACCENT, 0).coerceIn(0, 8))
        private set

    /** Put newly installed apps on the home grid. */
    var addNewApps by mutableStateOf(prefs.getBoolean(KEY_ADD_NEW, false))
        private set

    /** Search bar under the grid, or up beside the clock. */
    var searchAtBottom by mutableStateOf(prefs.getBoolean(KEY_SEARCH_BOTTOM, true))
        private set

    /** A row of the apps you open most, above the grid. */
    var showSuggestions by mutableStateOf(prefs.getBoolean(KEY_SUGGESTIONS, false))
        private set

    /** How many times each package was opened, for that row. */
    var launchCounts by mutableStateOf(readCounts())
        private set

    /** Packages seen on the last refresh, so a new install can be spotted. */
    var knownPackages by mutableStateOf(prefs.getStringSet(KEY_KNOWN, emptySet()) ?: emptySet())
        private set

    /** False until the welcome screen has been dismissed. */
    var onboarded by mutableStateOf(prefs.getBoolean(KEY_ONBOARDED, false))
        private set

    /** Labels the user typed for an app, keyed by package. */
    var customLabels by mutableStateOf(readLabels())
        private set

    /** How many icons a folder tile previews: 1 (1x1), 2 (2x2) or 3 (3x3). */
    var folderPreview by mutableIntStateOf(prefs.getInt(KEY_FOLDER_PREVIEW, 2).coerceIn(1, 3))
        private set

    /** Translucent surfaces instead of flat ones, on the search bar, dock and folders. */
    var frosted by mutableStateOf(prefs.getBoolean(KEY_FROSTED, false))
        private set

    /** Which engine the web row opens: 0 system, 1 DuckDuckGo, 2 Startpage, 3 custom. */
    /** The chosen search provider, by id; see SearchProviders. */
    private val searchProviderPref = StringPref(KEY_SEARCH_PROVIDER, "local", prefs)

    val searchProvider: String get() = searchProviderPref.get()

    fun chooseSearchProvider(id: String) = searchProviderPref.set(id)

    var searchEngine by mutableIntStateOf(prefs.getInt(KEY_SEARCH_ENGINE, 0).coerceIn(0, 3))
        private set

    /** The template for a custom engine, with %s where the query goes. */
    var customSearchUrl by mutableStateOf(prefs.getString(KEY_CUSTOM_SEARCH, "") ?: "")
        private set

    /** The drawer as a grid of icons instead of a list of rows. */
    var drawerGrid by mutableStateOf(prefs.getBoolean(KEY_DRAWER_GRID, false))
        private set

    /** Columns in the drawer grid. */
    var drawerColumns by mutableIntStateOf(prefs.getInt(KEY_DRAWER_COLUMNS, 5).coerceIn(3, 6))
        private set

    /** Gesture actions for the horizontal swipes and the two pinches. */
    var swipeLeftAction by mutableIntStateOf(prefs.getInt(KEY_SWIPE_LEFT, ACTION_NOTHING))
        private set

    var swipeRightAction by mutableIntStateOf(prefs.getInt(KEY_SWIPE_RIGHT, ACTION_NOTHING))
        private set

    var pinchInAction by mutableIntStateOf(prefs.getInt(KEY_PINCH_IN, ACTION_NOTHING))
        private set

    var pinchOutAction by mutableIntStateOf(prefs.getInt(KEY_PINCH_OUT, ACTION_NOTHING))
        private set

    /** Skip the page transitions entirely. */
    var disableAnimations by mutableStateOf(prefs.getBoolean(KEY_NO_ANIM, false))
        private set

    /** Let the home screen follow the device rotation. */
    var allowRotation by mutableStateOf(prefs.getBoolean(KEY_ROTATION, false))
        private set

    /** Dock icon scale, percent. Separate from the home grid so a dock can stay compact. */
    var dockIconSize by mutableIntStateOf(prefs.getInt(KEY_DOCK_ICON, 100).coerceIn(70, 130))
        private set

    /** Show only the first row of app results in search. */
    var limitSearchRow by mutableStateOf(prefs.getBoolean(KEY_LIMIT_ROW, false))
        private set

    /** Corner radius for widgets, percent. */
    var widgetRadius by mutableIntStateOf(prefs.getInt(KEY_WIDGET_RADIUS, 16).coerceIn(0, 40))
        private set

    /** Page indicator drawn as short lines instead of dots. */
    var linePagination by mutableStateOf(prefs.getBoolean(KEY_LINE_PAGINATION, false))
        private set

    /** Hide the system status bar while the launcher is in front. */
    var hideStatusBar by mutableStateOf(prefs.getBoolean(KEY_HIDE_STATUS, false))
        private set

    /** Which sections the search screen shows. */
    var searchApps by mutableStateOf(prefs.getBoolean(KEY_SEARCH_APPS, true))
        private set

    var searchShortcutsOn by mutableStateOf(prefs.getBoolean(KEY_SEARCH_SHORTCUTS, true))
        private set

    var searchCalc by mutableStateOf(prefs.getBoolean(KEY_SEARCH_CALC, true))
        private set

    /** Remember what was searched, for the recent list. */
    var searchHistory by mutableStateOf(prefs.getBoolean(KEY_SEARCH_HISTORY, true))
        private set

    /** The last few queries, newest first, for the search screen's history. */
    var recentQueries by mutableStateOf(readRecent())
        private set

    /** The app a gesture launches when it is set to Open app. */
    var gestureApp by mutableStateOf(prefs.getString(KEY_GESTURE_APP, "") ?: "")
        private set

    /** Show the date inside the At a Glance card. */
    var glanceDate by mutableStateOf(prefs.getBoolean(KEY_GLANCE_DATE, true))
        private set

    /** Show the time inside the At a Glance card. */
    var glanceTime by mutableStateOf(prefs.getBoolean(KEY_GLANCE_TIME, false))
        private set

    /** A card above the clock with the charge state, instead of a line beside it. */
    var glanceCard by mutableStateOf(prefs.getBoolean(KEY_GLANCE_CARD, false))
        private set

    /** Launcher-level preferred apps: category key to package name. */
    var preferred by mutableStateOf(readPreferred())
        private set

    /** Battery and date next to the clock. No permission: the system broadcasts it. */
    var showGlance by mutableStateOf(prefs.getBoolean(KEY_GLANCE, true))
        private set

    /** Search bar corner radius in dp, 0-26. */
    var searchBarRadius by mutableIntStateOf(prefs.getInt(KEY_SEARCH_RADIUS, 26).coerceIn(0, 26))
        private set

    /** Search bar background opacity, percent. */
    var searchBarOpacity by mutableIntStateOf(prefs.getInt(KEY_SEARCH_OPACITY, 100).coerceIn(0, 100))
        private set

    /** Whether the dock draws its own surface behind the icons. */
    var dockBackground by mutableStateOf(prefs.getBoolean(KEY_DOCK_BACKGROUND, false))
        private set

    /** Extra space under the dock, percent of the base padding. */
    var dockPadding by mutableIntStateOf(prefs.getInt(KEY_DOCK_PADDING, 100).coerceIn(0, 200))
        private set

    /** Notification badges. Off until the user grants notification access. */
    var badgesEnabled by mutableStateOf(prefs.getBoolean(KEY_BADGES, false))
        private set

    /** App name scale under the icons, percent. */
    var labelSize by mutableIntStateOf(prefs.getInt(KEY_LABEL_SIZE, 100).coerceIn(MIN_LABEL_SIZE, MAX_LABEL_SIZE))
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
            if (dock.size >= dockCount) return false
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

    /** Remembers which app the user chose for a category, or forgets it on null. */
    fun setPreferred(category: String, packageName: String?) {
        val next = preferred.toMutableMap()
        if (packageName == null) next.remove(category) else next[category] = packageName
        preferred = next
        val json = org.json.JSONObject()
        for ((key, value) in next) json.put(key, value)
        prefs.edit().putString(KEY_PREFERRED, json.toString()).apply()
    }

    fun preferredFor(category: String): String? = preferred[category]

    private fun readPreferred(): Map<String, String> {
        val raw = prefs.getString(KEY_PREFERRED, null) ?: return emptyMap()
        return try {
            val json = org.json.JSONObject(raw)
            val map = LinkedHashMap<String, String>()
            for (key in json.keys()) map[key] = json.getString(key)
            map
        } catch (bad: org.json.JSONException) {
            emptyMap()
        }
    }

    fun setCornerRadius(percent: Int) {
        iconRadius = percent.coerceIn(0, 50)
        prefs.edit().putInt(KEY_ICON_RADIUS, iconRadius).apply()
    }

    fun setPalette(index: Int) {
        accentPalette = index.coerceIn(0, 8)
        prefs.edit().putInt(KEY_ACCENT, accentPalette).apply()
    }

    fun setAddNewToHome(on: Boolean) {
        addNewApps = on
        prefs.edit().putBoolean(KEY_ADD_NEW, on).apply()
    }

    fun setSearchPosition(on: Boolean) {
        searchAtBottom = on
        prefs.edit().putBoolean(KEY_SEARCH_BOTTOM, on).apply()
    }

    fun setSuggestions(on: Boolean) {
        showSuggestions = on
        prefs.edit().putBoolean(KEY_SUGGESTIONS, on).apply()
    }

    /** Bumps the counter for one package and keeps the top twenty. */
    fun recordLaunch(packageName: String) {
        val next = launchCounts.toMutableMap()
        next[packageName] = (next[packageName] ?: 0) + 1
        val trimmed = next.entries.sortedByDescending { it.value }.take(200).associate { it.key to it.value }
        launchCounts = trimmed
        val json = org.json.JSONObject()
        for ((key, value) in trimmed) json.put(key, value)
        prefs.edit().putString(KEY_COUNTS, json.toString()).apply()
    }

    /** Remembers the packages present now, so the next refresh can tell what is new. */
    fun rememberPackages(packages: Set<String>) {
        knownPackages = packages
        prefs.edit().putStringSet(KEY_KNOWN, packages).apply()
    }

    private fun readCounts(): Map<String, Int> {
        val raw = prefs.getString(KEY_COUNTS, null) ?: return emptyMap()
        return try {
            val json = org.json.JSONObject(raw)
            val map = LinkedHashMap<String, Int>()
            for (key in json.keys()) map[key] = json.getInt(key)
            map
        } catch (bad: org.json.JSONException) {
            emptyMap()
        }
    }

    fun setWelcomed(done: Boolean) {
        onboarded = done
        prefs.edit().putBoolean(KEY_ONBOARDED, done).apply()
    }

    /** Renames an app in this launcher only, or clears the name on null. */
    fun setCustomLabel(packageName: String, label: String?) {
        val next = customLabels.toMutableMap()
        if (label.isNullOrBlank()) next.remove(packageName) else next[packageName] = label.trim()
        customLabels = next
        val json = org.json.JSONObject()
        for ((key, value) in next) json.put(key, value)
        prefs.edit().putString(KEY_LABELS, json.toString()).apply()
    }

    fun labelFor(packageName: String): String? = customLabels[packageName]

    private fun readLabels(): Map<String, String> {
        val raw = prefs.getString(KEY_LABELS, null) ?: return emptyMap()
        return try {
            val json = org.json.JSONObject(raw)
            val map = LinkedHashMap<String, String>()
            for (key in json.keys()) map[key] = json.getString(key)
            map
        } catch (bad: org.json.JSONException) {
            emptyMap()
        }
    }

    fun setPreviewSize(columns: Int) {
        folderPreview = columns.coerceIn(1, 3)
        prefs.edit().putInt(KEY_FOLDER_PREVIEW, folderPreview).apply()
    }

    fun setFrostedLook(on: Boolean) {
        frosted = on
        prefs.edit().putBoolean(KEY_FROSTED, on).apply()
    }

    fun setSearchEngineChoice(index: Int) {
        searchEngine = index.coerceIn(0, 3)
        prefs.edit().putInt(KEY_SEARCH_ENGINE, searchEngine).apply()
    }

    fun setSearchUrl(url: String) {
        customSearchUrl = url
        prefs.edit().putString(KEY_CUSTOM_SEARCH, url).apply()
    }

    fun setGridDrawer(grid: Boolean) {
        drawerGrid = grid
        prefs.edit().putBoolean(KEY_DRAWER_GRID, grid).apply()
    }

    fun setGridColumns(count: Int) {
        drawerColumns = count.coerceIn(3, 6)
        prefs.edit().putInt(KEY_DRAWER_COLUMNS, drawerColumns).apply()
    }

    fun setCardGlance(card: Boolean) {
        glanceCard = card
        prefs.edit().putBoolean(KEY_GLANCE_CARD, card).apply()
    }

    fun setSwipeLeft(action: Int) {
        swipeLeftAction = action
        prefs.edit().putInt(KEY_SWIPE_LEFT, action).apply()
    }

    fun setSwipeRight(action: Int) {
        swipeRightAction = action
        prefs.edit().putInt(KEY_SWIPE_RIGHT, action).apply()
    }

    fun setPinchIn(action: Int) {
        pinchInAction = action
        prefs.edit().putInt(KEY_PINCH_IN, action).apply()
    }

    fun setPinchOut(action: Int) {
        pinchOutAction = action
        prefs.edit().putInt(KEY_PINCH_OUT, action).apply()
    }

    fun setAnimationsEnabled(on: Boolean) {
        disableAnimations = !on
        prefs.edit().putBoolean(KEY_NO_ANIM, !on).apply()
    }

    fun setRotationAllowed(on: Boolean) {
        allowRotation = on
        prefs.edit().putBoolean(KEY_ROTATION, on).apply()
    }

    fun setDockIconScale(percent: Int) {
        dockIconSize = percent.coerceIn(70, 130)
        prefs.edit().putInt(KEY_DOCK_ICON, dockIconSize).apply()
    }

    fun setOneRowLimit(on: Boolean) {
        limitSearchRow = on
        prefs.edit().putBoolean(KEY_LIMIT_ROW, on).apply()
    }

    fun setWidgetCornerRadius(percent: Int) {
        widgetRadius = percent.coerceIn(0, 40)
        prefs.edit().putInt(KEY_WIDGET_RADIUS, widgetRadius).apply()
    }

    fun setPaginationStyle(on: Boolean) {
        linePagination = on
        prefs.edit().putBoolean(KEY_LINE_PAGINATION, on).apply()
    }

    fun setStatusBarHidden(on: Boolean) {
        hideStatusBar = on
        prefs.edit().putBoolean(KEY_HIDE_STATUS, on).apply()
    }

    /** Records a query the user actually acted on, keeping the newest eight. */
    fun setAppsInSearch(on: Boolean) {
        searchApps = on
        prefs.edit().putBoolean(KEY_SEARCH_APPS, on).apply()
    }

    fun setSearchShortcuts(on: Boolean) {
        searchShortcutsOn = on
        prefs.edit().putBoolean(KEY_SEARCH_SHORTCUTS, on).apply()
    }

    fun setSearchCalculator(on: Boolean) {
        searchCalc = on
        prefs.edit().putBoolean(KEY_SEARCH_CALC, on).apply()
    }

    fun setHistoryOn(on: Boolean) {
        searchHistory = on
        prefs.edit().putBoolean(KEY_SEARCH_HISTORY, on).apply()
        if (!on) clearRecentQueries()
    }

    fun rememberQuery(query: String) {
        if (!searchHistory) return
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val next = (listOf(trimmed) + recentQueries.filterNot { it.equals(trimmed, true) }).take(8)
        recentQueries = next
        prefs.edit().putString(KEY_RECENT, next.joinToString("\u0001")).apply()
    }

    fun clearRecentQueries() {
        recentQueries = emptyList()
        prefs.edit().remove(KEY_RECENT).apply()
    }

    private fun readRecent(): List<String> {
        val raw = prefs.getString(KEY_RECENT, null) ?: return emptyList()
        return raw.split("\u0001").filter { it.isNotBlank() }
    }

    fun setGestureTarget(packageName: String) {
        gestureApp = packageName
        prefs.edit().putString(KEY_GESTURE_APP, packageName).apply()
    }

    fun setCardDate(show: Boolean) {
        glanceDate = show
        prefs.edit().putBoolean(KEY_GLANCE_DATE, show).apply()
    }

    fun setCardTime(show: Boolean) {
        glanceTime = show
        prefs.edit().putBoolean(KEY_GLANCE_TIME, show).apply()
    }

    fun setGlance(show: Boolean) {
        showGlance = show
        prefs.edit().putBoolean(KEY_GLANCE, show).apply()
    }

    fun setSearchRadius(radius: Int) {
        searchBarRadius = radius.coerceIn(0, 26)
        prefs.edit().putInt(KEY_SEARCH_RADIUS, searchBarRadius).apply()
    }

    fun setSearchOpacity(percent: Int) {
        searchBarOpacity = percent.coerceIn(0, 100)
        prefs.edit().putInt(KEY_SEARCH_OPACITY, searchBarOpacity).apply()
    }

    fun setDockBackgroundVisible(show: Boolean) {
        dockBackground = show
        prefs.edit().putBoolean(KEY_DOCK_BACKGROUND, show).apply()
    }

    fun setDockBottomPadding(percent: Int) {
        dockPadding = percent.coerceIn(0, 200)
        prefs.edit().putInt(KEY_DOCK_PADDING, dockPadding).apply()
    }

    fun setBadges(enabled: Boolean) {
        badgesEnabled = enabled
        prefs.edit().putBoolean(KEY_BADGES, enabled).apply()
    }

    fun setLabelScale(percent: Int) {
        labelSize = percent.coerceIn(MIN_LABEL_SIZE, MAX_LABEL_SIZE)
        prefs.edit().putInt(KEY_LABEL_SIZE, labelSize).apply()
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
        if (!root.has("schema")) return importJson(json)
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
        when (val stored = prefs.all[key]) {
            is String -> stored.split(SEPARATOR).filter { it.isNotBlank() }
            is Set<*> -> stored.filterIsInstance<String>()
            else -> emptyList()
        }

    private fun readSet(key: String): Set<String> =
        prefs.getStringSet(key, null)?.toSet() ?: emptySet()

    companion object {
        private const val FILE = "nijatva_launcher"
        private const val KEY_ICON_PACK = "icon_pack"
        private const val KEY_GRID_PADDING = "grid_padding"
        private const val KEY_INFINITE = "infinite_scroll"
        private const val KEY_BLUR = "blur_enabled"
        private const val KEY_DOCK_LABELS = "dock_labels"
        private const val KEY_CONTACTS_SEARCH = "contacts_in_search"
        private const val KEY_NIJATVA_TASTE = "nijatva_taste"
        private const val KEY_MINIMAL = "minimal_mode"
        private const val KEY_FILES_SEARCH = "files_in_search"
        private const val KEY_FOLDER_COLS = "folder_columns"
        private const val KEY_BLUR_RADIUS = "blur_radius"
        private const val KEY_KEEP_SCROLL = "keep_scroll_state"
        private const val KEY_DRAWER_LIST_INDEX = "drawer_list_index"
        private const val KEY_DRAWER_GRID_INDEX = "drawer_grid_index"
        private const val KEY_FOLDER_RADIUS = "folder_radius"
        private const val KEY_FOLDER_COLOUR = "folder_colour"
        private const val KEY_TWO_UP = "two_finger_up"
        private const val KEY_TWO_DOWN = "two_finger_down"
        private const val KEY_FREQUENT = "frequently_used"
        private const val KEY_SMART_FOLDERS = "smart_folders"
        private const val KEY_ALWAYS_RELOAD = "always_reload_icons"
        private const val KEY_ICON_SHADOW = "icon_shadow"
        private const val KEY_RESHAPE = "reshape_unthemed"
        private const val KEY_UNTHEMED_LIGHT = "unthemed_lightness"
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
        private const val KEY_LABEL_SIZE = "labelSize"
        private const val KEY_BADGES = "badgesEnabled"
        private const val KEY_GLANCE = "showGlance"
        private const val KEY_PREFERRED = "preferredApps"
        private const val KEY_DRAWER_GRID = "drawerGrid"
        private const val KEY_DRAWER_COLUMNS = "drawerColumns"
        private const val KEY_GLANCE_CARD = "glanceCard"
        private const val KEY_GESTURE_APP = "gestureApp"
        private const val KEY_RECENT = "recentQueries"
        private const val KEY_SEARCH_APPS = "searchApps"
        private const val KEY_SEARCH_SHORTCUTS = "searchShortcutsOn"
        private const val KEY_SEARCH_CALC = "searchCalc"
        private const val KEY_SEARCH_HISTORY = "searchHistory"
        private const val KEY_LINE_PAGINATION = "linePagination"
        private const val KEY_SWIPE_LEFT = "swipeLeft"
        private const val KEY_SWIPE_RIGHT = "swipeRight"
        private const val KEY_PINCH_IN = "pinchIn"
        private const val KEY_PINCH_OUT = "pinchOut"
        private const val KEY_NO_ANIM = "disableAnimations"
        private const val KEY_ROTATION = "allowRotation"
        private const val KEY_WIDGET_RADIUS = "widgetRadius"
        private const val KEY_DOCK_ICON = "dockIconSize"
        private const val KEY_LIMIT_ROW = "limitSearchRow"
        private const val KEY_HIDE_STATUS = "hideStatusBar"
        private const val KEY_GLANCE_DATE = "glanceDate"
        private const val KEY_GLANCE_TIME = "glanceTime"
        private const val KEY_FOLDER_PREVIEW = "folderPreview"
        private const val KEY_ONBOARDED = "onboarded"
        private const val KEY_ICON_RADIUS = "iconRadius"
        private const val KEY_ICON_SHAPE = "iconShape"
        private const val KEY_ACCENT = "accentPalette"
        private const val KEY_ADD_NEW = "addNewApps"
        private const val KEY_SEARCH_BOTTOM = "searchAtBottom"
        private const val KEY_SUGGESTIONS = "showSuggestions"
        private const val KEY_COUNTS = "launchCounts"
        private const val KEY_KNOWN = "knownPackages"
        private const val KEY_LABELS = "customLabels"
        private const val KEY_FROSTED = "frosted"
        private const val KEY_SEARCH_ENGINE = "searchEngine"
        private const val KEY_SEARCH_PROVIDER = "searchProvider"
        private const val KEY_CUSTOM_SEARCH = "customSearchUrl"
        private const val KEY_SEARCH_RADIUS = "searchBarRadius"
        private const val KEY_SEARCH_OPACITY = "searchBarOpacity"
        private const val KEY_DOCK_BACKGROUND = "dockBackground"
        private const val KEY_DOCK_PADDING = "dockPadding"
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
        const val DOCK_MAX = 10
        const val MIN_DOCK = 3

        const val MIN_ICON_SIZE = 70
        const val MAX_ICON_SIZE = 130
        const val MIN_LABEL_SIZE = 70
        const val MAX_LABEL_SIZE = 130

        /** Gesture action ids, shared by the three gesture settings. */
        const val ACTION_NOTHING = 0
        const val ACTION_SEARCH = 1
        const val ACTION_DRAWER = 2
        const val ACTION_OPEN_APP = 3
        const val ACTION_ASSISTANT = 4
        const val ACTION_SLEEP = 5
        const val ACTION_QUICK_PANEL = 6
        const val ACTION_CAMERA = 6
    }
}
