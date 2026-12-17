package `in`.bansil.care.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import `in`.bansil.care.applock.LockScreenActivity
import `in`.bansil.care.data.CarePrefs
import `in`.bansil.care.services.CareMonitorService

class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = CarePrefs(context)

        when (intent.action) {
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_BOOT_COMPLETED -> {
                if (prefs.speedAutoBoot || prefs.appLockEnabled ||
                    prefs.shakeFlashlightEnabled || prefs.twistCameraEnabled
                ) {
                    CareMonitorService.syncServiceState(context)
                }
            }

            Intent.ACTION_POWER_CONNECTED -> {
                if (prefs.chargingMonitorEnabled) {
                    CareMonitorService.syncServiceState(context)
                }
            }

            Intent.ACTION_USER_PRESENT -> {
                prefs.dailyUnlocksCount += 1
            }

            Intent.ACTION_PACKAGE_ADDED -> {
                val newPkg = intent.data?.schemeSpecificPart ?: return
                if (prefs.appLockEnabled && newPkg != context.packageName) {
                    // Auto-lock newly installed apps and prompt immediately
                    prefs.lockedPackages = prefs.lockedPackages + newPkg
                    val lockIntent = Intent(context, LockScreenActivity::class.java).apply {
                        putExtra("target_package", newPkg)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(lockIntent)
                }
            }
        }
    }
}