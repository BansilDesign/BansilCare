package `in`.bansil.care

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class BansilCareApp : Application() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val statusChannel = NotificationChannel(
                CHANNEL_LIVE_STATS,
                "Live Speed & Charging Monitor",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows live internet speed and charging power in the status bar"
                setShowBadge(false)
            }
            val alertChannel = NotificationChannel(
                CHANNEL_ALERTS,
                "Battery & Security Alerts",
                NotificationManager.IMPORTANCE_HIGH
            )
            nm.createNotificationChannel(statusChannel)
            nm.createNotificationChannel(alertChannel)
        }
    }

    companion object {
        const val CHANNEL_LIVE_STATS = "bansil_live_stats"
        const val CHANNEL_ALERTS = "bansil_alerts"
    }
}
