package `in`.bansil.care.features.storage

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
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
import androidx.compose.material.icons.outlined.*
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
import kotlinx.coroutines.withContext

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

    val volumes = remember { scanner.detectStorageVolumes() }
    var selectedVolume by remember { mutableStateOf(volumes.first()) }
    var scanJob by remember { mutableStateOf<Job?>(null) }
    var isScanning by remember { mutableStateOf(false) }
    var scannedCount by remember { mutableIntStateOf(0) }
    var scannedBytes by remember { mutableLongStateOf(0L) }
    var activeCategoryLabel by remember { mutableStateOf("Idle") }
    var allItems by remember { mutableStateOf<List<ScannedFileItem>>(emptyList()) }
    var selectedTier by remember { mutableStateOf(StorageFilterTier.MB_10) }
    var selectedCategory by remember { mutableStateOf<FileCategory?>(null) }
    var selectedSort by remember { mutableStateOf(StorageSortOption.SIZE_DESC) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showConfirmDelete by remember { mutableStateOf(false) }

    // SAF Copy / Move Target State
    var pendingSafActionItem by remember { mutableStateOf<ScannedFileItem?>(null) }
    var pendingSafIsMove by remember { mutableStateOf(false) }
    var itemAwaitingMoveOriginalDelete by remember { mutableStateOf<ScannedFileItem?>(null) }

    val deleteRequestLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK) {
            val removedIds = itemAwaitingMoveOriginalDelete?.let { setOf(it.id) } ?: selectedIds
            allItems = allItems.filterNot { it.id in removedIds }
            if (itemAwaitingMoveOriginalDelete == null) selectedIds = emptySet()
            itemAwaitingMoveOriginalDelete = null
            statusMessage = "Operation completed and original file(s) removed."
        } else {
            itemAwaitingMoveOriginalDelete = null
            statusMessage = "Original file deletion cancelled by user."
        }
    }

    fun requestSingleItemDeletion(target: ScannedFileItem) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && target.contentUri != null) {
            itemAwaitingMoveOriginalDelete = target
            val pi = MediaStore.createDeleteRequest(context.contentResolver, listOf(target.contentUri))
            deleteRequestLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
        } else {
            target.contentUri?.let { uri ->
                runCatching {
                    if (context.contentResolver.delete(uri, null, null) > 0) {
                        allItems = allItems.filterNot { it.id == target.id }
                        statusMessage = "Move complete: verified copy & removed original."
                    }
                }
            }
            itemAwaitingMoveOriginalDelete = null
        }
    }

    val safFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        val item = pendingSafActionItem
        val isMove = pendingSafIsMove
        pendingSafActionItem = null
        if (treeUri == null || item == null) {
            statusMessage = "Destination folder selection cancelled."
            return@rememberLauncherForActivityResult
        }

        scope.launch {
            statusMessage = "Copying ${item.displayName}..."
            val destUri = withContext(Dispatchers.IO) {
                scanner.copyFileToSafDirectory(item, treeUri)
            }
            if (destUri != null) {
                if (isMove) {
                    statusMessage = "Copy verified. Confirm removal of original file."
                    itemAwaitingMoveOriginalDelete = item
                } else {
                    statusMessage = "Verified copy saved: ${item.displayName}"
                }
            } else {
                statusMessage = "Copy failed or destination verification failed. Original file untouched."
            }
        }
    }

    fun startScan(volume: DetectedStorageVolume = selectedVolume) {
        scanJob?.cancel()
        selectedIds = emptySet()
        statusMessage = null
        if (!volume.isAvailable) {
            allItems = emptyList()
            scannedCount = 0
            scannedBytes = 0L
            activeCategoryLabel = "${volume.type.label} is unavailable"
            return
        }
        isScanning = true
        scanJob = scope.launch {
            scanner.scanVolume(volume)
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

    fun executeSafeBatchDeletion() {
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

    val visibleItems = remember(allItems, selectedTier, selectedCategory, selectedSort) {
        StorageScannerEngine.filterAndSortItems(allItems, selectedTier, selectedCategory, selectedSort)
    }

    // Move Confirmation Dialog after Copy Verification
    itemAwaitingMoveOriginalDelete?.let { moveTarget ->
        AlertDialog(
            onDismissRequest = { itemAwaitingMoveOriginalDelete = null },
            containerColor = BansilColors.PrimaryCard,
            title = { Text("Copy Verified — Remove Original?", color = BansilColors.PrimaryText) },
            text = {
                Text(
                    "\"${moveTarget.displayName}\" was copied and verified at the destination. Delete the original file now to complete the move?",
                    color = BansilColors.SecondaryText
                )
            },
            confirmButton = {
                TextButton(onClick = { requestSingleItemDeletion(moveTarget) }) {
Text("Remove Original", color = BansilColors.PrimaryYellow, fontWeight = FontWeight.Bold)
}
},
dismissButton = {
TextButton(onClick = {
itemAwaitingMoveOriginalDelete = null
statusMessage = "Kept both copies."
}) {
Text("Keep Both", color = BansilColors.SecondaryText)
}
}
)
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
executeSafeBatchDeletion()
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
verticalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)
) {
// Header
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Row(verticalAlignment = Alignment.CenterVertically) {
IconButton(onClick = onBack) {
Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = BansilColors.PrimaryText)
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
"BansilCare uses MediaStore and Storage Access Framework to inspect files safely without bypassing Android permissions.",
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
// 1. Storage Volume Selector (Internal, SD Card, USB OTG)
Row(
modifier = Modifier
.fillMaxWidth()
.horizontalScroll(rememberScrollState()),
horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)
) {
volumes.forEach { vol ->
FilterChip(
selected = selectedVolume.type == vol.type,
onClick = {
selectedVolume = vol
startScan(vol)
},
label = {
Text(if (vol.isAvailable) vol.type.label else "${vol.type.label} (Unavailable)")
},
colors = FilterChipDefaults.filterChipColors(
selectedContainerColor = BansilColors.PrimaryYellow,
selectedLabelColor = BansilColors.PrimaryBackground
)
)
}
}
// 2. Scan Progress Card
LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
Row(
modifier = Modifier.fillMaxWidth(),
horizontalArrangement = Arrangement.SpaceBetween,
verticalAlignment = Alignment.CenterVertically
) {
Column(modifier = Modifier.weight(1f)) {
Text("${selectedVolume.type.label}: $scannedCount files", style = MaterialTheme.typography.titleMedium)
Text(
"${DeviceTelemetryProvider.formatBytes(scannedBytes)} • $activeCategoryLabel",
style = MaterialTheme.typography.bodyMedium
)
}
if (isScanning) {
OutlinedButton(onClick = {
scanJob?.cancel()
isScanning = false
activeCategoryLabel = "Cancelled"
}) {
Text("Cancel", color = BansilColors.PrimaryYellow)
}
} else {
Button(
onClick = { startScan(selectedVolume) },
enabled = selectedVolume.isAvailable,
colors = ButtonDefaults.buttonColors(
containerColor = BansilColors.PrimaryYellow,
contentColor = BansilColors.PrimaryBackground
),
shape = BansilTokens.ShapeButton
) {
Text("Scan", fontWeight = FontWeight.Bold)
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
// 3. Size & Sort Filters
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
label = { Text(tier.label) }
)
}
}
Row(
modifier = Modifier
.fillMaxWidth()
.horizontalScroll(rememberScrollState()),
horizontalArrangement = Arrangement.spacedBy(BansilTokens.SpaceXS)
) {
StorageSortOption.entries.forEach { sortOpt ->
FilterChip(
selected = selectedSort == sortOpt,
onClick = { selectedSort = sortOpt },
label = { Text("Sort: ${sortOpt.label}") }
)
}
}
// 4. File List with Preview, Copy, Move & Share Actions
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
Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically
) {
Checkbox(
checked = checked,
onCheckedChange = { isChecked ->
selectedIds = if (isChecked) selectedIds + item.id else selectedIds - item.id
},
colors = CheckboxDefaults.colors(checkedColor = BansilColors.PrimaryYellow)
)
Column(modifier = Modifier.weight(1f)) {
Text(item.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
Text(
"${DeviceTelemetryProvider.formatBytes(item.sizeBytes)} • ${item.category.label} • ${item.formattedModifiedDate()}",
style = MaterialTheme.typography.labelMedium,
color = BansilColors.PrimaryYellow
)
Text(item.relativeLocation, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
}
// Action Row: Preview, Copy, Move, Share
Row(
modifier = Modifier.fillMaxWidth(),
horizontalArrangement = Arrangement.End
) {
TextButton(onClick = {
item.contentUri?.let { uri ->
runCatching {
val viewIntent = Intent(Intent.ACTION_VIEW).apply {
setDataAndType(uri, item.mimeType)
addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
context.startActivity(viewIntent)
}
}
}) { Text("Preview", color = BansilColors.SecondaryText) }
TextButton(onClick = {
pendingSafActionItem = item
pendingSafIsMove = false
safFolderPicker.launch(null)
}) { Text("Copy", color = BansilColors.PrimaryYellow) }
TextButton(onClick = {
pendingSafActionItem = item
pendingSafIsMove = true
safFolderPicker.launch(null)
}) { Text("Move", color = BansilColors.PrimaryYellow) }
TextButton(onClick = {
item.contentUri?.let { uri ->
runCatching {
val shareIntent = Intent(Intent.ACTION_SEND).apply {
type = item.mimeType
putExtra(Intent.EXTRA_STREAM, uri)
addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
context.startActivity(Intent.createChooser(shareIntent, "Share ${item.displayName}"))
}
}
}) { Text("Share", color = BansilColors.SecondaryText) }
}
}
}
}
}
}
}
}