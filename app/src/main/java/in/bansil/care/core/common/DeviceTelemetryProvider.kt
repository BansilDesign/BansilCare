package `in`.bansil.care.core.common

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import java.util.Locale

data class RamSnapshot(
    val totalBytes: Long,
    val availableBytes: Long,
    val usedBytes: Long,
    val usagePercent: Int,
    val isLowMemory: Boolean
)

data class StorageSnapshot(
    val totalBytes: Long,
    val freeBytes: Long,
    val usedBytes: Long,
    val usagePercent: Int
)

data class DeviceTelemetrySnapshot(
    val ram: RamSnapshot,
    val storage: StorageSnapshot,
    val batteryLevel: Int,
    val freeResourceIndex: Float, // Transparent average of free RAM % and free Storage %
    val statusSummary: String
)

class DeviceTelemetryProvider(private val context: Context) {

    fun captureSnapshot(): DeviceTelemetrySnapshot {
        val ram = readRam()
        val storage = readStorage()
        val battery = readBatteryLevel()

        // Transparent, deterministic calculation: average of available RAM ratio and free Storage ratio
        val freeRamRatio = if (ram.totalBytes > 0) ram.availableBytes.toFloat() / ram.totalBytes else 0f
        val freeStorageRatio = if (storage.totalBytes > 0) storage.freeBytes.toFloat() / storage.totalBytes else 0f
        val freeIndex = ((freeRamRatio + freeStorageRatio) / 2f).coerceIn(0f, 1f)

        val summary = when {
            ram.isLowMemory -> "Low RAM pressure detected"
            storage.usagePercent >= 90 -> "Storage space critically low"
            else -> "System operating within normal parameters"
        }

        return DeviceTelemetrySnapshot(
            ram = ram,
            storage = storage,
            batteryLevel = battery,
            freeResourceIndex = freeIndex,
            statusSummary = summary
        )
    }

    private fun readRam(): RamSnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val total = memInfo.totalMem.coerceAtLeast(1L)
        val avail = memInfo.availMem.coerceIn(0L, total)
        val used = (total - avail).coerceAtLeast(0L)
        val pct = ((used.toDouble() / total.toDouble()) * 100).toInt().coerceIn(0, 100)

        return RamSnapshot(
            totalBytes = total,
            availableBytes = avail,
            usedBytes = used,
            usagePercent = pct,
            isLowMemory = memInfo.lowMemory
        )
    }

    private fun readStorage(): StorageSnapshot {
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes.coerceAtLeast(1L)
        val free = stat.availableBytes.coerceIn(0L, total)
        val used = (total - free).coerceAtLeast(0L)
        val pct = ((used.toDouble() / total.toDouble()) * 100).toInt().coerceIn(0, 100)

        return StorageSnapshot(
            totalBytes = total,
            freeBytes = free,
            usedBytes = used,
            usagePercent = pct
        )
    }

    private fun readBatteryLevel(): Int {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        return if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else 0
    }

    companion object {
        fun formatBytes(bytes: Long): String {
            val gb = bytes / (1024.0 * 1024.0 * 1024.0)
            return if (gb >= 1.0) {
                String.format(Locale.US, "%.1f GB", gb)
            } else {
                val mb = bytes / (1024.0 * 1024.0)
                String.format(Locale.US, "%.0f MB", mb)
            }
        }
    }
}
