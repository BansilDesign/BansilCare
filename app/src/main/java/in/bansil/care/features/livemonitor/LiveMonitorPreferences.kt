package `in`.bansil.care.features.livemonitor

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import `in`.bansil.care.features.battery.BatteryTelemetrySnapshot
import `in`.bansil.care.features.internet.InternetSpeedMeter
import `in`.bansil.care.features.internet.NetworkSpeedSample
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

private val Context.liveMonitorDataStore by preferencesDataStore(name = "bansilcare_live_indicators")

enum class SpeedDisplayFormat(val label: String) {
    DOWN_AND_UP("Download + Upload"),
    DOWN_ONLY("Download Only"),
    UP_ONLY("Upload Only")
}

data class LiveIndicatorConfig(
    // Live Monitoring
    val internetSpeedEnabled: Boolean = false,
    val chargingMonitorEnabled: Boolean = false,
    val autoStartOnCharger: Boolean = false,
    val startedByChargerEvent: Boolean = false,

    // Display Options
    val persistentNotificationEnabled: Boolean = true,
    val floatingIndicatorEnabled: Boolean = false,

    // Internet Speed Format
    val speedFormat: SpeedDisplayFormat = SpeedDisplayFormat.DOWN_AND_UP,

    // Charging Information Fields
    val showBatteryPercentage: Boolean = true,
    val showChargingPower: Boolean = true,
    val showVoltageAndCurrent: Boolean = false,
    val showTemperature: Boolean = false,
    val showEstimatedTimeToFull: Boolean = true
) {
    val hasAnyActiveMonitor: Boolean
        get() = internetSpeedEnabled || chargingMonitorEnabled
}

class LiveMonitorPreferencesRepository(private val context: Context) {

    private object Keys {
        val INTERNET_SPEED_ENABLED = booleanPreferencesKey("internet_speed_enabled")
        val CHARGING_MONITOR_ENABLED = booleanPreferencesKey("charging_monitor_enabled")
        val AUTO_START_ON_CHARGER = booleanPreferencesKey("auto_start_on_charger")
        val STARTED_BY_CHARGER = booleanPreferencesKey("started_by_charger")
        val PERSISTENT_NOTIFICATION = booleanPreferencesKey("persistent_notification_enabled")
        val FLOATING_INDICATOR = booleanPreferencesKey("floating_indicator_enabled")
        val SPEED_FORMAT = stringPreferencesKey("speed_display_format")
        val SHOW_BATTERY_PCT = booleanPreferencesKey("show_battery_pct")
        val SHOW_CHARGING_POWER = booleanPreferencesKey("show_charging_power")
        val SHOW_VOLTAGE_CURRENT = booleanPreferencesKey("show_voltage_current")
        val SHOW_TEMPERATURE = booleanPreferencesKey("show_temperature")
        val SHOW_ETA_FULL = booleanPreferencesKey("show_eta_full")
    }

    val configFlow: Flow<LiveIndicatorConfig> = context.liveMonitorDataStore.data.map { prefs ->
        val rawFormat = prefs[Keys.SPEED_FORMAT] ?: SpeedDisplayFormat.DOWN_AND_UP.name
        val parsedFormat = runCatching { SpeedDisplayFormat.valueOf(rawFormat) }
            .getOrDefault(SpeedDisplayFormat.DOWN_AND_UP)

        LiveIndicatorConfig(
            internetSpeedEnabled = prefs[Keys.INTERNET_SPEED_ENABLED] ?: false,
            chargingMonitorEnabled = prefs[Keys.CHARGING_MONITOR_ENABLED] ?: false,
            autoStartOnCharger = prefs[Keys.AUTO_START_ON_CHARGER] ?: false,
            startedByChargerEvent = prefs[Keys.STARTED_BY_CHARGER] ?: false,
            persistentNotificationEnabled = prefs[Keys.PERSISTENT_NOTIFICATION] ?: true,
            floatingIndicatorEnabled = prefs[Keys.FLOATING_INDICATOR] ?: false,
            speedFormat = parsedFormat,
            showBatteryPercentage = prefs[Keys.SHOW_BATTERY_PCT] ?: true,
            showChargingPower = prefs[Keys.SHOW_CHARGING_POWER] ?: true,
            showVoltageAndCurrent = prefs[Keys.SHOW_VOLTAGE_CURRENT] ?: false,
            showTemperature = prefs[Keys.SHOW_TEMPERATURE] ?: false,
            showEstimatedTimeToFull = prefs[Keys.SHOW_ETA_FULL] ?: true
        )
    }

    suspend fun update(transform: (LiveIndicatorConfig) -> LiveIndicatorConfig) {
        context.liveMonitorDataStore.edit { prefs ->
            val current = LiveIndicatorConfig(
                internetSpeedEnabled = prefs[Keys.INTERNET_SPEED_ENABLED] ?: false,
                chargingMonitorEnabled = prefs[Keys.CHARGING_MONITOR_ENABLED] ?: false,
                autoStartOnCharger = prefs[Keys.AUTO_START_ON_CHARGER] ?: false,
                startedByChargerEvent = prefs[Keys.STARTED_BY_CHARGER] ?: false,
                persistentNotificationEnabled = prefs[Keys.PERSISTENT_NOTIFICATION] ?: true,
                floatingIndicatorEnabled = prefs[Keys.FLOATING_INDICATOR] ?: false,
                speedFormat = runCatching {
                    SpeedDisplayFormat.valueOf(prefs[Keys.SPEED_FORMAT] ?: SpeedDisplayFormat.DOWN_AND_UP.name)
                }.getOrDefault(SpeedDisplayFormat.DOWN_AND_UP),
                showBatteryPercentage = prefs[Keys.SHOW_BATTERY_PCT] ?: true,
                showChargingPower = prefs[Keys.SHOW_CHARGING_POWER] ?: true,
                showVoltageAndCurrent = prefs[Keys.SHOW_VOLTAGE_CURRENT] ?: false,
                showTemperature = prefs[Keys.SHOW_TEMPERATURE] ?: false,
                showEstimatedTimeToFull = prefs[Keys.SHOW_ETA_FULL] ?: true
            )
            val updated = transform(current)
            prefs[Keys.INTERNET_SPEED_ENABLED] = updated.internetSpeedEnabled
            prefs[Keys.CHARGING_MONITOR_ENABLED] = updated.chargingMonitorEnabled
            prefs[Keys.AUTO_START_ON_CHARGER] = updated.autoStartOnCharger
            prefs[Keys.STARTED_BY_CHARGER] = updated.startedByChargerEvent
            prefs[Keys.PERSISTENT_NOTIFICATION] = updated.persistentNotificationEnabled
            prefs[Keys.FLOATING_INDICATOR] = updated.floatingIndicatorEnabled
            prefs[Keys.SPEED_FORMAT] = updated.speedFormat.name
            prefs[Keys.SHOW_BATTERY_PCT] = updated.showBatteryPercentage
            prefs[Keys.SHOW_CHARGING_POWER] = updated.showChargingPower
            prefs[Keys.SHOW_VOLTAGE_CURRENT] = updated.showVoltageAndCurrent
            prefs[Keys.SHOW_TEMPERATURE] = updated.showTemperature
            prefs[Keys.SHOW_ETA_FULL] = updated.showEstimatedTimeToFull
        }
    }
}

object LiveIndicatorFormatter {

    fun formatSpeedLine(sample: NetworkSpeedSample, format: SpeedDisplayFormat): String {
        if (!sample.isConnected) return "Offline • No active connection"
        val down = InternetSpeedMeter.formatSpeed(sample.downloadBytesPerSec)
        val up = InternetSpeedMeter.formatSpeed(sample.uploadBytesPerSec)
        return when (format) {
            SpeedDisplayFormat.DOWN_AND_UP -> "↓ $down | ↑ $up"
            SpeedDisplayFormat.DOWN_ONLY -> "↓ $down"
            SpeedDisplayFormat.UP_ONLY -> "↑ $up"
        }
    }

    fun formatChargingLine(snapshot: BatteryTelemetrySnapshot, config: LiveIndicatorConfig): String {
        val parts = mutableListOf<String>()

        if (config.showBatteryPercentage) {
            parts.add("${snapshot.percentage}%")
        }
        parts.add(snapshot.statusLabel)

        if (config.showChargingPower) {
            if (snapshot.voltageVolts > 0f && snapshot.currentMilliamps != 0) {
                parts.add(String.format(Locale.US, "%.1f W", snapshot.powerWatts))
            } else {
                parts.add("Power Unavailable")
            }
        }

        if (config.showVoltageAndCurrent) {
            val voltText = if (snapshot.voltageVolts > 0f) String.format(Locale.US, "%.2fV", snapshot.voltageVolts) else "V N/A"
            val currText = if (snapshot.currentMilliamps != 0) {
                "${if (snapshot.currentMilliamps > 0) "+" else ""}${snapshot.currentMilliamps}mA"
            } else {
                "mA N/A"
            }
            parts.add("$voltText / $currText")
        }

        if (config.showTemperature) {
            if (snapshot.temperatureCelsius > 0f) {
                parts.add(String.format(Locale.US, "%.1f°C", snapshot.temperatureCelsius))
            } else {
                parts.add("Temp N/A")
            }
        }

        if (config.showEstimatedTimeToFull && snapshot.isCharging && snapshot.percentage < 100) {
            snapshot.estimatedMinutesToFull?.let { mins ->
                val h = mins / 60
                val m = mins % 60
                parts.add(if (h > 0) "ETA ${h}h ${m}m" else "ETA ${m}m")
            }
        }

        return parts.joinToString(" | ")
    }
}
