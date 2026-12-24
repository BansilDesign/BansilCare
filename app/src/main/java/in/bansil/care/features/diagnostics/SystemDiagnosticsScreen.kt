package `in`.bansil.care.features.diagnostics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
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
import `in`.bansil.care.core.design.components.CircularHealthGauge
import `in`.bansil.care.core.design.components.LiquidGlassCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SystemDiagnosticsScreen(
    isRamFocusMode: Boolean = false,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val provider = remember { SystemDiagnosticsProvider(context) }
    var report by remember { mutableStateOf<HardwareDiagnosticReport?>(null) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshTrigger) {
        report = withContext(Dispatchers.IO) { provider.runFullDiagnostics() }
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
                Text(
                    text = if (isRamFocusMode) "RAM Monitor" else "System Diagnostics",
                    style = MaterialTheme.typography.titleLarge
                )
            }
            IconButton(onClick = { refreshTrigger++ }) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Re-scan",
                    tint = BansilColors.PrimaryYellow
                )
            }
        }

        report?.let { data ->
            // RAM Live Card (Prominent in both modes)
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
                ) {
                    CircularHealthGauge(
                        progress = data.ramUsagePercent / 100f,
                        primaryValueText = "${data.ramUsagePercent}%",
                        subtitleText = "RAM Allocated",
                        diameter = 168.dp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatPair("Total", DeviceTelemetryProvider.formatBytes(data.totalRamBytes))
                        StatPair("Used", DeviceTelemetryProvider.formatBytes(data.usedRamBytes))
                        StatPair("Available", DeviceTelemetryProvider.formatBytes(data.availableRamBytes))
                    }
                    Text(
                        text = "Low-RAM Kernel Threshold: ${DeviceTelemetryProvider.formatBytes(data.lowMemoryThresholdBytes)}",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            // Diagnostic Audit Findings
            Text(
                text = "HARDWARE AUDIT",
                style = MaterialTheme.typography.labelMedium,
                color = BansilColors.PrimaryYellow
            )
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)) {
                    data.diagnosticFindings.forEach { finding ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
                        ) {
                            Icon(
                                imageVector = if (finding.isHealthy) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = if (finding.isHealthy) BansilColors.PrimaryYellow else BansilColors.SecondaryText,
                                modifier = Modifier.size(BansilTokens.IconSizeMD)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = finding.title, style = MaterialTheme.typography.titleMedium)
                                Text(text = finding.detail, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }

            if (!isRamFocusMode) {
                Text(
                    text = "DEVICE & CPU SPECIFICATIONS",
                    style = MaterialTheme.typography.labelMedium,
                    color = BansilColors.PrimaryYellow
                )
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
                        SpecRow("Device", "${data.manufacturer} ${data.model}")
                        SpecRow("Android OS", "Android ${data.androidVersion} (API ${data.sdkInt})")
                        SpecRow("Security Patch", data.securityPatch)
                        SpecRow("SoC / Hardware", data.socHardware)
                        SpecRow("CPU Cores", "${data.cpuCores} Cores")
                        SpecRow("System Uptime", data.uptimeFormatted)
                        val activeFreqs = data.cpuFrequenciesMhz.filter { it > 0 }
                        if (activeFreqs.isNotEmpty()) {
                            SpecRow("Live Core Clocks", activeFreqs.joinToString(" • ") { "${it}MHz" })
                        } else {
                            SpecRow("Core Clocks", "Restricted by kernel SELinux policy")
                        }
                    }
                }
            }
        } ?: Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = BansilColors.PrimaryYellow)
        }

        Spacer(modifier = Modifier.height(84.dp))
    }
}

@Composable
private fun StatPair(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(text = label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Text(text = value, style = MaterialTheme.typography.titleMedium)
    }
}
