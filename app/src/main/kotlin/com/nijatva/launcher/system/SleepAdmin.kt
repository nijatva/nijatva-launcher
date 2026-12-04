package com.nijatva.launcher.system

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/**
 * The screen-off gesture.
 *
 * Android gives no way to turn the screen off without either a device administrator or an
 * accessibility service. This is the administrator: the user turns it on once from the
 * gesture picker, the system shows its own confirmation, and from then on a gesture can
 * call [lock]. Nothing else is granted — the policy file asks for the lock alone.
 */
class SleepAdmin : DeviceAdminReceiver() {

    companion object {

        fun component(context: Context): ComponentName = ComponentName(context, SleepAdmin::class.java)

        /** True when the user has already made this app a device administrator. */
        fun isActive(context: Context): Boolean {
            val manager = context.getSystemService(DevicePolicyManager::class.java) ?: return false
            return manager.isAdminActive(component(context))
        }

        /** The system dialog that asks the user to turn the administrator on. */
        fun requestIntent(context: Context): Intent =
            Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component(context))
                .putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    context.getString(com.nijatva.launcher.R.string.sleep_admin_explanation),
                )

        /** Turns the screen off, if the administrator is active. */
        fun lock(context: Context): Boolean {
            val manager = context.getSystemService(DevicePolicyManager::class.java) ?: return false
            if (!manager.isAdminActive(component(context))) return false
            manager.lockNow()
            return true
        }
    }
}
