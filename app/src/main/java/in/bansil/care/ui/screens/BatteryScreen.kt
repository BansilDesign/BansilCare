package `in`.bansil.care.ui.screens

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.bansil.care.data.CarePrefs
import `in`.bansil.care.services.CareMonitorService
import `in`.bansil.care.ui.components.PillActionCard
import `in`.bansil.care.ui.components.PillToggleCard
import `in`.bansil.care.ui.theme.*
import kotlin.math.abs

@Composable
fun BatteryScreen(prefs: CarePrefs) {
    val context = LocalContext.current
    var chargingMon by remember { mutableStateOf(prefs.chargingMonitorEnabled) }
    var silentCutoff by remember { mutableStateOf(prefs.silentCutoffEnabled) }
    var cutoffPct by remember { mutableFloatStateOf(prefs.cutoffPercentage.toFloat()) }
    var speedMeter by remember { mutableStateOf(prefs.speedMeterEnabled) }
    var shakeFlash by remember { mutableStateOf(prefs.shakeFlashlightEnabled) }
    var twistCam by remember { mutableStateOf(prefs.twistCameraEnabled) }

    val batteryStats = remember { readLiveBattery(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Battery, Power & Tools", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)

        // Live Battery & Charging Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CardSurface,
            border = BorderStroke(1.dp, CardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "${batteryStats.level}% • ${batteryStats.statusText}",
                    color = WarmGold,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Power: ${batteryStats.watts}W (${batteryStats.currentMa} mA) • Temp: ${batteryStats.tempC}°C",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            }
        }

        PillToggleCard(
            icon = Icons.Rounded.Bolt,
            title = "Live Charging Power in Status Bar",
            subtitle = "Shows Watts (W) & time to full when plugged in",
            checked = chargingMon,
            onCheckedChange = {
                chargingMon = it
                prefs.chargingMonitorEnabled = it
                CareMonitorService.syncServiceState(context)
            }
        )

        // Silent 80% Night Cutoff Card
        PillToggleCard(
            icon = Icons.Rounded.NightlightRound,
            title = "Silent ${cutoffPct.toInt()}% Charging Cutoff",
            subtitle = "Stops charging silently via OEM limit or Smart Plug",
            checked = silentCutoff,
            onCheckedChange = {
                silentCutoff = it
                prefs.silentCutoffEnabled = it
            }
        )

        if (silentCutoff) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Target Stop Level: ${cutoffPct.toInt()}%", color = TextPrimary, fontSize = 14.sp)
                    Slider(
                        value = cutoffPct,
                        onValueChange = {
                            cutoffPct = it
                            prefs.cutoffPercentage = it.toInt()
                        },
                        valueRange = 70f..95f,
                        colors = SliderDefaults.colors(thumbColor = WarmGold, activeTrackColor = WarmGold)
                    )
                    Button(
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = WarmGold)
                    ) {
                        Text("Open OEM 80% Battery Protection", color = OledBlack, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        PillActionCard(
            icon = Icons.Rounded.Bedtime,
            title = "App Deep Sleep Queue",
            subtitle = "Hibernate background battery-draining apps",
            onClick = {
                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        )

        Text("Live Speed & Motion Gestures", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)

        PillToggleCard(
            icon = Icons.Rounded.Speed,
            title = "Live Internet Speed Meter",
            subtitle = "Status bar KB/s & MB/s (pauses when screen off)",
            checked = speedMeter,
            onCheckedChange = {
                speedMeter = it
                prefs.speedMeterEnabled = it
                CareMonitorService.syncServiceState(context)
            }
        )

        PillToggleCard(
            icon = Icons.Rounded.FlashlightOn,
            title = "Shake Twice for Flashlight",
            subtitle = "Chop gesture with pocket-detection safety",
            checked = shakeFlash,
            onCheckedChange = {
                shakeFlash = it
                prefs.shakeFlashlightEnabled = it
                CareMonitorService.syncServiceState(context)
            }
        )

        PillToggleCard(
            icon = Icons.Rounded.CameraAlt,
            title = "Twist / Wave to Open Camera",
            subtitle = "Quick wrist twist or wave gesture",
            checked = twistCam,
            onCheckedChange = {
                twistCam = it
                prefs.twistCameraEnabled = it
                CareMonitorService.syncServiceState(context)
            }
        )

        Spacer(modifier = Modifier.height(80.dp))
    }
}

private data class LiveBatteryData(
    val level: Int,
    val statusText: String,
    val watts: String,
    val currentMa: Int,
    val tempC: String
)

private fun readLiveBattery(context: Context): LiveBatteryData {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 80) ?: 80
    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 4000) ?: 4000
    val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 320) ?: 320

    val rawCurrent = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
    val currentMa = if (abs(rawCurrent) > 10000) abs(rawCurrent) / 1000 else abs(rawCurrent)
    val watts = String.format("%.1f", (voltageMv / 1000.0) * (currentMa / 1000.0))

    return LiveBatteryData(
        level = level,
        statusText = if (isCharging) "Charging" else "Discharging",
        watts = watts,
        currentMa = currentMa,
        tempC = String.format("%.1f", tempTenths / 10.0)
    )
}
