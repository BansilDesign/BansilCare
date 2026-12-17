package `in`.bansil.care

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import `in`.bansil.care.data.CarePrefs
import `in`.bansil.care.services.CareMonitorService
import `in`.bansil.care.ui.components.FloatingFiveCircleDock
import `in`.bansil.care.ui.screens.*
import `in`.bansil.care.ui.theme.BansilCareTheme
import `in`.bansil.care.ui.theme.OledBlack
import `in`.bansil.care.widgets.BroomBoostOverlayActivity

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = CarePrefs(this)
        CareMonitorService.syncServiceState(this)

        setContent {
            BansilCareTheme {
                var selectedTab by remember { mutableIntStateOf(0) }
                var activeSubScreen by remember { mutableStateOf<String?>(null) }
                val context = LocalContext.current

                Scaffold(
                    containerColor = OledBlack,
                    bottomBar = {
                        if (activeSubScreen == null) {
                            FloatingFiveCircleDock(
                                selectedTab = selectedTab,
                                onTabSelected = { selectedTab = it },
                                onCenterBoostClick = {
                                    context.startActivity(Intent(context, BroomBoostOverlayActivity::class.java))
                                }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        when (activeSubScreen) {
                            "junk" -> JunkCleanerSubScreen(onBack = { activeSubScreen = null })
                            "share" -> TapToShareSubScreen(onBack = { activeSubScreen = null })
                            "vault" -> VaultSubScreen(onBack = { activeSubScreen = null })
                            "intruders" -> IntruderLogsSubScreen(onBack = { activeSubScreen = null })
                            "apps" -> AppSelectorSubScreen(prefs = prefs, onBack = { activeSubScreen = null })
                            else -> when (selectedTab) {
                                0 -> HomeScreen(
                                    prefs = prefs,
                                    onNavigateTab = { selectedTab = it },
                                    onOpenTapShare = { activeSubScreen = "share" },
                                    onOpenJunkCleaner = { activeSubScreen = "junk" }
                                )
                                1 -> BatteryScreen(prefs = prefs)
                                2 -> SecurityScreen(
                                    prefs = prefs,
                                    onOpenVault = { activeSubScreen = "vault" },
                                    onOpenIntruderLogs = { activeSubScreen = "intruders" },
                                    onOpenAppSelector = { activeSubScreen = "apps" }
                                )
                                3 -> WellbeingScreen(prefs = prefs)
                            }
                        }
                    }
                }
            }
        }
    }
}
