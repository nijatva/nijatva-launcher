package com.nijatva.launcher.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Settings

/** One thing found on the device rather than on the web. */
data class LocalHit(
    val id: String,
    val title: String,
    val subtitle: String,
    val intent: Intent,
    val kind: Kind,
) {
    enum class Kind { SETTING, CONTACT }
}

/**
 * The on-device half of the search: settings and contacts.
 *
 * Both are cheap and local, and both fail quietly. A missing permission is not an error to
 * report — it is the ordinary state, because nothing here is switched on by default.
 */
object LocalSearch {

    /**
     * Android settings, by the words people use for them.
     *
     * A static table rather than a search over the Settings app: there is no public API to
     * search it, and the intents below are the supported way in.
     */
    private data class Entry(
        val id: String,
        val label: String,
        val words: List<String>,
        val action: String,
    )

    private val entries = listOf(
        Entry("wifi", "Wi-Fi", listOf("wifi", "wireless", "network", "internet"), Settings.ACTION_WIFI_SETTINGS),
        Entry("bluetooth", "Bluetooth", listOf("bluetooth", "pair", "headphone"), Settings.ACTION_BLUETOOTH_SETTINGS),
        Entry("data", "Mobile data", listOf("data", "mobile", "sim", "network"), Settings.ACTION_DATA_ROAMING_SETTINGS),
        Entry("display", "Display", listOf("display", "brightness", "screen", "dark"), Settings.ACTION_DISPLAY_SETTINGS),
        Entry("sound", "Sound", listOf("sound", "volume", "ringtone", "vibrate"), Settings.ACTION_SOUND_SETTINGS),
        Entry("battery", "Battery", listOf("battery", "charge", "power", "saver"), Settings.ACTION_BATTERY_SAVER_SETTINGS),
        Entry("storage", "Storage", listOf("storage", "space", "memory", "disk"), Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
        Entry("apps", "Apps", listOf("apps", "applications", "uninstall", "install"), Settings.ACTION_APPLICATION_SETTINGS),
        Entry("location", "Location", listOf("location", "gps", "privacy"), Settings.ACTION_LOCATION_SOURCE_SETTINGS),
        Entry("privacy", "Privacy", listOf("privacy", "permission", "security"), Settings.ACTION_PRIVACY_SETTINGS),
        Entry("notifications", "Notifications", listOf("notification", "alerts", "dnd"), Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
        Entry("language", "Language and input", listOf("language", "keyboard", "input", "hindi"), Settings.ACTION_LOCALE_SETTINGS),
        Entry("accessibility", "Accessibility", listOf("accessibility", "talkback", "font size"), Settings.ACTION_ACCESSIBILITY_SETTINGS),
        Entry("about", "About phone", listOf("about", "version", "update", "build"), Settings.ACTION_DEVICE_INFO_SETTINGS),
    )

    /** Settings whose name or alias contains the query. */
    fun settings(context: Context, query: String, limit: Int = 3): List<LocalHit> {
        val needle = query.trim().lowercase()
        if (needle.length < 2) return emptyList()

        return entries
            .filter { entry ->
                entry.label.lowercase().contains(needle) ||
                    entry.words.any { it.contains(needle) }
            }
            .take(limit)
            .map { entry ->
                LocalHit(
                    id = "setting-${entry.id}",
                    title = entry.label,
                    subtitle = "Settings",
                    intent = Intent(entry.action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    kind = LocalHit.Kind.SETTING,
                )
            }
    }

    /**
     * Contacts, by name or number.
     *
     * Returns nothing at all when the permission has not been granted, which is the default.
     * The launcher asks for it from the settings row that turns this on, never on its own.
     */
    fun contacts(
        context: Context,
        query: String,
        limit: Int = 3,
        enabled: Boolean = true,
    ): List<LocalHit> {
        if (!enabled) return emptyList()
        val needle = query.trim()
        if (needle.length < 2) return emptyList()

        val allowed = context.checkSelfPermission(Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
        if (!allowed) return emptyList()

        val uri = Uri.withAppendedPath(
            ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI,
            Uri.encode(needle),
        )
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
        )

        return runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                buildList {
                    while (cursor.moveToNext() && size < limit) {
                        val name = cursor.getString(0) ?: continue
                        val number = cursor.getString(1).orEmpty()
                        val id = cursor.getString(2).orEmpty()
                        add(
                            LocalHit(
                                id = "contact-$id-$number",
                                title = name,
                                subtitle = number,
                                intent = Intent(
                                    Intent.ACTION_DIAL,
                                    Uri.parse("tel:" + Uri.encode(number)),
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                kind = LocalHit.Kind.CONTACT,
                            )
                        )
                    }
                }
            }
        }.getOrNull().orEmpty()
    }

    /** Everything local, settings first because they never need a permission. */
    fun search(
        context: Context,
        query: String,
        contactsOn: Boolean = false,
    ): List<LocalHit> =
        settings(context, query) + contacts(context, query, enabled = contactsOn)
}
