package com.zen.launcher.services

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.zen.launcher.data.BlockedNotification
import com.zen.launcher.data.protectedApps
import com.zen.launcher.data.shouldBlock
import com.zen.launcher.zen

class NotificationFilterService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val store = zen.store
        // Most notifications stop here, before the default phone and message apps are looked up.
        if (sbn.packageName !in store.blockedApps) return

        val notification = sbn.notification
        val block = shouldBlock(
            packageName = sbn.packageName,
            category = notification.category,
            isClearable = sbn.isClearable,
            blockedApps = store.blockedApps,
            protectedApps = protectedApps(this)
        )
        if (!block) return

        val extras = notification.extras
        val entry = BlockedNotification(
            key = sbn.key,
            packageName = sbn.packageName,
            title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
            text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty(),
            time = sbn.postTime
        )
        if (!repeatsItsGroup(notification, entry)) {
            zen.blockedLog.add(entry)
            store.recordBlocked()
        }
        cancelNotification(sbn.key)
    }

    /** A group summary usually only repeats what the notifications in its group just said. */
    private fun repeatsItsGroup(notification: Notification, entry: BlockedNotification): Boolean {
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY == 0) return false
        if (entry.title.isBlank() && entry.text.isBlank()) return true
        return zen.blockedLog.entries.any {
            it.packageName == entry.packageName && entry.time - it.time < GROUP_WINDOW_MILLIS
        }
    }

    private companion object {
        const val GROUP_WINDOW_MILLIS = 5_000L
    }
}
