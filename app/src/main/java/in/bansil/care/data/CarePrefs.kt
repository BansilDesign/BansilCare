package `in`.bansil.care.data

import android.content.Context
import android.content.SharedPreferences

class CarePrefs(context: Context) {
    // Device-protected storage ensures settings remain readable on Direct Boot before first unlock
    private val storageContext = context.createDeviceProtectedStorageContext()
    private val prefs: SharedPreferences =
        storageContext.getSharedPreferences("bansil_care_prefs", Context.MODE_PRIVATE)

    // Module Toggles
    var speedMeterEnabled: Boolean
        get() = prefs.getBoolean("speed_meter_enabled", false)
        set(value) = prefs.edit().putBoolean("speed_meter_enabled", value).apply()

    var speedAutoBoot: Boolean
        get() = prefs.getBoolean("speed_auto_boot", true)
        set(value) = prefs.edit().putBoolean("speed_auto_boot", value).apply()

    var chargingMonitorEnabled: Boolean
        get() = prefs.getBoolean("charging_monitor_enabled", true)
        set(value) = prefs.edit().putBoolean("charging_monitor_enabled", value).apply()

    var silentCutoffEnabled: Boolean
        get() = prefs.getBoolean("silent_cutoff_enabled", false)
        set(value) = prefs.edit().putBoolean("silent_cutoff_enabled", value).apply()

    var cutoffPercentage: Int
        get() = prefs.getInt("cutoff_percentage", 80)
        set(value) = prefs.edit().putInt("cutoff_percentage", value).apply()

    var smartPlugWebhook: String
        get() = prefs.getString("smart_plug_webhook", "") ?: ""
        set(value) = prefs.edit().putString("smart_plug_webhook", value).apply()

    // Motion Gestures
    var shakeFlashlightEnabled: Boolean
        get() = prefs.getBoolean("shake_flashlight", false)
        set(value) = prefs.edit().putBoolean("shake_flashlight", value).apply()

    var twistCameraEnabled: Boolean
        get() = prefs.getBoolean("twist_camera", false)
        set(value) = prefs.edit().putBoolean("twist_camera", value).apply()

    var pocketGuardEnabled: Boolean
        get() = prefs.getBoolean("pocket_guard", true)
        set(value) = prefs.edit().putBoolean("pocket_guard", value).apply()

    // AppLock & Privacy
    var appLockEnabled: Boolean
        get() = prefs.getBoolean("applock_enabled", false)
        set(value) = prefs.edit().putBoolean("applock_enabled", value).apply()

    var masterPin: String
        get() = prefs.getString("master_pin", "1234") ?: "1234"
        set(value) = prefs.edit().putString("master_pin", value).apply()

    var biometricUnlockEnabled: Boolean
        get() = prefs.getBoolean("biometric_unlock", true)
        set(value) = prefs.edit().putBoolean("biometric_unlock", value).apply()

    var intruderSelfieEnabled: Boolean
        get() = prefs.getBoolean("intruder_selfie", true)
        set(value) = prefs.edit().putBoolean("intruder_selfie", value).apply()

    var fakeCrashCoverEnabled: Boolean
        get() = prefs.getBoolean("fake_crash_cover", false)
        set(value) = prefs.edit().putBoolean("fake_crash_cover", value).apply()

    var hideLockedNotifications: Boolean
        get() = prefs.getBoolean("hide_locked_notifs", false)
        set(value) = prefs.edit().putBoolean("hide_locked_notifs", value).apply()

    var lockedPackages: Set<String>
        get() = prefs.getStringSet(
            "locked_packages",
            setOf("com.android.settings", "com.google.android.packageinstaller", "com.android.packageinstaller")
        ) ?: emptySet()
        set(value) = prefs.edit().putStringSet("locked_packages", value).apply()

    // Screen Time & Exclusions
    var dailyGoalMinutes: Int
        get() = prefs.getInt("daily_goal_minutes", 240)
        set(value) = prefs.edit().putInt("daily_goal_minutes", value).apply()

    var excludeDeskClockFromScreenTime: Boolean
        get() = prefs.getBoolean("exclude_desk_clock", true)
        set(value) = prefs.edit().putBoolean("exclude_desk_clock", value).apply()

    var dailyUnlocksCount: Int
        get() = prefs.getInt("daily_unlocks_count", 0)
        set(value) = prefs.edit().putInt("daily_unlocks_count", value).apply()

    var dailyNotificationsCount: Int
        get() = prefs.getInt("daily_notifs_count", 0)
        set(value) = prefs.edit().putInt("daily_notifs_count", value).apply()

    // AOD & StandBy Desk Clock
    var aodEnabled: Boolean
        get() = prefs.getBoolean("aod_enabled", true)
        set(value) = prefs.edit().putBoolean("aod_enabled", value).apply()

    var use24HourClock: Boolean
        get() = prefs.getBoolean("clock_24h", false)
        set(value) = prefs.edit().putBoolean("clock_24h", value).apply()

    var useFahrenheit: Boolean
        get() = prefs.getBoolean("weather_fahrenheit", false)
        set(value) = prefs.edit().putBoolean("weather_fahrenheit", value).apply()

    var clockColorTheme: String
        get() = prefs.getString("clock_color_theme", "Gold") ?: "Gold"
        set(value) = prefs.edit().putString("clock_color_theme", value).apply()
}
