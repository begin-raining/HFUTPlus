package com.hfutplus.companion.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hfutplus.companion.AppContainer
import com.hfutplus.companion.core.design.Blue
import com.hfutplus.companion.core.design.Green
import com.hfutplus.companion.core.design.Orange
import com.hfutplus.companion.core.design.Pink
import com.hfutplus.companion.core.design.PriorityPill
import com.hfutplus.companion.core.design.Purple
import com.hfutplus.companion.core.design.accentBannerBrush
import com.hfutplus.companion.core.design.courseColors
import com.hfutplus.companion.core.design.parseHexColor
import com.hfutplus.companion.core.model.CampusSchedule
import com.hfutplus.companion.core.model.CampusUtilityState
import com.hfutplus.companion.core.model.CourseSession
import com.hfutplus.companion.core.model.TodoBucket
import com.hfutplus.companion.core.model.TodoItem
import com.hfutplus.companion.core.model.UtilityReading
import com.hfutplus.companion.core.model.WeatherSnapshot
import com.hfutplus.companion.core.util.TimeUtils
import com.hfutplus.companion.data.countdown.CountdownItem
import com.hfutplus.companion.data.settings.SettingsRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * 首页：HFUTBox 式仪表盘。
 *
 * 顶部是实时课程状态、校园卡和余额一览；下面按“常用 / 教务 / 校园 / 教学”
 * 分组展示现有功能入口，再保留今日课程、待办和倒数日卡片。所有数据都来自
 * 现有 Repository/Store；除“刷新余额”外不在这里发起网络请求。
 */
@Composable
fun HomeScreen(
    container: AppContainer,
    onNavigate: (HomeDestination) -> Unit,
) {
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(
        initialValue = SettingsRepository.defaultSettings(),
    )
    val sessions by container.courseRepository.sessions.collectAsStateWithLifecycle(
        initialValue = emptyList<CourseSession>(),
    )
    val todos by container.todoRepository.todos.collectAsStateWithLifecycle(
        initialValue = emptyList<TodoItem>(),
    )
    val weather by container.weatherRepository.state.collectAsStateWithLifecycle()
    val campusState by container.campusCardRepository.state.collectAsStateWithLifecycle()
    val utilities by container.campusCardRepository.utilityState.collectAsStateWithLifecycle()
    val countdowns by container.countdownStore.items.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = LocalDateTime.now()
        }
    }
    val today = now.toLocalDate()
    val currentWeek = TimeUtils.currentWeekOrNull(settings.semesterStart, settings.totalWeeks, today)
    val todaySessions = remember(sessions, currentWeek, today.dayOfWeek) {
        if (currentWeek == null) emptyList()
        else sessions
            .filter { it.dayOfWeek == today.dayOfWeek.value && it.weeks.isActive(currentWeek) }
            .sortedBy { it.startPeriod }
    }
    val openTodos = remember(todos) {
        todos.filter { !it.isDone && it.bucket == TodoBucket.TODO }.sortedWith(
            compareBy<TodoItem> { it.dueDate == null }
                .thenBy { it.dueDate?.toEpochDay() ?: Long.MAX_VALUE }
                .thenByDescending { it.priority.weight },
        )
    }
    val overdueTodoCount = remember(openTodos, today) {
        openTodos.count { it.dueDate?.let { due -> due < today } == true }
    }
    val nearestCountdown = remember(countdowns, today) {
        countdowns
            .mapNotNull { item -> TimeUtils.parseIsoOrNull(item.date)?.let { item to it } }
            .filter { (_, date) -> date >= today }
            .minByOrNull { (_, date) -> date }
    }
    val liveStatus = remember(todaySessions, now) {
        homeClassStatus(todaySessions, now.toLocalTime())
    }
    val hasUtilityData = listOf(utilities.electricity, utilities.water, utilities.washer).any { it != null }
    val hideBalances = settings.hideBalances
    val commonServices = commonServices(
        currentWeek = currentWeek,
        todayClassCount = todaySessions.size,
        openTodoCount = openTodos.size,
        overdueTodoCount = overdueTodoCount,
        campusConnected = campusState.isConfigured,
        campusBalance = settings.campusCardBalance,
        campusThreshold = settings.campusCardThreshold,
        hideBalances = hideBalances,
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "hero") {
            HomeHero(
                greeting = greeting(now.toLocalTime()),
                dateLabel = "${TimeUtils.formatFullDate(today)} ${
                    TimeUtils.weekdayLabels[today.dayOfWeek.value - 1]
                }",
                weekLabel = if (currentWeek != null) {
                    "第 $currentWeek 周 · ${settings.semesterName}"
                } else {
                    settings.semesterName
                },
                weather = weather,
                liveStatus = liveStatus,
                campusBalance = settings.campusCardBalance,
                campusConfigured = campusState.isConfigured,
                campusSyncing = campusState.isSyncing,
                hideBalances = hideBalances,
                balanceError = campusState.error,
                onOpenTimetable = { onNavigate(HomeDestination.TIMETABLE) },
                onOpenCampusCard = { onNavigate(HomeDestination.CAMPUS_CARD_SETTINGS) },
                onToggleHideBalances = {
                    scope.launch {
                        container.settingsRepository.setHideBalances(!hideBalances)
                    }
                },
                onRefreshBalances = {
                    if (!campusState.isSyncing) {
                        scope.launch { container.campusCardRepository.refresh() }
                    }
                },
            )
        }
        if (campusState.isConfigured || hasUtilityData) {
            item(key = "balance-strip") {
                UtilityBalanceStrip(
                    utilities = utilities,
                    hidden = hideBalances,
                    onClick = { onNavigate(HomeDestination.UTILITY_SETTINGS) },
                )
            }
        }
        item(key = "common") {
            HomeServiceSection(
                title = "常用",
                services = commonServices,
                bento = true,
                onNavigate = onNavigate,
            )
        }
        item(key = "sessions") {
            TodayScheduleCard(
                sessions = todaySessions,
                onOpenTimetable = { onNavigate(HomeDestination.TIMETABLE) },
            )
        }
        item(key = "todos") {
            TodoPreviewCard(
                todos = openTodos,
                today = today,
                onOpenTodos = { onNavigate(HomeDestination.AGENDA_TODO) },
            )
        }
        nearestCountdown?.let { (item, date) ->
            item(key = "countdown-${item.id}") {
                CountdownPreviewCard(
                    item = item,
                    date = date,
                    today = today,
                    onOpenCountdown = { onNavigate(HomeDestination.COUNTDOWN) },
                )
            }
        }
        item(key = "academic") {
            HomeServiceSection(
                title = "教务",
                services = academicServices(),
                bento = false,
                onNavigate = onNavigate,
            )
        }
        item(key = "campus") {
            HomeServiceSection(
                title = "校园",
                services = campusServices(),
                bento = false,
                onNavigate = onNavigate,
            )
        }
        item(key = "learning") {
            HomeServiceSection(
                title = "教学",
                services = learningServices(),
                bento = false,
                onNavigate = onNavigate,
            )
        }
    }
}

private data class HomeService(
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val destination: HomeDestination,
    val subtitle: String = "",
    val badge: String? = null,
    val badgeWarn: Boolean = false,
)

private fun commonServices(
    currentWeek: Int?,
    todayClassCount: Int,
    openTodoCount: Int,
    overdueTodoCount: Int,
    campusConnected: Boolean,
    campusBalance: Double?,
    campusThreshold: Double,
    hideBalances: Boolean,
): List<HomeService> {
    val cardBadge: String? = when {
        campusBalance != null && hideBalances -> "••••"
        campusBalance != null -> String.format(Locale.CHINA, "¥%.2f", campusBalance)
        campusConnected -> "—"
        else -> "未连接"
    }
    val cardLow = !hideBalances && campusBalance != null && campusBalance < campusThreshold
    return listOf(
        HomeService(
            label = "课表",
            icon = Icons.Rounded.CalendarMonth,
            tint = Blue,
            destination = HomeDestination.TIMETABLE,
            subtitle = "今天 $todayClassCount 节课",
            badge = currentWeek?.let { "第 $it 周" },
        ),
        HomeService(
            label = "日程",
            icon = Icons.Rounded.ViewAgenda,
            tint = Color(0xFF0E9F8A),
            destination = HomeDestination.AGENDA_CALENDAR,
            subtitle = "课程 · 考试",
        ),
        HomeService(
            label = "待办",
            icon = Icons.Rounded.Checklist,
            tint = Orange,
            destination = HomeDestination.AGENDA_TODO,
            subtitle = if (overdueTodoCount > 0) "$overdueTodoCount 项逾期" else "未完成",
            badge = "$openTodoCount 项",
            badgeWarn = overdueTodoCount > 0,
        ),
        HomeService(
            label = "成绩单",
            icon = Icons.Rounded.School,
            tint = Purple,
            destination = HomeDestination.GRADES,
            subtitle = "均分 · 绩点",
        ),
        HomeService(
            label = "教学平台",
            icon = Icons.Rounded.MenuBook,
            tint = Color(0xFF2F6FDE),
            destination = HomeDestination.STUDY_WORKS,
            subtitle = "学习通只读",
        ),
        HomeService(
            label = "雨课堂",
            icon = Icons.Rounded.PlayArrow,
            tint = Pink,
            destination = HomeDestination.STUDY_YUKETANG,
            subtitle = "课表提醒",
        ),
        HomeService(
            label = "AI 管家",
            icon = Icons.Rounded.AutoAwesome,
            tint = Purple,
            destination = HomeDestination.ASSISTANT,
            subtitle = "识图 · 本地命令",
        ),
        HomeService(
            label = "校园卡",
            icon = Icons.Rounded.AccountBalanceWallet,
            tint = Green,
            destination = HomeDestination.CAMPUS_CARD_SETTINGS,
            subtitle = "余额 · 充值",
            badge = cardBadge,
            badgeWarn = cardLow,
        ),
    )
}

private fun academicServices(): List<HomeService> = listOf(
    HomeService(
        label = "成绩单",
        icon = Icons.Rounded.School,
        tint = Purple,
        destination = HomeDestination.GRADES,
    ),
    HomeService(
        label = "考试",
        icon = Icons.Rounded.Event,
        tint = Orange,
        destination = HomeDestination.COUNTDOWN,
    ),
    HomeService(
        label = "教务同步",
        icon = Icons.Rounded.CloudSync,
        tint = Blue,
        destination = HomeDestination.PORTAL_SYNC,
    ),
    HomeService(
        label = "考试同步",
        icon = Icons.Rounded.EventNote,
        tint = Purple,
        destination = HomeDestination.PORTAL_EXAM_SYNC,
    ),
)

private fun campusServices(): List<HomeService> = listOf(
    HomeService(
        label = "校园卡",
        icon = Icons.Rounded.AccountBalanceWallet,
        tint = Green,
        destination = HomeDestination.CAMPUS_CARD_SETTINGS,
    ),
    HomeService(
        label = "生活缴费",
        icon = Icons.Rounded.Bolt,
        tint = Orange,
        destination = HomeDestination.UTILITY_SETTINGS,
    ),
    HomeService(
        label = "账单",
        icon = Icons.Rounded.ReceiptLong,
        tint = Color(0xFF3F6FD8),
        destination = HomeDestination.BILLS,
    ),
    HomeService(
        label = "付款码",
        icon = Icons.Rounded.QrCode2,
        tint = Color(0xFF3E8E9C),
        destination = HomeDestination.PAYMENT_CODE,
    ),
)

private fun learningServices(): List<HomeService> = listOf(
    HomeService(
        label = "作业",
        icon = Icons.Rounded.Description,
        tint = Color(0xFF2F6FDE),
        destination = HomeDestination.STUDY_WORKS,
    ),
    HomeService(
        label = "通知",
        icon = Icons.Rounded.NotificationsNone,
        tint = Orange,
        destination = HomeDestination.STUDY_NOTICES,
    ),
    HomeService(
        label = "课件",
        icon = Icons.Rounded.MenuBook,
        tint = Color(0xFF0E9F8A),
        destination = HomeDestination.STUDY_COURSEWARE,
    ),
    HomeService(
        label = "雨课堂",
        icon = Icons.Rounded.PlayArrow,
        tint = Pink,
        destination = HomeDestination.STUDY_YUKETANG,
    ),
)

@Composable
private fun HomeHero(
    greeting: String,
    dateLabel: String,
    weekLabel: String,
    weather: WeatherSnapshot?,
    liveStatus: HomeClassStatus,
    campusBalance: Double?,
    campusConfigured: Boolean,
    campusSyncing: Boolean,
    hideBalances: Boolean,
    balanceError: String?,
    onOpenTimetable: () -> Unit,
    onOpenCampusCard: () -> Unit,
    onToggleHideBalances: () -> Unit,
    onRefreshBalances: () -> Unit,
) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(accentBannerBrush())
            .padding(18.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.16f))
                .clickable(onClick = onOpenTimetable)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (liveStatus.ongoing) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF8CFFB5)),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.7f)),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = liveStatus.label,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "打开课表",
                tint = Color.White.copy(alpha = 0.78f),
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.86f),
                )
                Text(
                    text = weekLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.76f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            weather?.let { WeatherChip(it) }
        }
        Spacer(Modifier.height(14.dp))
        when {
            campusBalance != null || campusConfigured -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenCampusCard)
                            .padding(vertical = 2.dp),
                    ) {
                        Text(
                            text = "校园卡余额",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                        val amountText = when {
                            campusBalance == null && campusSyncing -> "正在同步余额…"
                            campusBalance == null -> "—"
                            hideBalances -> "¥ ••••"
                            else -> String.format(Locale.CHINA, "¥ %.2f", campusBalance)
                        }
                        Text(
                            text = amountText,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (campusBalance != null || campusConfigured) {
                        IconButton(
                            onClick = onToggleHideBalances,
                            colors = IconButtonDefaults.iconButtonColors(
                                contentColor = Color.White.copy(alpha = 0.9f),
                            ),
                        ) {
                            Icon(
                                imageVector = if (hideBalances) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = if (hideBalances) "显示余额" else "隐藏余额",
                            )
                        }
                    }
                    if (campusConfigured) {
                        IconButton(
                            onClick = onRefreshBalances,
                            enabled = !campusSyncing,
                            colors = IconButtonDefaults.iconButtonColors(
                                contentColor = Color.White.copy(alpha = 0.9f),
                                disabledContentColor = Color.White.copy(alpha = 0.45f),
                            ),
                        ) {
                            if (campusSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "刷新余额",
                                )
                            }
                        }
                    }
                }
                if (campusConfigured && balanceError != null && !campusSyncing) {
                    Text(
                        text = balanceError,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.84f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            else -> Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.16f))
                    .clickable(onClick = onOpenCampusCard)
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "连接校园账号，同步校园卡与生活缴费余额",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "打开校园卡设置",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun WeatherChip(weather: WeatherSnapshot) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.18f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (weather.willRain) Icons.Rounded.Umbrella else Icons.Rounded.WbSunny,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "${String.format(Locale.CHINA, "%.0f", weather.temperatureC)}° ${weather.description}",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            maxLines = 1,
        )
    }
}

@Composable
private fun UtilityBalanceStrip(
    utilities: CampusUtilityState,
    hidden: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BalanceStripCell("电费", utilities.electricity, hidden, Modifier.weight(1f))
            BalanceStripCell("水控", utilities.water, hidden, Modifier.weight(1f))
            BalanceStripCell("洗衣机", utilities.washer, hidden, Modifier.weight(1f))
        }
    }
}

@Composable
private fun BalanceStripCell(
    label: String,
    reading: UtilityReading?,
    hidden: Boolean,
    modifier: Modifier = Modifier,
) {
    val text = when {
        reading == null -> "—"
        hidden -> "••••"
        else -> readingValue(reading)
    }
    val valueColor = when {
        reading == null -> MaterialTheme.colorScheme.onSurfaceVariant
        hidden -> MaterialTheme.colorScheme.onSurface
        reading.isLow -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    Column(
        modifier = modifier.padding(horizontal = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HomeCard(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                trailing?.invoke()
            }
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun CompactTextButton(
    text: String,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun HomeServiceSection(
    title: String,
    services: List<HomeService>,
    bento: Boolean,
    onNavigate: (HomeDestination) -> Unit,
) {
    HomeCard(title = title) {
        if (bento) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                services.chunked(2).forEach { rowServices ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowServices.forEach { service ->
                            BentoServiceCard(
                                service = service,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(88.dp),
                                onClick = { onNavigate(service.destination) },
                            )
                        }
                        if (rowServices.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                services.chunked(4).forEach { rowServices ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        rowServices.forEach { service ->
                            CompactServiceTile(
                                service = service,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigate(service.destination) },
                            )
                        }
                        repeat(4 - rowServices.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoServiceCard(
    service: HomeService,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                service.badge?.let { badge ->
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (service.badgeWarn) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = service.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (service.subtitle.isNotBlank()) {
                    Text(
                        text = service.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(21.dp))
                    .background(service.tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = service.icon,
                    contentDescription = null,
                    tint = service.tint,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun CompactServiceTile(
    service: HomeService,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(service.tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = service.icon,
                contentDescription = null,
                tint = service.tint,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = service.label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TodayScheduleCard(
    sessions: List<CourseSession>,
    onOpenTimetable: () -> Unit,
) {
    HomeCard(
        title = "今日课程",
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${sessions.size} 节",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CompactTextButton(text = "课表", onClick = onOpenTimetable)
            }
        },
    ) {
        if (sessions.isEmpty()) {
            Text(
                text = "今天没有课，可以安排自习或处理待办。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 6.dp),
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                sessions.take(4).forEach { session ->
                    SessionPreviewRow(session)
                }
                if (sessions.size > 4) {
                    Text(
                        text = "还有 ${sessions.size - 4} 节，点击“课表”查看全部",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionPreviewRow(session: CourseSession) {
    val colors = courseColors(session.colorIndex)
    val time = CampusSchedule.timeLabel(session.startPeriod, session.endPeriod)
        ?: session.periodLabel
    val detail = listOfNotNull(
        time,
        session.room.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(42.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(colors.accent),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = session.courseName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TodoPreviewCard(
    todos: List<TodoItem>,
    today: LocalDate,
    onOpenTodos: () -> Unit,
) {
    HomeCard(
        title = "待办",
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${todos.size} 项",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CompactTextButton(text = "全部", onClick = onOpenTodos)
            }
        },
    ) {
        if (todos.isEmpty()) {
            Text(
                text = "暂无未完成待办。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 6.dp),
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                todos.take(3).forEach { todo ->
                    TodoPreviewRow(todo, today, onOpenTodos)
                }
                if (todos.size > 3) {
                    Text(
                        text = "还有 ${todos.size - 3} 项未完成",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TodoPreviewRow(
    todo: TodoItem,
    today: LocalDate,
    onOpenTodos: () -> Unit,
) {
    val dueLabel = todoDueLabel(todo, today)
    val overdue = todo.dueDate?.let { it < today } == true
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onOpenTodos)
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = todo.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                PriorityPill(todo.priority)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = dueLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (overdue) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun CountdownPreviewCard(
    item: CountdownItem,
    date: LocalDate,
    today: LocalDate,
    onOpenCountdown: () -> Unit,
) {
    val accent = parseHexColor(item.color, MaterialTheme.colorScheme.primary)
    val days = ChronoUnit.DAYS.between(today, date)
    val relative = when {
        days == 0L -> "今天"
        days > 0 -> "还有 $days 天"
        else -> "已过去 ${-days} 天"
    }
    HomeCard(
        title = "倒数日",
        trailing = { CompactTextButton(text = "全部", onClick = onOpenCountdown) },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenCountdown)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${date.year}年${date.monthValue}月${date.dayOfMonth}日",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.subtitle.isNotBlank()) {
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = relative,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
            )
        }
    }
}

private fun greeting(time: LocalTime): String = when (time.hour) {
    in 0..4 -> "夜深了"
    in 5..10 -> "上午好"
    in 11..13 -> "中午好"
    in 14..17 -> "下午好"
    else -> "晚上好"
}

private fun readingValue(reading: UtilityReading?): String {
    if (reading == null) return "—"
    return if (reading.unit == "元") {
        String.format(Locale.CHINA, "¥%.2f", reading.balance)
    } else {
        String.format(Locale.CHINA, "%.1f %s", reading.balance, reading.unit)
    }
}

private fun todoDueLabel(todo: TodoItem, today: LocalDate): String {
    val due = todo.dueDate ?: return "无日期"
    val days = ChronoUnit.DAYS.between(today, due)
    return when {
        days < 0 -> "逾期 ${-days} 天"
        days == 0L -> "今天截止"
        else -> "还有 $days 天截止"
    }
}
