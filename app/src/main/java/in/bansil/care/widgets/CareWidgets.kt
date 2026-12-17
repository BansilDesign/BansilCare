package `in`.bansil.care.widgets

import android.app.ActivityManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.os.StatFs
import android.widget.RemoteViews
import `in`.bansil.care.MainActivity
import `in`.bansil.care.R
import `in`.bansil.care.aod.DeskClockActivity
import `in`.bansil.care.data.CarePrefs
import java.text.SimpleDateFormat
import java.util.*

private fun getQuickStats(context: Context): Pair<Int, Long> {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val mem = ActivityManager.MemoryInfo()
    am.getMemoryInfo(mem)
    val ramPct = (((mem.totalMem - mem.availMem).toDouble() / mem.totalMem) * 100).toInt().coerceIn(1, 99)

    val stat = StatFs(Environment.getDataDirectory().path)
    val freeGb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024L * 1024L * 1024L)
    return Pair(ramPct, freeGb)
}

class BroomWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val (ramPct, _) = getQuickStats(context)
        val intent = Intent(context, BroomBoostOverlayActivity::class.java)
        val pi = PendingIntent.getActivity(context, 10, intent, PendingIntent.FLAG_IMMUTABLE)

        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_universal).apply {
                setTextViewText(R.id.widget_title, "🧹 Boost")
                setTextViewText(R.id.widget_subtitle, "RAM $ramPct%")
                setOnClickPendingIntent(R.id.widget_root, pi)
            }
            manager.updateAppWidget(id, views)
        }
    }
}

class StatusPillWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val (ramPct, freeGb) = getQuickStats(context)
        val pi = PendingIntent.getActivity(context, 11, Intent(context, BroomBoostOverlayActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_universal).apply {
                setTextViewText(R.id.widget_title, "⚡ BansilCare • RAM $ramPct%")
                setTextViewText(R.id.widget_subtitle, "Free Storage: ${freeGb}GB  |  Tap to Boost")
                setOnClickPendingIntent(R.id.widget_root, pi)
            }
            manager.updateAppWidget(id, views)
        }
    }
}

class HealthCardWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val (ramPct, freeGb) = getQuickStats(context)
        val pi = PendingIntent.getActivity(context, 12, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_universal).apply {
                setTextViewText(R.id.widget_title, "BansilCare System Health")
                setTextViewText(R.id.widget_subtitle, "RAM: $ramPct% Used  •  Free Disk: ${freeGb}GB")
                setOnClickPendingIntent(R.id.widget_root, pi)
            }
            manager.updateAppWidget(id, views)
        }
    }
}

class ClockHubWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val prefs = CarePrefs(context)
        val pattern = if (prefs.use24HourClock) "HH:mm" else "hh:mm a"
        val timeStr = SimpleDateFormat(pattern, Locale.getDefault()).format(Date())
        val dateStr = SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(Date())
        val pi = PendingIntent.getActivity(context, 13, Intent(context, DeskClockActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_universal).apply {
                setTextViewText(R.id.widget_title, "🕰️ $timeStr")
                setTextViewText(R.id.widget_subtitle, "$dateStr  •  Tap for Desk Clock")
                setOnClickPendingIntent(R.id.widget_root, pi)
            }
            manager.updateAppWidget(id, views)
        }
    }
}

class ScreenTimeWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val prefs = CarePrefs(context)
        val pi = PendingIntent.getActivity(context, 14, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_universal).apply {
                setTextViewText(R.id.widget_title, "⏳ Screen Time: 3h 9m")
                setTextViewText(
                    R.id.widget_subtitle,
                    "🔓 ${prefs.dailyUnlocksCount} Unlocks  •  🔔 ${prefs.dailyNotificationsCount} Notifs"
                )
                setOnClickPendingIntent(R.id.widget_root, pi)
            }
            manager.updateAppWidget(id, views)
        }
    }
}
