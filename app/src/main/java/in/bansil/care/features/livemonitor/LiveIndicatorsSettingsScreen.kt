package `in`.bansil.care.features.livemonitor

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import `in`.bansil.care.core.design.BansilColors
import `in`.bansil.care.core.design.BansilTokens
import `in`.bansil.care.core.design.components.LiquidGlassCard
import `in`.bansil.care.features.scrollsense.ScrollSenseAccessibilityService
import `in`.bansil.care.features.scrollsense.ScrollSenseConfig
import `in`.bansil.care.features.scrollsense.ScrollSenseRepository
import kotlinx.coroutines.launch

@Composable
fun LiveIndicatorsSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { LiveMonitorPreferencesRepository(context) }
    val config by repo.configFlow.collectAsState(initial = LiveIndicatorConfig())

    val scrollRepo = remember { ScrollSenseRepository(context) }
    val scrollConfig by scrollRepo.configFlow.collectAsState(initial = ScrollSenseConfig())
    val isScrollServiceConnected by ScrollSenseAccessibilityService.isServiceConnected.collectAsState()
    val isServiceActuallyRunning by LiveMonitorController.isServiceRunning.collectAsState()

    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }
    var hasOverlayPermission by remember { mutableStateOf(LiveMonitorController.canDrawOverlays(context)) }
    var permissionNotice by remember { mutableStateOf<String?>(null) }
    var recoveryFeedback by remember { mutableStateOf<String?>(null) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (!granted) {
            permissionNotice = "Notification permission denied. Enable notifications in system settings to view persistent indicators."
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasOverlayPermission = LiveMonitorController.canDrawOverlays(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasNotificationPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
        if (config.floatingIndicatorEnabled && !hasOverlayPermission) {
            scope.launch {
                repo.update { it.copy(floatingIndicatorEnabled = false) }
            }
        }
    }

    fun applyConfigChange(transform: (LiveIndicatorConfig) -> LiveIndicatorConfig) {
        scope.launch {
            repo.update(transform)
            val updated = transform(config)
            LiveMonitorController.syncServiceState(context, updated)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BansilColors.PrimaryBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = BansilTokens.SpaceMD, vertical = BansilTokens.SpaceSM),
        verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceMD)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = BansilColors.PrimaryText
                )
            }
            Text("Background & Restart Protection", style = MaterialTheme.typography.titleLarge)
        }

        permissionNotice?.let { msg ->
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), borderColor = BansilColors.PrimaryYellow) {
                Text(text = msg, style = MaterialTheme.typography.bodyMedium, color = BansilColors.PrimaryYellow)
            }
        }

        // 1. LIVE MONITORING
        SectionLabel("LIVE MONITORING")
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)) {
                ToggleRow(
                    title = "Internet Speed Indicator",
                    subtitle = "Live KB/s & MB/s throughput monitor",
                    checked = config.internetSpeedEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        applyConfigChange { it.copy(internetSpeedEnabled = enabled) }
                    }
                )
                HorizontalDivider(color = BansilColors.Border)
                ToggleRow(
                    title = "Charging & Battery Monitor",
                    subtitle = "Live %, status, wattage, voltage & temperature",
                    checked = config.chargingMonitorEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        applyConfigChange {
                            it.copy(chargingMonitorEnabled = enabled, startedByChargerEvent = false)
                        }
                    }
                )
                HorizontalDivider(color = BansilColors.Border)
                ToggleRow(
                    title = "Auto-Start on Charger Connect",
                    subtitle = "Starts charging monitor on plug-in and stops on unplug",
                    checked = config.autoStartOnCharger,
                    onCheckedChange = { autoStart ->
                        applyConfigChange { it.copy(autoStartOnCharger = autoStart) }
                    }
                )
            }
        }

        // 2. DISPLAY OPTIONS
        SectionLabel("DISPLAY OPTIONS")
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)) {
                ToggleRow(
                    title = "Persistent Notification",
                    subtitle = "Compact status-shade readout without duplicate alerts",
                    checked = config.persistentNotificationEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        applyConfigChange { it.copy(persistentNotificationEnabled = enabled) }
                    }
                )
                HorizontalDivider(color = BansilColors.Border)
                ToggleRow(
                    title = "Floating Indicator",
                    subtitle = if (hasOverlayPermission) "Draggable on-screen pill with quick close" else "Requires Display Over Other Apps permission",
                    checked = config.floatingIndicatorEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && !LiveMonitorController.canDrawOverlays(context)) {
                            val overlayIntent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            runCatching { context.startActivity(overlayIntent) }
                            permissionNotice = "Grant 'Display over other apps' for BansilCare, then toggle Floating Indicator ON."
                        } else {
                            applyConfigChange { it.copy(floatingIndicatorEnabled = enabled) }
                        }
                    }
                )
            }
        }

        // 3. CENTRAL RESTART PROTECTION & RECOVERY
        SectionLabel("RESTART PROTECTION & RECOVERY")
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
Text("Live Monitor Service Status", style = MaterialTheme.typography.titleMedium)
Text(
text = if (isServiceActuallyRunning) "RUNNING" else "STOPPED",
style = MaterialTheme.typography.labelMedium,
color = if (isServiceActuallyRunning) BansilColors.PrimaryYellow else BansilColors.SecondaryText,
fontWeight = FontWeight.Bold
)
}
HorizontalDivider(color = BansilColors.Border)
Row(
modifier = Modifier.fillMaxWidth(),
horizontalArrangement = Arrangement.SpaceBetween,
verticalAlignment = Alignment.CenterVertically
) {
Text("ScrollSense Accessibility Status", style = MaterialTheme.typography.titleMedium)
Text(
text = if (isScrollServiceConnected) "CONNECTED" else "DISCONNECTED",
style = MaterialTheme.typography.labelMedium,
color = if (isScrollServiceConnected) BansilColors.PrimaryYellow else BansilColors.SecondaryText,
fontWeight = FontWeight.Bold
)
}
HorizontalDivider(color = BansilColors.Border)
ToggleRow(
title = "Internet Speed Restart Protection",
subtitle = "Automatically restore speed monitor after device reboot",
checked = config.internetRestartProtection,
onCheckedChange = { enabled ->
applyConfigChange { it.copy(internetRestartProtection = enabled) }
}
)
HorizontalDivider(color = BansilColors.Border)
ToggleRow(
title = "Charging Monitor Restart Protection",
subtitle = "Automatically restore charging monitor after device reboot",
checked = config.chargingRestartProtection,
onCheckedChange = { enabled ->
applyConfigChange { it.copy(chargingRestartProtection = enabled) }
}
)
HorizontalDivider(color = BansilColors.Border)
ToggleRow(
title = "ScrollSense Restart Protection",
subtitle = "Preserve ScrollSense tracking preference across device reboots",
checked = scrollConfig.restartProtection,
onCheckedChange = { enabled ->
scope.launch {
scrollRepo.updateConfig { it.copy(restartProtection = enabled) }
}
}
)
Button(
onClick = {
val result = LiveMonitorController.recoverAndRestartService(context, config)
recoveryFeedback = result.message
},
modifier = Modifier.fillMaxWidth(),
colors = ButtonDefaults.buttonColors(
containerColor = BansilColors.SecondarySurface,
contentColor = BansilColors.PrimaryYellow
),
shape = BansilTokens.ShapeButton
) {
Text("Restart Monitoring", fontWeight = FontWeight.Bold)
}
recoveryFeedback?.let {
Text(text = it, style = MaterialTheme.typography.bodyMedium, color = BansilColors.PrimaryYellow)
}
}
}
// 4. INTERNET SPEED FORMAT
SectionLabel("INTERNET SPEED FORMAT")
LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
SpeedDisplayFormat.entries.forEach { format ->
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically
) {
RadioButton(
selected = config.speedFormat == format,
onClick = { applyConfigChange { it.copy(speedFormat = format) } },
colors = RadioButtonDefaults.colors(selectedColor = BansilColors.PrimaryYellow)
)
Spacer(Modifier.width(BansilTokens.SpaceXS))
Text(text = format.label, style = MaterialTheme.typography.titleMedium)
}
}
}
}
// 5. CHARGING INFORMATION
SectionLabel("CHARGING INFORMATION")
LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)) {
ToggleRow(
title = "Battery Percentage",
subtitle = "Show exact charge level (%)",
checked = config.showBatteryPercentage,
onCheckedChange = { v -> applyConfigChange { it.copy(showBatteryPercentage = v) } }
)
HorizontalDivider(color = BansilColors.Border)
ToggleRow(
title = "Charging Power",
subtitle = "Show watts (W) when voltage & current sensors report",
checked = config.showChargingPower,
onCheckedChange = { v -> applyConfigChange { it.copy(showChargingPower = v) } }
)
HorizontalDivider(color = BansilColors.Border)
ToggleRow(
title = "Voltage & Current",
subtitle = "Show normalized V and mA readings",
checked = config.showVoltageAndCurrent,
onCheckedChange = { v -> applyConfigChange { it.copy(showVoltageAndCurrent = v) } }
)
HorizontalDivider(color = BansilColors.Border)
ToggleRow(
title = "Temperature",
subtitle = "Show battery thermal reading (°C)",
checked = config.showTemperature,
onCheckedChange = { v -> applyConfigChange { it.copy(showTemperature = v) } }
)
HorizontalDivider(color = BansilColors.Border)
ToggleRow(
title = "Estimated Time to Full",
subtitle = "Displayed only when Android BatteryManager reports a valid estimate",
checked = config.showEstimatedTimeToFull,
onCheckedChange = { v -> applyConfigChange { it.copy(showEstimatedTimeToFull = v) } }
)
}
}
// Android OS Limitation Transparency Note
LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
Row(
verticalAlignment = Alignment.Top,
horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
) {
Icon(Icons.Outlined.Info, contentDescription = null, tint = BansilColors.PrimaryYellow)
Text(
text = "Android OS Restriction: Third-party apps cannot inject custom live text beside the system Wi-Fi or battery icons. BansilCare uses persistent notifications and an optional user-authorized floating overlay instead.",
style = MaterialTheme.typography.bodyMedium
)
}
}
Spacer(modifier = Modifier.height(84.dp))
}
}
@Composable
private fun SectionLabel(text: String) {
Text(
text = text,
style = MaterialTheme.typography.labelMedium,
color = BansilColors.PrimaryYellow,
fontWeight = FontWeight.Bold
)
}
@Composable
private fun ToggleRow(
title: String,
subtitle: String,
checked: Boolean,
onCheckedChange: (Boolean) -> Unit
) {
Row(
modifier = Modifier.fillMaxWidth(),
horizontalArrangement = Arrangement.SpaceBetween,
verticalAlignment = Alignment.CenterVertically
) {
Column(modifier = Modifier.weight(1f).padding(end = BansilTokens.SpaceSM)) {
Text(text = title, style = MaterialTheme.typography.titleMedium)
Text(text = subtitle, style = MaterialTheme.typography.bodyMedium)
}
Switch(
checked = checked,
onCheckedChange = onCheckedChange,
colors = SwitchDefaults.colors(checkedTrackColor = BansilColors.PrimaryYellow)
)
}
}