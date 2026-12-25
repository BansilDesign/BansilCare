package `in`.bansil.care.features.ramoptimizer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.bansil.care.core.common.DeviceTelemetryProvider
import `in`.bansil.care.core.design.BansilColors
import `in`.bansil.care.core.design.BansilTokens
import `in`.bansil.care.core.design.animation.CleaningAnimationVisualizer
import `in`.bansil.care.core.design.animation.CleaningSoundEngine
import `in`.bansil.care.core.design.components.LiquidGlassCard
import `in`.bansil.care.features.livemonitor.CleaningAnimationStyle
import `in`.bansil.care.features.livemonitor.LiveIndicatorConfig
import `in`.bansil.care.features.livemonitor.LiveMonitorPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

@Composable
fun RamOptimizerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { RamOptimizerEngine(context) }
    val telemetryProvider = remember { DeviceTelemetryProvider(context) }
    val prefsRepo = remember { LiveMonitorPreferencesRepository(context) }
    val config by prefsRepo.configFlow.collectAsState(initial = LiveIndicatorConfig())

    var snapshot by remember { mutableStateOf(telemetryProvider.captureSnapshot()) }
    var isRunning by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var activeStep by remember { mutableStateOf("Ready to audit & optimize") }
    var report by remember { mutableStateOf<RamOptimizationReport?>(null) }
    var showAnimSettings by remember { mutableStateOf(false) }

    fun triggerOptimization(mode: OptimizationMode) {
        if (isRunning) return
        scope.launch {
            isRunning = true
            report = null
            CleaningSoundEngine.playSweepCue(config.cleaningSoundEnabled, config.cleaningSoundVolume)

            engine.runOptimization(mode)
                .flowOn(Dispatchers.IO)
                .collect { event ->
                    when (event) {
                        is OptimizationProgressEvent.Running -> {
                            progress = event.progress
                            activeStep = event.activeStep
                        }
                        is OptimizationProgressEvent.Completed -> {
                            progress = 1f
                            activeStep = "${mode.title} completed"
                            report = event.report
                            snapshot = telemetryProvider.captureSnapshot()
                            isRunning = false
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
        modifier = Modifier
            .fillMaxSize()
            .background(BansilColors.PrimaryBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = BansilTokens.SpaceMD, vertical = BansilTokens.SpaceSM),
        verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceMD)
    ) {
        // Header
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
                Text("RAM Optimization", style = MaterialTheme.typography.titleLarge)
            }
            IconButton(onClick = { showAnimSettings = !showAnimSettings }) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = "Animation & Sound Settings",
                    tint = BansilColors.PrimaryYellow
                )
            }
        }

        // Collapsible Animation & Sound Settings (Part 4)
        if (showAnimSettings) {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), borderColor = BansilColors.PrimaryYellow) {
                Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
                    Text("CLEANING ANIMATION & SOUND", style = MaterialTheme.typography.labelMedium, color = BansilColors.PrimaryYellow)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Cleaning Animation", style = MaterialTheme.typography.titleMedium)
                        Switch(
                            checked = config.cleaningAnimationEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch { prefsRepo.update { it.copy(cleaningAnimationEnabled = enabled) } }
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = BansilColors.PrimaryYellow)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
                        CleaningAnimationStyle.entries.take(2).forEach { style ->
                            FilterChip(
                                selected = config.cleaningAnimationStyle == style,
                                onClick = {
                                    scope.launch { prefsRepo.update { it.copy(cleaningAnimationStyle = style) } }
                                },
                                label = { Text(style.label) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
                        CleaningAnimationStyle.entries.drop(2).forEach { style ->
                            FilterChip(
                                selected = config.cleaningAnimationStyle == style,
                                onClick = {
                                    scope.launch { prefsRepo.update { it.copy(cleaningAnimationStyle = style) } }
                                },
                                label = { Text(style.label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Cleaning Sound Effects", style = MaterialTheme.typography.titleMedium)
                        Switch(
                            checked = config.cleaningSoundEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch { prefsRepo.update { it.copy(cleaningSoundEnabled = enabled) } }
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = BansilColors.PrimaryYellow)
                        )
                    }
                    if (config.cleaningSoundEnabled) {
                        Text("Volume: ${(config.cleaningSoundVolume * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium)
                        Slider(
                            value = config.cleaningSoundVolume,
                            onValueChange = { vol ->
                                scope.launch { prefsRepo.update { it.copy(cleaningSoundVolume = vol) } }
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = BansilColors.PrimaryYellow,
                                activeTrackColor = BansilColors.PrimaryYellow
                            )
                        )
                    }
                }
            }
        }

        // Hero Visualizer & Live Memory Readout
        LiquidGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = BansilTokens.SpaceLG) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
            ) {
                CleaningAnimationVisualizer(
                    isRunning = isRunning,
                    isCompleted = report != null,
                    progress = if (isRunning || report != null) progress else (snapshot.ram.usagePercent / 100f),
                    style = config.cleaningAnimationStyle,
                    animationEnabled = config.cleaningAnimationEnabled,
                    statusLabel = activeStep
                )

                Text(
text = "${DeviceTelemetryProvider.formatBytes(snapshot.ram.availableBytes)} Available of ${DeviceTelemetryProvider.formatBytes(snapshot.ram.totalBytes)}",
style = MaterialTheme.typography.titleMedium,
color = BansilColors.PrimaryYellow
)
}
}
// Before-and-After Results & Device Care Diagnostic Checklist
report?.let { res ->
LiquidGlassCard(modifier = Modifier.fillMaxWidth(), borderColor = BansilColors.PrimaryYellow) {
Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
Text("${res.mode.title} Summary", style = MaterialTheme.typography.titleMedium, color = BansilColors.PrimaryYellow)
Text(text = res.summaryMessage, style = MaterialTheme.typography.bodyMedium)
res.limitationNotes.forEach { note ->
Text(text = "Note: $note", style = MaterialTheme.typography.labelMedium)
}
}
}
LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)) {
res.checks.forEachIndexed { idx, item ->
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Column(modifier = Modifier.weight(1f)) {
Text(text = item.title, style = MaterialTheme.typography.titleMedium)
Text(text = item.statusText, style = MaterialTheme.typography.bodyMedium)
}
Icon(
imageVector = if (item.isOptimal) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
contentDescription = null,
tint = if (item.isOptimal) BansilColors.PrimaryYellow else BansilColors.SecondaryText
)
}
if (idx < res.checks.lastIndex) {
HorizontalDivider(color = BansilColors.Border)
}
}
}
}
}
// Action Buttons: Optimize Now & Max Optimization
Button(
onClick = { triggerOptimization(OptimizationMode.STANDARD) },
enabled = !isRunning,
modifier = Modifier
.fillMaxWidth()
.height(BansilTokens.ButtonHeightPrimary),
shape = BansilTokens.ShapeButton,
colors = ButtonDefaults.buttonColors(
containerColor = BansilColors.PrimaryYellow,
contentColor = BansilColors.PrimaryBackground
)
) {
Icon(Icons.Outlined.Bolt, contentDescription = null)
Spacer(Modifier.width(8.dp))
Text("Optimize Now", fontWeight = FontWeight.Bold)
}
OutlinedButton(
onClick = { triggerOptimization(OptimizationMode.MAX) },
enabled = !isRunning,
modifier = Modifier
.fillMaxWidth()
.height(BansilTokens.ButtonHeightPrimary),
shape = BansilTokens.ShapeButton
) {
Icon(Icons.Outlined.RocketLaunch, contentDescription = null, tint = BansilColors.PrimaryYellow)
Spacer(Modifier.width(8.dp))
Text("Max Optimization", color = BansilColors.PrimaryYellow, fontWeight = FontWeight.Bold)
}
Spacer(modifier = Modifier.height(84.dp))
}
}