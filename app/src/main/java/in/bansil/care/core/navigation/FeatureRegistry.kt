package `in`.bansil.care.core.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector

enum class ToolCategory(val title: String) {
    DEVICE_CARE("DEVICE CARE"),
    BATTERY("BATTERY"),
    PRIVACY("PRIVACY"),
    DIGITAL_WELLBEING("DIGITAL WELLBEING"),
    SMART_TOOLS("SMART TOOLS"),
    GESTURES("GESTURES"),
    PERSONALIZATION("PERSONALIZATION"),
    APPLICATION("APPLICATION")
}

data class FeatureEntry(
    val id: String,
    val route: String,
    val category: ToolCategory,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val isImplemented: Boolean = false
)

/**
 * Central data-driven feature registry.
 * Adding new features requires registering an entry here and attaching its route.
 */
object FeatureRegistry {
    val entries: List<FeatureEntry> = listOf(
        // DEVICE CARE
        FeatureEntry("diagnostics", "feature/diagnostics", ToolCategory.DEVICE_CARE, "System Diagnostics", "Hardware sensors, CPU & OS health check", Icons.Outlined.MonitorHeart),
        FeatureEntry("ram_monitor", "feature/ram", ToolCategory.DEVICE_CARE, "RAM Monitor", "Live memory allocation & process telemetry", Icons.Outlined.Memory),
        FeatureEntry("ram_optimizer", "feature/ram_optimizer", ToolCategory.DEVICE_CARE, "RAM Optimization", "Optimize Now, Max Optimization & memory audit", Icons.Outlined.Bolt),
        FeatureEntry("storage_cleaner", "feature/storage", ToolCategory.DEVICE_CARE, "Storage Cleaner", "Large files, leftover APKs & duplicate finder", Icons.Outlined.CleaningServices),
        FeatureEntry("cache_cleaner", "feature/cache_cleaner", ToolCategory.DEVICE_CARE, "Clear App Cache", "Scan & clean accessible application cache", Icons.Outlined.DeleteSweep),
        FeatureEntry("phone_checkup", "feature/checkup", ToolCategory.DEVICE_CARE, "Phone Checkup", "20-point automatic & interactive hardware diagnostics", Icons.Outlined.FactCheck),

        // BATTERY
        FeatureEntry("battery_health", "feature/battery", ToolCategory.BATTERY, "Battery Health", "Voltage, temperature & cell condition", Icons.Outlined.BatteryChargingFull),
        FeatureEntry("charging_monitor", "feature/charging", ToolCategory.BATTERY, "Charging Monitor", "Live amperage, wattage & 80% limit alerts", Icons.Outlined.Bolt),
        FeatureEntry("deep_sleep", "feature/deepsleep", ToolCategory.BATTERY, "Deep Sleep Manager", "Restrict background battery drain", Icons.Outlined.Bedtime),

        // PRIVACY
        FeatureEntry("applock", "feature/applock", ToolCategory.PRIVACY, "AppLock", "PIN, Pattern & Biometric app protection", Icons.Outlined.Lock),
        FeatureEntry("privacy_vault", "feature/vault", ToolCategory.PRIVACY, "Privacy Vault", "Keystore-encrypted media & file safe", Icons.Outlined.EnhancedEncryption),
        FeatureEntry("app_privacy", "feature/app_privacy", ToolCategory.PRIVACY, "App Privacy", "Audit camera, mic & location permissions", Icons.Outlined.AdminPanelSettings),

        // DIGITAL WELLBEING
        FeatureEntry("screen_time", "feature/screentime", ToolCategory.DIGITAL_WELLBEING, "Screen Time", "Daily usage, unlocks & notification stats", Icons.Outlined.HourglassBottom),
        FeatureEntry("app_timers", "feature/timers", ToolCategory.DIGITAL_WELLBEING, "App Timers", "Daily usage limits per application", Icons.Outlined.Timer),

        // SMART TOOLS
        FeatureEntry("internet_speed", "feature/speed", ToolCategory.SMART_TOOLS, "Internet Speed", "Live KB/s & MB/s network throughput", Icons.Outlined.Speed),
        FeatureEntry("tap_to_share", "feature/share", ToolCategory.SMART_TOOLS, "Tap-to-Share", "Offline peer-to-peer local file transfer", Icons.Outlined.Share),

        // GESTURES
        FeatureEntry("gesture_centre", "feature/gestures", ToolCategory.GESTURES, "Gesture Control Centre", "Pocket-safe shake flashlight & motion actions", Icons.Outlined.Vibration),

        // PERSONALIZATION
        FeatureEntry("widgets", "feature/widgets", ToolCategory.PERSONALIZATION, "Home Screen Widgets", "Animated Broom, Status Pill & Clock widgets", Icons.Outlined.Widgets),
        FeatureEntry("desk_clock", "feature/deskclock", ToolCategory.PERSONALIZATION, "AOD & Desk Clock", "OLED burn-in safe StandBy landscape clock", Icons.Outlined.AccessTime),

        // APPLICATION
        FeatureEntry("permissions", "feature/permissions", ToolCategory.APPLICATION, "Permissions Centre", "Manage & troubleshoot granted access", Icons.Outlined.VerifiedUser),
        FeatureEntry("settings", "feature/settings", ToolCategory.APPLICATION, "Settings", "Module toggles, backup & update checker", Icons.Outlined.Settings),
        FeatureEntry("about", "feature/about", ToolCategory.APPLICATION, "About BansilCare", "Version, signing verification & privacy policy", Icons.Outlined.Info)
    )

    fun groupedByCategory(): Map<ToolCategory, List<FeatureEntry>> =
        entries.groupBy { it.category }
}
