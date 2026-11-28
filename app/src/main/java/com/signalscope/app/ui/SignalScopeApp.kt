package com.signalscope.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.signalscope.app.viewmodel.SignalViewModel
import com.signalscope.app.viewmodel.SpeedTestViewModel
import com.signalscope.app.viewmodel.WifiViewModel

private const val THEME_MODE_KEY = "theme_mode"

private enum class AppDestination(val route: String, val label: String, val icon: String) {
    DASHBOARD("dashboard", "Dashboard", "⌂"),
    SPEED_TEST("speed_test", "Speed test", "⇅"),
    HISTORY("history", "History", "◷"),
    HELP("help", "Settings", "⚙")
}

@Composable
fun SignalScopeApp(
    viewModel: SignalViewModel,
    speedTestViewModel: SpeedTestViewModel,
    wifiViewModel: WifiViewModel,
    canRequestPhonePermission: Boolean,
    onRequestPermissions: () -> Unit,
    onRequestCellInfoPermission: () -> Unit,
    onOpenAppSettings: () -> Unit
) {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("signalscope_preferences", android.content.Context.MODE_PRIVATE)
    }
    var themeMode by remember {
        mutableStateOf(
            preferences.getString(THEME_MODE_KEY, null)
                ?.let { stored -> AppThemeMode.entries.firstOrNull { it.name == stored } }
                ?: AppThemeMode.DEVICE
        )
    }

    SignalScopeTheme(themeMode) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route

        Scaffold(
            bottomBar = {
                NavigationBar {
                    AppDestination.entries.forEach { destination ->
                        NavigationBarItem(
                            selected = currentRoute == destination.route,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Text(destination.icon) },
                            label = { Text(destination.label) }
                        )
                    }
                }
            }
        ) { contentPadding ->
            NavHost(
                navController = navController,
                startDestination = AppDestination.DASHBOARD.route,
                modifier = Modifier.padding(contentPadding)
            ) {
                composable(AppDestination.DASHBOARD.route) {
                    DashboardScreen(
                        viewModel = viewModel,
                        wifiViewModel = wifiViewModel,
                        canRequestPhonePermission = canRequestPhonePermission,
                        onRequestPermissions = onRequestPermissions,
                        onRequestCellInfoPermission = onRequestCellInfoPermission,
                        onOpenAppSettings = onOpenAppSettings
                    )
                }
                composable(AppDestination.SPEED_TEST.route) {
                    SpeedTestScreen(viewModel = speedTestViewModel)
                }
                composable(AppDestination.HISTORY.route) {
                    HistoryScreen(
                        viewModel = viewModel,
                        speedTestViewModel = speedTestViewModel
                    )
                }
                composable(AppDestination.HELP.route) {
                    HelpScreen(
                        themeMode = themeMode,
                        onThemeModeChange = { mode ->
                            themeMode = mode
                            preferences.edit().putString(THEME_MODE_KEY, mode.name).apply()
                        }
                    )
                }
            }

        }
    }
}
