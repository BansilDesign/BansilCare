package `in`.bansil.care.features.livemonitor

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.ContextCompat

object LiveMonitorController {

    fun syncServiceState(context: Context, config: LiveIndicatorConfig) {
        val serviceIntent = Intent(context, LiveMonitorService::class.java)
        if (config.hasAnyActiveMonitor) {
            ContextCompat.startForegroundService(context, serviceIntent)
        } else {
            context.stopService(serviceIntent)
        }
    }

    fun canDrawOverlays(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }
}
