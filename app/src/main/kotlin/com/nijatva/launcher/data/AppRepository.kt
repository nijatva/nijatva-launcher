package com.nijatva.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * The only thing this app reads from the system: which activities answer MAIN/LAUNCHER.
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

    /** The system's own App info screen for a package, so "hide" is never the only option. */
    fun appDetailsIntent(packageName: String): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(android.net.Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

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
