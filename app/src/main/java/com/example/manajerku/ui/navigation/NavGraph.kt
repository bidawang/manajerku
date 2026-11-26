package com.example.manajerku.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.manajerku.data.model.TransactionType
import com.example.manajerku.di.AppContainer
import com.example.manajerku.ui.components.OfflineSyncBanner
import com.example.manajerku.ui.components.QuickTransactionDialog
import com.example.manajerku.ui.screens.auth.AuthScreen
import com.example.manajerku.ui.screens.auth.AuthViewModel
import com.example.manajerku.ui.screens.dashboard.DashboardScreen
import com.example.manajerku.ui.screens.dashboard.DashboardViewModel
import com.example.manajerku.ui.screens.finance.FinanceScreen
import com.example.manajerku.ui.screens.finance.FinanceViewModel
import com.example.manajerku.ui.screens.planning.PlanningScreen
import com.example.manajerku.ui.screens.planning.PlanningViewModel
import com.example.manajerku.ui.screens.reminders.RemindersScreen
import com.example.manajerku.ui.screens.reminders.RemindersViewModel
import com.example.manajerku.ui.screens.settings.SettingsScreen
import com.example.manajerku.ui.screens.settings.SettingsViewModel
import com.example.manajerku.ui.screens.tasks.TasksScreen
import com.example.manajerku.ui.screens.tasks.TasksViewModel
import com.example.manajerku.widget.WidgetUtils

@Composable
fun MainNavGraph(
    appContainer: AppContainer,
    modifier: Modifier = Modifier,
    quickTransactionType: TransactionType? = null,
    onDismissQuickTransaction: () -> Unit = {},
    navDestination: String? = null,
    onDismissNavDestination: () -> Unit = {}
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val authViewModel: AuthViewModel = viewModel(
        factory = AuthViewModel.Factory(appContainer.authRepository)
    )
    val dashboardViewModel: DashboardViewModel = viewModel(
        factory = DashboardViewModel.Factory(
            appContainer.dashboardRepository,
            appContainer.authRepository
        )
    )
    val financeViewModel: FinanceViewModel = viewModel(
        factory = FinanceViewModel.Factory(appContainer.financeRepository)
    )
    val planningViewModel: PlanningViewModel = viewModel(
        factory = PlanningViewModel.Factory(appContainer.planningRepository)
    )
    val tasksViewModel: TasksViewModel = viewModel(
        factory = TasksViewModel.Factory(appContainer.taskRepository)
    )
    val remindersViewModel: RemindersViewModel = viewModel(
        factory = RemindersViewModel.Factory(appContainer.reminderRepository)
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(
            appContainer.authRepository,
            appContainer.backupRepository
        )
    )

    val currentUser by authViewModel.currentUser.collectAsStateWithLifecycle()
    val pendingQueueCount by appContainer.syncQueueManager.pendingCount.collectAsStateWithLifecycle()
    val isSyncing by appContainer.syncQueueManager.isSyncing.collectAsStateWithLifecycle()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val shouldShowBottomBar = currentRoute in Screen.bottomNavItems.map { it.route }

    val startDestination = if (currentUser != null) {
        Screen.Dashboard.route
    } else {
        Screen.Auth.route
    }

    LaunchedEffect(navDestination) {
        if (navDestination == "tasks") {
            navController.navigate(Screen.Tasks.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            onDismissNavDestination()
        } else if (navDestination == "planning") {
            navController.navigate(Screen.Planning.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            onDismissNavDestination()
        }
    }

    if (quickTransactionType != null) {
        QuickTransactionDialog(
            initialType = quickTransactionType,
            onDismiss = onDismissQuickTransaction,
            onSave = { title, amount, type, note ->
                financeViewModel.saveTransaction(
                    title = title,
                    amount = amount,
                    type = type,
                    category = "",
                    date = System.currentTimeMillis(),
                    note = note,
                    paymentMethod = ""
                )
                WidgetUtils.updateAllWidgets(context)
                onDismissQuickTransaction()
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        bottomBar = {
            if (shouldShowBottomBar) {
                BottomNavBar(navController = navController)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OfflineSyncBanner(
                pendingCount = pendingQueueCount,
                isSyncing = isSyncing,
                onSyncNowClick = {
                    appContainer.syncQueueManager.triggerSync()
                }
            )

            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.weight(1f)
            ) {
                composable(Screen.Auth.route) {
                    AuthScreen(
                        viewModel = authViewModel,
                        onLoginSuccess = {
                            navController.navigate(Screen.Dashboard.route) {
                                popUpTo(Screen.Auth.route) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable(Screen.Dashboard.route) {
                    DashboardScreen(
                        viewModel = dashboardViewModel,
                        onNavigateToFinance = {
                            navController.navigate(Screen.Finance.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onNavigateToPlanning = {
                            navController.navigate(Screen.Planning.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onNavigateToTasks = {
                            navController.navigate(Screen.Tasks.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onNavigateToReminders = {
                            navController.navigate(Screen.Reminders.route)
                        },
                        onNavigateToSettings = {
                            navController.navigate(Screen.Settings.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }

                composable(Screen.Finance.route) {
                    FinanceScreen(viewModel = financeViewModel)
                }

                composable(Screen.Planning.route) {
                    PlanningScreen(
                        viewModel = planningViewModel,
                        onNavigateToHierarchy = { planId ->
                            navController.navigate(Screen.PlanHierarchy.createRoute(planId))
                        }
                    )
                }

                composable(
                    route = Screen.PlanHierarchy.route,
                    arguments = listOf(
                        androidx.navigation.navArgument("planId") {
                            type = androidx.navigation.NavType.StringType
                        }
                    )
                ) { backStackEntry ->
                    val planId = backStackEntry.arguments?.getString("planId").orEmpty()
                    com.example.manajerku.ui.screens.planning.PlanHierarchyScreen(
                        planId = planId,
                        viewModel = planningViewModel,
                        onBackClick = { navController.popBackStack() }
                    )
                }

                composable(Screen.Tasks.route) {
                    TasksScreen(viewModel = tasksViewModel)
                }

                composable(Screen.Settings.route) {
                    SettingsScreen(
                        viewModel = settingsViewModel,
                        onLogoutSuccess = {
                            navController.navigate(Screen.Auth.route) {
                                popUpTo(0) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable(Screen.Reminders.route) {
                    RemindersScreen(
                        viewModel = remindersViewModel,
                        onBackClick = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
