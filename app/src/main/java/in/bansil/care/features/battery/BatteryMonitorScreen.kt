package `in`.bansil.care.features.battery

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.SettingsApplications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.bansil.care.core.design.BansilColors
import `in`.bansil.care.core.design.BansilTokens
import `in`.bansil.care.core.design.components.CircularHealthGauge
import `in`.bansil.care.core.design.components.LiquidGlassCard
import `in`.bansil.care.features.livemonitor.LiveIndicatorConfig
import `in`.bansil.care.features.livemonitor.LiveMonitorController
import `in`.bansil.care.features.livemonitor.LiveMonitorPreferencesRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun BatteryMonitorScreen(
    isChargingFocusMode: Boolean = false,
    onOpenLiveIndicators: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val provider = remember { BatteryTelemetryProvider(context) }
    val prefsRepo = remember { LiveMonitorPreferencesRepository(context) }
    val config by prefsRepo.configFlow.collectAsState(initial = LiveIndicatorConfig())

    var snapshot by remember { mutableStateOf(provider.capture()) }
    var chargeLimitTarget by remember { mutableIntStateOf(80) }
    var limitAlertEnabled by remember { mutableStateOf(true) }
    var chargingSecondsElapsed by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            snapshot = provider.capture()
            if (snapshot.isCharging) chargingSecondsElapsed += 2 else chargingSecondsElapsed = 0
            delay(2000L)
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
            Text(
                text = if (isChargingFocusMode) "Charging Monitor" else "Battery Monitor",
                style = MaterialTheme.typography.titleLarge
            )
        }

        // Primary Charging Gauge
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
            ) {
                CircularHealthGauge(
                    progress = snapshot.percentage / 100f,
                    primaryValueText = "${snapshot.percentage}%",
                    subtitleText = snapshot.statusLabel,
                    diameter = 172.dp
                )
                Text(
                    text = "${snapshot.pluggedSource} • Health: ${snapshot.healthLabel}",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (snapshot.isCharging && chargingSecondsElapsed > 0) {
                    val mins = chargingSecondsElapsed / 60
                    val secs = chargingSecondsElapsed % 60
                    Text(
                        text = "Session Duration: ${mins}m ${secs}s",
                        style = MaterialTheme.typography.labelMedium,
                        color = BansilColors.SecondaryText
                    )
                }
                snapshot.estimatedMinutesToFull?.let { mins ->
                    val hrs = mins / 60
                    val remMins = mins % 60
                    val formatted = if (hrs > 0) "${hrs}h ${remMins}m to full" else "${remMins}m to full"
                    Text(
                        text = "Estimated $formatted",
                        style = MaterialTheme.typography.labelMedium,
                        color = BansilColors.PrimaryYellow
                    )
                }
            }
        }

        // Live Electrical Telemetry Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
        ) {
            ElectricalMetricBox(
                label = "Current",
                value = "${if (snapshot.currentMilliamps > 0) "+" else ""}${snapshot.currentMilliamps} mA",
                modifier = Modifier.weight(1f)
            )
            ElectricalMetricBox(
                label = "Power",
                value = String.format(Locale.US, "%.1f W", snapshot.powerWatts),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
        ) {
            ElectricalMetricBox(
                label = "Temperature",
                value = String.format(Locale.US, "%.1f °C", snapshot.temperatureCelsius),
                modifier = Modifier.weight(1f)
            )
            ElectricalMetricBox(
                label = "Voltage",
                value = String.format(Locale.US, "%.2f V", snapshot.voltageVolts),
                modifier = Modifier.weight(1f)
            )
        }

        // Direct Charging Monitor Quick Toggles (Part 5.3)
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
                Text("CHARGING MONITOR CONTROLS", style = MaterialTheme.typography.labelMedium, color = BansilColors.PrimaryYellow)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Charging Notification Monitor", style = MaterialTheme.typography.titleMedium)
                    Switch(
                        checked = config.chargingMonitorEnabled,
                        onCheckedChange = { enabled ->
                            scope.launch {
                                prefsRepo.update { it.copy(chargingMonitorEnabled = enabled, startedByChargerEvent = false) }
                                LiveMonitorController.syncServiceState(context, config.copy(chargingMonitorEnabled = enabled))
                            }
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = BansilColors.PrimaryYellow)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Auto-Activate on Charger Connect", style = MaterialTheme.typography.titleMedium)
                    Switch(
                        checked = config.autoStartOnCharger,
                        onCheckedChange = { autoStart ->
                            scope.launch {
                                prefsRepo.update { it.copy(autoStartOnCharger = autoStart) }
                            }
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = BansilColors.PrimaryYellow)
                    )
                }
            }
        }

        // 80% Charging Protection Alert Card
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = if (limitAlertEnabled && snapshot.isCharging && snapshot.percentage >= chargeLimitTarget)
                BansilColors.PrimaryYellow else BansilColors.Border
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Bolt, contentDescription = null, tint = BansilColors.PrimaryYellow)
                        Spacer(Modifier.width(BansilTokens.SpaceXS))
                        Text("Charge Limit Alert ($chargeLimitTarget%)", style = MaterialTheme.typography.titleMedium)
                    }
                    Switch(
                        checked = limitAlertEnabled,
                        onCheckedChange = { limitAlertEnabled = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = BansilColors.PrimaryYellow)
                    )
                }
                if (limitAlertEnabled) {
                    Slider(
value = chargeLimitTarget.toFloat(),
onValueChange = { chargeLimitTarget = it.toInt() },
valueRange = 70f..95f,
steps = 4,
colors = SliderDefaults.colors(
thumbColor = BansilColors.PrimaryYellow,
activeTrackColor = BansilColors.PrimaryYellow
)
)
}
Text(
text = "Notifies you to unplug at $chargeLimitTarget% to reduce Li-ion cell wear. Third-party apps cannot physically cut charging current without OEM hardware support.",
style = MaterialTheme.typography.bodyMedium
)
}
}
// Native System Battery Shortcuts
LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
Text("SYSTEM POWER CONTROLS", style = MaterialTheme.typography.labelMedium, color = BansilColors.PrimaryYellow)
OutlinedButton(
onClick = {
runCatching { context.startActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)) }
},
modifier = Modifier.fillMaxWidth(),
shape = BansilTokens.ShapeButton
) {
Icon(Icons.Outlined.BatterySaver, contentDescription = null, tint = BansilColors.PrimaryYellow)
Spacer(Modifier.width(BansilTokens.SpaceXS))
Text("Open Android Battery Saver", color = BansilColors.PrimaryText)
}
OutlinedButton(
onClick = {
runCatching { context.startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) }
},
modifier = Modifier.fillMaxWidth(),
shape = BansilTokens.ShapeButton
) {
Icon(Icons.Outlined.SettingsApplications, contentDescription = null, tint = BansilColors.PrimaryYellow)
Spacer(Modifier.width(BansilTokens.SpaceXS))
Text("Per-App Battery Usage & Deep Sleep", color = BansilColors.PrimaryText)
}
OutlinedButton(
onClick = onOpenLiveIndicators,
modifier = Modifier.fillMaxWidth(),
shape = BansilTokens.ShapeButton
) {
Text(
text = "Configure Live Notification & Floating Bar",
color = BansilColors.PrimaryYellow
)
}
}
}
Spacer(modifier = Modifier.height(84.dp))
}
}
@Composable
private fun ElectricalMetricBox(label: String, value: String, modifier: Modifier = Modifier) {
LiquidGlassCard(modifier = modifier) {
Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXXS)) {
Text(text = label, style = MaterialTheme.typography.labelMedium)
Text(
text = value,
style = MaterialTheme.typography.titleLarge,
color = BansilColors.PrimaryYellow,
fontWeight = FontWeight.Bold
)
}
}
}