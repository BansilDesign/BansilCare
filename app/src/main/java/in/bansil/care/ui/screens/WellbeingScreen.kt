package `in`.bansil.care.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import `in`.bansil.care.aod.DeskClockActivity
import `in`.bansil.care.data.CarePrefs
import `in`.bansil.care.ui.components.PillActionCard
import `in`.bansil.care.ui.components.PillToggleCard
import `in`.bansil.care.ui.theme.*
import `in`.bansil.care.widgets.*

@Composable
fun WellbeingScreen(prefs: CarePrefs) {
    val context = LocalContext.current
    var selectedRange by remember { mutableStateOf("Day") }
    var excludeDeskClock by remember { mutableStateOf(prefs.excludeDeskClockFromScreenTime) }
    var use24h by remember { mutableStateOf(prefs.use24HourClock) }
    var useFahrenheit by remember { mutableStateOf(prefs.useFahrenheit) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Screen Time & AOD Clock", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)

        // Day / Week / Month Selector
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Day", "Week", "Month").forEach { range ->
                FilterChip(
                    selected = selectedRange == range,
                    onClick = { selectedRange = range },
                    label = { Text(range) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = WarmGold,
                        selectedLabelColor = OledBlack
                    )
                )
            }
        }

        // Screen Time Summary Card (Matching Samsung Digital Wellbeing Card)
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CardSurface,
            border = BorderStroke(1.dp, CardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Screen Time ($selectedRange)", color = TextSecondary, fontSize = 13.sp)
                Text("3 hr 9 min", color = TextPrimary, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "🔓 ${prefs.dailyUnlocksCount} Unlocks   •   🔔 ${prefs.dailyNotificationsCount} Notifications",
                    color = WarmGold,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        PillToggleCard(
            icon = Icons.Rounded.DoNotDisturbOn,
            title = "Exclude Desk Clock from Screen Time",
            subtitle = "Prevents AOD/StandBy desk clock hours from inflating usage",
            checked = excludeDeskClock,
            onCheckedChange = {
                excludeDeskClock = it
                prefs.excludeDeskClockFromScreenTime = it
            }
        )

        Text("Always-On Display & Desk Clock", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)

        PillActionCard(
            icon = Icons.Rounded.AccessTimeFilled,
            title = "Open Full-Screen StandBy Desk Clock",
            subtitle = "Landscape Clock, Calendar, Weather, AQI & Reminders",
            onClick = { context.startActivity(Intent(context, DeskClockActivity::class.java)) }
        )

        PillToggleCard(
            icon = Icons.Rounded.Schedule,
            title = "24-Hour Clock Format",
            subtitle = "Switch between 12h AM/PM and 24h military time",
            checked = use24h,
            onCheckedChange = {
                use24h = it
                prefs.use24HourClock = it
            }
        )

        PillToggleCard(
            icon = Icons.Rounded.Thermostat,
            title = "Weather Unit (°F Fahrenheit)",
            subtitle = "OFF = Celsius (°C) • ON = Fahrenheit (°F)",
            checked = useFahrenheit,
            onCheckedChange = {
                useFahrenheit = it
                prefs.useFahrenheit = it
            }
        )

        Text("Pin Home Screen Widgets (1-Tap)", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)

        PillActionCard(
            icon = Icons.Rounded.CleaningServices,
            title = "Pin 1×1 Animated Broom Cleaner",
            subtitle = "One-tap sweeping brush RAM boost widget",
            onClick = { pinWidget(context, BroomWidgetProvider::class.java) }
        )
        PillActionCard(
            icon = Icons.Rounded.LinearScale,
            title = "Pin 4×1 Status Pill Widget",
            subtitle = "Compact RAM, Storage & Speed bar",
            onClick = { pinWidget(context, StatusPillWidgetProvider::class.java) }
        )
        PillActionCard(
            icon = Icons.Rounded.Dashboard,
            title = "Pin 4×2 System Health Card",
            subtitle = "Dual RAM/Storage rings & Battery temp",
            onClick = { pinWidget(context, HealthCardWidgetProvider::class.java) }
        )
        PillActionCard(
            icon = Icons.Rounded.WatchLater,
            title = "Pin 4×2 Customizable Clock Hub",
            subtitle = "StandBy Clock, Calendar, Weather & To-Do widget",
            onClick = { pinWidget(context, ClockHubWidgetProvider::class.java) }
        )
        PillActionCard(
            icon = Icons.Rounded.Insights,
            title = "Pin 4×2 Screen Time & Unlocks Widget",
            subtitle = "Daily screen time, unlock count & notifications",
            onClick = { pinWidget(context, ScreenTimeWidgetProvider::class.java) }
        )

        Spacer(modifier = Modifier.height(80.dp))
    }
}

private fun pinWidget(context: Context, providerClass: Class<*>) {
    val appWidgetManager = AppWidgetManager.getInstance(context)
    val myProvider = ComponentName(context, providerClass)
    if (appWidgetManager.isRequestPinAppWidgetSupported) {
        appWidgetManager.requestPinAppWidget(myProvider, null, null)
    }
}
