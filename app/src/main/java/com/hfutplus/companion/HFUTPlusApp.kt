package com.hfutplus.companion

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.hfutplus.companion.core.model.UtilityKind
import com.hfutplus.companion.data.update.UpdateState
import com.hfutplus.companion.feature.agenda.AgendaScreen
import com.hfutplus.companion.feature.assistant.AssistantScreen
import com.hfutplus.companion.feature.bills.BillsScreen
import com.hfutplus.companion.feature.campuscard.PaymentCodeScreen
import com.hfutplus.companion.feature.countdown.CountdownScreen
import com.hfutplus.companion.feature.home.HomeScreen
import com.hfutplus.companion.feature.recharge.RechargeScreen
import com.hfutplus.companion.feature.recharge.UtilityRechargeScreen
import com.hfutplus.companion.feature.settings.SettingsScreen
import com.hfutplus.companion.feature.timetable.TimetableScreen
import com.hfutplus.companion.feature.todo.TodoScreen
import com.hfutplus.companion.feature.yun.YunRunScreen

private enum class Dest(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    HOME("home", "首页", Icons.Rounded.Home),
    TIMETABLE("timetable", "课表", Icons.Rounded.CalendarMonth),
    AGENDA("agenda", "日程", Icons.Rounded.ViewAgenda),
    YUN("yun", "跑步", Icons.Rounded.DirectionsRun),
    ASSISTANT("assistant", "管家", Icons.Rounded.AutoAwesome),
    SETTINGS("settings", "我的", Icons.Rounded.Person),
}

@Composable
fun HFUTPlusApp() {
    val context = LocalContext.current
    val container = (context.applicationContext as HFUTPlusApplication).container
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val fullScreen = currentRoute == "bills" || currentRoute == "countdown" ||
        currentRoute == "todo" || currentRoute == "payment-code" ||
        currentRoute?.startsWith("recharge") == true
    val updateState by container.updateRepository.state.collectAsStateWithLifecycle()
    val hasUpdateNotice = updateState is UpdateState.Available ||
        updateState is UpdateState.Downloading ||
        updateState is UpdateState.Verifying ||
        updateState is UpdateState.ReadyToInstall ||
        updateState is UpdateState.NeedsInstallPermission
    fun openTab(route: String) {
        if (navController.currentBackStackEntry?.destination?.route == route) return
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (!fullScreen) NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
            ) {
                Dest.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = currentRoute == destination.route,
                        onClick = { openTab(destination.route) },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (destination == Dest.SETTINGS && hasUpdateNotice) {
                                        Badge()
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = destination.label,
                                )
                            }
                        },
                        label = { Text(destination.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Dest.HOME.route,
            modifier = Modifier.padding(
                bottom = if (fullScreen) 0.dp else innerPadding.calculateBottomPadding(),
            ),
            enterTransition = {
                fadeIn(animationSpec = tween(220)) +
                    slideInVertically(
                        animationSpec = tween(260),
                        initialOffsetY = { it / 18 },
                    )
            },
            exitTransition = {
                fadeOut(animationSpec = tween(150))
            },
            popEnterTransition = {
                fadeIn(animationSpec = tween(220)) +
                    slideInVertically(
                        animationSpec = tween(260),
                        initialOffsetY = { -it / 18 },
                    )
            },
            popExitTransition = {
                fadeOut(animationSpec = tween(150)) +
                    slideOutVertically(
                        animationSpec = tween(220),
                        targetOffsetY = { it / 18 },
                    )
            },
        ) {
            composable(Dest.HOME.route) {
                HomeScreen(
                    container = container,
                    onOpenTimetable = { openTab(Dest.TIMETABLE.route) },
                    onOpenAgenda = { openTab(Dest.AGENDA.route) },
                    onOpenTodos = { navController.navigate("todo") },
                    onOpenAssistant = { openTab(Dest.ASSISTANT.route) },
                    onOpenSettings = { openTab(Dest.SETTINGS.route) },
                    onOpenBills = { navController.navigate("bills") },
                    onOpenCountdown = { navController.navigate("countdown") },
                    onOpenPaymentCode = { navController.navigate("payment-code") },
                )
            }
            composable(Dest.TIMETABLE.route) {
                TimetableScreen(
                    container = container,
                    onOpenSettings = { openTab(Dest.SETTINGS.route) },
                )
            }
            composable(Dest.AGENDA.route) {
                AgendaScreen(
                    container = container,
                    onOpenTodos = { navController.navigate("todo") },
                )
            }
            composable("todo") {
                TodoScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Dest.YUN.route) {
                YunRunScreen(container = container)
            }
            composable(Dest.ASSISTANT.route) {
                AssistantScreen(
                    container = container,
                    onOpenAssistantSettings = { openTab(Dest.SETTINGS.route) },
                )
            }
            composable(Dest.SETTINGS.route) {
                SettingsScreen(
                    container = container,
                    onOpenBills = { navController.navigate("bills") },
                    onOpenRecharge = { id -> navController.navigate("recharge/$id") },
                    onOpenUtilityRecharge = { kind ->
                        navController.navigate("recharge-utility/${kind.name}")
                    },
                    onOpenCountdown = { navController.navigate("countdown") },
                    onOpenPaymentCode = { navController.navigate("payment-code") },
                )
            }
            composable("bills") {
                BillsScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                )
            }
            composable("countdown") {
                CountdownScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                )
            }
            composable("payment-code") {
                PaymentCodeScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onOpenSettings = { openTab(Dest.SETTINGS.route) },
                )
            }
            composable("recharge-utility/{kind}") { entry ->
                val kind = UtilityKind.entries.firstOrNull {
                    it.name == entry.arguments?.getString("kind")
                } ?: UtilityKind.ELECTRICITY
                UtilityRechargeScreen(
                    container = container,
                    kind = kind,
                    onBack = { navController.popBackStack() },
                    onOpenOfficial = { id -> navController.navigate("recharge/$id") },
                )
            }
            composable("recharge/{feeitemId}") { entry ->
                val feeitemId = entry.arguments?.getString("feeitemId")?.toIntOrNull() ?: 1
                RechargeScreen(
                    container = container,
                    feeitemId = feeitemId,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}
