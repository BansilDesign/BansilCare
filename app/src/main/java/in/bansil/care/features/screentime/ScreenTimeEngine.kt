package `in`.bansil.care.features.screentime

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Process
import java.util.Calendar

data class AppUsageEntry(
    val packageName: String,
    val appName: String,
    val foregroundMillis: Long,
    val usagePercentage: Float
)

data class ScreenTimeReport(
    val totalScreenTimeMillis: Long,
    val unlockCount: Int,
    val appBreakdown: List<AppUsageEntry>
)

enum class UsageWindow(val label: String, val daysBack: Int) {
    TODAY("Today", 0),
    WEEK("7 Days", 6),
    MONTH("30 Days", 29)
}

class ScreenTimeEngine(private val context: Context) {

    fun hasUsagePermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun queryReport(window: UsageWindow, excludeDeskClockOnly: Boolean = false): ScreenTimeReport {
        val now = System.currentTimeMillis()
        val startMs = computeWindowStartMillis(now, window.daysBack)
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        val events = usm.queryEvents(startMs, now)
        val event = UsageEvents.Event()

        val activeStarts = mutableMapOf<String, Long>()
        val accumulatedMillis = mutableMapOf<String, Long>()
        var unlocks = 0

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue

            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (!activeStarts.containsKey(pkg)) {
                        activeStarts[pkg] = event.timeStamp
                    }
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val start = activeStarts.remove(pkg)
                    if (start != null && event.timeStamp >= start) {
                        accumulatedMillis[pkg] = (accumulatedMillis[pkg] ?: 0L) + (event.timeStamp - start)
                    }
                }
                UsageEvents.Event.KEYGUARD_HIDDEN -> {
                    unlocks++
                }
            }
        }

        // Close any currently open foreground session up to 'now'
        activeStarts.forEach { (pkg, start) ->
            if (now >= start) {
                accumulatedMillis[pkg] = (accumulatedMillis[pkg] ?: 0L) + (now - start)
            }
        }

        // Subtract ONLY recorded Desk Clock / AOD sessions, keeping normal BansilCare usage intact
        if (excludeDeskClockOnly) {
            val deskClockMillis = DeskClockSessionTracker.getDeskClockDurationInWindow(context, startMs, now)
            listOf(context.packageName, "${context.packageName}.debug").forEach { pkgKey ->
                accumulatedMillis[pkgKey]?.let { currentMs ->
                    val remaining = (currentMs - deskClockMillis).coerceAtLeast(0L)
                    if (remaining >= 1000L) {
                        accumulatedMillis[pkgKey] = remaining
                    } else {
                        accumulatedMillis.remove(pkgKey)
                    }
                }
            }
        }

        val filtered = accumulatedMillis.filterValues { it >= 1000L }
        val totalMs = filtered.values.sum()
        val pm = context.packageManager

        val breakdown = filtered.entries
            .sortedByDescending { it.value }
            .map { (pkg, duration) ->
                val label = resolveAppLabel(pm, pkg)
                val pct = if (totalMs > 0L) (duration.toFloat() / totalMs.toFloat()) else 0f
                AppUsageEntry(pkg, label, duration, pct)
            }

        return ScreenTimeReport(
            totalScreenTimeMillis = totalMs,
            unlockCount = unlocks,
            appBreakdown = breakdown
        )
    }

    private fun resolveAppLabel(pm: PackageManager, packageName: String): String {
        return try {
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            packageName.substringAfterLast('.')
        }
    }

    companion object {
        fun computeWindowStartMillis(nowMillis: Long, daysBack: Int): Long {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (daysBack > 0) add(Calendar.DAY_OF_YEAR, -daysBack)
            }
            return cal.timeInMillis
        }

        fun formatDuration(millis: Long): String {
            val totalMinutes = millis / 60_000L
            val hours = totalMinutes / 60L
            val minutes = totalMinutes % 60L
            return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
        }
    }
}
