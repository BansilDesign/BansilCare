package `in`.bansil.care.features.storage

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import `in`.bansil.care.core.common.DeviceTelemetryProvider
import `in`.bansil.care.core.design.BansilColors
import `in`.bansil.care.core.design.BansilTokens
import `in`.bansil.care.core.design.components.LiquidGlassCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

@Composable
fun StorageCleanerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scanner = remember { StorageScannerEngine(context) }

    val requiredPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    var hasStoragePermission by remember {
        mutableStateOf(
            requiredPermissions.any {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasStoragePermission = result.values.any { it }
    }

    var scanJob by remember { mutableStateOf<Job?>(null) }
    var isScanning by remember { mutableStateOf(false) }
    var scannedCount by remember { mutableIntStateOf(0) }
    var scannedBytes by remember { mutableLongStateOf(0L) }
    var activeCategoryLabel by remember { mutableStateOf("Idle") }
    var allItems by remember { mutableStateOf<List<ScannedFileItem>>(emptyList()) }
    var selectedTier by remember { mutableStateOf(StorageFilterTier.MB_10) }
    var selectedCategory by remember { mutableStateOf<FileCategory?>(null) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showConfirmDelete by remember { mutableStateOf(false) }

    // Android 11+ MediaStore Trash/Delete Request Launcher
    val deleteRequestLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK) {
            val removedCount = selectedIds.size
            allItems = allItems.filterNot { it.id in selectedIds }
            selectedIds = emptySet()
            statusMessage = "Safely deleted $removedCount selected item(s)."
        } else {
            statusMessage = "Deletion cancelled by user."
        }
    }

    fun startScan() {
        scanJob?.cancel()
        selectedIds = emptySet()
        statusMessage = null
        isScanning = true
        scanJob = scope.launch {
            scanner.scanMediaStore(minSizeBytes = 0L)
                .flowOn(Dispatchers.IO)
                .collect { event ->
                    when (event) {
                        is ScanProgressEvent.Scanning -> {
                            scannedCount = event.filesScanned
                            scannedBytes = event.matchedBytes
                            activeCategoryLabel = event.currentCategory
                        }
                        is ScanProgressEvent.Completed -> {
                            scannedCount = event.totalScanned
                            allItems = event.items
                            scannedBytes = event.items.sumOf { it.sizeBytes }
                            isScanning = false
                        }
                    }
                }
        }
    }

    fun executeSafeDeletion() {
        val targets = allItems.filter { it.id in selectedIds }
        if (targets.isEmpty()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val pi = MediaStore.createDeleteRequest(context.contentResolver, targets.mapNotNull { it.contentUri })
            deleteRequestLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
        } else {
            var deleted = 0
                       targets.forEach { item ->
                try {
                    item.contentUri?.let { uri ->
                        if (context.contentResolver.delete(uri, null, null) > 0) deleted++
                    }
                } catch (_: Exception) { }
            }

            allItems = allItems.filterNot { it.id in selectedIds }
            selectedIds = emptySet()
            statusMessage = "Deleted $deleted file(s)."
        }
    }

    val visibleItems = remember(allItems, selectedTier, selectedCategory) {
        StorageScannerEngine.filterItems(allItems, selectedTier, selectedCategory)
    }

    if (showConfirmDelete) {
        AlertDialog(
            onDismissRequest = { showConfirmDelete = false },
            containerColor = BansilColors.PrimaryCard,
            title = { Text("Confirm File Deletion", color = BansilColors.PrimaryText) },
            text = {
                Text(
                    "Permanently delete ${selectedIds.size} selected file(s)? BansilCare never deletes personal files automatically.",
                    color = BansilColors.SecondaryText
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showConfirmDelete = false
                    executeSafeDeletion()
                }) {
                    Text("Delete", color = BansilColors.PrimaryYellow, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDelete = false }) {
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
            .padding(horizontal = BansilTokens.SpaceMD, vertical = BansilTokens.SpaceSM),
        verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
    ) {
        // Top Bar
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
                Text("Storage Cleaner", style = MaterialTheme.typography.titleLarge)
            }
            if (selectedIds.isNotEmpty()) {
                Button(
                    onClick = { showConfirmDelete = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BansilColors.PrimaryYellow,
                        contentColor = BansilColors.PrimaryBackground
                    ),
                    shape = BansilTokens.ShapePill
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Delete (${selectedIds.size})", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (!hasStoragePermission) {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)) {
                    Text("Media & Storage Access Required", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "BansilCare uses Android MediaStore to find large files, leftover APKs, and duplicates without accessing private app sandboxes.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = { permissionLauncher.launch(requiredPermissions) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BansilColors.PrimaryYellow,
                            contentColor = BansilColors.PrimaryBackground
                        ),
shape = BansilTokens.ShapeButton
) {
Text("Grant Media Access", fontWeight = FontWeight.Bold)
}
}
}
} else {
// Scan Control & Progress Card
LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
Column(verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)) {
Row(
modifier = Modifier.fillMaxWidth(),
horizontalArrangement = Arrangement.SpaceBetween,
verticalAlignment = Alignment.CenterVertically
) {
Column {
Text("Scanned: $scannedCount files", style = MaterialTheme.typography.titleMedium)
Text(
"Matched: ${DeviceTelemetryProvider.formatBytes(scannedBytes)} • $activeCategoryLabel",
style = MaterialTheme.typography.bodyMedium
)
}
if (isScanning) {
OutlinedButton(
onClick = {
scanJob?.cancel()
isScanning = false
activeCategoryLabel = "Cancelled"
},
border = ButtonDefaults.outlinedButtonBorder(enabled = true)
) {
Icon(Icons.Outlined.Cancel, contentDescription = null, tint = BansilColors.PrimaryYellow)
Spacer(Modifier.width(4.dp))
Text("Cancel", color = BansilColors.PrimaryYellow)
}
} else {
Button(
onClick = ::startScan,
colors = ButtonDefaults.buttonColors(
containerColor = BansilColors.PrimaryYellow,
contentColor = BansilColors.PrimaryBackground
),
shape = BansilTokens.ShapeButton
) {
Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
Spacer(Modifier.width(4.dp))
Text("Scan Storage", fontWeight = FontWeight.Bold)
}
}
}
if (isScanning) {
LinearProgressIndicator(
modifier = Modifier.fillMaxWidth(),
color = BansilColors.PrimaryYellow,
trackColor = BansilColors.SecondarySurface
)
}
statusMessage?.let {
Text(text = it, style = MaterialTheme.typography.labelMedium, color = BansilColors.PrimaryYellow)
}
}
}
// Size Filter Chips
Row(
modifier = Modifier
.fillMaxWidth()
.horizontalScroll(rememberScrollState()),
horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)
) {
StorageFilterTier.entries.forEach { tier ->
FilterChip(
selected = selectedTier == tier,
onClick = { selectedTier = tier },
label = { Text(tier.label) },
colors = FilterChipDefaults.filterChipColors(
selectedContainerColor = BansilColors.PrimaryYellow,
selectedLabelColor = BansilColors.PrimaryBackground,
containerColor = BansilColors.SecondarySurface,
labelColor = BansilColors.PrimaryText
)
)
}
}
// Category Filter Chips
Row(
modifier = Modifier
.fillMaxWidth()
.horizontalScroll(rememberScrollState()),
horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)
) {
FilterChip(
selected = selectedCategory == null,
onClick = { selectedCategory = null },
label = { Text("All Categories") }
)
FileCategory.entries.forEach { cat ->
FilterChip(
selected = selectedCategory == cat,
onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
label = { Text(cat.label) }
)
}
}
// File Results List
LazyColumn(
modifier = Modifier.weight(1f),
verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS),
contentPadding = PaddingValues(bottom = 96.dp)
) {
items(visibleItems, key = { it.id }) { item ->
val checked = item.id in selectedIds
LiquidGlassCard(
modifier = Modifier.fillMaxWidth(),
borderColor = if (checked) BansilColors.PrimaryYellow else BansilColors.Border,
onClick = {
selectedIds = if (checked) selectedIds - item.id else selectedIds + item.id
}
) {
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceSM)
) {
Checkbox(
checked = checked,
onCheckedChange = { isChecked ->
selectedIds = if (isChecked) selectedIds + item.id else selectedIds - item.id
},
colors = CheckboxDefaults.colors(checkedColor = BansilColors.PrimaryYellow)
)
Column(modifier = Modifier.weight(1f)) {
Text(
text = item.displayName,
style = MaterialTheme.typography.titleMedium,
maxLines = 1,
overflow = TextOverflow.Ellipsis
)
Text(
text = "${DeviceTelemetryProvider.formatBytes(item.sizeBytes)} • ${item.category.label}",
style = MaterialTheme.typography.labelMedium,
color = BansilColors.PrimaryYellow
)
Text(
text = item.relativeLocation,
style = MaterialTheme.typography.bodyMedium,
maxLines = 1,
overflow = TextOverflow.Ellipsis
)
}
IconButton(onClick = {
runCatching {
val viewIntent = Intent(Intent.ACTION_VIEW).apply {
setDataAndType(item.contentUri, item.mimeType)
addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
context.startActivity(viewIntent)
}
}) {
Icon(
imageVector = Icons.Outlined.FolderOpen,
contentDescription = "Preview",
tint = BansilColors.SecondaryText
)
}
}
}
}
}
}
}
}