package `in`.bansil.care.features.livemonitor

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ServiceRecoveryResult(
    val isServiceRunning: Boolean,
    val message: String
)

object LiveMonitorController {

    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    fun markServiceRunning(running: Boolean) {
        _isServiceRunning.value = running
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun canDrawOverlays(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }

    fun syncServiceState(context: Context, config: LiveIndicatorConfig): Boolean {
        val serviceIntent = Intent(context, LiveMonitorService::class.java)
        return if (config.hasAnyActiveMonitor) {
            runCatching {
                ContextCompat.startForegroundService(context, serviceIntent)
                true
            }.getOrDefault(false)
        } else {
            context.stopService(serviceIntent)
            _isServiceRunning.value = false
            false
        }
    }

    fun recoverAndRestartService(context: Context, config: LiveIndicatorConfig): ServiceRecoveryResult {
        val serviceIntent = Intent(context, LiveMonitorService::class.java)
        context.stopService(serviceIntent)
        _isServiceRunning.value = false

        if (!config.hasAnyActiveMonitor) {
            return ServiceRecoveryResult(
                isServiceRunning = false,
                message = "Both Internet Speed and Charging Monitor are currently OFF."
            )
        }

        if (!hasNotificationPermission(context) && !canDrawOverlays(context)) {
            return ServiceRecoveryResult(
                isServiceRunning = false,
                message = "Cannot start: Notification or Overlay permission is required."
            )
        }

        val started = runCatching {
            ContextCompat.startForegroundService(context, serviceIntent)
            true
        }.getOrElse { ex ->
            return ServiceRecoveryResult(
                isServiceRunning = false,
                message = "System blocked background start (${ex.javaClass.simpleName}). Check battery optimization settings."
            )
        }

        return ServiceRecoveryResult(
            isServiceRunning = started,
            message = "Monitoring service restarted and verified."
        )
    }
}