package com.nijatva.launcher.data

import android.content.Context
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

    /** Apps the grid and the drawer show: installed, and not hidden. */
    fun visibleApps(): List<AppEntry> = apps.filter { !prefs.isHidden(it.key) }

    /** Only the suite's own apps. */
    fun nijatvaApps(): List<AppEntry> = visibleApps().filter { it.isNijatva }

    /** The home grid: favourited, still installed, and not hidden. */
    fun favouriteApps(): List<AppEntry> = resolve(prefs.favourites)

    /** The dock row: docked, still installed, and not hidden. */
    fun dockApps(): List<AppEntry> = resolve(prefs.dock)

    private fun resolve(keys: List<String>): List<AppEntry> {
        val byKey = apps.associateBy { it.key }
        return keys.mapNotNull { byKey[it] }.filter { !prefs.isHidden(it.key) }
    }

    /** Hidden apps that are still installed, for the settings list. */
    fun hiddenApps(): List<AppEntry> = apps.filter { prefs.isHidden(it.key) }

    fun search(query: String): List<AppEntry> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return emptyList()
        return visibleApps().filter { it.searchKey.contains(needle) }
    }

    fun find(key: String): AppEntry? = apps.firstOrNull { it.key == key }

    fun isDefaultHome(): Boolean = repository.isDefaultHome()

    fun launchIntentFor(entry: AppEntry) = repository.launchIntent(entry)

    fun shortcutsFor(entry: AppEntry): List<AppShortcut> = repository.shortcuts(entry)

    fun startShortcut(entry: AppEntry, shortcut: AppShortcut): Boolean =
        repository.startShortcut(entry, shortcut)

    fun appDetailsIntentFor(packageName: String) = repository.appDetailsIntent(packageName)

    fun homeSettingsIntent() = repository.homeSettingsIntent()

    fun webSearchIntent(query: String) = repository.webSearchIntent(query)

    fun canWebSearch(): Boolean = repository.canWebSearch()
}
