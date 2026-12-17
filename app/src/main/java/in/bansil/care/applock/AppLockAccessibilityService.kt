package `in`.bansil.care.applock

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import `in`.bansil.care.data.CarePrefs

class AppLockAccessibilityService : AccessibilityService() {

    private lateinit var prefs: CarePrefs
    private var lastUnlockedPackage: String = ""
    private var lastUnlockTimestamp: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = CarePrefs(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (!prefs.appLockEnabled) return

        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return

        // Reset session unlock if user left the unlocked app
        if (pkg != lastUnlockedPackage && System.currentTimeMillis() - lastUnlockTimestamp > 2000L) {
            lastUnlockedPackage = ""
        }

        if (prefs.lockedPackages.contains(pkg) && pkg != lastUnlockedPackage) {
            val lockIntent = Intent(this, LockScreenActivity::class.java).apply {
                putExtra("target_package", pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            startActivity(lockIntent)
        }
    }

    override fun onInterrupt() {}

    companion object {
        var temporarilyUnlockedPkg: String = ""
    }
}
