package `in`.bansil.care.services

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.*
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraManager
import android.net.TrafficStats
import android.os.*
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import `in`.bansil.care.BansilCareApp
import `in`.bansil.care.data.CarePrefs
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs
import kotlin.math.sqrt

class CareMonitorService : Service(), SensorEventListener {

    private lateinit var prefs: CarePrefs
    private lateinit var sensorManager: SensorManager
    private val handler = Handler(Looper.getMainLooper())

    private var lastRxBytes = 0L
    private var lastTxBytes = 0L
    private var isScreenOn = true
    private var isPocketCovered = false
    private var torchOn = false

    // Gesture timestamps
    private var lastShakeTime = 0L
    private var shakeCount = 0
    private var lastTwistTime = 0L
    private var twistCount = 0
    private var cutoffTriggeredForCycle = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> isScreenOn = false
                Intent.ACTION_SCREEN_ON -> {
                    isScreenOn = true
                    lastRxBytes = TrafficStats.getTotalRxBytes()
                    lastTxBytes = TrafficStats.getTotalTxBytes()
                }
                Intent.ACTION_POWER_DISCONNECTED -> cutoffTriggeredForCycle = false
            }
        }
    }

    private val ticker = object : Runnable {
        override fun run() {
            if (isScreenOn) {
                updateLiveNotification()
            }
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = CarePrefs(this)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        lastRxBytes = TrafficStats.getTotalRxBytes()
        lastTxBytes = TrafficStats.getTotalTxBytes()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        registerReceiver(screenReceiver, filter)

        registerMotionSensors()
        val initialNotif = buildNotification("BansilCare Active", "Monitoring speed, charging & gestures")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, initialNotif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, initialNotif)
        }
        handler.post(ticker)
    }

    private fun registerMotionSensors() {
        sensorManager.unregisterListener(this)
        if (prefs.shakeFlashlightEnabled || prefs.twistCameraEnabled) {
            sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
            }
        }
        if (prefs.shakeFlashlightEnabled) {
            sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
            }
        }
        if (prefs.twistCameraEnabled) {
            val gyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
            if (gyro != null) {
                sensorManager.registerListener(this, gyro, SensorManager.SENSOR_DELAY_UI)
            }
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_PROXIMITY -> {
                isPocketCovered = event.values[0] < event.sensor.maximumRange
            }
            Sensor.TYPE_ACCELEROMETER -> {
                if (!prefs.shakeFlashlightEnabled || (prefs.pocketGuardEnabled && isPocketCovered)) return
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val gForce = sqrt((x * x + y * y + z * z).toDouble()) / SensorManager.GRAVITY_EARTH
                if (gForce > 2.6) {
                    val now = System.currentTimeMillis()
                    if (now - lastShakeTime < 650) {
                        shakeCount++
                        if (shakeCount >= 2) {
                            shakeCount = 0
                            toggleFlashlight()
                        }
                    } else {
                        shakeCount = 1
                    }
                    lastShakeTime = now
                }
            }
            Sensor.TYPE_GYROSCOPE -> {
                if (!prefs.twistCameraEnabled || (prefs.pocketGuardEnabled && isPocketCovered)) return
                val yRot = abs(event.values[1])
                if (yRot > 4.5f) {
                    val now = System.currentTimeMillis()
                    if (now - lastTwistTime < 700) {
                        twistCount++
                        if (twistCount >= 2) {
                            twistCount = 0
                            launchCamera()
                        }
                    } else {
                        twistCount = 1
                    }
                    lastTwistTime = now
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun toggleFlashlight() {
        try {
            val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cm.cameraIdList.firstOrNull() ?: return
            torchOn = !torchOn
            cm.setTorchMode(cameraId, torchOn)
        } catch (_: Exception) {}
    }

    private fun launchCamera() {
        try {
            val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (_: Exception) {}
    }

    private fun updateLiveNotification() {
        val parts = mutableListOf<String>()

        // 1. Live Internet Speed
        if (prefs.speedMeterEnabled) {
            val rxNow = TrafficStats.getTotalRxBytes()
            val txNow = TrafficStats.getTotalTxBytes()
            val downSpeed = (rxNow - lastRxBytes).coerceAtLeast(0L)
            val upSpeed = (txNow - lastTxBytes).coerceAtLeast(0L)
            lastRxBytes = rxNow
            lastTxBytes = txNow
            parts.add("↓${formatBytes(downSpeed)}/s ↑${formatBytes(upSpeed)}/s")
        }

        // 2. Live Charging Power & Silent 80% Cutoff
        val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val batIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val status = batIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val level = batIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        if (isCharging && prefs.chargingMonitorEnabled) {
            val voltageMv = batIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 4000) ?: 4000
            val rawCur = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            val ma = if (abs(rawCur) > 10000) abs(rawCur) / 1000 else abs(rawCur)
            val watts = String.format("%.1f", (voltageMv / 1000.0) * (ma / 1000.0))
            val minsLeft = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val ms = bm.computeChargeTimeRemaining()
                if (ms > 0) " • ${ms / 60000}m left" else ""
            } else ""
            parts.add("⚡${watts}W ($level%$minsLeft)")

            // Silent 80% Smart Plug Webhook Cutoff
            if (prefs.silentCutoffEnabled && level >= prefs.cutoffPercentage && !cutoffTriggeredForCycle) {
                cutoffTriggeredForCycle = true
                triggerSmartPlugCutoff(prefs.smartPlugWebhook)
            }
        }

        val title = if (parts.isEmpty()) "BansilCare Gestures Active" else parts.joinToString("  |  ")
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotification(title, "Tap to open BansilCare Dashboard"))
    }

    private fun triggerSmartPlugCutoff(webhookUrl: String) {
        if (webhookUrl.isBlank()) return
        Thread {
            try {
                val conn = URL(webhookUrl).openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.connectTimeout = 4000
                conn.responseCode
                conn.disconnect()
            } catch (_: Exception) {}
        }.start()
    }

    private fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1024 * 1024 -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
            bytes >= 1024 -> "${bytes / 1024} KB"
            else -> "$bytes B"
        }
    }

    private fun buildNotification(title: String, subtitle: String): Notification {
        return NotificationCompat.Builder(this, BansilCareApp.CHANNEL_LIVE_STATS)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle(title)
            .setContentText(subtitle)
.setOngoing(true)
.setOnlyAlertOnce(true)
.setPriority(NotificationCompat.PRIORITY_LOW)
.build()
}
override fun onDestroy() {
handler.removeCallbacks(ticker)
sensorManager.unregisterListener(this)
unregisterReceiver(screenReceiver)
super.onDestroy()
}
override fun onBind(intent: Intent?): IBinder? = null
companion object {
private const val NOTIF_ID = 1001
fun syncServiceState(context: Context) {
val prefs = CarePrefs(context)
val needed = prefs.speedMeterEnabled || prefs.shakeFlashlightEnabled ||
prefs.twistCameraEnabled || prefs.chargingMonitorEnabled
val intent = Intent(context, CareMonitorService::class.java)
if (needed) {
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
context.startForegroundService(intent)
} else {
context.startService(intent)
}
} else {
context.stopService(intent)
}
}
}
}