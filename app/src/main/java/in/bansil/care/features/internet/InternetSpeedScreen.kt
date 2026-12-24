package `in`.bansil.care.features.internet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import `in`.bansil.care.core.design.BansilColors
import `in`.bansil.care.core.design.BansilTokens
import `in`.bansil.care.core.design.components.LiquidGlassCard
import kotlinx.coroutines.delay

@Composable
fun InternetSpeedScreen(
    onOpenLiveIndicators: () -> Unit,
    onBack: () -> Unit
) {

    val context = LocalContext.current
    val meter = remember { InternetSpeedMeter(context) }

    var isMeterEnabled by remember { mutableStateOf(true) }
    var isScreenActive by remember { mutableStateOf(true) }
    var intervalMs by remember { mutableLongStateOf(1000L) }
    var sample by remember { mutableStateOf(NetworkSpeedSample(0L, 0L, "Checking...", false)) }

    // Auto-pause polling when app goes to background / screen turns off
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isScreenActive = true
        meter.resetBaseline()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        isScreenActive = false
    }

    LaunchedEffect(isMeterEnabled, isScreenActive, intervalMs) {
        if (isMeterEnabled && isScreenActive) {
            meter.resetBaseline()
            delay(intervalMs)
            while (isMeterEnabled && isScreenActive) {
                sample = meter.sampleSpeed()
                delay(intervalMs)
            }
        } else {
            sample = sample.copy(downloadBytesPerSec = 0L, uploadBytesPerSec = 0L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BansilColors.PrimaryBackground)
            .statusBarsPadding()
            .padding(horizontal = BansilTokens.SpaceMD, vertical = BansilTokens.SpaceSM),
        verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceMD)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = BansilColors.PrimaryText
                    )
                }
                Text("Internet Speed", style = MaterialTheme.typography.titleLarge)
            }
            Switch(
                checked = isMeterEnabled,
                onCheckedChange = { isMeterEnabled = it },
                colors = SwitchDefaults.colors(checkedTrackColor = BansilColors.PrimaryYellow)
            )
        }

        // Active Network Banner
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
            ) {
                Icon(Icons.Outlined.Wifi, contentDescription = null, tint = BansilColors.PrimaryYellow)
                Column {
                    Text(sample.networkType, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (isMeterEnabled) "Live TrafficStats telemetry • Auto-pauses when screen locks" else "Speed meter paused",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        // Download & Upload Throughput Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
        ) {
            LiquidGlassCard(modifier = Modifier.weight(1f)) {
                Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.ArrowDownward, contentDescription = null, tint = BansilColors.PrimaryYellow)
                        Spacer(Modifier.width(4.dp))
                        Text("DOWNLOAD", style = MaterialTheme.typography.labelMedium)
                    }
                    Text(
                        text = InternetSpeedMeter.formatSpeed(sample.downloadBytesPerSec),
                        style = MaterialTheme.typography.headlineLarge,
                        color = BansilColors.PrimaryYellow,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            LiquidGlassCard(modifier = Modifier.weight(1f)) {
                Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.ArrowUpward, contentDescription = null, tint = BansilColors.PrimaryText)
                        Spacer(Modifier.width(4.dp))
                        Text("UPLOAD", style = MaterialTheme.typography.labelMedium)
                    }
                    Text(
                        text = InternetSpeedMeter.formatSpeed(sample.uploadBytesPerSec),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Refresh Interval Selector
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
                Text("SAMPLING INTERVAL", style = MaterialTheme.typography.labelMedium, color = BansilColors.PrimaryYellow)
                Row(horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
                    listOf(1000L to "1s (Live)", 2000L to "2s (Balanced)", 5000L to "5s (Battery Saver)").forEach { (ms, label) ->
                        FilterChip(
                            selected = intervalMs == ms,
                            onClick = { intervalMs = ms },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BansilColors.PrimaryYellow,
                                selectedLabelColor = BansilColors.PrimaryBackground
                            )
                        )
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onOpenLiveIndicators,
            modifier = Modifier.fillMaxWidth(),
            shape = BansilTokens.ShapeButton
        ) {
            Text(
                text = "Configure Live Notification & Floating Indicator",
                color = BansilColors.PrimaryYellow
            )
        }
    }
}
