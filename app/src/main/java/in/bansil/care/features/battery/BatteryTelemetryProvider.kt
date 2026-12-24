package `in`.bansil.care.features.battery

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlin.math.abs

data class BatteryTelemetrySnapshot(
    val percentage: Int,
    val isCharging: Boolean,
    val statusLabel: String,
    val pluggedSource: String,
    val temperatureCelsius: Float,
    val voltageVolts: Float,
    val currentMilliamps: Int,
    val powerWatts: Float,
    val healthLabel: String,
    val technology: String,
    val estimatedMinutesToFull: Int?
)

class BatteryTelemetryProvider(private val context: Context) {

    fun capture(): BatteryTelemetrySnapshot {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0

        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val pluggedLabel = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Wall Charger"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB Port"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless Pad"
            else -> "On Battery"
        }

        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10f

        val rawVoltage = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val volts = normalizeVoltageVolts(rawVoltage)

        val rawCurrent = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val milliamps = normalizeCurrentMilliamps(rawCurrent, isCharging)
        val watts = (volts * abs(milliamps)) / 1000f

        val healthCode = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
            ?: BatteryManager.BATTERY_HEALTH_UNKNOWN
        val tech = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "Li-ion"

        val remainingMs = if (isCharging && pct < 100) {
            bm.computeChargeTimeRemaining()
        } else -1L
        val remainingMin = if (remainingMs > 0L) (remainingMs / 60_000L).toInt() else null

        val statusText = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_FULL -> "Charged (100%)"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
            else -> "Unknown"
        }

        return BatteryTelemetrySnapshot(
            percentage = pct,
            isCharging = isCharging,
            statusLabel = statusText,
            pluggedSource = pluggedLabel,
            temperatureCelsius = tempC,
            voltageVolts = volts,
            currentMilliamps = milliamps,
            powerWatts = watts,
            healthLabel = mapHealth(healthCode),
            technology = tech,
            estimatedMinutesToFull = remainingMin
        )
    }

    private fun mapHealth(code: Int): String = when (code) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
        BatteryManager.BATTERY_HEALTH_DEAD -> "Degraded / Dead"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
        BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
        else -> "Unknown"
    }

    companion object {
        /**
         * Normalizes OEM BATTERY_PROPERTY_CURRENT_NOW values:
         * - Standard Android reports microamperes (e.g., 1500000 uA = 1500 mA).
         * - Some OEMs (Samsung/Xiaomi/OnePlus) report milliamperes directly (e.g., 1500 or -1500).
         * - Sign convention is standardized: positive (+) when charging, negative (-) when discharging.
         */
        fun normalizeCurrentMilliamps(rawValue: Int, isCharging: Boolean): Int {
            if (rawValue == 0 || rawValue == Int.MIN_VALUE) return 0
            val magnitude = abs(rawValue)
            val ma = if (magnitude >= 10_000) magnitude / 1000 else magnitude
            return if (isCharging) ma else -ma
        }

        fun normalizeVoltageVolts(rawVoltage: Int): Float {
            if (rawVoltage <= 0) return 0f
            return if (rawVoltage > 100) rawVoltage / 1000f else rawVoltage.toFloat()
        }
    }
}
