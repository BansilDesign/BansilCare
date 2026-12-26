package `in`.bansil.care.features.battery

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.bansil.care.core.design.BansilColors
import `in`.bansil.care.core.design.BansilTokens
import `in`.bansil.care.core.design.components.LiquidGlassCard
import java.util.Locale

@Composable
fun BatteryHealthScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val provider = remember { BatteryTelemetryProvider(context) }
    val snapshot = remember { provider.capture() }

    val bm = remember { context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager }
    val rawIntent = remember { context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }

    // Charge counter in microampere-hours (uAh) -> mAh when supported by kernel
    val chargeCounterUah = remember { bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) }
    val estimatedFullMah = remember(chargeCounterUah, snapshot.percentage) {
        if (chargeCounterUah > 0 && snapshot.percentage in 5..100) {
            val currentMah = chargeCounterUah / 1000
            ((currentMah * 100f) / snapshot.percentage).toInt()
        } else null
    }

    val cycleCount = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val cycles = rawIntent?.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1) ?: -1
            if (cycles >= 0) "$cycles cycles" else "Not exposed by OEM kernel"
        } else {
            "Requires Android 14+ & OEM support"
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
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = BansilColors.PrimaryText)
            }
            Text("Battery Health", style = MaterialTheme.typography.titleLarge)
        }

        // Long-Term Condition Hero Card
        LiquidGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = BansilTokens.SpaceLG) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceMD)
            ) {
                Icon(
                    imageVector = Icons.Outlined.BatteryChargingFull,
                    contentDescription = null,
                    tint = BansilColors.PrimaryYellow,
                    modifier = Modifier.size(44.dp)
                )
                Column {
                    Text("CELL HEALTH CONDITION", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = snapshot.healthLabel,
                        style = MaterialTheme.typography.headlineLarge,
                        color = BansilColors.PrimaryYellow,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Android BatteryManager diagnostic state",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        // Technical Specifications Card
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)) {
                HealthSpecRow(
                    label = "Estimated Full Capacity",
                    value = estimatedFullMah?.let { "~$it mAh (calculated)" } ?: "Unavailable on this device"
                )
                HorizontalDivider(color = BansilColors.Border)
                HealthSpecRow(label = "Charge Cycle Count", value = cycleCount)
                HorizontalDivider(color = BansilColors.Border)
                HealthSpecRow(label = "Battery Chemistry", value = snapshot.technology)
                HorizontalDivider(color = BansilColors.Border)
                HealthSpecRow(
                    label = "Cell Temperature",
                    value = if (snapshot.temperatureCelsius > 0f) String.format(Locale.US, "%.1f °C", snapshot.temperatureCelsius) else "Unavailable"
                )
                HorizontalDivider(color = BansilColors.Border)
                HealthSpecRow(
                    label = "Cell Voltage",
                    value = if (snapshot.voltageVolts > 0f) String.format(Locale.US, "%.2f V", snapshot.voltageVolts) else "Unavailable"
                )
                HorizontalDivider(color = BansilColors.Border)
                HealthSpecRow(label = "Current Charge State", value = "${snapshot.percentage}% (${snapshot.statusLabel})")
            }
        }

        // Battery Care Recommendations
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("BATTERY LONGEVITY GUIDANCE", style = MaterialTheme.typography.labelMedium, color = BansilColors.PrimaryYellow)
                Text("• Keep daily charging between 20% and 80% when possible to minimize lithium-ion cathode wear.", style = MaterialTheme.typography.bodyMedium)
                Text("• Avoid sustained charging when battery temperature exceeds 40 °C.", style = MaterialTheme.typography.bodyMedium)
                Text("• Estimated capacity is derived from kernel charge-counter telemetry and may vary across charge cycles.", style = MaterialTheme.typography.bodyMedium)
            }
        }

        Spacer(modifier = Modifier.height(84.dp))
    }
}

@Composable
private fun HealthSpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}