package com.hfutplus.companion

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.hfutplus.companion.core.model.AssistantPage
import com.hfutplus.companion.core.model.StudyTab
import com.hfutplus.companion.core.model.UtilityKind
import com.hfutplus.companion.data.update.UpdateState
import com.hfutplus.companion.feature.agenda.AgendaScreen
import com.hfutplus.companion.feature.agenda.AgendaSection
import com.hfutplus.companion.feature.assistant.AssistantScreen
import com.hfutplus.companion.feature.bills.BillsScreen
import com.hfutplus.companion.feature.campuscard.PaymentCodeScreen
import com.hfutplus.companion.feature.countdown.CountdownScreen
import com.hfutplus.companion.feature.home.HomeDestination
import com.hfutplus.companion.feature.home.HomeScreen
import com.hfutplus.companion.feature.onboarding.OnboardingScreen
import com.hfutplus.companion.feature.onboarding.SetupGuideScreen
import com.hfutplus.companion.feature.portal.GradesScreen
import com.hfutplus.companion.feature.portal.PortalSyncMode
import com.hfutplus.companion.feature.portal.PortalSyncScreen
import com.hfutplus.companion.feature.recharge.RechargeScreen
import com.hfutplus.companion.feature.recharge.UtilityRechargeScreen
import com.hfutplus.companion.feature.settings.SettingsFocus
import com.hfutplus.companion.feature.settings.SettingsScreen
import com.hfutplus.companion.feature.study.StudyScreen
import com.hfutplus.companion.feature.timetable.TimetableScreen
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
    val onboardingCompleted by container.onboardingStore.completed.collectAsStateWithLifecycle()
    val setupGuideCompleted by container.onboardingStore.setupGuideCompleted
        .collectAsStateWithLifecycle()
    var replayOnboarding by rememberSaveable { mutableStateOf(false) }
    var replaySetupGuide by rememberSaveable { mutableStateOf(false) }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val fullScreen = currentRoute == "bills" || currentRoute == "countdown" ||
        currentRoute == "payment-code" || currentRoute == "portal-sync" ||
        currentRoute == "portal-exam-sync" || currentRoute == "grades" || currentRoute == "study" ||
        currentRoute?.startsWith("recharge") == true
    val updateState by container.updateRepository.state.collectAsStateWithLifecycle()
    val hasUpdateNotice = updateState is UpdateState.Available ||
        updateState is UpdateState.Downloading ||
        updateState is UpdateState.Verifying ||
        updateState is UpdateState.ReadyToInstall ||
        updateState is UpdateState.NeedsInstallPermission
    val onboardingVisible = !onboardingCompleted || replayOnboarding ||
        !setupGuideCompleted || replaySetupGuide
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
    fun openCountdownFromSync() {
        val previous = navController.previousBackStackEntry?.destination?.route
        if (previous == "countdown") {
            navController.popBackStack()
        } else {
            navController.popBackStack()
            navController.navigate("countdown")
        }
    }
    fun openAssistantPage(page: AssistantPage) {
        when (page) {
            AssistantPage.HOME -> openTab(Dest.HOME.route)
            AssistantPage.TIMETABLE -> openTab(Dest.TIMETABLE.route)
            AssistantPage.AGENDA_CALENDAR -> {
                container.agendaSectionRequestStore.request(AgendaSection.CALENDAR)
                openTab(Dest.AGENDA.route)
            }
            AssistantPage.AGENDA_TODO -> {
                container.agendaSectionRequestStore.request(AgendaSection.TODO)
                openTab(Dest.AGENDA.route)
            }
            AssistantPage.AGENDA_INBOX -> {
                container.agendaSectionRequestStore.request(AgendaSection.INBOX)
                openTab(Dest.AGENDA.route)
            }
            AssistantPage.YUN -> openTab(Dest.YUN.route)
            AssistantPage.ASSISTANT -> openTab(Dest.ASSISTANT.route)
            AssistantPage.SETTINGS -> openTab(Dest.SETTINGS.route)
            AssistantPage.BILLS -> navController.navigate("bills")
            AssistantPage.COUNTDOWN -> navController.navigate("countdown")
            AssistantPage.PORTAL_SYNC -> navController.navigate("portal-sync")
            AssistantPage.PORTAL_EXAM_SYNC -> navController.navigate("portal-exam-sync")
            AssistantPage.GRADES -> navController.navigate("grades")
            AssistantPage.STUDY -> {
                container.studyTabRequestStore.request(StudyTab.WORKS)
                navController.navigate("study")
            }
            AssistantPage.YUKETANG -> {
                container.studyTabRequestStore.request(StudyTab.YUKETANG)
                navController.navigate("study")
            }
        }
    }
    fun openHomeDestination(destination: HomeDestination) {
        when (destination) {
            HomeDestination.TIMETABLE -> openTab(Dest.TIMETABLE.route)
            HomeDestination.AGENDA_CALENDAR -> {
                container.agendaSectionRequestStore.request(AgendaSection.CALENDAR)
                openTab(Dest.AGENDA.route)
            }
            HomeDestination.AGENDA_TODO -> {
                container.agendaSectionRequestStore.request(AgendaSection.TODO)
                openTab(Dest.AGENDA.route)
            }
            HomeDestination.AGENDA_INBOX -> {
                container.agendaSectionRequestStore.request(AgendaSection.INBOX)
                openTab(Dest.AGENDA.route)
            }
            HomeDestination.ASSISTANT -> openTab(Dest.ASSISTANT.route)
            HomeDestination.CAMPUS_CARD_SETTINGS -> {
                container.settingsFocusRequestStore.request(SettingsFocus.CAMPUS_CARD)
                openTab(Dest.SETTINGS.route)
            }
            HomeDestination.UTILITY_SETTINGS -> {
                container.settingsFocusRequestStore.request(SettingsFocus.UTILITY)
                openTab(Dest.SETTINGS.route)
            }
            HomeDestination.BILLS -> navController.navigate("bills")
            HomeDestination.COUNTDOWN -> navController.navigate("countdown")
            HomeDestination.PAYMENT_CODE -> navController.navigate("payment-code")
            HomeDestination.STUDY_WORKS -> {
                container.studyTabRequestStore.request(StudyTab.WORKS)
                navController.navigate("study")
            }
            HomeDestination.STUDY_NOTICES -> {
                container.studyTabRequestStore.request(StudyTab.NOTICES)
                navController.navigate("study")
            }
            HomeDestination.STUDY_COURSEWARE -> {
                container.studyTabRequestStore.request(StudyTab.COURSEWARE)
                navController.navigate("study")
            }
            HomeDestination.STUDY_YUKETANG -> {
                container.studyTabRequestStore.request(StudyTab.YUKETANG)
                navController.navigate("study")
            }
            HomeDestination.GRADES -> navController.navigate("grades")
            HomeDestination.PORTAL_SYNC -> navController.navigate("portal-sync")
            HomeDestination.PORTAL_EXAM_SYNC -> navController.navigate("portal-exam-sync")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(currentRoute, fullScreen, onboardingVisible) {
                if (fullScreen || onboardingVisible) return@pointerInput
                val currentTab = Dest.entries.firstOrNull { it.route == currentRoute }
                    ?: return@pointerInput
                var total = 0f
                val threshold = 72.dp.toPx()
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragCancel = { total = 0f },
                    onHorizontalDrag = { _, dragAmount -> total += dragAmount },
                    onDragEnd = {
                        val index = currentTab.ordinal
                        when {
                            total < -threshold && index < Dest.entries.lastIndex ->
                                openTab(Dest.entries[index + 1].route)
                            total > threshold && index > 0 ->
                                openTab(Dest.entries[index - 1].route)
                        }
                    },
                )
            },
    ) {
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        bottom = if (fullScreen) 0.dp else innerPadding.calculateBottomPadding(),
                    ),
            ) {
                NavHost(
                    navController = navController,
                    startDestination = Dest.HOME.route,
                    modifier = Modifier.fillMaxSize(),
                    enterTransition = {
                        val direction = tabSlideDirection(
                            initialState.destination.route,
                            targetState.destination.route,
                        )
                        if (direction != null) {
                            slideInHorizontally(animationSpec = tween(260)) { width ->
                                width * direction
                            } + fadeIn(animationSpec = tween(200))
                        } else {
                            fadeIn(animationSpec = tween(220)) +
                                slideInVertically(
                                    animationSpec = tween(260),
                                    initialOffsetY = { it / 18 },
                                )
                        }
                    },
                    exitTransition = {
                        val direction = tabSlideDirection(
                            initialState.destination.route,
                            targetState.destination.route,
                        )
                        if (direction != null) {
                            slideOutHorizontally(animationSpec = tween(220)) { width ->
                                -width * direction
                            } + fadeOut(animationSpec = tween(160))
                        } else {
                            fadeOut(animationSpec = tween(150))
                        }
                    },
                    popEnterTransition = {
                        val direction = tabSlideDirection(
                            initialState.destination.route,
                            targetState.destination.route,
                        )
                        if (direction != null) {
                            slideInHorizontally(animationSpec = tween(260)) { width ->
                                width * direction
                            } + fadeIn(animationSpec = tween(200))
                        } else {
                            fadeIn(animationSpec = tween(220)) +
                                slideInVertically(
                                    animationSpec = tween(260),
                                    initialOffsetY = { -it / 18 },
                                )
                        }
                    },
                    popExitTransition = {
                        val direction = tabSlideDirection(
                            initialState.destination.route,
                            targetState.destination.route,
                        )
                        if (direction != null) {
                            slideOutHorizontally(animationSpec = tween(220)) { width ->
                                -width * direction
                            } + fadeOut(animationSpec = tween(160))
                        } else {
                            fadeOut(animationSpec = tween(150)) +
                                slideOutVertically(
                                    animationSpec = tween(220),
                                    targetOffsetY = { it / 18 },
                                )
                        }
                    },
                ) {
                composable(Dest.HOME.route) {
                    HomeScreen(
                        container = container,
                        onNavigate = ::openHomeDestination,
                    )
                }
                composable(Dest.TIMETABLE.route) {
                    TimetableScreen(
                        container = container,
                        onOpenSettings = { openTab(Dest.SETTINGS.route) },
                        onOpenPortalSync = { navController.navigate("portal-sync") },
                    )
                }
                composable(Dest.AGENDA.route) {
                    AgendaScreen(container = container)
                }
                composable(Dest.YUN.route) {
                    YunRunScreen(container = container)
                }
                composable(Dest.ASSISTANT.route) {
                    AssistantScreen(
                        container = container,
                        onOpenAssistantSettings = { openTab(Dest.SETTINGS.route) },
                        onOpenPage = ::openAssistantPage,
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
                        onOpenPortalSync = { navController.navigate("portal-sync") },
                        onOpenPortalExamSync = { navController.navigate("portal-exam-sync") },
                        onOpenGrades = { navController.navigate("grades") },
                        onOpenStudy = { navController.navigate("study") },
                        onOpenOnboarding = { replayOnboarding = true },
                        onOpenSetupGuide = { replaySetupGuide = true },
                    )
                }
                composable("portal-sync") {
                    PortalSyncScreen(
                        container = container,
                        mode = PortalSyncMode.TIMETABLE,
                        onBack = { navController.popBackStack() },
                        onOpenTimetable = {
                            navController.popBackStack()
                            openTab(Dest.TIMETABLE.route)
                        },
                        onOpenCountdown = ::openCountdownFromSync,
                    )
                }
                composable("portal-exam-sync") {
                    PortalSyncScreen(
                        container = container,
                        mode = PortalSyncMode.EXAMS,
                        onBack = { navController.popBackStack() },
                        onOpenTimetable = {
                            navController.popBackStack()
                            openTab(Dest.TIMETABLE.route)
                        },
                        onOpenCountdown = ::openCountdownFromSync,
                    )
                }
                composable("study") {
                    StudyScreen(
                        container = container,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("grades") {
                    GradesScreen(
                        container = container,
                        onBack = { navController.popBackStack() },
                        onOpenPortalSync = { navController.navigate("portal-sync") },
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
                        onOpenPortalExamSync = { navController.navigate("portal-exam-sync") },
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

        if (!onboardingCompleted || replayOnboarding) {
            OverlayHost {
                OnboardingScreen(
                    isReplay = replayOnboarding,
                    onDone = {
                        if (!onboardingCompleted) container.onboardingStore.complete()
                        replayOnboarding = false
                    },
                    onSkip = {
                        if (!onboardingCompleted) {
                            container.onboardingStore.skipAll()
                        }
                        replayOnboarding = false
                    },
                )
            }
        } else if (!setupGuideCompleted || replaySetupGuide) {
            OverlayHost {
                SetupGuideScreen(
                    container = container,
                    isReplay = replaySetupGuide,
                    onDone = {
                        container.onboardingStore.completeSetupGuide()
                        replaySetupGuide = false
                    },
                    onOpenSettings = { focus ->
                        container.onboardingStore.completeSetupGuide()
                        container.settingsFocusRequestStore.request(focus)
                        replaySetupGuide = false
                        openTab(Dest.SETTINGS.route)
                    },
                )
            }
        }
    }
}

/**
 * 引导层盖在主导航之上，这样重看引导或设置指南后返回时不会丢失原来的页面和返回栈。
 * 同时吃掉落在空白区域的触摸，避免穿透到下面的首页。
 */
/** 只有底部 Tab 之间切换才使用横向平移；全屏子页面仍保留原来的纵向淡入淡出。 */
private fun tabSlideDirection(initialRoute: String?, targetRoute: String?): Int? {
    val initialTab = Dest.entries.firstOrNull { it.route == initialRoute } ?: return null
    val targetTab = Dest.entries.firstOrNull { it.route == targetRoute } ?: return null
    return when {
        targetTab.ordinal > initialTab.ordinal -> 1
        targetTab.ordinal < initialTab.ordinal -> -1
        else -> null
    }
}

@Composable
private fun OverlayHost(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                    }
                }
            },
    ) {
        content()
    }
}
