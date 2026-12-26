package `in`.bansil.care.features.permissions

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import `in`.bansil.care.core.design.BansilColors
import `in`.bansil.care.core.design.BansilTokens
import `in`.bansil.care.core.design.components.LiquidGlassCard
import `in`.bansil.care.features.scrollsense.ScrollSenseAccessibilityService

data class PermissionAuditItem(
    val title: String,
    val featureName: String,
    val reason: String,
    val isGranted: Boolean,
    val openSettingsAction: () -> Unit
)

@Composable
fun PermissionCentreScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var refreshKey by remember { mutableIntStateOf(0) }
    val isAccessibilityConnected by ScrollSenseAccessibilityService.isServiceConnected.collectAsState()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refreshKey++
    }

    val permissions = remember(refreshKey, isAccessibilityConnected) {
        buildPermissionList(context, isAccessibilityConnected)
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = BansilColors.PrimaryText)
            }
            Text("Permission Centre", style = MaterialTheme.typography.titleLarge)
        }

        // Android 13+ Restricted Settings Guide for Sideloaded APKs
        LiquidGlassCard(modifier = Modifier.fillMaxWidth(), borderColor = BansilColors.PrimaryYellow) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = BansilColors.PrimaryYellow)
                    Spacer(Modifier.width(8.dp))
                    Text("Android 13–16 Restricted Settings Guide", style = MaterialTheme.typography.titleMedium, color = BansilColors.PrimaryYellow)
                }
                Text(
                    text = "If Android grays out Accessibility Service when installed from the BansilCare website: Open Android Settings → Apps → BansilCare → tap the top-right ⋮ menu → 'Allow restricted settings', then return here to enable ScrollSense.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                            )
                        }
                    },
                    shape = BansilTokens.ShapeButton
                ) {
                    Text("Open BansilCare App Info", color = BansilColors.PrimaryYellow)
                }
            }
        }

        // Individual Permission Cards
        permissions.forEach { item ->
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium)
                            Text("Required for: ${item.featureName}", style = MaterialTheme.typography.labelMedium, color = BansilColors.PrimaryYellow)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (item.isGranted) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = if (item.isGranted) BansilColors.PrimaryYellow else BansilColors.SecondaryText,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (item.isGranted) "Granted" else "Not Granted",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(item.reason, style = MaterialTheme.typography.bodyMedium)
                    if (!item.isGranted) {
                        Button(
                            onClick = item.openSettingsAction,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BansilColors.PrimaryYellow,
                                contentColor = BansilColors.PrimaryBackground
                            ),
                            shape = BansilTokens.ShapeButton
                        ) {
                            Text("Enable in Settings", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Manufacturer Background Execution Guide
        Text("OEM BACKGROUND & BATTERY GUIDE", style = MaterialTheme.typography.labelMedium, color = BansilColors.PrimaryYellow)
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("• Samsung (One UI): Settings → Apps → BansilCare → Battery → Unrestricted.", style = MaterialTheme.typography.bodyMedium)
                Text("• Xiaomi / Redmi / Poco (MIUI / HyperOS): Enable 'Autostart' in Security App and set Battery Saver to 'No restrictions'.", style = MaterialTheme.typography.bodyMedium)
                Text("• OnePlus / Oppo / Vivo: Allow 'Auto-launch' and 'Background activity' in App Management.", style = MaterialTheme.typography.bodyMedium)
            }
        }

        Spacer(modifier = Modifier.height(84.dp))
    }
}

private fun buildPermissionList(context: Context, accessibilityConnected: Boolean): List<PermissionAuditItem> {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val usageGranted = appOps.unsafeCheckOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS,
        Process.myUid(),
        context.packageName
    ) == AppOpsManager.MODE_ALLOWED

    val overlayGranted = Settings.canDrawOverlays(context)
    val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else true

    val mediaGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
    } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

    val cameraGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    val micGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    val openAppDetails = {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
            )
        }
        Unit
    }

    return listOf(
        PermissionAuditItem(
            title = "Usage Access",
            featureName = "Screen Time & App Cache Scanner",
            reason = "Reads foreground app durations and StorageStatsManager cache sizes locally.",
            isGranted = usageGranted,
            openSettingsAction = { runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } }
),
PermissionAuditItem(
title = "Accessibility Service",
featureName = "ScrollSense",
reason = "Detects short-form video feed transitions (Reels, Shorts, TikTok, Spotlight) without reading private messages.",
isGranted = accessibilityConnected,
openSettingsAction = { runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } }
),
PermissionAuditItem(
title = "Display Over Other Apps",
featureName = "Floating Speed Bar, Charging Bar & ScrollSense Bar",
reason = "Renders optional user-authorized compact floating indicators and Gentle Interruption reminders.",
isGranted = overlayGranted,
openSettingsAction = {
runCatching {
context.startActivity(
Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
)
}
}
),
PermissionAuditItem(
title = "Notifications",
featureName = "Live Speed & Charging Monitors",
reason = "Displays persistent live status notifications when enabled.",
isGranted = notifGranted,
openSettingsAction = {
runCatching {
context.startActivity(
Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
}
)
}
}
),
PermissionAuditItem(
title = "Storage & Media Access",
featureName = "Storage Cleaner",
reason = "Scans large files, leftover APKs, and duplicates across accessible storage.",
isGranted = mediaGranted,
openSettingsAction = openAppDetails
),
PermissionAuditItem(
title = "Camera & Microphone",
featureName = "Phone Checkup Interactive Tests",
reason = "Used only when you explicitly start the Camera or Microphone diagnostic checks.",
isGranted = cameraGranted && micGranted,
openSettingsAction = openAppDetails
)
)
}