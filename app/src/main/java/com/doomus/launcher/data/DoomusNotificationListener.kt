package com.doomus.launcher.data

import android.app.Notification
import android.content.Context
import android.os.UserManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.doomus.launcher.model.PackageUserKey

/**
 * Listens for active notifications (when granted Notification Access by the user) and publishes
 * per-package badge counts into [NotificationBadgeStore], filtering out ongoing/foreground and
 * redundant group summary notifications.
 */
class DoomusNotificationListener : NotificationListenerService() {

    private val userManager: UserManager by lazy {
        getSystemService(Context.USER_SERVICE) as UserManager
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        publishActiveNotifications()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        publishActiveNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        publishActiveNotifications()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        NotificationBadgeStore.clear()
    }

    private fun publishActiveNotifications() {
        val active = runCatching { activeNotifications }.getOrNull() ?: run {
            NotificationBadgeStore.clear()
            return
        }
        val selfPkg = packageName
        val counts = linkedMapOf<PackageUserKey, Int>()

        // Track groups that have at least one non-summary child so we don't double-count summaries.
        val groupsWithChildren = hashSetOf<String>()
        for (sbn in active) {
            val notification = sbn.notification ?: continue
            val isSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
            if (!isSummary && sbn.groupKey != null && shouldCountNotification(sbn, selfPkg)) {
                groupsWithChildren += sbn.groupKey
            }
        }

        for (sbn in active) {
            if (!shouldCountNotification(sbn, selfPkg)) continue
            val notification = sbn.notification ?: continue
            val isSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
            if (isSummary && sbn.groupKey in groupsWithChildren) continue

            val serial = runCatching { userManager.getSerialNumberForUser(sbn.user) }.getOrDefault(0L)
            val key = PackageUserKey(packageName = sbn.packageName, userSerial = serial)
            counts[key] = (counts[key] ?: 0) + 1
        }

        NotificationBadgeStore.updateCounts(counts)
    }

    private fun shouldCountNotification(sbn: StatusBarNotification, selfPkg: String): Boolean {
        if (sbn.packageName == selfPkg) return false
        val notification = sbn.notification ?: return false
        val flags = notification.flags
        if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return false
        if ((flags and Notification.FLAG_FOREGROUND_SERVICE) != 0) return false
        return true
    }
}
