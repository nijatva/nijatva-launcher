package com.nijatva.launcher.data

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.pm.LauncherApps
import android.os.Process
import android.os.UserHandle
import android.provider.Settings

/**
 * The only thing this app reads from the system: which activities a profile can launch,
 * and which shortcuts they publish.
 *
 * Everything goes through LauncherApps rather than PackageManager, because that is the API
 * that knows about work profiles: one call per profile, and the launcher sees both without
 * a permission. No QUERY_ALL_PACKAGES.
 */
class AppRepository(private val context: Context) {

    private fun launcherApps(): LauncherApps? =
        context.getSystemService(LauncherApps::class.java)

    /** Every launchable activity in every profile the device exposes. */
    fun loadLaunchable(iconPack: String = ""): List<AppEntry> {
        val launcherApps = launcherApps() ?: return emptyList()
        val own = context.packageName
        val seen = HashSet<String>()
        val apps = ArrayList<AppEntry>()

        for (profile in profiles()) {
            val activities = try {
                launcherApps.getActivityList(null, profile)
            } catch (denied: SecurityException) {
                emptyList()
            }
            for (activity in activities) {
                val packageName = activity.applicationInfo.packageName
                // A launcher that lists itself is one tap of noise.
                if (packageName == own) continue
                val component = activity.componentName
                val key = component.flattenToString() + "#" + profile.hashCode()
                if (!seen.add(key)) continue
                val label = activity.label?.toString()?.takeIf { it.isNotBlank() } ?: packageName
                val systemIcon = runCatching {
                    if (profile == Process.myUserHandle()) {
                        activity.getIcon(0)
                    } else {
                        // Only a genuinely different profile earns the badge.
                        activity.getBadgedIcon(0)
                    }
                }.getOrNull()
                // A pack's icon replaces the system one, but only where the pack has one.
                val packed = if (iconPack.isBlank()) {
                    null
                } else {
                    runCatching {
                        IconPacks.iconFor(context, iconPack, packageName, component.flattenToString())
                    }.getOrNull()
                }
                apps.add(
                    AppEntry(
                        component = component,
                        label = label,
                        packageName = packageName,
                        icon = packed ?: systemIcon,
                        user = profile,
                    ),
                )
            }
        }
        return apps.sortedBy { it.label.lowercase() }
    }

    /** The profiles worth showing: the current one, plus a work profile if there is one. */
    fun profiles(): List<UserHandle> {
        val launcherApps = launcherApps() ?: return listOf(Process.myUserHandle())
        val all = try {
            launcherApps.profiles
        } catch (denied: SecurityException) {
            emptyList()
        }
        return all.ifEmpty { listOf(Process.myUserHandle()) }
    }

    /** Opens an app in the profile it belongs to. False when the system refuses. */
    fun launch(entry: AppEntry): Boolean {
        val launcherApps = launcherApps() ?: return false
        return try {
            launcherApps.startMainActivity(entry.component, entry.handle, null, null)
            true
        } catch (missing: ActivityNotFoundException) {
            false
        } catch (denied: SecurityException) {
            false
        } catch (illegal: IllegalStateException) {
            false
        }
    }

    /**
     * Shortcuts the app publishes: dynamic, manifest and pinned.
     *
     * A SecurityException here means this process is not allowed to read that profile's
     * shortcuts. That is a permission answer, not a failure, so it becomes an empty list
     * and the menu simply has no shortcut section.
     */
    fun shortcuts(entry: AppEntry): List<AppShortcut> {
        val launcherApps = launcherApps() ?: return emptyList()
        return try {
            val query = LauncherApps.ShortcutQuery()
                .setPackage(entry.packageName)
                .setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
                )
            launcherApps.getShortcuts(query, entry.handle)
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
        val launcherApps = launcherApps() ?: return false
        return try {
            launcherApps.startShortcut(entry.packageName, shortcut.id, null, null, entry.handle)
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

    /**
     * A web search, only ever from an explicit tap. The query leaves in the intent.
     *
     * Engine 0 hands the query to whatever the device calls its search app; the others open
     * a URL, which is the only way to reach a specific engine without an SDK.
     */
    fun webSearchIntent(query: String, engine: Int, custom: String): Intent {
        val template = when (engine) {
            1 -> "https://duckduckgo.com/?q=%s"
            2 -> "https://www.startpage.com/sp/search?query=%s"
            3 -> custom.takeIf { it.contains("%s") }
            else -> null
        }
        if (template == null) {
            return Intent(Intent.ACTION_WEB_SEARCH)
                .putExtra(SearchManager.QUERY, query)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val url = template.replace("%s", Uri.encode(query))
        return Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** True when something on the device can answer the chosen web search. */
    fun canWebSearch(engine: Int, custom: String): Boolean {
        if (engine in 1..2) {
            return context.packageManager
                .resolveActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")), 0) != null
        }
        if (engine == 3 && !custom.contains("%s")) return false
        return context.packageManager.resolveActivity(webSearchIntent("", engine, custom), 0) != null
    }

    /** The picker where the user makes this app the home app. */
    fun homeSettingsIntent(): Intent {
        val direct = Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (context.packageManager.resolveActivity(direct, 0) != null) {
            direct
        } else {
            Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    /** True when this package is the resolved handler for the HOME intent. */
    /**
     * True when this app is the device's home app right now.
     *
     * Two checks, because neither is complete on its own. The role manager answers the
     * question the system actually holds (API 29+); resolving the HOME intent answers it on
     * older versions and catches a launcher chosen through a different path. Reading a saved
     * preference would answer a question nobody asked.
     */
    fun isDefaultHome(): Boolean {
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            val roles = context.getSystemService(android.app.role.RoleManager::class.java)
            if (roles != null && roles.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME)) {
                return roles.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)
            }
        }
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = context.packageManager.resolveActivity(home, 0) ?: return false
        return resolved.activityInfo?.packageName == context.packageName
    }
}
