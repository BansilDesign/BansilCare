package `in`.bansil.care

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
import `in`.bansil.care.features.dashboard.DashboardViewModel
import `in`.bansil.care.features.dashboard.HomeDashboardScreen
import `in`.bansil.care.features.tools.ToolsMenuScreen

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
                        pendingNotice = "Settings & Permissions Centre scheduled in Phase 2"
                    }
                )
            }
            composable(PrimaryTab.TOOLS.route) {
                ToolsMenuScreen(
                    onSelectFeature = { feature ->
                        pendingNotice = "${feature.title} module queued for upcoming phase"
                    }
                )
            }
            composable(PrimaryTab.REPORTS.route) {
                PhaseStatusContainer("Reports & Usage Analytics", "Screen Time & Battery analytics unlock in Phase 2.")
            }
            composable(PrimaryTab.PROFILE.route) {
                PhaseStatusContainer("BansilCare Profile & Security", "Permissions Centre, Backup & Signing Info unlock in Phase 2.")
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
