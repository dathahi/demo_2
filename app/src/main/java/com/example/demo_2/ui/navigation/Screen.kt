package com.example.demo_2.ui.navigation

sealed class Screen(val route: String) {
    object Login : Screen("login")
    object Monitor : Screen("monitor")
    object Settings : Screen("settings")
}
