package `in`.bansil.care.features.screentime

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import `in`.bansil.care.core.design.BansilColors
import `in`.bansil.care.core.design.BansilTokens
import `in`.bansil.care.core.design.components.LiquidGlassCard
import `in`.bansil.care.features.livemonitor.LiveIndicatorConfig
import `in`.bansil.care.features.livemonitor.LiveMonitorPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ScreenTimeScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { ScreenTimeEngine(context) }
    val prefsRepo = remember { LiveMonitorPreferencesRepository(context) }
    val config by prefsRepo.configFlow.collectAsState(initial = LiveIndicatorConfig())

    var hasPermission by remember { mutableStateOf(engine.hasUsagePermission()) }
    var selectedWindow by remember { mutableStateOf(UsageWindow.TODAY) }
    var report by remember { mutableStateOf<ScreenTimeReport?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasPermission = engine.hasUsagePermission()
    }

    LaunchedEffect(hasPermission, selectedWindow, config.excludeDeskClockFromScreenTime) {
        if (hasPermission) {
            report = withContext(Dispatchers.IO) {
                engine.queryReport(selectedWindow, config.excludeDeskClockFromScreenTime)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BansilColors.PrimaryBackground)
            .statusBarsPadding()
            .padding(horizontal = BansilTokens.SpaceMD, vertical = BansilTokens.SpaceSM),
        verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = BansilColors.PrimaryText
                )
            }
            Text("Screen Time", style = MaterialTheme.typography.titleLarge)
        }

        if (!hasPermission) {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)) {
                    Text("Usage Access Permission Required", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Android requires Usage Access to calculate real app screen time and unlock counts. Data stays strictly on your device.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BansilColors.PrimaryYellow,
                            contentColor = BansilColors.PrimaryBackground
                        ),
                        shape = BansilTokens.ShapeButton
                    ) {
                        Text("Open Usage Access Settings", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            // Time Window Tabs
            Row(horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
                UsageWindow.entries.forEach { window ->
                    FilterChip(
                        selected = selectedWindow == window,
                        onClick = { selectedWindow = window },
                        label = { Text(window.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BansilColors.PrimaryYellow,
                            selectedLabelColor = BansilColors.PrimaryBackground
                        )
                    )
                }
            }

            // Summary Header Card with Persisted Desk Clock Exclusion Toggle
            report?.let { data ->
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("ACTIVE SCREEN TIME", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    text = ScreenTimeEngine.formatDuration(data.totalScreenTimeMillis),
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = BansilColors.PrimaryYellow
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.LockOpen, contentDescription = null, tint = BansilColors.PrimaryYellow)
                                Spacer(Modifier.width(4.dp))
                                Text("${data.unlockCount} Unlocks", style = MaterialTheme.typography.titleMedium)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Exclude BansilCare AOD / Desk Clock",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = config.excludeDeskClockFromScreenTime,
                                onCheckedChange = { checked ->
                                    scope.launch {
                                        prefsRepo.update { it.copy(excludeDeskClockFromScreenTime = checked) }
                                    }
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = BansilColors.PrimaryYellow)
                            )
                        }
                    }
                }

                // Per-App Breakdown List with Cached Launcher Icons
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    items(data.appBreakdown, key = { it.packageName }) { app ->
                        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
                            ) {
                                AppPackageIcon(packageName = app.packageName)

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXXS)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = app.appName,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = BansilTokens.SpaceXS)
                                        )
                                        Text(
text = "${ScreenTimeEngine.formatDuration(app.foregroundMillis)} (${(app.usagePercentage * 100).toInt()}%)",
style = MaterialTheme.typography.titleMedium,
color = BansilColors.PrimaryYellow
)
}
LinearProgressIndicator(
progress = { app.usagePercentage.coerceIn(0f, 1f) },
modifier = Modifier.fillMaxWidth().height(4.dp),
color = BansilColors.PrimaryYellow,
trackColor = BansilColors.SecondarySurface
)
}
}
}
}
}
}
}
}
}
@Composable
private fun AppPackageIcon(packageName: String) {
val context = LocalContext.current
val iconBitmap = remember(packageName) {
runCatching {
context.packageManager
.getApplicationIcon(packageName)
.toBitmap(width = 72, height = 72)
.asImageBitmap()
}.getOrNull()
}
if (iconBitmap != null) {
        Image(
            bitmap = iconBitmap,
            contentDescription = null,
            modifier = Modifier
                .size(36.dp)
                .clip(BansilTokens.ShapeContainer)
        )

} else {
Icon(
imageVector = Icons.Outlined.Apps,
contentDescription = null,
tint = BansilColors.PrimaryYellow,
modifier = Modifier.size(36.dp)
)
}
}