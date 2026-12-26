package `in`.bansil.care.features.scrollsense

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import `in`.bansil.care.core.design.BansilColors
import `in`.bansil.care.core.design.BansilTokens
import `in`.bansil.care.core.design.components.CircularHealthGauge
import `in`.bansil.care.core.design.components.LiquidGlassCard
import kotlinx.coroutines.launch

@Composable
fun ScrollSenseScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { ScrollSenseRepository(context) }

    val config by repo.configFlow.collectAsState(initial = ScrollSenseConfig())
    val todayStats by repo.todayStatsFlow.collectAsState(
        initial = DailyScrollStats(ScrollSenseRepository.currentDateKey(), emptyMap(), 0, 0, 0L)
    )
    val weeklyHistory by repo.weeklyHistoryFlow.collectAsState(initial = emptyList())
    val isAccessibilityConnected by ScrollSenseAccessibilityService.isServiceConnected.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Today, 1 = Limits & Floating Bar, 2 = Weekly Report
    var showConsentDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    val mood = remember(todayStats.totalVideos, config.moodThresholds) {
        ScrollSenseRepository.evaluateMood(todayStats.totalVideos, config.moodThresholds)
    }

    // Explicit Accessibility Disclosure & Consent Dialog (Part 7.3)
    if (showConsentDialog) {
        AlertDialog(
            onDismissRequest = { showConsentDialog = false },
            containerColor = BansilColors.PrimaryCard,
            title = { Text("Enable ScrollSense Accessibility Detection", color = BansilColors.PrimaryText) },
            text = {
                Text(
                    "ScrollSense uses Android AccessibilityService strictly to detect short-form video feed transitions in Instagram Reels, YouTube Shorts, TikTok, Facebook Reels, and Snapchat Spotlight.\n\n• Never reads messages, passwords, or private text\n• Never captures screenshots or sends data off-device\n• You can disable it anytime in Android Accessibility settings.",
                    color = BansilColors.SecondaryText
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showConsentDialog = false
                    scope.launch { repo.updateConfig { it.copy(trackingEnabled = true) } }
                    runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                }) {
                    Text("Agree & Open Settings", color = BansilColors.PrimaryYellow, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConsentDialog = false }) {
                    Text("Cancel", color = BansilColors.SecondaryText)
                }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = BansilColors.PrimaryCard,
            title = { Text("Reset ScrollSense History?", color = BansilColors.PrimaryText) },
            text = { Text("Clear today's scroll counts, session records, and weekly history?", color = BansilColors.SecondaryText) },
            confirmButton = {
                TextButton(onClick = {
                    showResetDialog = false
                    scope.launch { repo.resetAllHistory() }
                }) {
                    Text("Reset", color = BansilColors.PrimaryYellow, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = BansilColors.SecondaryText)
                }
            }
        )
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
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = BansilColors.PrimaryText)
                }
                Column {
                    Text("ScrollSense", style = MaterialTheme.typography.titleLarge)
                    Text("Know your scroll. Take back your time.", style = MaterialTheme.typography.labelMedium, color = BansilColors.PrimaryYellow)
                }
            }
            Switch(
                checked = config.trackingEnabled && isAccessibilityConnected,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        if (!isAccessibilityConnected) {
                            showConsentDialog = true
                        } else {
                            scope.launch { repo.updateConfig { it.copy(trackingEnabled = true) } }
                        }
                    } else {
                        scope.launch { repo.updateConfig { it.copy(trackingEnabled = false) } }
                    }
                },
                colors = SwitchDefaults.colors(checkedTrackColor = BansilColors.PrimaryYellow)
            )
        }

        // Accessibility Service Status Banner
        if (config.trackingEnabled && !isAccessibilityConnected) {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), borderColor = BansilColors.PrimaryYellow) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Accessibility Service Not Enabled", style = MaterialTheme.typography.titleMedium, color = BansilColors.PrimaryYellow)
                    Text("Enable 'BansilCare ScrollSense' in Android Accessibility Settings to begin counting short-form video transitions.", style = MaterialTheme.typography.bodyMedium)
                    Button(
                        onClick = { showConsentDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = BansilColors.PrimaryYellow, contentColor = BansilColors.PrimaryBackground),
                        shape = BansilTokens.ShapeButton
                    ) {
                        Text("Enable ScrollSense Service", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Section Tabs: Today | Controls & Limits | Weekly Report
        Row(horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
            listOf("Dashboard", "Limits & Bar", "Weekly Report").forEachIndexed { idx, title ->
                FilterChip(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    label = { Text(title) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BansilColors.PrimaryYellow,
                        selectedLabelColor = BansilColors.PrimaryBackground
                    )
                )
            }
        }

        when (selectedTab) {
            0 -> ScrollSenseDashboardTab(todayStats, config, mood)
            1 -> ScrollSenseControlsTab(
                config = config,
                onUpdateConfig = { transform -> scope.launch { repo.updateConfig(transform) } },
                onRequestOverlay = {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                        )
                    }
                }
            )
            2 -> ScrollSenseWeeklyReportTab(
                todayStats = todayStats,
                history = weeklyHistory,
                onResetClick = { showResetDialog = true }
            )
        }

        Spacer(modifier = Modifier.height(84.dp))
    }
}

@Composable
private fun ScrollSenseDashboardTab(
    todayStats: DailyScrollStats,
    config: ScrollSenseConfig,
    mood: ScrollMood
) {
    val context = LocalContext.current
    val limitProgress = if (config.totalDailyLimit > 0) {
        (todayStats.totalVideos.toFloat() / config.totalDailyLimit.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val estMinutes = (todayStats.estimatedViewingSeconds / 60L).toInt()

    // Hero Gauge + Mood Card
    LiquidGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = BansilTokens.SpaceLG) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
) {
CircularHealthGauge(
progress = limitProgress,
primaryValueText = "${todayStats.totalVideos}",
subtitleText = "of ${config.totalDailyLimit} limit",
diameter = 160.dp
)
Text(
text = "${mood.emoji} ${mood.label}",
style = MaterialTheme.typography.titleLarge,
color = BansilColors.PrimaryYellow,
fontWeight = FontWeight.Bold
)
Text(text = mood.encouragement, style = MaterialTheme.typography.bodyMedium)
Row(
modifier = Modifier.fillMaxWidth(),
horizontalArrangement = Arrangement.SpaceEvenly
) {
MiniStat("Est. Time", "${estMinutes}m")
MiniStat("Sessions", "${todayStats.sessionCount}")
MiniStat("Longest", "${todayStats.longestSessionVideos} vids")
}
}
}
// Platform Breakdown with Real Installed Icons
Text("PLATFORM BREAKDOWN", style = MaterialTheme.typography.labelMedium, color = BansilColors.PrimaryYellow)
LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)) {
ScrollPlatform.entries.forEachIndexed { index, platform ->
val count = todayStats.platformCounts[platform] ?: 0
val installedPkg = platform.packageNames.firstOrNull { pkg ->
runCatching { context.packageManager.getApplicationInfo(pkg, 0) }.isSuccess
}
val iconBitmap = remember(installedPkg) {
installedPkg?.let { pkg ->
runCatching { context.packageManager.getApplicationIcon(pkg).toBitmap(64, 64).asImageBitmap() }.getOrNull()
}
}
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Row(verticalAlignment = Alignment.CenterVertically) {
if (iconBitmap != null) {
Image(
bitmap = iconBitmap,
contentDescription = null,
modifier = Modifier.size(32.dp).clip(BansilTokens.ShapeContainer)
)
} else {
Icon(Icons.Outlined.PlayCircleOutline, contentDescription = null, tint = BansilColors.PrimaryYellow, modifier = Modifier.size(32.dp))
}
Spacer(Modifier.width(10.dp))
Column {
Text(platform.displayName, style = MaterialTheme.typography.titleMedium)
Text(
text = when {
installedPkg == null -> "Not installed"
!platform.isExactSignatureSupported -> "Estimated feed transitions"
else -> "Active short-video detection"
},
style = MaterialTheme.typography.labelMedium
)
}
}
Text(
text = count.toString(),
style = MaterialTheme.typography.titleLarge,
color = BansilColors.PrimaryYellow,
fontWeight = FontWeight.Bold
)
}
if (index < ScrollPlatform.entries.lastIndex) {
HorizontalDivider(color = BansilColors.Border)
}
}
}
}
}
@Composable
private fun ScrollSenseControlsTab(
config: ScrollSenseConfig,
onUpdateConfig: ((ScrollSenseConfig) -> ScrollSenseConfig) -> Unit,
onRequestOverlay: () -> Unit
) {
val context = LocalContext.current
val canOverlay = Settings.canDrawOverlays(context)
// Daily Limit & Gentle Interruption Settings (Option B)
Text("DAILY LIMIT & GENTLE INTERRUPTION", style = MaterialTheme.typography.labelMedium, color = BansilColors.PrimaryYellow)
LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
Text("Total Daily Video Limit: ${config.totalDailyLimit} videos", style = MaterialTheme.typography.titleMedium)
Slider(
value = config.totalDailyLimit.toFloat(),
onValueChange = { v -> onUpdateConfig { it.copy(totalDailyLimit = v.toInt()) } },
valueRange = 20f..400f,
steps = 18,
colors = SliderDefaults.colors(thumbColor = BansilColors.PrimaryYellow, activeTrackColor = BansilColors.PrimaryYellow)
)
Text("Gentle Break Reminder Every: ${config.reminderFrequencyVideos} videos over limit", style = MaterialTheme.typography.bodyMedium)
Slider(
value = config.reminderFrequencyVideos.toFloat(),
onValueChange = { v -> onUpdateConfig { it.copy(reminderFrequencyVideos = v.toInt()) } },
valueRange = 10f..100f,
steps = 8,
colors = SliderDefaults.colors(thumbColor = BansilColors.PrimaryYellow, activeTrackColor = BansilColors.PrimaryYellow)
)
Text(
text = "Option B (Gentle Interruption): Displays a dismissible break reminder with 'Take a Break' and 'Continue Scrolling' options—never blocks or force-closes apps.",
style = MaterialTheme.typography.labelMedium
)
}
}
// Floating ScrollSense Bar Controls
Text("FLOATING SCROLLSENSE BAR", style = MaterialTheme.typography.labelMedium, color = BansilColors.PrimaryYellow)
LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
SimpleSwitchRow("Floating Bar", config.floatingBarEnabled) { enabled ->
if (enabled && !canOverlay) onRequestOverlay()
else onUpdateConfig { it.copy(floatingBarEnabled = enabled) }
}
SimpleSwitchRow("Show Scroll Count", config.showScrollCount) { v -> onUpdateConfig { it.copy(showScrollCount = v) } }
SimpleSwitchRow("Show Mood Emoji", config.showMoodEmoji) { v -> onUpdateConfig { it.copy(showMoodEmoji = v) } }
SimpleSwitchRow("Show Daily Limit Progress", config.showLimitProgress) { v -> onUpdateConfig { it.copy(showLimitProgress = v) } }
SimpleSwitchRow("Minimize to Floating Bubble", config.minimizeToBubble) { v -> onUpdateConfig { it.copy(minimizeToBubble = v) } }
SimpleSwitchRow("Hide Outside Supported Feeds", config.hideOutsideSupportedFeeds) { v -> onUpdateConfig { it.copy(hideOutsideSupportedFeeds = v) } }
}
}
}
@Composable
private fun ScrollSenseWeeklyReportTab(
    todayStats: DailyScrollStats,
    history: List<DailyScrollStats>,
    onResetClick: () -> Unit
) {

val allDays = remember(todayStats, history) { (history + todayStats).takeLast(7) }
val weeklyTotal = allDays.sumOf { it.totalVideos }
val dailyAvg = if (allDays.isNotEmpty()) weeklyTotal / allDays.size else 0
val highestDay = allDays.maxByOrNull { it.totalVideos }
val lowestDay = allDays.minByOrNull { it.totalVideos }
LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)) {
Text("7-DAY SCROLL SUMMARY", style = MaterialTheme.typography.labelMedium, color = BansilColors.PrimaryYellow)
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
MiniStat("Weekly Total", "$weeklyTotal")
MiniStat("Daily Avg", "$dailyAvg")
MiniStat("Peak Day", "${highestDay?.totalVideos ?: 0}")
MiniStat("Lowest Day", "${lowestDay?.totalVideos ?: 0}")
}
HorizontalDivider(color = BansilColors.Border)
allDays.forEach { day ->
Row(
modifier = Modifier.fillMaxWidth(),
horizontalArrangement = Arrangement.SpaceBetween
) {
Text(day.dateKey, style = MaterialTheme.typography.bodyMedium)
Text("${day.totalVideos} videos", style = MaterialTheme.typography.titleMedium, color = BansilColors.PrimaryYellow)
}
}
}
}
OutlinedButton(
onClick = onResetClick,
modifier = Modifier.fillMaxWidth(),
shape = BansilTokens.ShapeButton
) {
Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = BansilColors.PrimaryYellow)
Spacer(Modifier.width(8.dp))
Text("Reset / Delete ScrollSense History", color = BansilColors.PrimaryYellow)
}
}
@Composable
private fun MiniStat(label: String, value: String) {
Column(horizontalAlignment = Alignment.CenterHorizontally) {
Text(value, style = MaterialTheme.typography.titleMedium, color = BansilColors.PrimaryYellow, fontWeight = FontWeight.Bold)
Text(label, style = MaterialTheme.typography.labelMedium)
}
}
@Composable
private fun SimpleSwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
Row(
modifier = Modifier.fillMaxWidth(),
horizontalArrangement = Arrangement.SpaceBetween,
verticalAlignment = Alignment.CenterVertically
) {
Text(title, style = MaterialTheme.typography.titleMedium)
Switch(
checked = checked,
onCheckedChange = onCheckedChange,
colors = SwitchDefaults.colors(checkedTrackColor = BansilColors.PrimaryYellow)
)
}
}