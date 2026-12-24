package `in`.bansil.care.features.diagnostics

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import java.io.File
import java.util.Locale

data class HardwareDiagnosticReport(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdkInt: Int,
    val securityPatch: String,
    val socHardware: String,
    val cpuCores: Int,
    val cpuFrequenciesMhz: List<Int>,
    val uptimeFormatted: String,
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val usedRamBytes: Long,
    val ramUsagePercent: Int,
    val lowMemoryThresholdBytes: Long,
    val isLowMemory: Boolean,
    val totalStorageBytes: Long,
    val freeStorageBytes: Long,
    val batteryPercent: Int,
    val batteryTempCelsius: Float,
    val batteryHealthLabel: String,
    val hasAccelerometer: Boolean,
    val hasProximitySensor: Boolean,
    val hasGyroscope: Boolean,
    val diagnosticFindings: List<DiagnosticFinding>
)

data class DiagnosticFinding(
    val title: String,
    val detail: String,
    val isHealthy: Boolean
)

class SystemDiagnosticsProvider(private val context: Context) {

    fun runFullDiagnostics(): HardwareDiagnosticReport {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val totalRam = memInfo.totalMem.coerceAtLeast(1L)
        val availRam = memInfo.availMem.coerceIn(0L, totalRam)
        val usedRam = (totalRam - availRam).coerceAtLeast(0L)
        val ramPct = ((usedRam.toDouble() / totalRam.toDouble()) * 100).toInt().coerceIn(0, 100)

        val stat = StatFs(Environment.getDataDirectory().path)
        val totalStorage = stat.totalBytes.coerceAtLeast(1L)
        val freeStorage = stat.availableBytes.coerceIn(0L, totalStorage)
        val storageFreePct = ((freeStorage.toDouble() / totalStorage.toDouble()) * 100).toInt()

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else 0
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10f
        val healthCode = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
            ?: BatteryManager.BATTERY_HEALTH_UNKNOWN

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val hasAccel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
        val hasProx = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null
        val hasGyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null

        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val freqs = readCpuFrequenciesMhz(cores)

        val findings = buildList {
            add(
                DiagnosticFinding(
                    title = "Memory Pressure",
                    detail = if (memInfo.lowMemory) "System flagged low RAM ($ramPct% used)" else "Normal ($ramPct% used)",
                    isHealthy = !memInfo.lowMemory && ramPct < 88
                )
            )
            add(
                DiagnosticFinding(
                    title = "Internal Storage Headroom",
                    detail = "$storageFreePct% free space remaining",
                    isHealthy = storageFreePct >= 12
                )
            )
            add(
                DiagnosticFinding(
                    title = "Battery Thermal State",
                    detail = String.format(Locale.US, "%.1f °C (%s)", tempC, mapBatteryHealth(healthCode)),
                    isHealthy = tempC in 10f..42f
                )
            )
            add(
                DiagnosticFinding(
                    title = "Gesture & Pocket Sensors",
                    detail = "Accelerometer: ${if (hasAccel) "OK" else "Missing"} • Proximity: ${if (hasProx) "OK" else "Missing"}",
                    isHealthy = hasAccel && hasProx
                )
            )
        }

        return HardwareDiagnosticReport(
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase(Locale.US) },
            model = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE,
            sdkInt = Build.VERSION.SDK_INT,
            securityPatch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Build.VERSION.SECURITY_PATCH else "N/A",
            socHardware = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL else Build.HARDWARE,
            cpuCores = cores,
            cpuFrequenciesMhz = freqs,
            uptimeFormatted = formatUptime(SystemClock.elapsedRealtime()),
            totalRamBytes = totalRam,
            availableRamBytes = availRam,
            usedRamBytes = usedRam,
            ramUsagePercent = ramPct,
            lowMemoryThresholdBytes = memInfo.threshold,
            isLowMemory = memInfo.lowMemory,
            totalStorageBytes = totalStorage,
            freeStorageBytes = freeStorage,
            batteryPercent = batteryPct,
            batteryTempCelsius = tempC,
            batteryHealthLabel = mapBatteryHealth(healthCode),
            hasAccelerometer = hasAccel,
            hasProximitySensor = hasProx,
            hasGyroscope = hasGyro,
            diagnosticFindings = findings
        )
    }

    private fun readCpuFrequenciesMhz(coreCount: Int): List<Int> {
        return (0 until coreCount).map { core ->
            try {
                val file = File("/sys/devices/system/cpu/cpu$core/cpufreq/scaling_cur_freq")
                if (file.exists() && file.canRead()) {
                    val khz = file.readText().trim().toLongOrNull() ?: 0L
                    (khz / 1000L).toInt()
                } else {
                    0
                }
            } catch (_: Exception) {
                0
            }
        }
    }

    private fun mapBatteryHealth(code: Int): String = when (code) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
        BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
        BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
        else -> "Unknown"
    }

    private fun formatUptime(millis: Long): String {
        val totalSeconds = millis / 1000
        val days = totalSeconds / 86400
        val hours = (totalSeconds % 86400) / 3600
        val minutes = (totalSeconds % 3600) / 60
        return if (days > 0) "${days}d ${hours}h ${minutes}m" else "${hours}h ${minutes}m"
    }
}
