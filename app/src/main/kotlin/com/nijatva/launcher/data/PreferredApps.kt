package com.nijatva.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import com.nijatva.launcher.R

/**
 * Preferred apps for the things the launcher itself hands off: which app opens a photo,
 * plays a video, edits a note, and so on.
 *
 * These are not system roles — Android has no "preferred gallery" concept. The launcher
 * keeps its own choice for each category and uses it wherever it would otherwise show a
 * chooser. Nothing here is a permission: the list comes from querying intents, and the
 * choice is stored locally.
 */
object PreferredApps {

    /** One category: what it is called, and the intent that finds the apps that can do it. */
    data class Category(
        val key: String,
        val labelRes: Int,
        val query: Intent,
        /** Extra intents to merge in, for categories no single intent describes. */
        val extraQueries: List<Intent> = emptyList(),
    )

    val categories: List<Category> = listOf(
        Category(
            key = "gallery",
            labelRes = R.string.pref_gallery,
            query = Intent(Intent.ACTION_VIEW).setType("image/*"),
        ),
        Category(
            key = "video",
            labelRes = R.string.pref_video,
            query = Intent(Intent.ACTION_VIEW).setType("video/*"),
        ),
        Category(
            key = "music",
            labelRes = R.string.pref_music,
            query = Intent(Intent.ACTION_VIEW).setType("audio/*"),
        ),
        // A camera app can advertise itself three ways, so all three are asked and merged.
        Category(
            key = "camera",
            labelRes = R.string.pref_camera,
            query = Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE),
            extraQueries = listOf(
                Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
                Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE),
            ),
        ),
        Category(
            key = "files",
            labelRes = R.string.pref_files,
            query = Intent(Intent.ACTION_GET_CONTENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),
        ),
        Category(
            key = "contacts",
            labelRes = R.string.pref_contacts,
            query = Intent(Intent.ACTION_VIEW).setData(Uri.parse("content://com.android.contacts/contacts")),
        ),
        Category(
            key = "email",
            labelRes = R.string.pref_email,
            query = Intent(Intent.ACTION_SENDTO).setData(Uri.parse("mailto:")),
        ),
        Category(
            key = "maps",
            labelRes = R.string.pref_maps,
            query = Intent(Intent.ACTION_VIEW).setData(Uri.parse("geo:0,0")),
        ),
        Category(
            key = "notes",
            labelRes = R.string.pref_notes,
            query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR),
        ),
    )

    /**
     * The apps that can answer this category, one row per package, Nijatva first.
     *
     * A package with several matching activities appears once — the user is choosing an
     * app, not an activity.
     */
    fun candidates(context: Context, category: Category): List<AppEntry> {
        val manager = context.packageManager
        val resolved = try {
            (listOf(category.query) + category.extraQueries)
                .flatMap { manager.queryIntentActivities(it, 0) }
        } catch (failed: Exception) {
            emptyList()
        }
        val seen = HashSet<String>()
        val entries = ArrayList<AppEntry>(resolved.size)
        for (info in resolved) {
            val packageName = info.activityInfo?.packageName ?: continue
            if (!seen.add(packageName)) continue
            val component = ComponentName(packageName, info.activityInfo.name)
            entries.add(
                AppEntry(
                    component = component,
                    label = info.loadLabel(manager).toString(),
                    packageName = packageName,
                    icon = try {
                        info.loadIcon(manager)
                    } catch (failed: Exception) {
                        null
                    },
                ),
            )
        }
        return entries.sortedWith(compareBy({ if (it.isNijatva) 0 else 1 }, { it.label.lowercase() }))
    }

    /** Where a resolution came from, so the row can say it out loud. */
    enum class Source { CHOICE, SUITE, NONE }

    /** One answer: the package that should open this category, and why. */
    data class Resolution(val packageName: String?, val source: Source)

    /**
     * The rule, in one place.
     *
     * A stored choice always wins, including a third-party one — never re-apply a suite
     * default over it. With no choice, the suite app for the category takes it if it is
     * installed. Otherwise nothing, and the caller offers the chooser as a button.
     */
    fun resolve(context: Context, category: Category, stored: String?): Resolution {
        if (stored != null) {
            val installed = context.packageManager.getLaunchIntentForPackage(stored) != null ||
                context.packageManager.getPackageInfo(stored, 0) != null
            if (installed) return Resolution(stored, Source.CHOICE)
        }
        val suite = SuiteApps.forCategory[category.key]
        if (suite != null) {
            // Release first, then whatever test build is installed beside it.
            val variant = SuiteApps.installedVariant(context, suite)
            if (variant != null) return Resolution(variant, Source.SUITE)
        }
        return Resolution(null, Source.NONE)
    }

    /** True when this package is on the device. */
    fun isInstalled(context: Context, packageName: String): Boolean = try {
        context.packageManager.getPackageInfo(packageName, 0)
        true
    } catch (missing: Exception) {
        false
    }

    /** The app the user picked for this category, resolved to something launchable. */
    fun chosen(context: Context, category: Category, packageName: String?): AppEntry? {
        if (packageName == null) return null
        return candidates(context, category).firstOrNull { it.packageName == packageName }
    }

    /** The keyboard that is enabled right now, if the system reports one. */
    fun currentKeyboard(context: Context): String? {
        val manager = context.getSystemService(InputMethodManager::class.java) ?: return null
        val enabled = manager.enabledInputMethodList
        if (enabled.isEmpty()) return null
        val active = try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        } catch (blocked: Exception) {
            null
        }
        val chosen = enabled.firstOrNull { it.id == active } ?: enabled.first()
        return try {
            chosen.loadLabel(context.packageManager).toString()
        } catch (failed: Exception) {
            chosen.packageName
        }
    }

    /** Where the user changes the keyboard: the system's own picker. */
    fun keyboardSettings(): Intent =
        Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
