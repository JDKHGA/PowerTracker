package com.example.powertracker.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.powertracker.AppSettings
import com.example.powertracker.SystemBarsStyle
import com.example.powertracker.data.AuthRepository
import com.example.powertracker.screens.AddMeterScreen
import com.example.powertracker.screens.AddTokenScreen
import com.example.powertracker.screens.HomeScreen
import com.example.powertracker.screens.InsightsScreen
import com.example.powertracker.screens.LoginScreen
import com.example.powertracker.screens.MetersScreen
import com.example.powertracker.screens.RegistrationScreen
import com.example.powertracker.screens.SettingsScreen
import com.example.powertracker.screens.TokenHistoryScreen
import com.example.powertracker.viewmodel.HomeViewModel

@Composable
fun AppNavHost() {
    // Null until the saved session has loaded; deciding earlier would ask for a login every time
    val isLoggedIn by produceState<Boolean?>(null) { value = AuthRepository.restoreSession() }
    isLoggedIn?.let { AppNavHost(startDestination = if (it) Routes.MAIN else Routes.LOGIN) }
}

@Composable
private fun AppNavHost(startDestination: String) {
    val navController = rememberNavController()

    val route = navController.currentBackStackEntryAsState().value?.destination?.route ?: startDestination
    val isDarkMode = AppSettings.isDarkMode.value
    SystemBarsStyle(
        darkTheme = isDarkMode,
        // The login screen has the indigo panel at the top in both themes.
        darkStatusBar = isDarkMode || route == Routes.LOGIN
    )

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Routes.LOGIN) { LoginScreen(navController) }
        composable(Routes.REGISTER) { RegistrationScreen(navController) }
        composable(Routes.MAIN) { MainScaffold(navController) }
    }
}

@Composable
fun MainScaffold(rootNavController: NavHostController) {
    val navController = rememberNavController()
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route

    // Shared by Home and Insights, so the meter chosen on one is the meter shown on the other.
    val homeViewModel: HomeViewModel = viewModel { HomeViewModel() }

    Scaffold(
        bottomBar = {
            // Settings and the forms take the full screen.
            if (BottomNavItem.entries.any { it.route == currentRoute }) {
                BottomNavBar(currentRoute) { item ->
                    navController.navigate(item.route) {
                        popUpTo(Routes.HOME)
                        launchSingleTop = true
                    }
                }
            }
        },
        // Each screen handles the status bar itself.
        contentWindowInsets = WindowInsets(0.dp)
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)
        ) {
            composable(Routes.HOME) { HomeScreen(navController, homeViewModel) }
            composable(Routes.INSIGHTS) { InsightsScreen(navController, homeViewModel) }
            composable(Routes.TOKENS) { TokenHistoryScreen(navController) }
            composable(Routes.METERS) { MetersScreen(navController) }
            composable(Routes.SETTINGS) {
                SettingsScreen(navController, onLogout = {
                    rootNavController.navigate(Routes.LOGIN) {
                        popUpTo(0)
                    }
                })
            }
            composable(Routes.ADD_TOKEN) { AddTokenScreen(navController) }
            composable(Routes.ADD_METER) { AddMeterScreen(navController) }
        }
    }
}
