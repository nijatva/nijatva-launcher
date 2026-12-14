package com.nijatva.launcher.data

import android.content.Context
import android.os.UserHandle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Everything the screens read, in one place, so a package change refreshes all of them.
 *
 * Held by the activity through `remember`; the preferences underneath survive a
 * process death, so nothing here needs to be saved across recreation.
 */
class LauncherState(context: Context) {

    private val appContext = context.applicationContext
    private val repository = AppRepository(appContext)

    val prefs = LauncherPrefs(appContext)
    val widgets = WidgetStore(appContext)

    /** The home page last shown, so returning from the drawer or search keeps it. */
    var homePage = 0

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var loading: Job? = null

    var apps by mutableStateOf<List<AppEntry>>(emptyList())
        private set

    var loaded by mutableStateOf(false)
        private set

    /** Re-reads the installed apps. Called at start and on every package change. */
    /** Switches icon pack and re-reads the icons; the grid redraws from [apps]. */
    fun chooseIconPack(packageName: String) {
        prefs.chooseIconPack(packageName)
        refresh()
    }

    fun refresh() {
        loading?.cancel()
        val pack = prefs.iconPack
        loading = scope.launch {
            // Labels and icons are slow to read, so they load off the main thread.
            val loadedApps = withContext(Dispatchers.IO) { repository.loadLaunchable(pack) }
            showApps(loadedApps)
        }
    }

    private fun showApps(loadedApps: List<AppEntry>) {
        apps = loadedApps
        loaded = true

        val present = loadedApps.map { it.packageName }.toSet()
        val known = prefs.knownPackages
        if (prefs.addNewApps && known.isNotEmpty()) {
            // Only packages that appeared since the last look, so the first run adds nothing.
            val fresh = present - known
            for (packageName in fresh) {
                val entry = loadedApps.firstOrNull { it.packageName == packageName } ?: continue
                prefs.addToHome(entry.key, 0)
            }
        }
        if (present != known) prefs.rememberPackages(present)
    }

    /** The last app taken off the home screen, so the undo bar has something to restore. */
    var lastRemoved by mutableStateOf<AppEntry?>(null)
        private set

    /** Removes an app from the grid and remembers it for a few seconds. */
    fun removeFromHome(entry: AppEntry) {
        prefs.removeFromHome(entry.key)
        lastRemoved = entry
    }

    fun undoRemove() {
        val entry = lastRemoved ?: return
        prefs.addToHome(entry.key, 0)
        lastRemoved = null
    }

    fun clearUndo() {
        lastRemoved = null
    }

    /** Folders whose name matches the query. */
    fun searchFolders(query: String): List<Folder> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return emptyList()
        return prefs.layout.folders.values.filter { it.name.lowercase().contains(needle) }
    }

    /** The apps opened most often, for the suggestions row. */
    fun suggestions(limit: Int = 5): List<AppEntry> {
        val counts = prefs.launchCounts
        if (counts.isEmpty()) return emptyList()
        val byPackage = visibleApps().associateBy { it.packageName }
        return counts.entries
            .sortedByDescending { it.value }
            .mapNotNull { byPackage[it.key] }
            .take(limit)
    }

    /** Fills the first page with apps that are not on the home grid yet. */
    fun autofillHome(): Int {
        val layout = prefs.layout
        val used = layout.allKeys().toSet()
        val missing = visibleApps().filter { it.key !in used }
        if (missing.isEmpty()) return 0
        var next = layout
        var placed = 0
        for (entry in missing) {
            val before = next.page(0).size
            next = next.withAppAdded(0, entry.key)
            if (next.page(0).size <= before) break
            placed++
        }
        prefs.updateLayout(next)
        return placed
    }

    // ---------------------------------------------------------------- apps

    /** Apps the drawer and the search screen show: installed, and not hidden. */
    /** Apps with any name the user gave them, so every screen shows the same label. */
    private fun renamed(entry: AppEntry): AppEntry {
        val label = prefs.customLabels[entry.packageName] ?: return entry
        return if (label == entry.label) entry else entry.copy(label = label)
    }

    fun visibleApps(): List<AppEntry> =
        apps.filter { !prefs.isHidden(it.key) }.map(::renamed)

    /** Only the suite's own apps. */
    fun nijatvaApps(): List<AppEntry> = visibleApps().filter { it.isNijatva }

    /** Hidden apps that are still installed, for the settings list. */
    fun hiddenApps(): List<AppEntry> = apps.filter { prefs.isHidden(it.key) }

    fun find(key: String): AppEntry? = apps.firstOrNull { it.key == key }

    /** The entry for a package, for the default-apps page, which works in package names. */
    fun appByPackage(packageName: String): AppEntry? =
        apps.firstOrNull { it.packageName == packageName }

    /**
     * Apps matching the query, best first.
     *
     * The score comes from [SearchRanking]; a small bonus is added for apps the user opens
     * often, which is what makes a search feel like it knows you without any permission.
     */
    fun search(query: String): List<AppEntry> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return emptyList()
        val counts = prefs.launchCounts
        return visibleApps()
            .map { entry -> entry to SearchRanking.score(needle, entry.label) }
            .filter { it.second > 0 }
            .sortedWith(
                compareByDescending<Pair<AppEntry, Int>> { it.second + (counts[it.first.packageName] ?: 0).coerceAtMost(5) * 10 }
                    .thenBy { it.first.label.lowercase() },
            )
            .map { it.first }
    }

    // ---------------------------------------------------------------- home screen

    /**
     * What a page shows, with anything uninstalled or hidden already gone, and each item
     * paired with its index in the stored page so a move edits the right slot.
     */
    fun pageSlots(pageIndex: Int): List<Pair<Int, HomeItem>> {
        val layout = prefs.layout
        return layout.page(pageIndex).withIndex().mapNotNull { (index, item) ->
            val visible = when (item) {
                is HomeItem.App -> {
                    val entry = find(item.key)
                    entry != null && !prefs.isHidden(item.key)
                }

                is HomeItem.FolderRef -> folderApps(item.id).isNotEmpty()
            }
            if (visible) index to item else null
        }
    }

    fun folder(id: String): Folder? = prefs.layout.folders[id]

    /** The apps inside a folder, in order, skipping anything uninstalled or hidden. */
    fun folderApps(id: String): List<AppEntry> {
        val folder = prefs.layout.folders[id] ?: return emptyList()
        return folder.items.mapNotNull { find(it) }.filter { !prefs.isHidden(it.key) }
    }

    /** The dock: docked, still installed, and not hidden. */
    fun dockApps(): List<AppEntry> {
        val byKey = apps.associateBy { it.key }
        return prefs.dock.mapNotNull { byKey[it] }.filter { !prefs.isHidden(it.key) }
    }

    fun isOnHome(key: String): Boolean = prefs.layout.contains(key)

    /** Moves an app that is already on the home screen to the end of another page. */
    fun moveAppToPage(key: String, pageIndex: Int) {
        val layout = prefs.layout
        for ((page, items) in layout.pages.withIndex()) {
            val index = items.indexOfFirst { it is HomeItem.App && it.key == key }
            if (index >= 0) {
                prefs.updateLayout(
                    layout.withItemMoved(page, index, pageIndex, layout.page(pageIndex).size),
                )
                return
            }
        }
    }

    /** Wraps an app that is already on the home screen in a new folder. */
    fun createFolderWith(key: String, name: String) {
        val layout = prefs.layout
        if (!layout.contains(key)) return
        prefs.updateLayout(layout.withFolderCreated(name, listOf(key), 0))
    }

    // ---------------------------------------------------------------- system

    /**
     * What a brand-new home screen starts with.
     *
     * Deliberately short and personal-only: the phone, messages, a browser, the camera and
     * Settings when they exist, then the first few other personal apps up to eight. Work
     * apps never appear here — they belong to their own tab, and a home screen cluttered
     * with a second profile's apps is not a home screen anyone chose.
     */
    fun firstHomeApps(limit: Int = 8): List<AppEntry> {
        val personal = visibleApps().filter { !it.isWork }
        val wanted = listOf(
            SuiteApps.DIALER, SuiteApps.CONTACTS, SuiteApps.MESSAGES,
            SuiteApps.BROWSER, SuiteApps.CAMERA, SuiteApps.GALLERY,
        )
        val picked = mutableListOf<AppEntry>()
        for (pkg in wanted) {
            personal.firstOrNull { SuiteApps.matches(it.packageName, pkg) }?.let { picked.add(it) }
        }
        personal.firstOrNull { it.packageName.contains("settings", true) }?.let { picked.add(it) }
        for (entry in personal) {
            if (picked.size >= limit) break
            if (picked.none { it.key == entry.key }) picked.add(entry)
        }
        return picked.take(limit)
    }

    fun isDefaultHome(): Boolean = repository.isDefaultHome()

    /** Opens an app in the profile it belongs to. False when the system refuses. */
    fun launch(entry: AppEntry): Boolean = repository.launch(entry)

    /** The profiles to show as tabs: the personal one, plus work when it exists. */
    fun profiles(): List<UserHandle> = repository.profiles()

    /** True when the device has more than one profile, so the tabs are worth drawing. */
    fun hasWorkProfile(): Boolean = profiles().size > 1

    /** Apps of one profile, for the drawer's tabs. */
    fun appsForProfile(user: UserHandle): List<AppEntry> =
        visibleApps().filter { it.handle == user }

    fun shortcutsFor(entry: AppEntry): List<AppShortcut> = repository.shortcuts(entry)

    /**
     * Shortcuts whose label matches the query.
     *
     * Only apps already matching the query, plus a slice of the rest, are asked: pulling
     * every shortcut on the device for every keystroke would be slow and mostly pointless.
     * Call this off the main thread.
     */
    fun searchShortcuts(query: String, limit: Int = 8): List<Pair<AppEntry, AppShortcut>> {
        val needle = query.trim().lowercase()
        if (needle.length < 2) return emptyList()
        val byLabel = visibleApps().filter { it.label.lowercase().contains(needle) }
        val rest = visibleApps().filterNot { it.label.lowercase().contains(needle) }.take(40)
        val found = ArrayList<Pair<AppEntry, AppShortcut>>()
        for (entry in byLabel + rest) {
            for (shortcut in repository.shortcuts(entry)) {
                if (shortcut.label.lowercase().contains(needle)) {
                    found.add(entry to shortcut)
                    if (found.size >= limit) return found
                }
            }
        }
        return found
    }

    fun startShortcut(entry: AppEntry, shortcut: AppShortcut): Boolean =
        repository.startShortcut(entry, shortcut)

    fun appDetailsIntentFor(packageName: String) = repository.appDetailsIntent(packageName)

    fun homeSettingsIntent() = repository.homeSettingsIntent()

    /**
     * Where the chosen search provider sends this query, or null when it cannot answer
     * (an app provider whose app is not installed, or the local app search).
     */
    fun providerIntent(context: android.content.Context, query: String) = SearchProviders.intentFor(
        context = context,
        provider = SearchProviders.byId(prefs.searchProvider),
        query = query,
        customUrl = prefs.customSearchUrl,
    )

    fun webSearchIntent(query: String) =
        repository.webSearchIntent(query, prefs.searchEngine, prefs.customSearchUrl)

    fun canWebSearch(): Boolean = repository.canWebSearch(prefs.searchEngine, prefs.customSearchUrl)
}
