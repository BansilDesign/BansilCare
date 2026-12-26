package `in`.bansil.care.core.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector

enum class ToolCategory(val title: String) {
    DEVICE_CARE("DEVICE CARE"),
    BATTERY("BATTERY"),
    DIGITAL_WELLBEING("DIGITAL WELLBEING"),
    ADVANCED_DIAGNOSTICS("ADVANCED DIAGNOSTICS"),
    PRIVACY("PRIVACY"),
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
 * Central data-driven feature registry organized per Phase 2.2 Part 3 specification.
 */
object FeatureRegistry {
    val entries: List<FeatureEntry> = listOf(
        // 1–4. DEVICE CARE
        FeatureEntry("ram_optimizer", "feature/ram_optimizer", ToolCategory.DEVICE_CARE, "Optimize Memory", "Clean memory, Max Optimization & before/after audit", Icons.Outlined.Bolt),
        FeatureEntry("cache_cleaner", "feature/cache_cleaner", ToolCategory.DEVICE_CARE, "Cache Cleaner", "Scan & clean accessible application cache", Icons.Outlined.DeleteSweep),
        FeatureEntry("storage_cleaner", "feature/storage", ToolCategory.DEVICE_CARE, "Storage Cleaner", "Internal, SD & USB large files, APKs & duplicates", Icons.Outlined.CleaningServices),
        FeatureEntry("phone_checkup", "feature/checkup", ToolCategory.DEVICE_CARE, "Phone Checkup", "20-point automatic & interactive hardware diagnostics", Icons.Outlined.FactCheck),

        // 5–6. BATTERY
        FeatureEntry("battery_health", "feature/battery", ToolCategory.BATTERY, "Battery Health", "Long-term cell condition, capacity, cycles & chemistry", Icons.Outlined.BatteryChargingFull),
        FeatureEntry("charging_monitor", "feature/charging", ToolCategory.BATTERY, "Charging Monitor", "Live wattage, mA current, ETA & floating bar", Icons.Outlined.ElectricalServices),
        FeatureEntry("deep_sleep", "feature/deepsleep", ToolCategory.BATTERY, "Deep Sleep Manager", "Restrict background battery drain", Icons.Outlined.Bedtime),

        // 7–8. DIGITAL WELLBEING
        FeatureEntry("screen_time", "feature/screentime", ToolCategory.DIGITAL_WELLBEING, "Screen Time", "Daily usage, app icons, unlocks & Desk Clock filter", Icons.Outlined.HourglassBottom),
        FeatureEntry("scroll_sense", "feature/scrollsense", ToolCategory.DIGITAL_WELLBEING, "ScrollSense", "Short-form video scroll tracker, mood & gentle breaks", Icons.Outlined.SwipeVertical),
        FeatureEntry("app_timers", "feature/timers", ToolCategory.DIGITAL_WELLBEING, "App Timers", "Daily usage limits per application", Icons.Outlined.Timer),

        // 9. ADVANCED DIAGNOSTICS
        FeatureEntry("diagnostics", "feature/diagnostics", ToolCategory.ADVANCED_DIAGNOSTICS, "System Diagnostics", "SoC specs, CPU core clocks, OS & sensor audit", Icons.Outlined.MonitorHeart),
        FeatureEntry("ram_monitor", "feature/ram", ToolCategory.ADVANCED_DIAGNOSTICS, "RAM Monitor", "Kernel memory allocation & low-RAM thresholds", Icons.Outlined.Memory),

        // PRIVACY
        FeatureEntry("applock", "feature/applock", ToolCategory.PRIVACY, "AppLock", "PIN, Pattern & Biometric app protection", Icons.Outlined.Lock),
        FeatureEntry("privacy_vault", "feature/vault", ToolCategory.PRIVACY, "Privacy Vault", "Keystore-encrypted media & file safe", Icons.Outlined.EnhancedEncryption),
        FeatureEntry("app_privacy", "feature/app_privacy", ToolCategory.PRIVACY, "App Privacy", "Audit camera, mic & location permissions", Icons.Outlined.AdminPanelSettings),

        // SMART TOOLS
        FeatureEntry("internet_speed", "feature/speed", ToolCategory.SMART_TOOLS, "Internet Speed", "Shared live KB/s & MB/s network throughput", Icons.Outlined.Speed),
        FeatureEntry("tap_to_share", "feature/share", ToolCategory.SMART_TOOLS, "Tap-to-Share", "Offline peer-to-peer local file transfer", Icons.Outlined.Share),

        // GESTURES
        FeatureEntry("gesture_centre", "feature/gestures", ToolCategory.GESTURES, "Gesture Control Centre", "Pocket-safe shake flashlight & motion actions", Icons.Outlined.Vibration),

        // PERSONALIZATION
        FeatureEntry("widgets", "feature/widgets", ToolCategory.PERSONALIZATION, "Home Screen Widgets", "Animated Broom, Status Pill & Clock widgets", Icons.Outlined.Widgets),
        FeatureEntry("desk_clock", "feature/deskclock", ToolCategory.PERSONALIZATION, "AOD & Desk Clock", "OLED burn-in safe StandBy landscape clock", Icons.Outlined.AccessTime),

        // 10. APPLICATION (Permission Centre & Restart Protection)
        FeatureEntry("permissions", "feature/permissions", ToolCategory.APPLICATION, "Permission Centre", "Manage access & OEM restricted-settings guide", Icons.Outlined.VerifiedUser),
        FeatureEntry("restart_protection", "feature/live_indicators", ToolCategory.APPLICATION, "Background & Restart Protection", "Live notifications, floating bars & reboot recovery", Icons.Outlined.SyncLock),
        FeatureEntry("settings", "feature/settings", ToolCategory.APPLICATION, "Settings", "Module toggles, backup & update checker", Icons.Outlined.Settings),
        FeatureEntry("about", "feature/about", ToolCategory.APPLICATION, "About BansilCare", "Version, signing verification & privacy policy", Icons.Outlined.Info)
    )

    fun groupedByCategory(): Map<ToolCategory, List<FeatureEntry>> =
        entries.groupBy { it.category }
}
