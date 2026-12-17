package com.example.powertracker.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ElectricMeter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ElectricMeter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.ui.graphics.vector.ImageVector

object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val MAIN = "main"

    const val HOME = "home"
    const val INSIGHTS = "insights"
    const val TOKENS = "history"
    const val METERS = "meters"

    const val SETTINGS = "settings"
    const val ADD_TOKEN = "addToken"
    const val ADD_METER = "addMeter"
}

enum class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    Home(Routes.HOME, "Home", Icons.Outlined.Home, Icons.Filled.Home),
    Insights(Routes.INSIGHTS, "Insights", Icons.Outlined.BarChart, Icons.Filled.BarChart),
    Tokens(
        Routes.TOKENS, "Tokens",
        Icons.AutoMirrored.Outlined.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong
    ),
    Meters(Routes.METERS, "Meters", Icons.Outlined.ElectricMeter, Icons.Filled.ElectricMeter),
}
