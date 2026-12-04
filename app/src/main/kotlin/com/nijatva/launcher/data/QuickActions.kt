package com.nijatva.launcher.data

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.net.Uri
import com.nijatva.launcher.R

/**
 * Things the search box can do that are not an app: open the web, dial, take a photo, start
 * a timer.
 *
 * KISS calls these aliases and Kvaesitso calls them parts. Either way the rule is the same:
 * a short word typed in full offers one action, above the app list, and only that word —
 * so typing "web" never buries an app called Webmail.
 */
object QuickActions {

    /**
     * The camera the user picked, or whatever the system answers.
     *
     * A chosen camera is launched through its package, which is what makes a third-party
     * camera actually open instead of the stock one.
     */
    fun cameraIntent(context: Context, preferredCamera: String?): Intent {
        if (preferredCamera != null) {
            val launch = context.packageManager.getLaunchIntentForPackage(preferredCamera)
            if (launch != null) {
                return launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return Intent(MediaStore.ACTION_IMAGE_CAPTURE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** One thing the query can start. */
    data class Match(val labelRes: Int, val intent: Intent)

    private val timer = Regex("""^(\d{1,3})\s*(m|min|mins|minute|minutes|h|hr|hrs|hour|hours)$""")

    /** A timer, an alias, or null. Never a network call by itself. */
    fun match(context: Context, raw: String, preferredCamera: String? = null): Match? {
        val query = raw.trim().lowercase()
        if (query.isEmpty()) return null

        timer.matchEntire(query)?.let { found ->
            val amount = found.groupValues[1].toIntOrNull() ?: return null
            val unit = found.groupValues[2]
            val seconds = if (unit.startsWith("h")) amount * 3600 else amount * 60
            return Match(
                labelRes = R.string.quick_timer,
                intent = Intent(AlarmClock.ACTION_SET_TIMER)
                    .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }

        return when (query) {
            "web", "browser" -> Match(
                R.string.quick_web,
                Intent(Intent.ACTION_VIEW, Uri.parse("https://duckduckgo.com"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            "call", "dial", "phone" -> Match(
                R.string.quick_dial,
                Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            "camera", "cam", "photo" -> Match(
                R.string.quick_camera,
                cameraIntent(context, preferredCamera),
            )
            "mail", "email" -> Match(
                R.string.quick_mail,
                Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            "map", "maps", "navigate" -> Match(
                R.string.quick_maps,
                Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            "settings" -> Match(
                R.string.quick_settings,
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            else -> null
        }
    }
}
