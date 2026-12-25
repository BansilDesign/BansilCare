package `in`.bansil.care.features.cachecleaner

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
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
import `in`.bansil.care.core.common.DeviceTelemetryProvider
import `in`.bansil.care.core.design.BansilColors
import `in`.bansil.care.core.design.BansilTokens
import `in`.bansil.care.core.design.animation.CleaningSoundEngine
import `in`.bansil.care.core.design.components.LiquidGlassCard
import `in`.bansil.care.features.livemonitor.LiveIndicatorConfig
import `in`.bansil.care.features.livemonitor.LiveMonitorPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

@Composable
fun AppCacheCleanerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { AppCacheEngine(context) }
    val prefsRepo = remember { LiveMonitorPreferencesRepository(context) }
    val config by prefsRepo.configFlow.collectAsState(initial = LiveIndicatorConfig())

    var hasPermission by remember { mutableStateOf(engine.hasUsageStatsPermission()) }
    var isScanning by remember { mutableStateOf(false) }
    var scanJob by remember { mutableStateOf<Job?>(null) }
    var currentAppLabel by remember { mutableStateOf("Ready") }
    var scannedCount by remember { mutableIntStateOf(0) }
    var totalAppsCount by remember { mutableIntStateOf(0) }
    var totalCacheBytes by remember { mutableLongStateOf(0L) }
    var cacheItems by remember { mutableStateOf<List<AppCacheItem>>(emptyList()) }
    var selectedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }
    var cleanSummary by remember { mutableStateOf<CacheCleanSummary?>(null) }
    var popupBannerText by remember { mutableStateOf<String?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasPermission = engine.hasUsageStatsPermission()
    }

    fun startCacheScan() {
        scanJob?.cancel()
        isScanning = true
        cleanSummary = null
        scanJob = scope.launch {
            engine.scanInstalledAppCaches()
                .flowOn(Dispatchers.IO)
                .collect { event ->
                    when (event) {
                        is CacheScanEvent.Scanning -> {
                            currentAppLabel = event.currentAppName
                            scannedCount = event.scannedCount
                            totalAppsCount = event.totalCount
                            totalCacheBytes = event.runningTotalCacheBytes
                        }
                        is CacheScanEvent.Completed -> {
                            cacheItems = event.items
                            totalCacheBytes = event.totalCacheBytes
                            selectedPackages = event.items.map { it.packageName }.toSet()
                            isScanning = false
                            popupBannerText = "Cache scan completed • ${DeviceTelemetryProvider.formatBytes(event.totalCacheBytes)} identified"
                            delay(2200L)
                            popupBannerText = null
                        }
                    }
                }
        }
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission && cacheItems.isEmpty() && !isScanning) {
            startCacheScan()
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
                Text("Clear App Cache", style = MaterialTheme.typography.titleLarge)
            }
            if (hasPermission && !isScanning) {
                IconButton(onClick = ::startCacheScan) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Rescan", tint = BansilColors.PrimaryYellow)
                }
            }
        }

        // Timed 2-Second Completion Popup Banner
        popupBannerText?.let { banner ->
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), borderColor = BansilColors.PrimaryYellow) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = BansilColors.PrimaryYellow)
                    Spacer(Modifier.width(8.dp))
                    Text(text = banner, style = MaterialTheme.typography.titleMedium, color = BansilColors.PrimaryYellow)
                }
            }
        }

        if (!hasPermission) {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)) {
                    Text("Storage Stats Access Required", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Android requires Usage Access to query per-app cache sizes via StorageStatsManager.",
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
                        Text("Grant Usage Access", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            // Summary & Progress Card
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
                    Text("TOTAL IDENTIFIED CACHE", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = DeviceTelemetryProvider.formatBytes(totalCacheBytes),
                        style = MaterialTheme.typography.headlineLarge,
                        color = BansilColors.PrimaryYellow
                    )
                    if (isScanning) {
                        Text(
                            text = "Scanning ($scannedCount / $totalAppsCount): $currentAppLabel",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        LinearProgressIndicator(
                            progress = { if (totalAppsCount > 0) scannedCount.toFloat() / totalAppsCount else 0f },
                            modifier = Modifier.fillMaxWidth(),
                            color = BansilColors.PrimaryYellow,
                            trackColor = BansilColors.SecondarySurface
                        )
                        OutlinedButton(onClick = {
                            scanJob?.cancel()
                            isScanning = false
                        }) {
                            Text("Cancel Scan", color = BansilColors.PrimaryYellow)
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
                            TextButton(onClick = { selectedPackages = cacheItems.map { it.packageName }.toSet() }) {
                                Text("Select All", color = BansilColors.PrimaryYellow)
                            }
                            TextButton(onClick = { selectedPackages = emptySet() }) {
                                Text("Deselect All", color = BansilColors.SecondaryText)
                            }
                        }
                    }
                }
            }

            cleanSummary?.let { summary ->
                LiquidGlassCard(modifier = Modifier.fillMaxWidth(), borderColor = BansilColors.PrimaryYellow) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
text = "${DeviceTelemetryProvider.formatBytes(summary.actualReleasedBytes)} direct cache released (${summary.percentageReleased}%)",
style = MaterialTheme.typography.titleMedium,
color = BansilColors.PrimaryYellow
)
Text(
text = "Processed ${summary.processedCount} app(s). ${summary.manualActionRequiredCount} third-party app(s) require tapping 'Manage' to clear cache in Android App Info due to OS sandbox rules.",
style = MaterialTheme.typography.bodyMedium
)
}
}
}
// App Cache List
LazyColumn(
modifier = Modifier.weight(1f),
verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS),
contentPadding = PaddingValues(bottom = 12.dp)
) {
items(cacheItems, key = { it.packageName }) { item ->
val checked = item.packageName in selectedPackages
val iconBitmap = remember(item.packageName) {
runCatching {
context.packageManager.getApplicationIcon(item.packageName).toBitmap(64, 64).asImageBitmap()
}.getOrNull()
}
LiquidGlassCard(
modifier = Modifier.fillMaxWidth(),
borderColor = if (checked) BansilColors.PrimaryYellow else BansilColors.Border,
onClick = {
selectedPackages = if (checked) selectedPackages - item.packageName else selectedPackages + item.packageName
}
) {
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)
) {
Checkbox(
checked = checked,
onCheckedChange = { isChecked ->
selectedPackages = if (isChecked) selectedPackages + item.packageName else selectedPackages - item.packageName
},
colors = CheckboxDefaults.colors(checkedColor = BansilColors.PrimaryYellow)
)
                            if (iconBitmap != null) {
                                Image(
                                    bitmap = iconBitmap,
                                    contentDescription = null,
                                    modifier = Modifier.size(34.dp).clip(BansilTokens.ShapeContainer)
                                )
                            } else {
Icon(Icons.Outlined.Apps, contentDescription = null, tint = BansilColors.PrimaryYellow, modifier = Modifier.size(34.dp))
}
Column(modifier = Modifier.weight(1f)) {
Text(item.appName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
Text(
text = "${DeviceTelemetryProvider.formatBytes(item.cacheBytes)} • ${item.capability.label}",
style = MaterialTheme.typography.bodyMedium
)
}
if (item.capability == CacheClearCapability.USER_CONFIRMATION_REQUIRED) {
TextButton(onClick = {
runCatching {
val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
data = Uri.parse("package:${item.packageName}")
}
context.startActivity(intent)
}
}) {
Text("Manage", color = BansilColors.PrimaryYellow)
}
}
}
}
}
}
// Clear Selected Cache Action Button
if (selectedPackages.isNotEmpty() && !isScanning) {
Button(
onClick = {
scope.launch {
CleaningSoundEngine.playSweepCue(config.cleaningSoundEnabled, config.cleaningSoundVolume)
val selectedList = cacheItems.filter { it.packageName in selectedPackages }
val result = engine.clearAccessibleSelectedCaches(selectedList)
cleanSummary = result
CleaningSoundEngine.playCompletionChime(config.cleaningSoundEnabled, config.cleaningSoundVolume)
popupBannerText = "${DeviceTelemetryProvider.formatBytes(result.actualReleasedBytes)} cache released"
delay(2000L)
popupBannerText = null
}
},
modifier = Modifier
.fillMaxWidth()
.height(BansilTokens.ButtonHeightPrimary),
shape = BansilTokens.ShapeButton,
colors = ButtonDefaults.buttonColors(
containerColor = BansilColors.PrimaryYellow,
contentColor = BansilColors.PrimaryBackground
)
) {
Icon(Icons.Outlined.CleaningServices, contentDescription = null)
Spacer(Modifier.width(8.dp))
Text("Clear Selected Cache (${selectedPackages.size})", fontWeight = FontWeight.Bold)
}
}
}
}
}