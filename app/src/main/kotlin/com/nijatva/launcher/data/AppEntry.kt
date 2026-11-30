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
}
