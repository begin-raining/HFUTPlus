package com.hfutplus.companion.feature.agenda

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hfutplus.companion.AppContainer
import com.hfutplus.companion.core.design.Dot
import com.hfutplus.companion.core.design.EmptyState
import com.hfutplus.companion.core.design.PriorityPill
import com.hfutplus.companion.core.design.SectionTitle
import com.hfutplus.companion.core.design.courseColors
import com.hfutplus.companion.core.design.headerBrush
import com.hfutplus.companion.core.design.parseHexColor
import com.hfutplus.companion.core.model.CampusSchedule
import com.hfutplus.companion.core.model.ExamEvent
import com.hfutplus.companion.core.model.ScheduleEntry
import com.hfutplus.companion.core.model.TodoItem
import com.hfutplus.companion.core.util.TimeUtils
import com.hfutplus.companion.core.model.TodoBucket
import com.hfutplus.companion.data.countdown.CountdownItem
import com.hfutplus.companion.feature.todo.TodoSection
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val timeLabelFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun AgendaScreen(
    container: AppContainer,
) {
    val viewModel: AgendaViewModel = viewModel(
        factory = AgendaViewModel.factory(
            container.courseRepository,
            container.todoRepository,
            container.settingsRepository,
            container.countdownStore,
        ),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val requestedSection by container.agendaSectionRequestStore.request.collectAsStateWithLifecycle()
    var section by rememberSaveable { mutableStateOf(AgendaSection.CALENDAR) }
    var monthMode by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(requestedSection) {
        requestedSection?.let {
            section = it
            container.agendaSectionRequestStore.consume()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AgendaHeader(
            state = state,
            section = section,
            monthMode = monthMode,
            onSectionChange = { section = it },
            onPreviousWeek = { viewModel.shiftWeek(-1) },
            onNextWeek = { viewModel.shiftWeek(1) },
            onPreviousMonth = { viewModel.shiftMonth(-1) },
            onNextMonth = { viewModel.shiftMonth(1) },
            onToday = viewModel::goToday,
            onToggleMonth = { monthMode = !monthMode },
        )
        when (section) {
            AgendaSection.CALENDAR -> Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(monthMode) {
                        var total = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { total = 0f },
                            onHorizontalDrag = { _, dragAmount -> total += dragAmount },
                            onDragEnd = {
                                if (total > 100f) {
                                    if (monthMode) viewModel.shiftMonth(-1) else viewModel.shiftDay(-1)
                                } else if (total < -100f) {
                                    if (monthMode) viewModel.shiftMonth(1) else viewModel.shiftDay(1)
                                }
                            },
                        )
                    },
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    WeekStrip(state = state, onSelect = viewModel::selectDate)
                    if (monthMode) {
                        MonthAgendaContent(
                            state = state,
                            onOpenTodos = { section = AgendaSection.TODO },
                            onToggleTodo = viewModel::toggleTodo,
                            onSelectDate = viewModel::selectDate,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        DayAgendaContent(
                            state = state,
                            onOpenTodos = { section = AgendaSection.TODO },
                            onToggleTodo = viewModel::toggleTodo,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            AgendaSection.TODO -> TodoSection(
                container = container,
                bucket = TodoBucket.TODO,
                modifier = Modifier.weight(1f),
            )

            AgendaSection.INBOX -> TodoSection(
                container = container,
                bucket = TodoBucket.INBOX,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DayAgendaContent(
    state: AgendaUiState,
    onOpenTodos: () -> Unit,
    onToggleTodo: (TodoItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val daySchedule = buildDaySchedule(state)
    val scheduleSummary = buildString {
        if (state.entries.isNotEmpty()) append("${state.entries.size} 节")
        if (state.exams.isNotEmpty()) {
            if (isNotEmpty()) append(" · ")
            append("${state.exams.size} 场考试")
        }
    }
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 8.dp,
            bottom = 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item {
            SectionTitle(
                title = "当天课程与考试",
                trailing = {
                    if (scheduleSummary.isNotEmpty()) {
                        Text(
                            text = scheduleSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        }
        if (daySchedule.isEmpty()) {
            item {
                EmptyState(
                    title = "这一天没有课或考试",
                    message = "可以打开待办清单，安排自习或处理作业。",
                    icon = Icons.Rounded.EventBusy,
                )
            }
        } else {
            items(daySchedule, key = { it.key }) { item ->
                when (item) {
                    is DayScheduleItem.Course -> TimelineEntry(item.entry)
                    is DayScheduleItem.Exam -> ExamTimelineEntry(item.exam)
                }
            }
        }

        item {
            Spacer(Modifier.height(18.dp))
            SectionTitle(
                title = "待办",
                trailing = {
                    TextButton(onClick = onOpenTodos) { Text("查看全部") }
                },
            )
        }
        val visibleTodos = state.overdueTodos + state.dayTodos
        if (visibleTodos.isEmpty()) {
            item {
                EmptyState(
                    title = "今天没有待办",
                    message = "在“待办”里添加作业、考试或生活事项。",
                    icon = Icons.Rounded.NotificationsNone,
                )
            }
        } else {
            items(visibleTodos, key = { "todo-${it.id}" }) { todo ->
                AgendaTodoRow(
                    todo = todo,
                    overdue = todo.dueDate != null && todo.dueDate < state.selectedDate,
                    onToggle = { onToggleTodo(todo) },
                )
            }
        }
    }
}

@Composable
private fun MonthAgendaContent(
    state: AgendaUiState,
    onOpenTodos: () -> Unit,
    onToggleTodo: (TodoItem) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val month = YearMonth.from(state.selectedDate)
    val gridDates = state.monthGridDates.ifEmpty { monthGridDates(month) }
    val daySchedule = buildDaySchedule(state)
    val scheduleExamIds = state.exams.map { it.id }.toSet()
    val dayCountdowns = state.countdowns
        .mapNotNull { item ->
            val date = TimeUtils.parseIsoOrNull(item.date) ?: return@mapNotNull null
            if (date == state.selectedDate) item to date else null
        }
        .filterNot { it.first.id in scheduleExamIds }
        .sortedByDescending { it.first.pinned }
    val itemCount = daySchedule.size + state.dayTodos.size + dayCountdowns.size

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 6.dp,
            bottom = 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            MonthCalendarGrid(
                dates = gridDates,
                month = month,
                selectedDate = state.selectedDate,
                today = state.today,
                classDates = state.monthClassDates,
                todoDates = state.todoDates,
                countdownDates = state.countdownDates,
                onSelectDate = onSelectDate,
            )
        }
        item {
            Spacer(Modifier.height(10.dp))
            SectionTitle(
                title = "${TimeUtils.formatFullDate(state.selectedDate)} · ${
                    TimeUtils.weekdayLabels[state.selectedDate.dayOfWeek.value - 1]
                }",
                trailing = {
                    if (itemCount > 0) {
                        Text(
                            text = "$itemCount 项",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        }
        if (itemCount == 0) {
            item {
                EmptyState(
                    title = "这一天没有课程、考试或待办",
                    message = "点选有圆点的日期查看当天事项；也可以在待办里添加任务。",
                    icon = Icons.Rounded.NotificationsNone,
                )
            }
        } else {
            if (daySchedule.isNotEmpty()) {
                item {
                    Text(
                        text = "课程与考试",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
                    )
                }
                items(daySchedule, key = { "month-${it.key}" }) { item ->
                    when (item) {
                        is DayScheduleItem.Course -> TimelineEntry(item.entry)
                        is DayScheduleItem.Exam -> ExamTimelineEntry(item.exam)
                    }
                }
            }
            if (state.dayTodos.isNotEmpty() || dayCountdowns.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(if (daySchedule.isNotEmpty()) 10.dp else 0.dp))
                    Text(
                        text = "待办与倒数日",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(state.dayTodos, key = { "month-todo-${it.id}" }) { todo ->
                    AgendaTodoRow(
                        todo = todo,
                        overdue = todo.dueDate != null && todo.dueDate < state.selectedDate,
                        onToggle = { onToggleTodo(todo) },
                        relativeLabel = taskRelativeLabel(todo, state.today),
                        relativeLabelIsError = !todo.isDone &&
                            todo.dueDate != null &&
                            todo.dueDate < state.today,
                        showNotes = true,
                    )
                }
                items(dayCountdowns, key = { "month-countdown-${it.first.id}" }) { pair ->
                    MonthCountdownRow(
                        item = pair.first,
                        date = pair.second,
                        today = state.today,
                    )
                }
            }
        }
        if (state.selectedDate == state.today && state.overdueTodos.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "另有 ${state.overdueTodos.size} 项逾期待办",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onOpenTodos) { Text("查看待办") }
                }
            }
        }
        item {
            Text(
                text = "点击日期查看当天事项。无截止日期的待办只在“待办”页显示。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp, bottom = 12.dp),
            )
        }
    }
}

@Composable
private fun MonthCountdownRow(
    item: CountdownItem,
    date: LocalDate,
    today: LocalDate,
) {
    val accent = parseHexColor(item.color)
    val relative = countdownRelativeLabel(date, today)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Dot(color = accent, size = 10)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.subtitle.ifBlank {
                    if (item.pinned) "置顶倒数日" else "倒数日"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = relative,
            style = MaterialTheme.typography.labelMedium,
            color = accent,
        )
    }
}

private fun taskRelativeLabel(todo: TodoItem, today: LocalDate): String {
    if (todo.isDone) return "已完成"
    val dueDate = todo.dueDate ?: return ""
    val days = ChronoUnit.DAYS.between(today, dueDate)
    return when {
        days > 0 -> "还有 $days 天"
        days == 0L -> "今天截止"
        else -> "已逾期 ${-days} 天"
    }
}

private fun countdownRelativeLabel(date: LocalDate, today: LocalDate): String {
    val days = ChronoUnit.DAYS.between(today, date)
    return when {
        days > 0 -> "还有 $days 天"
        days == 0L -> "就是今天"
        else -> "已过去 ${-days} 天"
    }
}

@Composable
private fun AgendaHeader(
    state: AgendaUiState,
    section: AgendaSection,
    monthMode: Boolean,
    onSectionChange: (AgendaSection) -> Unit,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToday: () -> Unit,
    onToggleMonth: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(headerBrush()),
    ) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(top = 12.dp, bottom = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "日程",
                        style = MaterialTheme.typography.displaySmall,
                    )
                    Text(
                        text = when (section) {
                            AgendaSection.CALENDAR ->
                                "${TimeUtils.formatFullDate(state.selectedDate)} · ${
                                    TimeUtils.weekdayLabels[state.selectedDate.dayOfWeek.value - 1]
                                }"
                            AgendaSection.TODO -> "把要安排的事放在这里，按截止日期管理"
                            AgendaSection.INBOX -> "随手记下，不安排时间；点条目可编辑或转为待办"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (section == AgendaSection.CALENDAR) {
                    TextButton(onClick = onToday) { Text("今天") }
                    TextButton(onClick = onToggleMonth) {
                        Text(if (monthMode) "日视图" else "月历")
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            AgendaSectionSwitch(
                selected = section,
                onSelect = onSectionChange,
            )
            if (section == AgendaSection.CALENDAR) {
                Spacer(Modifier.height(2.dp))
                if (monthMode) {
                    val month = YearMonth.from(state.selectedDate)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onPreviousMonth) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "上个月")
                        }
                        Text(
                            text = "${month.year}年${month.monthValue}月",
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onNextMonth) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "下个月")
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onPreviousWeek) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "上一周")
                        }
                        Text(
                            text = if (state.selectedWeek in 1..state.totalWeeks) {
                                "第 ${state.selectedWeek} 周 · ${state.semesterName}"
                            } else {
                                "不在学期内 · ${state.semesterName}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onNextWeek) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "下一周")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgendaSectionSwitch(
    selected: AgendaSection,
    onSelect: (AgendaSection) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            AgendaSection.entries.forEach { item ->
                val active = item == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                        )
                        .clickable { onSelect(item) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekStrip(
    state: AgendaUiState,
    onSelect: (LocalDate) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        state.weekDates.forEach { date ->
            val selected = date == state.selectedDate
            val today = date == state.today
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else Color.Transparent,
                    )
                    .clickable { onSelect(date) }
                    .padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = TimeUtils.weekdayLabels[date.dayOfWeek.value - 1].removePrefix("周"),
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        selected -> MaterialTheme.colorScheme.onPrimary
                        today -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Text(
                    text = date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = when {
                        selected -> MaterialTheme.colorScheme.onPrimary
                        else -> MaterialTheme.colorScheme.onBackground
                    },
                    fontWeight = if (today || selected) FontWeight.Bold else FontWeight.Normal,
                )
                Row(
                    modifier = Modifier.height(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (date in state.classDates) {
                        Dot(
                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.primary,
                            size = 4,
                        )
                    }
                    if (date in state.todoDates) {
                        Dot(
                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.secondary,
                            size = 4,
                        )
                    }
                    if (date in state.countdownDates) {
                        Dot(
                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.tertiary,
                            size = 4,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineEntry(entry: ScheduleEntry) {
    val colors = courseColors(entry.session.colorIndex)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
    ) {
        Column(
            modifier = Modifier.width(50.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Text(
                text = entry.start.format(timeLabelFormatter),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = entry.end.format(timeLabelFormatter),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = CampusSchedule.forPeriod(entry.session.startPeriod)?.index?.let { "第${it}节" } ?: "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(
            modifier = Modifier.width(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Dot(color = colors.accent, size = 8, modifier = Modifier.padding(top = 5.dp))
            Box(
                modifier = Modifier
                    .width(1.5.dp)
                    .height(48.dp)
                    .background(colors.accent.copy(alpha = 0.28f)),
            )
        }
        Surface(
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp, end = 0.dp),
            color = colors.container.copy(alpha = 0.72f),
            shape = RoundedCornerShape(12.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    text = entry.session.courseName,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.content,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${entry.session.room.ifBlank { "地点待补充" }} · ${entry.session.periodLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.content.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 日视图与月历选中日共用的当天时间线，课程和考试按开始时间混排。 */
private sealed interface DayScheduleItem {
    val key: String
    val start: LocalTime

    data class Course(val entry: ScheduleEntry) : DayScheduleItem {
        override val key: String get() = "schedule-course-${entry.session.id}"
        override val start: LocalTime get() = entry.start
    }

    data class Exam(val exam: ExamEvent) : DayScheduleItem {
        override val key: String get() = "schedule-exam-${exam.id}"
        override val start: LocalTime get() = exam.startTime
    }
}

private fun buildDaySchedule(state: AgendaUiState): List<DayScheduleItem> =
    (state.entries.map { DayScheduleItem.Course(it) } +
        state.exams.map { DayScheduleItem.Exam(it) })
        .sortedBy { it.start }

@Composable
private fun ExamTimelineEntry(exam: ExamEvent) {
    val accent = parseHexColor(exam.colorHex, MaterialTheme.colorScheme.tertiary)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
    ) {
        Column(
            modifier = Modifier.width(50.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Text(
                text = exam.startTime.format(timeLabelFormatter),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = exam.endTime.format(timeLabelFormatter),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "考试",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
            )
        }
        Column(
            modifier = Modifier.width(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Dot(color = accent, size = 8, modifier = Modifier.padding(top = 5.dp))
            Box(
                modifier = Modifier
                    .width(1.5.dp)
                    .height(48.dp)
                    .background(accent.copy(alpha = 0.28f)),
            )
        }
        Surface(
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp, end = 0.dp),
            color = accent.copy(alpha = 0.14f),
            shape = RoundedCornerShape(12.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    text = exam.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = exam.venue.ifBlank { "地点待补充" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun AgendaTodoRow(
    todo: TodoItem,
    overdue: Boolean,
    onToggle: () -> Unit,
    relativeLabel: String? = null,
    relativeLabelIsError: Boolean = false,
    showNotes: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = todo.isDone,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(
                checkedColor = MaterialTheme.colorScheme.secondary,
            ),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = todo.title,
                style = MaterialTheme.typography.bodyMedium,
                textDecoration = if (todo.isDone) TextDecoration.LineThrough else null,
                color = if (todo.isDone) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onBackground,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                PriorityPill(todo.priority)
                if (todo.dueDate != null) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = relativeLabel ?: if (overdue) {
                            "已逾期 · ${TimeUtils.formatMonthDay(todo.dueDate)}"
                        } else {
                            TimeUtils.formatMonthDay(todo.dueDate)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (relativeLabelIsError || overdue) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (showNotes && todo.notes.isNotBlank()) {
                Text(
                    text = todo.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
    }
}
