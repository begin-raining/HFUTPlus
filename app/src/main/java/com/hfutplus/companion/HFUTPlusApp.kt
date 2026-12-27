package com.hfutplus.companion

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ViewAgenda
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
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.hfutplus.companion.feature.agenda.AgendaScreen
import com.hfutplus.companion.feature.assistant.AssistantScreen
import com.hfutplus.companion.feature.bills.BillsScreen
import com.hfutplus.companion.feature.countdown.CountdownScreen
import com.hfutplus.companion.core.model.UtilityKind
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
    TIMETABLE("timetable", "课表", Icons.Rounded.CalendarMonth),
    AGENDA("agenda", "日程", Icons.Rounded.ViewAgenda),
    TODO("todo", "待做", Icons.Rounded.Checklist),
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
        currentRoute?.startsWith("recharge") == true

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
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = destination.label,
                            )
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
            startDestination = Dest.TIMETABLE.route,
            modifier = Modifier.padding(
                bottom = if (fullScreen) 0.dp else innerPadding.calculateBottomPadding(),
            ),
        ) {
            composable(Dest.TIMETABLE.route) {
                TimetableScreen(
                    container = container,
                    onOpenSettings = { navController.navigate(Dest.SETTINGS.route) },
                )
            }
            composable(Dest.AGENDA.route) {
                AgendaScreen(
                    container = container,
                    onOpenTodos = { navController.navigate(Dest.TODO.route) },
                )
            }
            composable(Dest.TODO.route) {
                TodoScreen(container = container)
            }
            composable(Dest.YUN.route) {
                YunRunScreen(container = container)
            }
            composable(Dest.ASSISTANT.route) {
                AssistantScreen(
                    container = container,
                    onOpenAssistantSettings = { navController.navigate(Dest.SETTINGS.route) },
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
