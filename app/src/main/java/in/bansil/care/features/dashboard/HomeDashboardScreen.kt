package `in`.bansil.care.features.dashboard

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.bansil.care.R
import `in`.bansil.care.core.common.DeviceTelemetryProvider
import `in`.bansil.care.core.design.BansilColors
import `in`.bansil.care.core.design.BansilTokens
import `in`.bansil.care.core.design.animation.CleaningAnimationVisualizer
import `in`.bansil.care.core.design.animation.CleaningSoundEngine
import `in`.bansil.care.core.design.components.LiquidGlassCard
import `in`.bansil.care.features.livemonitor.LiveIndicatorConfig
import `in`.bansil.care.features.livemonitor.LiveMonitorPreferencesRepository
import `in`.bansil.care.features.ramoptimizer.OptimizationMode
import `in`.bansil.care.features.ramoptimizer.OptimizationProgressEvent
import `in`.bansil.care.features.ramoptimizer.RamOptimizationReport
import `in`.bansil.care.features.ramoptimizer.RamOptimizerEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

@Composable
fun HomeDashboardScreen(
    viewModel: DashboardViewModel,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snapshot by viewModel.telemetry.collectAsState()
    val optimizerEngine = remember { RamOptimizerEngine(context) }
    val prefsRepo = remember { LiveMonitorPreferencesRepository(context) }
    val config by prefsRepo.configFlow.collectAsState(initial = LiveIndicatorConfig())

    var isCleaning by remember { mutableStateOf(false) }
    var cleanProgress by remember { mutableFloatStateOf(0f) }
    var activeStep by remember { mutableStateOf("Ready to optimize memory") }
    var latestReport by remember { mutableStateOf<RamOptimizationReport?>(null) }

    LaunchedEffect(Unit) {
        viewModel.refreshTelemetry()
    }

    fun executeCleanMemory() {
        if (isCleaning) return
        scope.launch {
            isCleaning = true
            latestReport = null
            CleaningSoundEngine.playSweepCue(config.cleaningSoundEnabled, config.cleaningSoundVolume)

            optimizerEngine.runOptimization(OptimizationMode.STANDARD)
                .flowOn(Dispatchers.IO)
                .collect { event ->
                    when (event) {
                        is OptimizationProgressEvent.Running -> {
                            cleanProgress = event.progress
                            activeStep = event.activeStep
                        }
                        is OptimizationProgressEvent.Completed -> {
                            cleanProgress = 1f
                            activeStep = "Memory audit & cleanup complete"
                            latestReport = event.report
                            viewModel.refreshTelemetry()
                            isCleaning = false
                            CleaningSoundEngine.playCompletionChime(
                                config.cleaningSoundEnabled,
                                config.cleaningSoundVolume
                            )
                        }
                    }
                }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BansilColors.PrimaryBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = BansilTokens.SpaceMD, vertical = BansilTokens.SpaceSM),
        verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceMD)
    ) {
        // 1. Header with Original BansilCare Logo & Settings Access
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.bansilcare_logo_dark),
                contentDescription = "BansilCare",
                contentScale = ContentScale.Fit,
                modifier = Modifier.height(34.dp)
            )
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Settings",
                    tint = BansilColors.PrimaryText
                )
            }
        }

        // 2. Primary Memory Cleaning Card (Hero Action)
        LiquidGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = BansilTokens.SpaceLG) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
            ) {
                CleaningAnimationVisualizer(
                    isRunning = isCleaning,
                    isCompleted = latestReport != null,
                    progress = if (isCleaning || latestReport != null) cleanProgress else (snapshot.ram.usagePercent / 100f),
                    style = config.cleaningAnimationStyle,
                    animationEnabled = config.cleaningAnimationEnabled,
                    statusLabel = activeStep,
                    diameter = 148.dp
                )

                Text(
                    text = "${DeviceTelemetryProvider.formatBytes(snapshot.ram.availableBytes)} Free • ${DeviceTelemetryProvider.formatBytes(snapshot.ram.usedBytes)} Used of ${DeviceTelemetryProvider.formatBytes(snapshot.ram.totalBytes)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = BansilColors.PrimaryText
                )

                Button(
                    onClick = ::executeCleanMemory,
                    enabled = !isCleaning,
                    shape = BansilTokens.ShapeButton,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BansilColors.PrimaryYellow,
                        contentColor = BansilColors.PrimaryBackground
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(BansilTokens.ButtonHeightPrimary)
                ) {
                    Icon(Icons.Outlined.CleaningServices, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isCleaning) "CLEANING MEMORY..." else "CLEAN MEMORY",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 3. Before-and-After Result Banner
        latestReport?.let { rep ->
            val diff = rep.afterAvailableBytes - rep.beforeAvailableBytes
            val diffText = when {
                diff > 0L -> "+${DeviceTelemetryProvider.formatBytes(diff)} available RAM"
                diff < 0L -> "${DeviceTelemetryProvider.formatBytes(diff)} (OS allocation active)"
                else -> "0 B change (RAM steady)"
            }
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), borderColor = BansilColors.PrimaryYellow) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Memory Check Complete • $diffText",
                        style = MaterialTheme.typography.titleMedium,
                        color = BansilColors.PrimaryYellow
                    )
                    Text(text = rep.summaryMessage, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // 4. Compact RAM & Storage Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
        ) {
            CompactMetricCard(
                title = "RAM",
                icon = Icons.Outlined.Memory,
                percent = snapshot.ram.usagePercent,
                detail = "${DeviceTelemetryProvider.formatBytes(snapshot.ram.availableBytes)} available",
                modifier = Modifier.weight(1f)
            )
            CompactMetricCard(
                title = "Storage",
                icon = Icons.Outlined.Storage,
                percent = snapshot.storage.usagePercent,
                detail = "${DeviceTelemetryProvider.formatBytes(snapshot.storage.freeBytes)} free",
                modifier = Modifier.weight(1f)
            )
        }

        // 5. Secondary Free Headroom Summary Bar
        val headroomPct = (snapshot.freeResourceIndex * 100).toInt()
        LiquidGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = BansilTokens.SpaceSM) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Free Headroom Index", style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = "$headroomPct% • ${snapshot.statusSummary}",
                    style = MaterialTheme.typography.labelMedium,
                    color = BansilColors.PrimaryYellow
                )
            }
        }

        Spacer(modifier = Modifier.height(84.dp))
    }
}

@Composable
    private fun CompactMetricCard(
    title: String,
    icon: ImageVector,
    percent: Int,
    detail: String,
    modifier: Modifier = Modifier
    ) {
        LiquidGlassCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
            ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = BansilColors.PrimaryYellow, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Text("$percent%", style = MaterialTheme.typography.titleMedium, color = BansilColors.PrimaryYellow)
        }
            LinearProgressIndicator(
                progress = { (percent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(4.dp),
                color = BansilColors.PrimaryYellow,
                trackColor = BansilColors.SecondarySurface
            )
            Text(detail, style = MaterialTheme.typography.bodyMedium)
        }
    }
}