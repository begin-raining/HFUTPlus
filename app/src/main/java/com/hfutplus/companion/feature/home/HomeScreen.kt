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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * 首页：把“今天最重要的事”放在第一屏——校园卡、生活缴费、今日课程、待办与倒数日。
 * 所有数据都来自现有 Repository/Store，不新增持久化，也不重复拉取网络。
 */
@Composable
fun HomeScreen(
    container: AppContainer,
    onOpenTimetable: () -> Unit,
    onOpenAgenda: () -> Unit,
    onOpenTodos: () -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBills: () -> Unit,
    onOpenCountdown: () -> Unit,
    onOpenPaymentCode: () -> Unit,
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
    val nearestCountdown = remember(countdowns, today) {
        countdowns
            .mapNotNull { item -> TimeUtils.parseIsoOrNull(item.date)?.let { item to it } }
            .filter { (_, date) -> date >= today }
            .minByOrNull { (_, date) -> date }
    }
    val hasUtilityData = listOf(utilities.electricity, utilities.water, utilities.washer).any { it != null }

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
                campusBalance = settings.campusCardBalance,
                campusConfigured = campusState.isConfigured,
                nextClassLabel = nextClassLabel(todaySessions, now.toLocalTime()),
                onOpenTimetable = onOpenTimetable,
                onOpenSettings = onOpenSettings,
            )
        }
        if (hasUtilityData) {
            item(key = "utilities") {
                UtilityPreviewCard(
                    utilities = utilities,
                    onOpenSettings = onOpenSettings,
                )
            }
        } else if (!campusState.isConfigured) {
            item(key = "connect") {
                ConnectCampusCard(onOpenSettings = onOpenSettings)
            }
        }
        item(key = "services") {
            QuickServicesCard(
                onOpenTimetable = onOpenTimetable,
                onOpenAgenda = onOpenAgenda,
                onOpenTodos = onOpenTodos,
                onOpenAssistant = onOpenAssistant,
                onOpenSettings = onOpenSettings,
                onOpenBills = onOpenBills,
                onOpenCountdown = onOpenCountdown,
                onOpenPaymentCode = onOpenPaymentCode,
            )
        }
        item(key = "sessions") {
            TodayScheduleCard(
                sessions = todaySessions,
                onOpenTimetable = onOpenTimetable,
            )
        }
        item(key = "todos") {
            TodoPreviewCard(
                todos = openTodos,
                today = today,
                onOpenTodos = onOpenTodos,
            )
        }
        nearestCountdown?.let { (item, date) ->
            item(key = "countdown-${item.id}") {
                CountdownPreviewCard(
                    item = item,
                    date = date,
                    today = today,
                    onOpenCountdown = onOpenCountdown,
                )
            }
        }
    }
}

@Composable
private fun HomeHero(
    greeting: String,
    dateLabel: String,
    weekLabel: String,
    weather: WeatherSnapshot?,
    campusBalance: Double?,
    campusConfigured: Boolean,
    nextClassLabel: String,
    onOpenTimetable: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(accentBannerBrush())
            .padding(20.dp),
    ) {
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
        Spacer(Modifier.height(18.dp))
        when {
            campusBalance != null -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenSettings)
                    .padding(vertical = 2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "校园卡余额",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "打开校园卡设置",
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = String.format(Locale.CHINA, "¥ %.2f", campusBalance),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }

            campusConfigured -> Text(
                text = "正在同步校园卡余额…",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.86f),
            )

            else -> Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.16f))
                    .clickable(onClick = onOpenSettings)
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "连接校园账号，同步校园卡与缴费余额",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.16f))
                .clickable(onClick = onOpenTimetable)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = nextClassLabel,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.78f),
                modifier = Modifier.size(18.dp),
            )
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

private data class HomeService(
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val onClick: () -> Unit,
)

@Composable
private fun QuickServicesCard(
    onOpenTimetable: () -> Unit,
    onOpenAgenda: () -> Unit,
    onOpenTodos: () -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBills: () -> Unit,
    onOpenCountdown: () -> Unit,
    onOpenPaymentCode: () -> Unit,
) {
    val services = listOf(
        HomeService("课表", Icons.Rounded.CalendarMonth, Blue, onOpenTimetable),
        HomeService("日程", Icons.Rounded.ViewAgenda, Color(0xFF0E9F8A), onOpenAgenda),
        HomeService("待办", Icons.Rounded.Checklist, Orange, onOpenTodos),
        HomeService("AI管家", Icons.Rounded.AutoAwesome, Purple, onOpenAssistant),
        HomeService("校园卡", Icons.Rounded.AccountBalanceWallet, Green, onOpenSettings),
        HomeService("账单", Icons.Rounded.ReceiptLong, Color(0xFF3F6FD8), onOpenBills),
        HomeService("倒数日", Icons.Rounded.Flag, Pink, onOpenCountdown),
        HomeService("付款码", Icons.Rounded.QrCode2, Color(0xFF3E8E9C), onOpenPaymentCode),
    )
    HomeCard(title = "快捷服务") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            services.chunked(4).forEach { rowServices ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    rowServices.forEach { service ->
                        ServiceTile(
                            service = service,
                            modifier = Modifier.weight(1f),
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

@Composable
private fun ServiceTile(
    service: HomeService,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = service.onClick)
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
private fun ConnectCampusCard(onOpenSettings: () -> Unit) {
    HomeCard(title = "校园账户") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "连接慧新易校",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "绑定后自动同步校园卡与生活缴费余额。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(10.dp))
            CompactTextButton(text = "去连接", onClick = onOpenSettings)
        }
    }
}

@Composable
private fun UtilityPreviewCard(
    utilities: CampusUtilityState,
    onOpenSettings: () -> Unit,
) {
    HomeCard(
        title = "生活缴费",
        trailing = { CompactTextButton(text = "管理", onClick = onOpenSettings) },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            UtilityCell(
                label = "电费",
                reading = utilities.electricity,
                modifier = Modifier.weight(1f),
            )
            UtilityCell(
                label = "水控",
                reading = utilities.water,
                modifier = Modifier.weight(1f),
            )
            UtilityCell(
                label = "洗衣机",
                reading = utilities.washer,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun UtilityCell(
    label: String,
    reading: UtilityReading?,
    modifier: Modifier = Modifier,
) {
    val valueColor = when {
        reading == null -> MaterialTheme.colorScheme.onSurfaceVariant
        reading.isLow -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = readingValue(reading),
            style = MaterialTheme.typography.titleMedium,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun readingValue(reading: UtilityReading?): String {
    if (reading == null) return "—"
    return if (reading.unit == "元") {
        String.format(Locale.CHINA, "¥%.2f", reading.balance)
    } else {
        String.format(Locale.CHINA, "%.1f %s", reading.balance, reading.unit)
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
                    .clip(RoundedCornerShape(50))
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

private fun nextClassLabel(sessions: List<CourseSession>, time: LocalTime): String {
    val ongoing = sessions.firstOrNull { session ->
        val start = CampusSchedule.forPeriod(session.startPeriod)?.start ?: return@firstOrNull false
        val end = CampusSchedule.forPeriod(session.endPeriod)?.end ?: start
        !time.isBefore(start) && !time.isAfter(end)
    }
    if (ongoing != null) return "正在上课 · ${ongoing.courseName}"
    val next = sessions.firstOrNull { session ->
        CampusSchedule.forPeriod(session.startPeriod)?.start?.isAfter(time) == true
    }
    if (next != null) {
        val start = CampusSchedule.forPeriod(next.startPeriod)?.start
        return "${start ?: ""} · ${next.courseName}"
    }
    return if (sessions.isNotEmpty()) "今日课程已结束" else "今天没有课"
}

private fun todoDueLabel(todo: TodoItem, today: LocalDate): String {
    val due = todo.dueDate ?: return "无日期"
    val days = ChronoUnit.DAYS.between(today, due)
    return when {
        days < 0 -> "逾期 ${-days} 天"
        days == 0L -> "今天截止"
        days == 1L -> "明天截止"
        else -> "${due.monthValue}月${due.dayOfMonth}日截止"
    }
}
