package com.nijatva.launcher.data

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.nijatva.launcher.R

/**
 * Which app opens links, dials, receives texts, runs the home screen and answers the
 * assistant.
 *
 * Android owns this decision. The launcher never sets a default itself: it shows who holds
 * each role now, and tapping asks the system, which shows its own confirmation dialog. No
 * permission is involved on either side.
 */
object DefaultApps {

    /** One role: the system's role id, the intent that reveals who holds it, and its labels. */
    data class Role(
        val id: String,
        val labelRes: Int,
        val noteRes: Int,
        val probe: Intent,
    )

    /**
     * Role ids are compile-time constants, so this list is safe to build on any API level.
     * The probe intent is how the current holder is found: RoleManager.getRoleHolders is not
     * public API, so the launcher resolves the intent instead.
     */
    val roles: List<Role> = listOf(
        Role(
            id = RoleManager.ROLE_HOME,
            labelRes = R.string.role_home,
            noteRes = R.string.role_home_note,
            probe = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
        ),
        Role(
            id = RoleManager.ROLE_DIALER,
            labelRes = R.string.role_dialer,
            noteRes = R.string.role_dialer_note,
            probe = Intent(Intent.ACTION_DIAL),
        ),
        Role(
            id = RoleManager.ROLE_SMS,
            labelRes = R.string.role_sms,
            noteRes = R.string.role_sms_note,
            probe = Intent(Intent.ACTION_SENDTO).setData(Uri.parse("smsto:")),
        ),
        Role(
            id = RoleManager.ROLE_BROWSER,
            labelRes = R.string.role_browser,
            noteRes = R.string.role_browser_note,
            probe = Intent(Intent.ACTION_VIEW).setData(Uri.parse("http://example.com")),
        ),
        Role(
            id = RoleManager.ROLE_ASSISTANT,
            labelRes = R.string.role_assistant,
            noteRes = R.string.role_assistant_note,
            probe = Intent("android.intent.action.ASSIST"),
        ),
    )

    /** The package that currently answers this role, or null when nothing does. */
    fun holder(context: Context, role: Role): String? {
        val resolved = context.packageManager.resolveActivity(role.probe, 0) ?: return null
        return resolved.activityInfo?.packageName
    }

    /** True when this app is the one holding the role. */
    fun isHeldByUs(context: Context, role: Role): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return holder(context, role) == context.packageName
        }
        val manager = context.getSystemService(RoleManager::class.java) ?: return false
        return try {
            manager.isRoleHeld(role.id)
        } catch (unsupported: IllegalArgumentException) {
            false
        }
    }

    /**
     * The intent that lets the user pick an app for this role: the system's own role request
     * on API 29+, and the default-apps settings screen before that.
     */
    fun requestIntent(context: Context, role: Role): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val manager = context.getSystemService(RoleManager::class.java)
            if (manager != null) {
                try {
                    if (manager.isRoleAvailable(role.id)) {
                        return manager.createRequestRoleIntent(role.id)
                    }
                } catch (unsupported: IllegalArgumentException) {
                    // Fall through to the settings screen.
                }
            }
        }
        return Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
