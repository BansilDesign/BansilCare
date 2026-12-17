package `in`.bansil.care.ui.screens

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.bansil.care.applock.CareDeviceAdminReceiver
import `in`.bansil.care.data.CarePrefs
import `in`.bansil.care.ui.components.PillActionCard
import `in`.bansil.care.ui.components.PillToggleCard
import `in`.bansil.care.ui.theme.TextPrimary

@Composable
fun SecurityScreen(
    prefs: CarePrefs,
    onOpenVault: () -> Unit,
    onOpenIntruderLogs: () -> Unit,
    onOpenAppSelector: () -> Unit
) {
    val context = LocalContext.current
    var appLockOn by remember { mutableStateOf(prefs.appLockEnabled) }
    var biometricOn by remember { mutableStateOf(prefs.biometricUnlockEnabled) }
    var intruderOn by remember { mutableStateOf(prefs.intruderSelfieEnabled) }
    var fakeCrashOn by remember { mutableStateOf(prefs.fakeCrashCoverEnabled) }
    var hideNotifOn by remember { mutableStateOf(prefs.hideLockedNotifications) }
    var iconDisguiseOn by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("AppLock & Privacy Vault", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)

        PillToggleCard(
            icon = Icons.Rounded.Lock,
            title = "Master AppLock Protection",
            subtitle = "Locks Settings, Package Installer & selected apps",
            checked = appLockOn,
            onCheckedChange = {
                appLockOn = it
                prefs.appLockEnabled = it
            }
        )

        PillActionCard(
            icon = Icons.Rounded.Apps,
            title = "Select Locked Apps (${prefs.lockedPackages.size})",
            subtitle = "Choose apps to protect with PIN / Face",
            onClick = onOpenAppSelector
        )

        PillToggleCard(
            icon = Icons.Rounded.Fingerprint,
            title = "Face & Fingerprint Unlock",
            subtitle = "Instant biometric unlock on lock screen",
            checked = biometricOn,
            onCheckedChange = {
                biometricOn = it
                prefs.biometricUnlockEnabled = it
            }
        )

        PillToggleCard(
            icon = Icons.Rounded.CameraFront,
            title = "Silent Intruder Selfie",
            subtitle = "Captures front photo silently on wrong PIN",
            checked = intruderOn,
            onCheckedChange = {
                intruderOn = it
                prefs.intruderSelfieEnabled = it
            }
        )

        PillActionCard(
            icon = Icons.Rounded.AdminPanelSettings,
            title = "Enable Uninstall Protection",
            subtitle = "Activates Device Admin so intruders cannot uninstall",
            onClick = {
                val adminComponent = ComponentName(context, CareDeviceAdminReceiver::class.java)
                val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                    putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
                    putExtra(
                        DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                        "Prevents unauthorized uninstallation of BansilCare AppLock."
                    )
                }
                context.startActivity(intent)
            }
        )

        PillActionCard(
            icon = Icons.Rounded.AccessibilityNew,
            title = "Enable Zero-Lag Lock Service",
            subtitle = "Opens Accessibility (If grayed out: App Info -> ⋮ -> Allow restricted settings)",
            onClick = {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        )

        PillActionCard(
            icon = Icons.Rounded.Info,
            title = "Unlock Restricted Settings (Android 13–17)",
            subtitle = "Opens BansilCare App Info to allow sideloaded permissions",
            onClick = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
                context.startActivity(intent)
            }
        )

        PillToggleCard(
            icon = Icons.Rounded.Warning,
            title = "Fake Crash Decoy Cover",
            subtitle = "Shows 'App keeps stopping' before PIN screen",
            checked = fakeCrashOn,
            onCheckedChange = {
                fakeCrashOn = it
                prefs.fakeCrashCoverEnabled = it
            }
        )

        PillToggleCard(
            icon = Icons.Rounded.NotificationsOff,
            title = "Mask Locked App Notifications",
            subtitle = "Hides sender & message preview until unlocked",
            checked = hideNotifOn,
            onCheckedChange = {
                hideNotifOn = it
                prefs.hideLockedNotifications = it
                if (it) context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        )

        PillToggleCard(
            icon = Icons.Rounded.Calculate,
            title = "Disguise App Icon as Calculator",
            subtitle = "Replaces BansilCare launcher icon & name",
            checked = iconDisguiseOn,
            onCheckedChange = {
                iconDisguiseOn = it
                toggleCalculatorAlias(context, it)
            }
        )

        PillActionCard(
            icon = Icons.Rounded.FolderSpecial,
            title = "Encrypted Media Vault",
            subtitle = "Hide private photos & videos securely in-app",
            onClick = onOpenVault
        )

        PillActionCard(
            icon = Icons.Rounded.PhotoCameraFront,
            title = "View Intruder Selfie Logs",
            subtitle = "Inspect captured photos & failed PIN attempts",
            onClick = onOpenIntruderLogs
        )

        Spacer(modifier = Modifier.height(80.dp))
    }
}

private fun toggleCalculatorAlias(context: Context, enableCalculator: Boolean) {
    val pm = context.packageManager
    val mainComp = ComponentName(context, "in.bansil.care.MainActivity")
    val aliasComp = ComponentName(context, "in.bansil.care.AliasCalculator")
    pm.setComponentEnabledSetting(
        aliasComp,
        if (enableCalculator) android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        else android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        android.content.pm.PackageManager.DONT_KILL_APP
    )
    pm.setComponentEnabledSetting(
        mainComp,
        if (enableCalculator) android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        else android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
        android.content.pm.PackageManager.DONT_KILL_APP
    )
}
