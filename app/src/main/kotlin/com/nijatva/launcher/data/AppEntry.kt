package com.nijatva.launcher.data

import android.content.ComponentName
import android.graphics.drawable.Drawable
import android.os.Process
import android.os.UserHandle

/**
 * One launchable activity, as the home screen sees it.
 *
 * [user] is the profile it lives in: null or the current user for a personal app, and the
 * work profile's handle for a work app. [key] carries the user too, so the same package in
 * two profiles is two different tiles with two different preferences.
 */
data class AppEntry(
    val component: ComponentName,
    val label: String,
    val packageName: String,
    val icon: Drawable?,
    val user: UserHandle? = null,
) {
    val key: String = component.flattenToString() +
        (user?.let { "#" + it.hashCode() } ?: "")

    /** Label and package, lowercased, for the search field to match against. */
    val searchKey: String = (label + " " + packageName).lowercase()

    /** True for an app that ships under the suite's two package prefixes. */
    val isNijatva: Boolean = run {
        // A test build of one of ours is still one of ours.
        val base = packageName
            .removeSuffix(".debug")
            .removeSuffix(".dev")
            .removeSuffix(".test")
        base.startsWith("com.nijatva.") || base.startsWith("in.nijatva.")
    }

    /** True when this app lives in a profile other than the one the launcher runs in. */
    val isWork: Boolean = user != null && user != Process.myUserHandle()

    /** The handle to launch and query with. */
    val handle: UserHandle get() = user ?: Process.myUserHandle()
}

/** One published shortcut of an app, as LauncherApps reports it. */
data class AppShortcut(
    val id: String,
    val label: String,
    val icon: Drawable?,
)
