package `in`.bansil.care.aod

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.bansil.care.data.CarePrefs
import `in`.bansil.care.ui.theme.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

class DeskClockActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val prefs = CarePrefs(this)

        setContent {
            BansilCareTheme {
                var now by remember { mutableStateOf(Date()) }
                var shiftX by remember { mutableIntStateOf(0) }
                var shiftY by remember { mutableIntStateOf(0) }
                var themeChoice by remember { mutableStateOf(prefs.clockColorTheme) }
                var reminders by remember {
                    mutableStateOf(listOf("💧 Drink Water", "🧘 Take a Break", "💊 Evening Medicine"))
                }

                val accentColor = when (themeChoice) {
                    "Neon" -> Color(0xFF00F5D4)
                    "Pastel" -> Color(0xFFFFB5A7)
                    "Soft" -> Color(0xFFA8DADC)
                    else -> WarmGold
                }

                // 1-second clock tick + 60-second OLED burn-in pixel shift
                LaunchedEffect(Unit) {
                    var ticks = 0
                    while (true) {
                        now = Date()
                        ticks++
                        if (ticks % 60 == 0) {
                            shiftX = (-6..6).random()
                            shiftY = (-6..6).random()
                        }
                        delay(1000L)
                    }
                }

                val timePattern = if (prefs.use24HourClock) "HH:mm" else "hh:mm a"
                val timeStr = SimpleDateFormat(timePattern, Locale.getDefault()).format(now)
                val dateStr = SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(now)

                val batIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val batLevel = batIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 85) ?: 85
                val tempDisplay = if (prefs.useFahrenheit) "82°F • AQI 58" else "28°C • AQI 58"

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .offset { IntOffset(shiftX, shiftY) },
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left Panel: Large StandBy Clock + Weather + Charging
                        Surface(
                            modifier = Modifier.weight(1.1f).fillMaxHeight(),
                            shape = RoundedCornerShape(28.dp),
                            color = Color(0xFF111111),
                            border = BorderStroke(1.dp, Color(0xFF242424))
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = timeStr,
                                    color = accentColor,
                                    fontSize = 68.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(text = dateStr, color = TextPrimary, fontSize = 18.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    Text("☀️ $tempDisplay", color = TextSecondary, fontSize = 14.sp)
                                    Text("⚡ Battery $batLevel%", color = accentColor, fontSize = 14.sp)
                                }
                                // Quick Theme Switcher Pills
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Gold", "Neon", "Pastel", "Soft").forEach { mode ->
                                        Surface(
                                            shape = CircleShape,
                                            color = if (themeChoice == mode) accentColor else CardSurface,
                                            modifier = Modifier.clickable {
                                                themeChoice = mode
                                                prefs.clockColorTheme = mode
                                            }
                                        ) {
                                            Text(
                                                text = mode,
                                                color = if (themeChoice == mode) OledBlack else TextSecondary,
                                                fontSize = 12.sp,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Right Panel: Today's Schedule & Wellness Reminders
                        Surface(
                            modifier = Modifier.weight(0.9f).fillMaxHeight(),
                            shape = RoundedCornerShape(28.dp),
                            color = Color(0xFF111111),
                            border = BorderStroke(1.dp, Color(0xFF242424))
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Today's Focus & Reminders", color = accentColor, fontWeight = FontWeight.Bold)
                                    IconButton(onClick = { finish() }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextSecondary)
                                    }
                                }
                                reminders.forEach { item ->
                                    Surface(
                                        shape = CircleShape,
                                        color = CardSurface,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(10.dp))
                                            Text(item, color = TextPrimary, fontSize = 14.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}