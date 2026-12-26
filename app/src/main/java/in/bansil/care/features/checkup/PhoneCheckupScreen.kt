package `in`.bansil.care.features.checkup

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import `in`.bansil.care.core.design.BansilColors
import `in`.bansil.care.core.design.BansilTokens
import `in`.bansil.care.core.design.components.CircularHealthGauge
import `in`.bansil.care.core.design.components.LiquidGlassCard
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun PhoneCheckupScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { PhoneCheckupEngine(context) }

    var checks by remember { mutableStateOf(engine.initialChecks()) }
    var activeInteractiveDialog by remember { mutableStateOf<DiagnosticCheckItem?>(null) }
    var faqQuery by remember { mutableStateOf("") }
    var expandedFaqIndex by remember { mutableStateOf<Int?>(null) }

    val summary = remember(checks) { PhoneCheckupEngine.calculateSummary(checks) }

    fun updateCheck(id: String, status: CheckStatus, detail: String) {
        checks = checks.map { if (it.id == id) it.copy(status = status, detail = detail) else it }
    }

    var isRunningAutoChecks by remember { mutableStateOf(false) }

fun runAutomaticSuite() {
    if (isRunningAutoChecks) return
    scope.launch {
        isRunningAutoChecks = true
        val autoResults: Map<String, DiagnosticCheckItem> = withContext(Dispatchers.IO) {
            runCatching { engine.runAllAutomaticChecks().associateBy { it.id } }.getOrDefault(emptyMap())
        }
        if (isRunningAutoChecks && autoResults.isNotEmpty()) {
            checks = checks.map { autoResults[it.id] ?: it }
        }
        isRunningAutoChecks = false
    }
}

    // Run automatic hardware/OS checks asynchronously on screen entry
    LaunchedEffect(Unit) {
        runAutomaticSuite()
    }


    // Runtime permission launchers for interactive Camera & Microphone checks
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch {
                val amp = engine.measureMicrophonePeakAmplitude()
                if (amp != null && amp > 0) {
                    updateCheck("int_mic", CheckStatus.NORMAL, "Microphone captured audio (peak level $amp)")
                } else {
                    updateCheck("int_mic", CheckStatus.ISSUE_DETECTED, "No audio signal detected from microphone")
                }
            }
        } else {
            updateCheck("int_mic", CheckStatus.PERMISSION_REQUIRED, "Microphone permission denied by user")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val count = engine.checkCameraHardwareCount()
            if (count > 0) {
                updateCheck("int_camera", CheckStatus.NORMAL, "$count camera sensor(s) verified via Camera2")
            } else {
                updateCheck("int_camera", CheckStatus.NOT_SUPPORTED, "No camera hardware detected")
            }
        } else {
            updateCheck("int_camera", CheckStatus.PERMISSION_REQUIRED, "Camera permission denied by user")
        }
    }

    // Interactive Guided Test Dialog
    activeInteractiveDialog?.let { item ->
        InteractiveTestDialog(
            item = item,
            engine = engine,
            onResult = { status, detail ->
                updateCheck(item.id, status, detail)
                activeInteractiveDialog = null
            },
            onDismiss = { activeInteractiveDialog = null }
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
        // Header with Share Report Action
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = BansilColors.PrimaryText)
                }
                Text("Phone Checkup", style = MaterialTheme.typography.titleLarge)
            }
            IconButton(onClick = {
                val reportText = engine.buildShareableReportText(checks, summary)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "BansilCare Diagnostic Report")
                    putExtra(Intent.EXTRA_TEXT, reportText)
                }
                runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share Diagnostic Report")) }
            }) {
                Icon(Icons.Outlined.Share, contentDescription = "Share Report", tint = BansilColors.PrimaryYellow)
            }
        }

        // Top Diagnostic Score Ring + Legend (Matches Reference Layout in OLED Black & Yellow)
        LiquidGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = BansilTokens.SpaceLG) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceMD)
            ) {
                CircularHealthGauge(
                    progress = summary.normalCount.toFloat() / summary.totalCount.coerceAtLeast(1),
                    primaryValueText = "${summary.normalCount} / ${summary.totalCount}",
                    subtitleText = "Normal",
                    diameter = 136.dp
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)
                ) {
                    LegendStatRow("Normal", summary.normalCount, BansilColors.PrimaryYellow)
                    LegendStatRow("Issues", summary.issueCount, Color(0xFFFF6B6B))
                    LegendStatRow("Not tested", summary.notTestedCount, BansilColors.SecondaryText)
                    LegendStatRow("Unsupported", summary.unsupportedCount, BansilColors.Border)
                }
            }
        }

        // Automatic Checks 4-Column Grid Card
        val autoChecks = checks.filter { it.category == CheckCategory.AUTOMATIC }
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)) {
                Text("Automatic checks", style = MaterialTheme.typography.titleMedium)
                CheckGrid4Column(
                    items = autoChecks,
                    onItemClick = { clicked -> activeInteractiveDialog = clicked }
                )
                Button(
                    onClick = ::runAutomaticSuite,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = BansilTokens.ShapePill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BansilColors.PrimaryYellow,
                        contentColor = BansilColors.PrimaryBackground
                    )
                ) {
                    Text("Restart diagnostics", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Interactive Checks 4-Column Grid Card
        val interactiveChecks = checks.filter { it.category == CheckCategory.INTERACTIVE }
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)) {
                Text("Interactive checks", style = MaterialTheme.typography.titleMedium)
                CheckGrid4Column(
                    items = interactiveChecks,
                    onItemClick = { clicked ->
                        when (clicked.id) {
                            "int_mic" -> {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                    scope.launch {
                                        updateCheck("int_mic", CheckStatus.IN_PROGRESS, "Listening for 1.5s...")
                                        val amp = engine.measureMicrophonePeakAmplitude()
                                        if (amp != null && amp > 0) {
                                            updateCheck("int_mic", CheckStatus.NORMAL, "Microphone captured audio (peak $amp)")
} else {
updateCheck("int_mic", CheckStatus.ISSUE_DETECTED, "No audio signal detected")
}
}
} else {
micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
}
}
"int_camera" -> {
if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
val count = engine.checkCameraHardwareCount()
updateCheck(
"int_camera",
if (count > 0) CheckStatus.NORMAL else CheckStatus.NOT_SUPPORTED,
if (count > 0) "$count camera sensor(s) verified" else "No camera hardware found"
)
} else {
cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
}
}
else -> activeInteractiveDialog = clicked
}
}
)
Button(
onClick = {
val nextUntested = interactiveChecks.firstOrNull { it.status == CheckStatus.NOT_TESTED }
?: interactiveChecks.first()
activeInteractiveDialog = nextUntested
},
modifier = Modifier.fillMaxWidth().height(48.dp),
shape = BansilTokens.ShapePill,
colors = ButtonDefaults.buttonColors(
containerColor = BansilColors.PrimaryYellow,
contentColor = BansilColors.PrimaryBackground
)
) {
Text("Resume", fontWeight = FontWeight.Bold)
}
}
}
// Searchable Phone Checkup FAQs (Part 9.6)
Text("TROUBLESHOOTING & FAQS", style = MaterialTheme.typography.labelMedium, color = BansilColors.PrimaryYellow)
OutlinedTextField(
value = faqQuery,
onValueChange = { faqQuery = it },
placeholder = { Text("Search battery, heating, Wi-Fi, fingerprint...", color = BansilColors.SecondaryText) },
singleLine = true,
modifier = Modifier.fillMaxWidth(),
shape = BansilTokens.ShapeContainer
)
val filteredFaqs = remember(faqQuery) {
if (faqQuery.isBlank()) PhoneCheckupEngine.defaultFaqs
else PhoneCheckupEngine.defaultFaqs.filter {
it.question.contains(faqQuery, ignoreCase = true) || it.answer.contains(faqQuery, ignoreCase = true)
}
}
LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
filteredFaqs.forEachIndexed { index, faq ->
val expanded = expandedFaqIndex == index
Column(
modifier = Modifier
.fillMaxWidth()
.clickable { expandedFaqIndex = if (expanded) null else index }
.padding(vertical = 6.dp)
) {
Text(faq.question, style = MaterialTheme.typography.titleMedium)
if (expanded) {
Spacer(Modifier.height(4.dp))
Text(faq.answer, style = MaterialTheme.typography.bodyMedium)
}
}
if (index < filteredFaqs.lastIndex) {
HorizontalDivider(color = BansilColors.Border)
}
}
}
}
Spacer(modifier = Modifier.height(84.dp))
}
}
@Composable
private fun LegendStatRow(label: String, count: Int, dotColor: Color) {
Row(
modifier = Modifier.fillMaxWidth(),
horizontalArrangement = Arrangement.SpaceBetween,
verticalAlignment = Alignment.CenterVertically
) {
Row(verticalAlignment = Alignment.CenterVertically) {
Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(dotColor))
Spacer(Modifier.width(8.dp))
Text(label, style = MaterialTheme.typography.bodyMedium)
}
Text(count.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}
}
@Composable
private fun CheckGrid4Column(
    items: List<DiagnosticCheckItem>,
    onItemClick: (DiagnosticCheckItem) -> Unit
) {

Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)) {
items.chunked(4).forEach { rowItems ->
Row(
modifier = Modifier.fillMaxWidth(),
horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)
) {
rowItems.forEach { item ->
Column(
modifier = Modifier
.weight(1f)
.clickable { onItemClick(item) },
horizontalAlignment = Alignment.CenterHorizontally,
verticalArrangement = Arrangement.spacedBy(4.dp)
) {
Box(contentAlignment = Alignment.BottomEnd) {
Box(
modifier = Modifier
.size(52.dp)
.clip(CircleShape)
.background(BansilColors.SecondarySurface)
.border(1.dp, BansilColors.Border, CircleShape),
contentAlignment = Alignment.Center
) {
Icon(
imageVector = item.icon,
contentDescription = item.title,
tint = BansilColors.PrimaryText,
modifier = Modifier.size(24.dp)
)
}
// Status Badge Overlay
val badgeIcon = when (item.status) {
CheckStatus.NORMAL -> Icons.Outlined.CheckCircle
CheckStatus.ISSUE_DETECTED -> Icons.Outlined.Error
CheckStatus.NOT_SUPPORTED -> Icons.Outlined.Block
else -> null
}
val badgeTint = when (item.status) {
CheckStatus.NORMAL -> BansilColors.PrimaryYellow
CheckStatus.ISSUE_DETECTED -> Color(0xFFFF6B6B)
else -> BansilColors.SecondaryText
}
badgeIcon?.let {
Icon(
imageVector = it,
contentDescription = item.status.label,
tint = badgeTint,
modifier = Modifier
.size(18.dp)
.clip(CircleShape)
.background(BansilColors.PrimaryBackground)
)
}
}
Text(
text = item.title,
style = MaterialTheme.typography.labelMedium,
textAlign = TextAlign.Center,
maxLines = 2,
overflow = TextOverflow.Ellipsis
)
}
}
// Fill trailing empty slots on final row to preserve strict 4-column geometry
repeat(4 - rowItems.size) {
Spacer(modifier = Modifier.weight(1f))
}
}
}
}
}
@Composable
private fun InteractiveTestDialog(
item: DiagnosticCheckItem,
engine: PhoneCheckupEngine,
onResult: (CheckStatus, String) -> Unit,
onDismiss: () -> Unit
) {
val scope = rememberCoroutineScope()
val focusRequester = remember { FocusRequester() }
var detectedKeyPress by remember { mutableStateOf(false) }
var touchConfirmed by remember { mutableStateOf(false) }
    LaunchedEffect(item.id) {
        if (item.id == "int_buttons") {
            delay(150L)
            runCatching { focusRequester.requestFocus() }
        }
    }
AlertDialog(
onDismissRequest = onDismiss,
containerColor = BansilColors.PrimaryCard,
title = { Text(item.title, color = BansilColors.PrimaryText) },
text = {
Column(
modifier = Modifier
.focusRequester(focusRequester)
.focusable()
.onKeyEvent { event ->
if (event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
) {
detectedKeyPress = true
true
} else false
},
verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
) {
Text("Status: ${item.status.label}", style = MaterialTheme.typography.labelMedium, color = BansilColors.PrimaryYellow)
Text(item.detail, style = MaterialTheme.typography.bodyMedium)
when (item.id) {
"int_buttons" -> {
Text(
text = if (detectedKeyPress) "Hardware Volume key press detected!" else "Press Volume Up or Volume Down on your phone now.",
color = BansilColors.PrimaryYellow
)
}
"int_vibration" -> {
Button(
onClick = {
val ok = engine.triggerTestVibration()
if (!ok) onResult(CheckStatus.NOT_SUPPORTED, "No vibrator motor available")
},
colors = ButtonDefaults.buttonColors(containerColor = BansilColors.PrimaryYellow, contentColor = BansilColors.PrimaryBackground)
) { Text("Trigger Vibration Pulse", fontWeight = FontWeight.Bold) }
}
"int_speaker" -> {
Button(
onClick = { scope.launch { engine.playSpeakerTestTone() } },
colors = ButtonDefaults.buttonColors(containerColor = BansilColors.PrimaryYellow, contentColor = BansilColors.PrimaryBackground)
) { Text("Play 440Hz Test Tone", fontWeight = FontWeight.Bold) }
}
"int_touch" -> {
Box(
modifier = Modifier
.fillMaxWidth()
.height(84.dp)
.clip(BansilTokens.ShapeContainer)
.background(if (touchConfirmed) BansilColors.YellowSubtle else BansilColors.SecondarySurface)
.border(1.dp, BansilColors.PrimaryYellow, BansilTokens.ShapeContainer)
.clickable { touchConfirmed = true },
contentAlignment = Alignment.Center
) {
Text(
text = if (touchConfirmed) "Touch Input Verified ✓" else "Tap Inside This Pad to Test Touch",
color = BansilColors.PrimaryYellow,
fontWeight = FontWeight.Bold
)
}
}
"int_fingerprint" -> {
val status = engine.checkBiometricAvailability(strongOnly = true)
Text("Hardware Check: ${status.label}", color = BansilColors.PrimaryYellow)
}
"int_face" -> {
val status = engine.checkBiometricAvailability(strongOnly = false)
Text("Biometric Check: ${status.label}", color = BansilColors.PrimaryYellow)
}
"int_charging" -> {
val plugged = engine.isCableChargingConnected()
Text(
text = if (plugged) "Charging cable detected!" else "No charging cable currently connected.",
color = BansilColors.PrimaryYellow
)
}
"int_headphones" -> {
val connected = engine.isWiredHeadsetConnected()
Text(
text = if (connected) "Wired headset audio output detected!" else "No wired headphones detected.",
color = BansilColors.PrimaryYellow
)
}
}
Text("Tip: ${item.troubleshootingTip}", style = MaterialTheme.typography.bodyMedium)
}
},
confirmButton = {
if (item.category == CheckCategory.INTERACTIVE) {
TextButton(onClick = { onResult(CheckStatus.NORMAL, "Verified working by user") }) {
Text("Working (Normal)", color = BansilColors.PrimaryYellow, fontWeight = FontWeight.Bold)
}
} else {
TextButton(onClick = onDismiss) {
Text("Close", color = BansilColors.PrimaryYellow)
}
}
},
dismissButton = {
if (item.category == CheckCategory.INTERACTIVE) {
TextButton(onClick = { onResult(CheckStatus.ISSUE_DETECTED, "User reported hardware issue") }) {
Text("Report Issue", color = Color(0xFFFF6B6B))
}
}
}
)
}