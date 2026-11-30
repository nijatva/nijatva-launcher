package com.nijatva.launcher.data

import android.content.ComponentName
import android.graphics.drawable.Drawable

/**
 * One launchable activity, as the home screen sees it.
 *
 * [key] is the flattened component name, so a preference survives a label change
 * and an app update that renames the activity is the only thing that loses it.
 */
data class AppEntry(
    val component: ComponentName,
    val label: String,
    val packageName: String,
    val icon: Drawable?,
) {
    val key: String = component.flattenToString()

    /** Label and package, lowercased, for the search field to match against. */
    val searchKey: String = (label + " " + packageName).lowercase()

    /**
     * True for an app that ships under the suite's two package prefixes.
     *
     * Deliberately a prefix test and not a list: `nijatva-core/tools/apps.json` is out of
     * date in both directions, and a hardcoded list would show apps that are not installed
     * and miss the ones that are. A package name is the only thing an app cannot fake by
     * accident, and the prefix is public anyway.
     */
    val isNijatva: Boolean =
        packageName.startsWith("com.nijatva.") || packageName.startsWith("in.nijatva.")
}

/** One published shortcut of an app, as LauncherApps reports it. */
data class AppShortcut(
    val id: String,
    val label: String,
    val icon: Drawable?,
)
