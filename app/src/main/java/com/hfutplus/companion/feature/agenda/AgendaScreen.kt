package com.hfutplus.companion.feature.agenda

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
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
import com.hfutplus.companion.core.model.CampusSchedule
import com.hfutplus.companion.core.model.ScheduleEntry
import com.hfutplus.companion.core.model.TodoItem
import com.hfutplus.companion.core.util.TimeUtils
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun AgendaScreen(
    container: AppContainer,
    onOpenTodos: () -> Unit,
) {
    val viewModel: AgendaViewModel = viewModel(
        factory = AgendaViewModel.factory(
            container.courseRepository,
            container.todoRepository,
            container.settingsRepository,
        ),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onHorizontalDrag = { _, dragAmount -> total += dragAmount },
                    onDragEnd = {
                        if (total > 100f) viewModel.shiftDay(-1)
                        else if (total < -100f) viewModel.shiftDay(1)
                    },
                )
            },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AgendaHeader(
                state = state,
                onPreviousWeek = { viewModel.shiftWeek(-1) },
                onNextWeek = { viewModel.shiftWeek(1) },
                onToday = viewModel::goToday,
            )
            WeekStrip(state = state, onSelect = viewModel::selectDate)
            LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 8.dp,
                bottom = 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item {
                SectionTitle(
                    title = "当天课程",
                    trailing = {
                        Text(
                            text = "${state.entries.size} 节",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                )
            }
            if (state.entries.isEmpty()) {
                item {
                    EmptyState(
                        title = "这一天没有课",
                        message = "可以切换到待做清单，安排自习或处理作业。",
                        icon = Icons.Rounded.EventBusy,
                    )
                }
            } else {
                items(state.entries, key = { "session-${it.session.id}" }) { entry ->
                    TimelineEntry(entry)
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
                        message = "在“待做”里添加作业、考试或生活事项。",
                        icon = Icons.Rounded.NotificationsNone,
                    )
                }
            } else {
                items(visibleTodos, key = { "todo-${it.id}" }) { todo ->
                    AgendaTodoRow(
                        todo = todo,
                        overdue = todo.dueDate != null && todo.dueDate < state.selectedDate,
                        onToggle = { viewModel.toggleTodo(todo) },
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun AgendaHeader(
    state: AgendaUiState,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onToday: () -> Unit,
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
                        text = "${TimeUtils.formatFullDate(state.selectedDate)} · ${
                            TimeUtils.weekdayLabels[state.selectedDate.dayOfWeek.value - 1]
                        }",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onToday) { Text("今天") }
            }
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
                text = entry.start.format(DateTimeFormatter.ofPattern("HH:mm")),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = entry.end.format(DateTimeFormatter.ofPattern("HH:mm")),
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

@Composable
private fun AgendaTodoRow(
    todo: TodoItem,
    overdue: Boolean,
    onToggle: () -> Unit,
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
                        text = if (overdue) "已逾期 · ${TimeUtils.formatMonthDay(todo.dueDate)}"
                        else TimeUtils.formatMonthDay(todo.dueDate),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (overdue) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
    }
}
