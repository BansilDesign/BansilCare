package `in`.bansil.care.features.livemonitor

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import `in`.bansil.care.MainActivity
import `in`.bansil.care.R
import `in`.bansil.care.features.battery.BatteryTelemetryProvider
import `in`.bansil.care.features.internet.InternetSpeedMeter
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest

class LiveMonitorService : Service() {

    companion object {
        const val CHANNEL_ID = "bansilcare_live_monitors"
        const val NOTIF_ID_PRIMARY = 2001
        const val NOTIF_ID_CHARGING = 2002
        const val ACTION_STOP_ALL = "in.bansil.care.action.STOP_LIVE_MONITORS"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var prefsRepo: LiveMonitorPreferencesRepository
    private lateinit var speedMeter: InternetSpeedMeter
    private lateinit var batteryProvider: BatteryTelemetryProvider
    private lateinit var notificationManager: NotificationManager

    private var currentConfig = LiveIndicatorConfig()
    private var monitorJob: Job? = null
    private var isScreenInteractive = true

    // Floating Overlay Views
    private var windowManager: WindowManager? = null
    private var overlayContainer: LinearLayout? = null
    private var overlaySpeedText: TextView? = null
    private var overlayBatteryText: TextView? = null
    private var overlayParams: WindowManager.LayoutParams? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> isScreenInteractive = false
                Intent.ACTION_SCREEN_ON -> {
                    isScreenInteractive = true
                    speedMeter.resetBaseline()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefsRepo = LiveMonitorPreferencesRepository(applicationContext)
        speedMeter = InternetSpeedMeter(applicationContext)
        batteryProvider = BatteryTelemetryProvider(applicationContext)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        isScreenInteractive = pm.isInteractive

        createNotificationChannel()
        registerReceiver(screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        })

        // Promote immediately to Foreground Service to satisfy Android 12+ 5-second rule
        val initialNotif = buildNotification(
            title = "BansilCare – Live Monitor",
            body = "Initializing telemetry..."
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID_PRIMARY, initialNotif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID_PRIMARY, initialNotif)
        }

        observePreferences()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_ALL) {
            serviceScope.launch {
                prefsRepo.update {
                    it.copy(
                        internetSpeedEnabled = false,
                        chargingMonitorEnabled = false,
                        startedByChargerEvent = false
                    )
                }
                stopSelf()
            }
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun observePreferences() {
        serviceScope.launch {
            prefsRepo.configFlow.collectLatest { config ->
                currentConfig = config
                if (!config.hasAnyActiveMonitor) {
                    removeFloatingOverlay()
                    notificationManager.cancel(NOTIF_ID_CHARGING)
                    stopSelf()
                    return@collectLatest
                }

                syncFloatingOverlay(config)
                restartTelemetryLoop()
            }
        }
    }

    private fun restartTelemetryLoop() {
        monitorJob?.cancel()
        speedMeter.resetBaseline()

        monitorJob = serviceScope.launch {
            while (isActive && currentConfig.hasAnyActiveMonitor) {
                val speedText = if (currentConfig.internetSpeedEnabled) {
                    val sample = if (isScreenInteractive) speedMeter.sampleSpeed()
                    else speedMeter.sampleSpeed().copy(downloadBytesPerSec = 0L, uploadBytesPerSec = 0L)
                    LiveIndicatorFormatter.formatSpeedLine(sample, currentConfig.speedFormat)
                } else null

                val chargingText = if (currentConfig.chargingMonitorEnabled) {
                    val bat = batteryProvider.capture()
                    LiveIndicatorFormatter.formatChargingLine(bat, currentConfig)
                } else null

                updateNotifications(speedText, chargingText)
                updateOverlayTexts(speedText, chargingText)

                // Efficient polling: 1.5s while screen is active, 5s when screen is locked
                delay(if (isScreenInteractive) 1500L else 5000L)
            }
        }
    }

    private fun updateNotifications(speedText: String?, chargingText: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        if (!currentConfig.persistentNotificationEnabled) {
            // Keep minimal required foreground service anchor while cancelling secondary notification
            notificationManager.cancel(NOTIF_ID_CHARGING)
            val quietAnchor = buildNotification(
                title = "BansilCare Floating Indicator Active",
                body = "Tap to configure live overlay settings"
            )
            notificationManager.notify(NOTIF_ID_PRIMARY, quietAnchor)
            return
        }

        when {
            speedText != null && chargingText != null -> {
                notificationManager.notify(
                    NOTIF_ID_PRIMARY,
                    buildNotification("BansilCare – Internet Monitor", speedText)
                )
                notificationManager.notify(
                    NOTIF_ID_CHARGING,
                    buildNotification("BansilCare – Charging Monitor", chargingText)
                )
            }
            speedText != null -> {
                notificationManager.cancel(NOTIF_ID_CHARGING)
                notificationManager.notify(
                    NOTIF_ID_PRIMARY,
                    buildNotification("BansilCare – Internet Monitor", speedText)
                )
            }
            chargingText != null -> {
                notificationManager.cancel(NOTIF_ID_CHARGING)
                notificationManager.notify(
                    NOTIF_ID_PRIMARY,
                    buildNotification("BansilCare – Charging Monitor", chargingText)
                )
            }
        }
    }

    private fun buildNotification(title: String, body: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, LiveMonitorService::class.java).apply { action = ACTION_STOP_ALL },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_mono)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    private fun syncFloatingOverlay(config: LiveIndicatorConfig) {
        if (!config.floatingIndicatorEnabled || !Settings.canDrawOverlays(this)) {
            removeFloatingOverlay()
            return
        }

        if (overlayContainer == null) {
            createFloatingOverlay()
        }
        overlaySpeedText?.visibility = if (config.internetSpeedEnabled) View.VISIBLE else View.GONE
        overlayBatteryText?.visibility = if (config.chargingMonitorEnabled) View.VISIBLE else View.GONE
    }

    private fun createFloatingOverlay() {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val pillBg = GradientDrawable().apply {
        setColor(0xE60D0D0D.toInt())
        cornerRadius = 48f
        setStroke(2, 0xFF292929.toInt())
    }
        val container = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = pillBg
        setPadding(28, 14, 20, 14)
    }
val speedTv = TextView(this).apply {
setTextColor(0xFFFBBD05.toInt())
textSize = 11f
typeface = Typeface.DEFAULT_BOLD
text = "↓ 0.0 KB/s"
}
val batteryTv = TextView(this).apply {
setTextColor(0xFFFFFFFF.toInt())
textSize = 11f
typeface = Typeface.DEFAULT_BOLD
setPadding(16, 0, 0, 0)
text = "--%"
}
val closeBtn = TextView(this).apply {
setTextColor(0xFFA3A3A3.toInt())
textSize = 12f
typeface = Typeface.DEFAULT_BOLD
setPadding(20, 0, 6, 0)
text = "✕"
setOnClickListener {
serviceScope.launch {
prefsRepo.update { it.copy(floatingIndicatorEnabled = false) }
}
}
}
container.addView(speedTv)
container.addView(batteryTv)
container.addView(closeBtn)
val params = WindowManager.LayoutParams(
WindowManager.LayoutParams.WRAP_CONTENT,
WindowManager.LayoutParams.WRAP_CONTENT,
WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
PixelFormat.TRANSLUCENT
).apply {
gravity = Gravity.TOP or Gravity.START
x = 40
y = 140
}
// Smooth drag-to-reposition touch listener
var initialX = 0
var initialY = 0
var initialTouchX = 0f
var initialTouchY = 0f
container.setOnTouchListener { _, event ->
when (event.action) {
MotionEvent.ACTION_DOWN -> {
initialX = params.x
initialY = params.y
initialTouchX = event.rawX
initialTouchY = event.rawY
true
}
MotionEvent.ACTION_MOVE -> {
params.x = initialX + (event.rawX - initialTouchX).toInt()
params.y = initialY + (event.rawY - initialTouchY).toInt()
runCatching { windowManager?.updateViewLayout(container, params) }
true
}
else -> false
}
}
runCatching {
windowManager?.addView(container, params)
overlayContainer = container
overlaySpeedText = speedTv
overlayBatteryText = batteryTv
overlayParams = params
}
}
private fun updateOverlayTexts(speedText: String?, chargingText: String?) {
speedText?.let { overlaySpeedText?.text = it }
chargingText?.let { overlayBatteryText?.text = it }
}
private fun removeFloatingOverlay() {
overlayContainer?.let { view ->
runCatching { windowManager?.removeView(view) }
}
overlayContainer = null
overlaySpeedText = null
overlayBatteryText = null
overlayParams = null
}
private fun createNotificationChannel() {
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
val channel = NotificationChannel(
CHANNEL_ID,
"Live Status Indicators",
NotificationManager.IMPORTANCE_LOW
).apply {
description = "Persistent notifications for optional Internet Speed and Charging monitors"
setShowBadge(false)
}
notificationManager.createNotificationChannel(channel)
}
}
override fun onDestroy() {
monitorJob?.cancel()
serviceScope.cancel()
removeFloatingOverlay()
runCatching { unregisterReceiver(screenReceiver) }
super.onDestroy()
}
override fun onBind(intent: Intent?): IBinder? = null
}
