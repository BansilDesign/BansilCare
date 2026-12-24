package `in`.bansil.care.features.livemonitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PowerConnectionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_POWER_CONNECTED && action != Intent.ACTION_POWER_DISCONNECTED) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val repo = LiveMonitorPreferencesRepository(appContext)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val current = repo.configFlow.first()
                if (action == Intent.ACTION_POWER_CONNECTED) {
                    if (current.autoStartOnCharger && !current.chargingMonitorEnabled) {
                        repo.update {
                            it.copy(chargingMonitorEnabled = true, startedByChargerEvent = true)
                        }
                        val updated = repo.configFlow.first()
                        LiveMonitorController.syncServiceState(appContext, updated)
                    }
                } else if (action == Intent.ACTION_POWER_DISCONNECTED) {
                    if (current.startedByChargerEvent && current.chargingMonitorEnabled) {
                        repo.update {
                            it.copy(chargingMonitorEnabled = false, startedByChargerEvent = false)
                        }
                        val updated = repo.configFlow.first()
                        LiveMonitorController.syncServiceState(appContext, updated)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
