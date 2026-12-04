package com.nijatva.launcher.notifications

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Unread counts per package, kept only in memory.
 *
 * This is the one place the launcher asks for something beyond its own sandbox, so it is
 * off until the user turns it on in Settings → Optional features. Nothing is stored and
 * nothing is sent: the counts live in this object and disappear with the process.
 */
object BadgeStore {
    var counts by mutableStateOf<Map<String, Int>>(emptyMap())
        private set

    fun update(next: Map<String, Int>) {
        counts = next
    }

    fun clear() {
        counts = emptyMap()
    }

    fun countFor(packageName: String): Int = counts[packageName] ?: 0
}

/**
 * Reads which apps have notifications waiting, and nothing else.
 *
 * Notification text is never read, stored or forwarded — only the package name and the
 * number the notification carries. The system only binds this once the user grants
 * notification access.
 */
class BadgeListener : NotificationListenerService() {

    override fun onListenerConnected() {
        publish()
    }

    override fun onListenerDisconnected() {
        BadgeStore.clear()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        publish()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        publish()
    }

    private fun publish() {
        val posted = try {
            activeNotifications
        } catch (notConnected: SecurityException) {
            null
        } ?: return

        val counts = HashMap<String, Int>()
        for (sbn in posted) {
            val notification = sbn.notification ?: continue
            // Ongoing notifications (music, downloads) are not "unread".
            if (sbn.isOngoing) continue
            // A group summary stands for the children already counted.
            if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) continue
            val number = notification.number
            val contribution = if (number > 0) number else 1
            counts[sbn.packageName] = (counts[sbn.packageName] ?: 0) + contribution
        }
        BadgeStore.update(counts)
    }
}
