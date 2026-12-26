package `in`.bansil.care.features.livemonitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val repo = LiveMonitorPreferencesRepository(appContext)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val saved = repo.configFlow.first()

                val restoreInternet = saved.internetSpeedEnabled && saved.internetRestartProtection
                val restoreCharging = saved.chargingMonitorEnabled && saved.chargingRestartProtection

                repo.update {
                    it.copy(
                        internetSpeedEnabled = restoreInternet,
                        chargingMonitorEnabled = restoreCharging,
                        startedByChargerEvent = false
                    )
                }

                val updated = repo.configFlow.first()
                if (updated.hasAnyActiveMonitor) {
                    val started = LiveMonitorController.syncServiceState(appContext, updated)
                    if (!started) {
                        repo.update {
                            it.copy(internetSpeedEnabled = false, chargingMonitorEnabled = false)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
                val scrollRepo = `in`.bansil.care.features.scrollsense.ScrollSenseRepository(appContext)
                val scrollCfg = scrollRepo.configFlow.first()
                if (scrollCfg.trackingEnabled && !scrollCfg.restartProtection) {
                scrollRepo.updateConfig { it.copy(trackingEnabled = false) }
            }
        }
    }
}
