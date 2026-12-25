package `in`.bansil.care.features.livemonitor

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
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

enum class SpeedSamplingInterval(val label: String, val intervalMs: Long, val detail: String) {
    LIVE("Live", 500L, "500ms high-frequency refresh"),
    SEC_1("1 second", 1000L, "1s standard refresh"),
    SEC_3("3 seconds", 3000L, "3s balanced refresh"),
    SEC_5("5 seconds", 5000L, "5s low-battery refresh"),
    SEC_10("10 seconds", 10000L, "10s ultra-saver refresh")
}

enum class CleaningAnimationStyle(val label: String) {
    BROOM_SWEEP("Brush Sweeping Dust"),
    ROCKET_BOOST("Rocket Flying Upward"),
    PARTICLE_BIN("Particles Into Dustbin"),
    CIRCULAR_RING("Circular Cleaning Progress")
}

data class LiveIndicatorConfig(
    // Live Monitoring
    val internetSpeedEnabled: Boolean = false,
    val internetSpeedPaused: Boolean = false,
    val speedSamplingInterval: SpeedSamplingInterval = SpeedSamplingInterval.SEC_1,
    val chargingMonitorEnabled: Boolean = false,
    val autoStartOnCharger: Boolean = false,
    val startedByChargerEvent: Boolean = false,

    // Restart Protection (Part 6)
    val internetRestartProtection: Boolean = true,
    val chargingRestartProtection: Boolean = true,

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
    val showEstimatedTimeToFull: Boolean = true,

    // Screen Time Desk Clock Exclusion (Part 8)
    val excludeDeskClockFromScreenTime: Boolean = false,

    // Cleaning Animation & Sound Settings (Part 4)
    val cleaningAnimationEnabled: Boolean = true,
    val cleaningSoundEnabled: Boolean = true,
    val cleaningAnimationStyle: CleaningAnimationStyle = CleaningAnimationStyle.BROOM_SWEEP,
    val cleaningSoundVolume: Float = 0.7f
) {
    val hasAnyActiveMonitor: Boolean
        get() = internetSpeedEnabled || chargingMonitorEnabled
}

class LiveMonitorPreferencesRepository(private val context: Context) {

    private object Keys {
        val INTERNET_SPEED_ENABLED = booleanPreferencesKey("internet_speed_enabled")
        val INTERNET_SPEED_PAUSED = booleanPreferencesKey("internet_speed_paused")
        val SPEED_SAMPLING_INTERVAL = stringPreferencesKey("speed_sampling_interval")
        val CHARGING_MONITOR_ENABLED = booleanPreferencesKey("charging_monitor_enabled")
        val AUTO_START_ON_CHARGER = booleanPreferencesKey("auto_start_on_charger")
        val STARTED_BY_CHARGER = booleanPreferencesKey("started_by_charger")
        val INTERNET_RESTART_PROTECTION = booleanPreferencesKey("internet_restart_protection")
        val CHARGING_RESTART_PROTECTION = booleanPreferencesKey("charging_restart_protection")
        val PERSISTENT_NOTIFICATION = booleanPreferencesKey("persistent_notification_enabled")
        val FLOATING_INDICATOR = booleanPreferencesKey("floating_indicator_enabled")
        val SPEED_FORMAT = stringPreferencesKey("speed_display_format")
        val SHOW_BATTERY_PCT = booleanPreferencesKey("show_battery_pct")
        val SHOW_CHARGING_POWER = booleanPreferencesKey("show_charging_power")
        val SHOW_VOLTAGE_CURRENT = booleanPreferencesKey("show_voltage_current")
        val SHOW_TEMPERATURE = booleanPreferencesKey("show_temperature")
        val SHOW_ETA_FULL = booleanPreferencesKey("show_eta_full")
        val EXCLUDE_DESK_CLOCK = booleanPreferencesKey("exclude_desk_clock_screentime")
        val CLEANING_ANIM_ENABLED = booleanPreferencesKey("cleaning_anim_enabled")
        val CLEANING_SOUND_ENABLED = booleanPreferencesKey("cleaning_sound_enabled")
        val CLEANING_ANIM_STYLE = stringPreferencesKey("cleaning_anim_style")
        val CLEANING_SOUND_VOLUME = floatPreferencesKey("cleaning_sound_volume")
    }

    val configFlow: Flow<LiveIndicatorConfig> = context.liveMonitorDataStore.data.map { prefs ->
        LiveIndicatorConfig(
            internetSpeedEnabled = prefs[Keys.INTERNET_SPEED_ENABLED] ?: false,
            internetSpeedPaused = prefs[Keys.INTERNET_SPEED_PAUSED] ?: false,
            speedSamplingInterval = runCatching {
                SpeedSamplingInterval.valueOf(prefs[Keys.SPEED_SAMPLING_INTERVAL] ?: SpeedSamplingInterval.SEC_1.name)
            }.getOrDefault(SpeedSamplingInterval.SEC_1),
            chargingMonitorEnabled = prefs[Keys.CHARGING_MONITOR_ENABLED] ?: false,
            autoStartOnCharger = prefs[Keys.AUTO_START_ON_CHARGER] ?: false,
            startedByChargerEvent = prefs[Keys.STARTED_BY_CHARGER] ?: false,
            internetRestartProtection = prefs[Keys.INTERNET_RESTART_PROTECTION] ?: true,
            chargingRestartProtection = prefs[Keys.CHARGING_RESTART_PROTECTION] ?: true,
            persistentNotificationEnabled = prefs[Keys.PERSISTENT_NOTIFICATION] ?: true,
            floatingIndicatorEnabled = prefs[Keys.FLOATING_INDICATOR] ?: false,
            speedFormat = runCatching {
                SpeedDisplayFormat.valueOf(prefs[Keys.SPEED_FORMAT] ?: SpeedDisplayFormat.DOWN_AND_UP.name)
            }.getOrDefault(SpeedDisplayFormat.DOWN_AND_UP),
            showBatteryPercentage = prefs[Keys.SHOW_BATTERY_PCT] ?: true,
            showChargingPower = prefs[Keys.SHOW_CHARGING_POWER] ?: true,
            showVoltageAndCurrent = prefs[Keys.SHOW_VOLTAGE_CURRENT] ?: false,
            showTemperature = prefs[Keys.SHOW_TEMPERATURE] ?: false,
            showEstimatedTimeToFull = prefs[Keys.SHOW_ETA_FULL] ?: true,
            excludeDeskClockFromScreenTime = prefs[Keys.EXCLUDE_DESK_CLOCK] ?: false,
            cleaningAnimationEnabled = prefs[Keys.CLEANING_ANIM_ENABLED] ?: true,
            cleaningSoundEnabled = prefs[Keys.CLEANING_SOUND_ENABLED] ?: true,
            cleaningAnimationStyle = runCatching {
                CleaningAnimationStyle.valueOf(prefs[Keys.CLEANING_ANIM_STYLE] ?: CleaningAnimationStyle.BROOM_SWEEP.name)
            }.getOrDefault(CleaningAnimationStyle.BROOM_SWEEP),
            cleaningSoundVolume = prefs[Keys.CLEANING_SOUND_VOLUME] ?: 0.7f
        )
    }

    suspend fun update(transform: (LiveIndicatorConfig) -> LiveIndicatorConfig) {
        context.liveMonitorDataStore.edit { prefs ->
            val current = LiveIndicatorConfig(
                internetSpeedEnabled = prefs[Keys.INTERNET_SPEED_ENABLED] ?: false,
                internetSpeedPaused = prefs[Keys.INTERNET_SPEED_PAUSED] ?: false,
                speedSamplingInterval = runCatching {
                    SpeedSamplingInterval.valueOf(prefs[Keys.SPEED_SAMPLING_INTERVAL] ?: SpeedSamplingInterval.SEC_1.name)
                }.getOrDefault(SpeedSamplingInterval.SEC_1),
                chargingMonitorEnabled = prefs[Keys.CHARGING_MONITOR_ENABLED] ?: false,
                autoStartOnCharger = prefs[Keys.AUTO_START_ON_CHARGER] ?: false,
                startedByChargerEvent = prefs[Keys.STARTED_BY_CHARGER] ?: false,
                internetRestartProtection = prefs[Keys.INTERNET_RESTART_PROTECTION] ?: true,
                chargingRestartProtection = prefs[Keys.CHARGING_RESTART_PROTECTION] ?: true,
                persistentNotificationEnabled = prefs[Keys.PERSISTENT_NOTIFICATION] ?: true,
                floatingIndicatorEnabled = prefs[Keys.FLOATING_INDICATOR] ?: false,
                speedFormat = runCatching {
                    SpeedDisplayFormat.valueOf(prefs[Keys.SPEED_FORMAT] ?: SpeedDisplayFormat.DOWN_AND_UP.name)
                }.getOrDefault(SpeedDisplayFormat.DOWN_AND_UP),
                showBatteryPercentage = prefs[Keys.SHOW_BATTERY_PCT] ?: true,
                showChargingPower = prefs[Keys.SHOW_CHARGING_POWER] ?: true,
                showVoltageAndCurrent = prefs[Keys.SHOW_VOLTAGE_CURRENT] ?: false,
                showTemperature = prefs[Keys.SHOW_TEMPERATURE] ?: false,
                showEstimatedTimeToFull = prefs[Keys.SHOW_ETA_FULL] ?: true,
                excludeDeskClockFromScreenTime = prefs[Keys.EXCLUDE_DESK_CLOCK] ?: false,
                cleaningAnimationEnabled = prefs[Keys.CLEANING_ANIM_ENABLED] ?: true,
                cleaningSoundEnabled = prefs[Keys.CLEANING_SOUND_ENABLED] ?: true,
                cleaningAnimationStyle = runCatching {
                    CleaningAnimationStyle.valueOf(prefs[Keys.CLEANING_ANIM_STYLE] ?: CleaningAnimationStyle.BROOM_SWEEP.name)
                }.getOrDefault(CleaningAnimationStyle.BROOM_SWEEP),
                cleaningSoundVolume = prefs[Keys.CLEANING_SOUND_VOLUME] ?: 0.7f
            )
            val updated = transform(current)
            prefs[Keys.INTERNET_SPEED_ENABLED] = updated.internetSpeedEnabled
            prefs[Keys.INTERNET_SPEED_PAUSED] = updated.internetSpeedPaused
            prefs[Keys.SPEED_SAMPLING_INTERVAL] = updated.speedSamplingInterval.name
            prefs[Keys.CHARGING_MONITOR_ENABLED] = updated.chargingMonitorEnabled
prefs[Keys.AUTO_START_ON_CHARGER] = updated.autoStartOnCharger
prefs[Keys.STARTED_BY_CHARGER] = updated.startedByChargerEvent
prefs[Keys.INTERNET_RESTART_PROTECTION] = updated.internetRestartProtection
prefs[Keys.CHARGING_RESTART_PROTECTION] = updated.chargingRestartProtection
prefs[Keys.PERSISTENT_NOTIFICATION] = updated.persistentNotificationEnabled
prefs[Keys.FLOATING_INDICATOR] = updated.floatingIndicatorEnabled
prefs[Keys.SPEED_FORMAT] = updated.speedFormat.name
prefs[Keys.SHOW_BATTERY_PCT] = updated.showBatteryPercentage
prefs[Keys.SHOW_CHARGING_POWER] = updated.showChargingPower
prefs[Keys.SHOW_VOLTAGE_CURRENT] = updated.showVoltageAndCurrent
prefs[Keys.SHOW_TEMPERATURE] = updated.showTemperature
prefs[Keys.SHOW_ETA_FULL] = updated.showEstimatedTimeToFull
prefs[Keys.EXCLUDE_DESK_CLOCK] = updated.excludeDeskClockFromScreenTime
prefs[Keys.CLEANING_ANIM_ENABLED] = updated.cleaningAnimationEnabled
prefs[Keys.CLEANING_SOUND_ENABLED] = updated.cleaningSoundEnabled
prefs[Keys.CLEANING_ANIM_STYLE] = updated.cleaningAnimationStyle.name
prefs[Keys.CLEANING_SOUND_VOLUME] = updated.cleaningSoundVolume
}
}
}
object LiveIndicatorFormatter {
fun formatSpeedLine(sample: NetworkSpeedSample, format: SpeedDisplayFormat, isPaused: Boolean = false): String {
if (isPaused) return "Speed Monitor Paused"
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