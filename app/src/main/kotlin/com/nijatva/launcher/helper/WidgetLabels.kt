package com.nijatva.launcher.helper

import android.content.Context
import android.content.pm.LauncherApps

/**
 * The name and icon of the app a widget belongs to.
 *
 * `PackageManager` only knows the profile the launcher runs in. A widget provider installed
 * in the work profile therefore fails every lookup, and the picker falls back to the package
 * name — `com.snapchat.android` instead of Snapchat. `LauncherApps` sees every profile, so it
 * answers for both.
 */
object WidgetLabels {

    /** The app's own label, or a readable name built from the package when nothing answers. */
    fun labelFor(context: Context, packageName: String): String {
        val manager = context.packageManager
        runCatching {
            manager.getApplicationLabel(manager.getApplicationInfo(packageName, 0)).toString()
        }.getOrNull()?.takeIf { it.isNotBlank() }?.let { return it }

        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
        if (launcherApps != null) {
            for (profile in runCatching { launcherApps.profiles }.getOrNull().orEmpty()) {
                // LauncherApps answers with an ApplicationInfo, not a LauncherActivityInfo.
                // The label still comes from the package manager, which now has an entry for
                // a profile it could not see a moment ago.
                val info: android.content.pm.ApplicationInfo? = runCatching {
                    launcherApps.getApplicationInfo(packageName, 0, profile)
                }.getOrNull()
                if (info != null) {
                    val label = runCatching { manager.getApplicationLabel(info).toString() }.getOrNull()
                    if (!label.isNullOrBlank()) return label
                }
            }
        }

        return readable(packageName)
    }

    /** `com.prollery.flashlightwidget` -> `Flashlightwidget`, for the case nothing resolves. */
    fun readable(packageName: String): String {
        val tail = packageName.substringAfterLast('.').ifBlank { packageName }
        return tail
            .replace('-', ' ')
            .replace('_', ' ')
            .split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { it.uppercaseChar() }
            }
    }
}
