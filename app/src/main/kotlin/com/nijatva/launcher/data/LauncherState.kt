package com.nijatva.launcher.data

import android.content.Context
import android.os.UserHandle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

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

    var apps by mutableStateOf<List<AppEntry>>(emptyList())
        private set

    var loaded by mutableStateOf(false)
        private set

    /** Re-reads the installed apps. Called at start and on every package change. */
    fun refresh() {
        apps = repository.loadLaunchable()
        loaded = true
    }

    // ---------------------------------------------------------------- apps

    /** Apps the drawer and the search screen show: installed, and not hidden. */
    fun visibleApps(): List<AppEntry> = apps.filter { !prefs.isHidden(it.key) }

    /** Only the suite's own apps. */
    fun nijatvaApps(): List<AppEntry> = visibleApps().filter { it.isNijatva }

    /** Hidden apps that are still installed, for the settings list. */
    fun hiddenApps(): List<AppEntry> = apps.filter { prefs.isHidden(it.key) }

    fun find(key: String): AppEntry? = apps.firstOrNull { it.key == key }

    fun search(query: String): List<AppEntry> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return emptyList()
        return visibleApps().filter { it.searchKey.contains(needle) }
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

    fun startShortcut(entry: AppEntry, shortcut: AppShortcut): Boolean =
        repository.startShortcut(entry, shortcut)

    fun appDetailsIntentFor(packageName: String) = repository.appDetailsIntent(packageName)

    fun homeSettingsIntent() = repository.homeSettingsIntent()

    fun webSearchIntent(query: String) = repository.webSearchIntent(query)

    fun canWebSearch(): Boolean = repository.canWebSearch()
}
