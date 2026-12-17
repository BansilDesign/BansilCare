package `in`.bansil.care.applock

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import `in`.bansil.care.data.CarePrefs

class CareNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        if (pkg == packageName) return

        val prefs = CarePrefs(this)
        prefs.dailyNotificationsCount += 1

        if (prefs.appLockEnabled && prefs.hideLockedNotifications && prefs.lockedPackages.contains(pkg)) {
            // Cancels sensitive message preview from locked apps until user unlocks
            cancelNotification(sbn.key)
        }
    }
}
