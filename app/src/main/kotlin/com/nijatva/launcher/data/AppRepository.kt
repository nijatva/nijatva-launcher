package com.nijatva.launcher.data

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Process
import android.provider.Settings

/**
 * The only thing this app reads from the system: which activities answer MAIN/LAUNCHER,
 * and which shortcuts they publish.
 *
 * No QUERY_ALL_PACKAGES. Package visibility comes from the <queries> block in the
 * manifest, which asks for exactly that one intent, so the app sees launcher entries
 * and nothing else about other packages.
 */
class AppRepository(private val context: Context) {

    fun loadLaunchable(): List<AppEntry> {
        val pm = context.packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(query, 0)
        val own = context.packageName
        val seen = HashSet<String>(resolved.size)
        val apps = ArrayList<AppEntry>(resolved.size)

        for (info in resolved) {
            val activity = info.activityInfo ?: continue
            // A launcher that lists itself is one tap of noise.
            if (activity.packageName == own) continue
            val component = ComponentName(activity.packageName, activity.name)
            if (!seen.add(component.flattenToString())) continue
            val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() }
                ?: activity.packageName
            apps.add(AppEntry(component, label, activity.packageName, info.loadIcon(pm)))
        }
        return apps.sortedBy { it.label.lowercase() }
    }

    /** The intent that opens this exact activity, from outside this app. */
    fun launchIntent(entry: AppEntry): Intent =
        Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(entry.component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)

    /**
     * Shortcuts the app publishes: dynamic, manifest and pinned.
     *
     * A SecurityException here means this process is not allowed to read another app's
     * shortcuts. That is a permission answer, not a failure, so it becomes an empty list
     * and the menu simply has no shortcut section.
     */
    fun shortcuts(entry: AppEntry): List<AppShortcut> {
        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return emptyList()
        return try {
            val query = LauncherApps.ShortcutQuery()
                .setPackage(entry.packageName)
                .setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
                )
            launcherApps.getShortcuts(query, Process.myUserHandle())
                .orEmpty()
                .mapNotNull { info ->
                    val label = info.shortLabel?.toString()?.takeIf { it.isNotBlank() }
                        ?: info.longLabel?.toString()?.takeIf { it.isNotBlank() }
                        ?: return@mapNotNull null
                    val icon = runCatching {
                        launcherApps.getShortcutIconDrawable(
                            info,
                            context.resources.displayMetrics.densityDpi,
                        )
                    }.getOrNull()
                    AppShortcut(info.id, label, icon)
                }
        } catch (denied: SecurityException) {
            emptyList()
        } catch (missing: IllegalStateException) {
            emptyList()
        }
    }

    /** Starts one shortcut. False when the system refuses, so the caller can say so. */
    fun startShortcut(entry: AppEntry, shortcut: AppShortcut): Boolean {
        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return false
        return try {
            launcherApps.startShortcut(entry.packageName, shortcut.id, null, null, Process.myUserHandle())
            true
        } catch (missing: ActivityNotFoundException) {
            false
        } catch (denied: SecurityException) {
            false
        } catch (illegal: IllegalStateException) {
            false
        }
    }

    /** The system's own App info screen for a package, so "hide" is never the only option. */
    fun appDetailsIntent(packageName: String): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(android.net.Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** A web search, only ever from an explicit tap. The query leaves in the intent. */
    fun webSearchIntent(query: String): Intent =
        Intent(Intent.ACTION_WEB_SEARCH)
            .putExtra(SearchManager.QUERY, query)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** True when something on the device can answer a web search. */
    fun canWebSearch(): Boolean =
        context.packageManager.resolveActivity(webSearchIntent(""), 0) != null

    /** The picker where the user makes this app the home app. */
    fun homeSettingsIntent(): Intent {
        val direct = Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pm = context.packageManager
        return if (pm.resolveActivity(direct, 0) != null) {
            direct
        } else {
            Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    /** True when this package is the resolved handler for the HOME intent. */
    fun isDefaultHome(): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = context.packageManager.resolveActivity(home, 0) ?: return false
        return resolved.activityInfo?.packageName == context.packageName
    }
}
