package `in`.bansil.care

import `in`.bansil.care.features.livemonitor.LiveIndicatorsSettingsScreen
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import `in`.bansil.care.core.design.BansilCareTheme
import `in`.bansil.care.core.design.BansilColors
import `in`.bansil.care.core.design.components.BansilBottomBar
import `in`.bansil.care.core.design.components.PrimaryTab
import `in`.bansil.care.features.battery.BatteryMonitorScreen
import `in`.bansil.care.features.dashboard.DashboardViewModel
import `in`.bansil.care.features.dashboard.HomeDashboardScreen
import `in`.bansil.care.features.diagnostics.SystemDiagnosticsScreen
import `in`.bansil.care.features.internet.InternetSpeedScreen
import `in`.bansil.care.features.screentime.ScreenTimeScreen
import `in`.bansil.care.features.storage.StorageCleanerScreen
import `in`.bansil.care.features.tools.ToolsMenuScreen
import `in`.bansil.care.features.cachecleaner.AppCacheCleanerScreen
import `in`.bansil.care.features.ramoptimizer.RamOptimizerScreen
import `in`.bansil.care.features.checkup.PhoneCheckupScreen
import `in`.bansil.care.features.battery.BatteryHealthScreen
import `in`.bansil.care.features.permissions.PermissionCentreScreen
import `in`.bansil.care.features.scrollsense.ScrollSenseScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )

        setContent {
            BansilCareTheme {
                BansilCareApp()
            }
        }
    }
}

@Composable
fun BansilCareApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val dashboardViewModel: DashboardViewModel = viewModel()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingNotice by remember { mutableStateOf<String?>(null) }

    val implementedRoutes = remember {
        setOf(
            "feature/diagnostics",
            "feature/ram",
            "feature/ram_optimizer",
            "feature/storage",
            "feature/cache_cleaner",
            "feature/checkup",
            "feature/battery",
            "feature/charging",
            "feature/speed",
            "feature/screentime",
            "feature/scrollsense",
            "feature/permissions",
            "feature/live_indicators"
        )
    }

    LaunchedEffect(pendingNotice) {
        pendingNotice?.let {
            snackbarHostState.showSnackbar(it)
            pendingNotice = null
        }
    }

    Scaffold(
        containerColor = BansilColors.PrimaryBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (currentRoute in PrimaryTab.entries.map { it.route }) {
                BansilBottomBar(
                    currentRoute = currentRoute,
                    onSelectTab = { tab ->
                        navController.navigate(tab.route) {
                            popUpTo(PrimaryTab.HOME.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = PrimaryTab.HOME.route,
            modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            composable(PrimaryTab.HOME.route) {
                HomeDashboardScreen(
                    viewModel = dashboardViewModel,
                    onOpenSettings = {
                        navController.navigate("feature/live_indicators")
                    }
                )
            }
            composable(PrimaryTab.TOOLS.route) {
                ToolsMenuScreen(
                    onSelectFeature = { feature ->
                        if (feature.route in implementedRoutes) {
                            navController.navigate(feature.route)
                        } else {
                            pendingNotice = "${feature.title} unlocks in Phase 3–5"
                        }
                    }
                )
            }
            composable(PrimaryTab.REPORTS.route) {
                ScreenTimeScreen(onBack = { navController.navigate(PrimaryTab.HOME.route) })
            }
            composable(PrimaryTab.PROFILE.route) {
                PhaseStatusContainer(
                    title = "BansilCare Profile & Security",
                    subtitle = "AppLock, Privacy Vault & Permissions Centre unlock in Phase 3."
                )
            }
            composable("feature/ram_optimizer") {
                RamOptimizerScreen(onBack = { navController.popBackStack() })
            }
            composable("feature/cache_cleaner") {
                AppCacheCleanerScreen(onBack = { navController.popBackStack() })
            }
            composable("feature/checkup") {
                PhoneCheckupScreen(onBack = { navController.popBackStack() })
            }

            // Phase 2 Implemented Routes
            composable("feature/diagnostics") {
                SystemDiagnosticsScreen(isRamFocusMode = false, onBack = { navController.popBackStack() })
            }
            composable("feature/ram") {
                SystemDiagnosticsScreen(isRamFocusMode = true, onBack = { navController.popBackStack() })
            }
            composable("feature/storage") {
                StorageCleanerScreen(onBack = { navController.popBackStack() })
            }
            composable("feature/battery") {
                BatteryHealthScreen(onBack = { navController.popBackStack() })
            }
            composable("feature/charging") {
                BatteryMonitorScreen(
                    isChargingFocusMode = true,
                    onOpenLiveIndicators = { navController.navigate("feature/live_indicators") },
                    onBack = { navController.popBackStack() }
                )
            }
            composable("feature/speed") {
                InternetSpeedScreen(
                    onOpenLiveIndicators = { navController.navigate("feature/live_indicators") },
                    onBack = { navController.popBackStack() }
                )
            }
            composable("feature/screentime") {
                ScreenTimeScreen(onBack = { navController.popBackStack() })
            }
            composable("feature/live_indicators") {
                LiveIndicatorsSettingsScreen(onBack = { navController.popBackStack() })
            }
            composable("feature/scrollsense") {
            ScrollSenseScreen(onBack = { navController.popBackStack() })
            }
            composable("feature/permissions") {
            PermissionCentreScreen(onBack = { navController.popBackStack() })
            }

        }
    }
}

@Composable
private fun PhaseStatusContainer(title: String, subtitle: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BansilColors.PrimaryBackground),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = title, style = MaterialTheme.typography.titleLarge)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
