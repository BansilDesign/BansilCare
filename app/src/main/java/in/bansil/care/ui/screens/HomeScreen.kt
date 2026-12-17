package `in`.bansil.care.ui.screens

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.bansil.care.aod.DeskClockActivity
import `in`.bansil.care.data.CarePrefs
import `in`.bansil.care.ui.components.HeroHealthArc
import `in`.bansil.care.ui.components.PillActionCard
import `in`.bansil.care.ui.theme.*
import `in`.bansil.care.widgets.BroomBoostOverlayActivity

@Composable
fun HomeScreen(
    prefs: CarePrefs,
    onNavigateTab: (Int) -> Unit,
    onOpenTapShare: () -> Unit,
    onOpenJunkCleaner: () -> Unit
) {
    val context = LocalContext.current
    val (ramPct, storagePct) = remember { getDeviceMetrics(context) }
    val healthPct = (100 - ((ramPct + storagePct) / 4)).coerceIn(60, 99)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Row: Brand Title + Live Speed Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Bansil",
                    color = TextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic
                )
                Text(
                    text = "CARE",
                    color = WarmGold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.sp
                )
            }

            Surface(
                shape = CircleShape,
                color = CardSurface,
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Text(
                    text = if (prefs.speedMeterEnabled) "↓ Live Speed ON" else "Speed Meter OFF",
                    color = if (prefs.speedMeterEnabled) WarmGold else TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // Hero Arc Gauge
        HeroHealthArc(
            healthPercent = healthPct,
            ramPercent = ramPct,
            storagePercent = storagePct
        )

        // Two Action Pill Buttons: Quick Boost & Deep Scan
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = {
                    context.startActivity(Intent(context, BroomBoostOverlayActivity::class.java))
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = CardSurface),
                border = BorderStroke(1.dp, WarmGold)
            ) {
                Icon(Icons.Rounded.RocketLaunch, contentDescription = null, tint = WarmGold, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Quick Boost", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            }

            Button(
                onClick = onOpenJunkCleaner,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = CardSurface),
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = WarmGold, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Deep Scan", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            }
        }

        // Main Feature Pill Rows
        PillActionCard(
            icon = Icons.Rounded.CleaningServices,
            title = "Junk & Large Files",
            subtitle = "Clean leftover APKs, cache & heavy videos",
            onClick = onOpenJunkCleaner,
            trailingBadge = {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(WarmGold, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = OledBlack, modifier = Modifier.size(18.dp))
                }
            }
        )

        PillActionCard(
            icon = Icons.Rounded.Lock,
            title = "AppLock & Privacy Vault",
            subtitle = if (prefs.appLockEnabled) "Protected • Settings & apps locked" else "Tap to enable Face/PIN lock & Vault",
            onClick = { onNavigateTab(2) }
        )

        PillActionCard(
            icon = Icons.Rounded.HourglassBottom,
            title = "Screen Time & Unlocks",
            subtitle = "${prefs.dailyUnlocksCount} unlocks • ${prefs.dailyNotificationsCount} notifications today",
            onClick = { onNavigateTab(3) }
        )

        PillActionCard(
            icon = Icons.Rounded.Share,
            title = "Tap-to-Share (AirDrop)",
            subtitle = "Offline NFC & Wi-Fi P2P fast file transfer",
            onClick = onOpenTapShare
        )

        PillActionCard(
            icon = Icons.Rounded.Schedule,
            title = "AOD StandBy Desk Clock",
            subtitle = "Launch full-screen clock, weather & calendar",
            onClick = {
                context.startActivity(Intent(context, DeskClockActivity::class.java))
            },
            trailingBadge = {
                Surface(
                    shape = CircleShape,
                    border = BorderStroke(1.dp, WarmGold),
                    color = CardSurface
                ) {
                    Text(
                        text = "Launch",
                        color = WarmGold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        )

        Spacer(modifier = Modifier.height(80.dp))
    }
}

private fun getDeviceMetrics(context: Context): Pair<Int, Int> {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    am.getMemoryInfo(memInfo)
    val ramUsedPct = (((memInfo.totalMem - memInfo.availMem).toDouble() / memInfo.totalMem) * 100).toInt()

    val stat = StatFs(Environment.getDataDirectory().path)
    val totalBytes = stat.blockCountLong * stat.blockSizeLong
    val availBytes = stat.availableBlocksLong * stat.blockSizeLong
    val diskUsedPct = (((totalBytes - availBytes).toDouble() / totalBytes) * 100).toInt()

    return Pair(ramUsedPct.coerceIn(1, 99), diskUsedPct.coerceIn(1, 99))
}
