package `in`.bansil.care.features.internet

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Wifi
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
import `in`.bansil.care.features.livemonitor.LiveIndicatorConfig
import `in`.bansil.care.features.livemonitor.LiveMonitorController
import `in`.bansil.care.features.livemonitor.LiveMonitorPreferencesRepository
import `in`.bansil.care.features.livemonitor.SpeedSamplingInterval
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun InternetSpeedScreen(
    onOpenLiveIndicators: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val meter = remember { InternetSpeedMeter(context) }
    val prefsRepo = remember { LiveMonitorPreferencesRepository(context) }
    val config by prefsRepo.configFlow.collectAsState(initial = LiveIndicatorConfig())

    var sample by remember { mutableStateOf(NetworkSpeedSample(0L, 0L, "Checking...", false)) }

    // Strictly obeys persisted Enabled, Paused, and SamplingInterval states across navigation & restarts
    LaunchedEffect(config.internetSpeedEnabled, config.internetSpeedPaused, config.speedSamplingInterval) {
        if (!config.internetSpeedEnabled) {
            sample = sample.copy(downloadBytesPerSec = 0L, uploadBytesPerSec = 0L, networkType = "Monitoring OFF")
            return@LaunchedEffect
        }
        if (config.internetSpeedPaused) {
            sample = sample.copy(downloadBytesPerSec = 0L, uploadBytesPerSec = 0L, networkType = "Paused by user")
            return@LaunchedEffect
        }

        val intervalMs = config.speedSamplingInterval.intervalMs
        meter.resetBaseline()
        delay(intervalMs)
        while (config.internetSpeedEnabled && !config.internetSpeedPaused) {
            sample = meter.sampleSpeed()
            delay(intervalMs)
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
                checked = config.internetSpeedEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        prefsRepo.update { it.copy(internetSpeedEnabled = enabled) }
                        LiveMonitorController.syncServiceState(context, config.copy(internetSpeedEnabled = enabled))
                    }
                },
                colors = SwitchDefaults.colors(checkedTrackColor = BansilColors.PrimaryYellow)
            )
        }

        // Network Status & Dedicated Pause/Resume Control
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
                ) {
                    Icon(Icons.Outlined.Wifi, contentDescription = null, tint = BansilColors.PrimaryYellow)
                    Column {
                        Text(sample.networkType, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = when {
                                !config.internetSpeedEnabled -> "Turn ON switch above to start monitoring"
                                config.internetSpeedPaused -> "Sampling suspended • Interval: ${config.speedSamplingInterval.label}"
                                else -> "Active (${config.speedSamplingInterval.detail})"
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                if (config.internetSpeedEnabled) {
                    FilledTonalButton(
                        onClick = {
                            scope.launch {
                                prefsRepo.update { it.copy(internetSpeedPaused = !it.internetSpeedPaused) }
                            }
                        },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (config.internetSpeedPaused) BansilColors.PrimaryYellow else BansilColors.SecondarySurface,
                            contentColor = if (config.internetSpeedPaused) BansilColors.PrimaryBackground else BansilColors.PrimaryYellow
                        ),
                        shape = BansilTokens.ShapePill
                    ) {
                        Icon(
                            imageVector = if (config.internetSpeedPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (config.internetSpeedPaused) "Resume" else "Pause",
                            fontWeight = FontWeight.Bold
                        )
                    }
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

        // Persisted Sampling Interval Selector (Live, 1s, 3s, 5s, 10s)
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
                Text("SAMPLING INTERVAL (SAVED)", style = MaterialTheme.typography.labelMedium, color = BansilColors.PrimaryYellow)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)
                ) {
                    SpeedSamplingInterval.entries.forEach { interval ->
                        FilterChip(
                            selected = config.speedSamplingInterval == interval,
                            onClick = {
                                scope.launch {
prefsRepo.update { it.copy(speedSamplingInterval = interval) }
}
},
label = { Text(interval.label) },
colors = FilterChipDefaults.filterChipColors(
selectedContainerColor = BansilColors.PrimaryYellow,
selectedLabelColor = BansilColors.PrimaryBackground,
containerColor = BansilColors.SecondarySurface,
labelColor = BansilColors.PrimaryText
)
)
}
}
Text(
text = "Live mode samples TrafficStats every 500ms while on screen; background notification updates at 1.5s to preserve battery.",
style = MaterialTheme.typography.bodyMedium
)
}
}
OutlinedButton(
onClick = onOpenLiveIndicators,
modifier = Modifier.fillMaxWidth(),
shape = BansilTokens.ShapeButton
) {
Text(
text = "Configure Live Notification, Restart Protection & Overlay",
color = BansilColors.PrimaryYellow
)
}
}
}