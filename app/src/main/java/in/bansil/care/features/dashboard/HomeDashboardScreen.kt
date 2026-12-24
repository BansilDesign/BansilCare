package `in`.bansil.care.features.dashboard

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.bansil.care.R
import `in`.bansil.care.core.common.DeviceTelemetryProvider
import `in`.bansil.care.core.design.BansilColors
import `in`.bansil.care.core.design.BansilTokens
import `in`.bansil.care.core.design.components.CircularHealthGauge
import `in`.bansil.care.core.design.components.LiquidGlassCard

@Composable
fun HomeDashboardScreen(
    viewModel: DashboardViewModel,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot by viewModel.telemetry.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val lastAudit by viewModel.lastAudit.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.refreshTelemetry()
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
        // 1. Header with Original BansilCare Logo & Settings Action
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

        // 2. Transparent System Resource Gauge Card
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = BansilTokens.SpaceLG
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
            ) {
                val headroomPercent = (snapshot.freeResourceIndex * 100).toInt()
                CircularHealthGauge(
                    progress = snapshot.freeResourceIndex,
                    primaryValueText = "$headroomPercent%",
                    subtitleText = "Free Headroom"
                )
                Text(
                    text = snapshot.statusSummary,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Calculated from live free RAM & available storage",
                    style = MaterialTheme.typography.labelMedium,
                    color = BansilColors.SecondaryText
                )
            }
        }

        // 3. Real Telemetry Audit Result Banner (Shown after Quick Boost check)
        lastAudit?.let { audit ->
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = BansilColors.PrimaryYellow
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircleOutline,
                        contentDescription = null,
                        tint = BansilColors.PrimaryYellow
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Diagnostic Refresh Complete",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "RAM Available: ${DeviceTelemetryProvider.formatBytes(audit.beforeRamAvailable)} → ${DeviceTelemetryProvider.formatBytes(audit.afterRamAvailable)} | Free Storage: ${DeviceTelemetryProvider.formatBytes(audit.storageFreeBytes)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    TextButton(onClick = viewModel::dismissAuditBanner) {
                        Text("OK", color = BansilColors.PrimaryYellow)
                    }
                }
            }
        }

        // 4. RAM & Storage Telemetry Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
        ) {
            TelemetryMetricCard(
                title = "RAM Usage",
                icon = Icons.Outlined.Memory,
                percent = snapshot.ram.usagePercent,
                primaryStat = "${DeviceTelemetryProvider.formatBytes(snapshot.ram.usedBytes)} / ${DeviceTelemetryProvider.formatBytes(snapshot.ram.totalBytes)}",
                secondaryStat = "${DeviceTelemetryProvider.formatBytes(snapshot.ram.availableBytes)} available",
                modifier = Modifier.weight(1f)
            )

            TelemetryMetricCard(
                title = "Storage",
                icon = Icons.Outlined.Storage,
                percent = snapshot.storage.usagePercent,
                primaryStat = "${DeviceTelemetryProvider.formatBytes(snapshot.storage.usedBytes)} / ${DeviceTelemetryProvider.formatBytes(snapshot.storage.totalBytes)}",
                secondaryStat = "${DeviceTelemetryProvider.formatBytes(snapshot.storage.freeBytes)} free",
                modifier = Modifier.weight(1f)
            )
        }

        // 5. Prominent Quick Boost / Diagnostic Action Button
        Button(
            onClick = viewModel::runQuickDiagnosticCheck,
            enabled = !isScanning,
            shape = BansilTokens.ShapeButton,
            colors = ButtonDefaults.buttonColors(
                containerColor = BansilColors.PrimaryYellow,
                contentColor = BansilColors.PrimaryBackground,
                disabledContainerColor = BansilColors.SecondarySurface,
                disabledContentColor = BansilColors.SecondaryText
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(BansilTokens.ButtonHeightPrimary)
        ) {
            if (isScanning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = BansilColors.PrimaryYellow,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(BansilTokens.SpaceXS))
                Text("Measuring System State...", fontWeight = FontWeight.SemiBold)
            } else {
                Icon(
                    imageVector = Icons.Outlined.Bolt,
                    contentDescription = null,
                    modifier = Modifier.size(BansilTokens.IconSizeMD)
                )
                Spacer(modifier = Modifier.width(BansilTokens.SpaceXS))
                Text("Quick Boost & Audit", fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(84.dp))
    }
}

@Composable
private fun TelemetryMetricCard(
    title: String,
    icon: ImageVector,
    percent: Int,
    primaryStat: String,
    secondaryStat: String,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                imageVector = icon,
                contentDescription = title,
                tint = BansilColors.PrimaryYellow,
                modifier = Modifier.size(BansilTokens.IconSizeMD)
            )
        Text(
        text = "$percent%",
        style = MaterialTheme.typography.titleMedium,
        color = BansilColors.PrimaryYellow
        )
        }
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        LinearProgressIndicator(
        progress = { (percent / 100f).coerceIn(0f, 1f) },
               modifier = Modifier
                .fillMaxWidth()
                .height(4.dp),
                color = BansilColors.PrimaryYellow,
                trackColor = BansilColors.SecondarySurface
            )
                Text(text = primaryStat, style = MaterialTheme.typography.bodyMedium)
                Text(text = secondaryStat, style = MaterialTheme.typography.labelMedium)
         }
     }
 }
