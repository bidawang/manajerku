package com.example.manajerku.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(
    val route: String,
    val title: String,
    val selectedIcon: ImageVector? = null,
    val unselectedIcon: ImageVector? = null
) {
    object Auth : Screen("auth", "Masuk")
    object Dashboard : Screen("dashboard", "Beranda", Icons.Filled.Home, Icons.Outlined.Home)
    object Finance : Screen("finance", "Keuangan", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet)
    object Planning : Screen("planning", "Perencanaan", Icons.Filled.Flag, Icons.Outlined.Flag)
    object Tasks : Screen("tasks", "Tugas", Icons.AutoMirrored.Filled.Assignment, Icons.AutoMirrored.Outlined.Assignment)
    object Settings : Screen("settings", "Pengaturan", Icons.Filled.Settings, Icons.Outlined.Settings)
    object Reminders : Screen("reminders", "Pengingat")
    object PlanHierarchy : Screen("plan_hierarchy/{planId}", "Hierarki Rencana") {
        fun createRoute(planId: String) = "plan_hierarchy/$planId"
    }

    companion object {
        val bottomNavItems = listOf(
            Dashboard,
            Finance,
            Planning,
            Tasks,
            Settings
        )
    }
}
