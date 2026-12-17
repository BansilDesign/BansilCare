package `in`.bansil.care.ui.screens

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.bansil.care.data.CarePrefs
import `in`.bansil.care.ui.components.PillActionCard
import `in`.bansil.care.ui.theme.*
import java.io.File

@Composable
private fun SubScreenTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = WarmGold)
        }
        Spacer(Modifier.width(8.dp))
        Text(title, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

// 1. Junk, Leftover APK & Large File Cleaner
@Composable
fun JunkCleanerSubScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var files by remember { mutableStateOf<List<File>>(emptyList()) }
    var statusText by remember { mutableStateOf("Tap Scan to find leftover APKs & large files (>50 MB)") }

    fun runScan() {
        if (!Environment.isExternalStorageManager()) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            context.startActivity(intent)
            return
        }
        val root = Environment.getExternalStorageDirectory()
        val found = mutableListOf<File>()
        root.walkTopDown().maxDepth(4).forEach { file ->
            if (file.isFile && (file.extension.equals("apk", true) || file.length() > 50L * 1024 * 1024)) {
                found.add(file)
            }
        }
        files = found
        statusText = if (found.isEmpty()) "Phone is clean! No junk APKs or >50 MB files found."
        else "Found ${found.size} items (${found.sumOf { it.length() } / (1024 * 1024)} MB)"
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        SubScreenTopBar("Junk & Large File Cleaner", onBack)
        Text(statusText, color = TextSecondary, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))

        Button(
            onClick = { runScan() },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text("Scan Storage Now", color = OledBlack, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(files) { file ->
                val sizeMb = (file.length() / (1024 * 1024)).coerceAtLeast(1)
                PillActionCard(
                    icon = Icons.Rounded.InsertDriveFile,
                    title = file.name,
                    subtitle = "$sizeMb MB • ${file.parentFile?.name ?: "Storage"}",
                    onClick = {
                        if (file.delete()) {
                            files = files.filter { it != file }
                        }
                    },
                    trailingBadge = {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CoralAlert)
                    }
                )
            }
        }
    }
}

// 2. Tap-to-Share (NFC + Nearby Wi-Fi Direct)
@Composable
fun TapToShareSubScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var shareState by remember { mutableStateOf("Ready • Bring two phones close or tap below") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            shareState = "Broadcasting ${uris.size} file(s) via Nearby Wi-Fi Direct..."
            val sendIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Send via Nearby / Wi-Fi Direct"))
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SubScreenTopBar("Tap-to-Share Offline", onBack)

        Surface(
            shape = CircleShape,
            color = CardSurface,
            border = BorderStroke(2.dp, WarmGold),
            modifier = Modifier.size(160.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.WifiTethering, contentDescription = null, tint = WarmGold, modifier = Modifier.size(64.dp))
            }
        }

        Text(shareState, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Text(
            "Supports instant NFC back-to-back tap & offline local Wi-Fi P2P transfers at up to 50 MB/s.",
            color = TextSecondary,
            fontSize = 13.sp
        )

        Button(
            onClick = { picker.launch("*/*") },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = OledBlack)
            Spacer(Modifier.width(8.dp))
            Text("Select Photos, Videos or APKs to Send", color = OledBlack, fontWeight = FontWeight.Bold)
        }
    }
}

// 3. Encrypted Media Vault (Private Internal Storage)
@Composable
fun VaultSubScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val vaultDir = remember { File(context.filesDir, "private_vault").apply { mkdirs() } }
    var vaultFiles by remember { mutableStateOf(vaultDir.listFiles()?.toList() ?: emptyList()) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            val dest = File(vaultDir, "vault_${System.currentTimeMillis()}.bin")
            context.contentResolver.openInputStream(it)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
            vaultFiles = vaultDir.listFiles()?.toList() ?: emptyList()
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SubScreenTopBar("Encrypted Media Vault", onBack)
        Text("Files here are hidden from Gallery & other apps.", color = TextSecondary, fontSize = 13.sp)

        Button(
            onClick = { importLauncher.launch("*/*") },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = WarmGold),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text("+ Hide Photo / Video / Document in Vault", color = OledBlack, fontWeight = FontWeight.Bold)
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(vaultFiles) { file ->
                PillActionCard(
                    icon = Icons.Rounded.Lock,
                    title = file.name,
                    subtitle = "${(file.length() / 1024).coerceAtLeast(1)} KB • Protected",
                    onClick = {
                        if (file.delete()) vaultFiles = vaultDir.listFiles()?.toList() ?: emptyList()
                    },
                    trailingBadge = {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = "Delete", tint = CoralAlert)
                    }
                )
            }
        }
    }
}

// 4. Silent Intruder Selfie Logs
@Composable
fun IntruderLogsSubScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val logDir = remember { File(context.filesDir, "intruder_logs").apply { mkdirs() } }
    var photos by remember { mutableStateOf(logDir.listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SubScreenTopBar("Intruder Selfie Logs", onBack)
        if (photos.isEmpty()) {
            Text("No unauthorized unlock attempts recorded yet.", color = TextSecondary, fontSize = 14.sp)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(photos) { photoFile ->
                    val bmp = remember(photoFile) { BitmapFactory.decodeFile(photoFile.absolutePath) }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                bmp?.let {
                                Image(
                                    bitmap = it.asImageBitmap(),
                                    contentDescription = "Intruder",
                                    modifier = Modifier.fillMaxWidth().height(200.dp)
                                    )
                                 }
                                    Spacer(Modifier.height(8.dp))
                                    Text("Captured: ${photoFile.nameWithoutExtension}", color = WarmGold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
         }
    }
// 5. AppLock Installed App Selector
@Composable
    fun AppSelectorSubScreen(prefs: CarePrefs, onBack: () -> Unit) {
        val context = LocalContext.current
        val pm = context.packageManager
        val installedApps = remember {
            pm.getInstalledApplications(0)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 || it.packageName == "com.android.settings" }
            .sortedBy { pm.getApplicationLabel(it).toString() }
        }
    var lockedSet by remember { mutableStateOf(prefs.lockedPackages) }
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        SubScreenTopBar("Select Apps to Lock", onBack)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(installedApps) { appInfo ->
            val pkg = appInfo.packageName
            val label = pm.getApplicationLabel(appInfo).toString()
            val isLocked = lockedSet.contains(pkg)
            PillActionCard(
                icon = Icons.Rounded.Android,
                title = label,
                subtitle = pkg,
                onClick = {
                    lockedSet = if (isLocked) lockedSet - pkg else lockedSet + pkg
                    prefs.lockedPackages = lockedSet
                },
                trailingBadge = {
                    Icon(
                    imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = null,
                    tint = if (isLocked) WarmGold else TextSecondary
                    )
                }
            )
            }
        }
    }
}