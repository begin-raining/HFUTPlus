package com.hfutplus.companion.feature.agenda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hfutplus.companion.core.model.CampusSchedule
import com.hfutplus.companion.core.model.ExamEvent
import com.hfutplus.companion.core.model.ScheduleEntry
import com.hfutplus.companion.core.model.TodoBucket
import com.hfutplus.companion.core.model.TodoItem
import com.hfutplus.companion.core.util.TimeUtils
import com.hfutplus.companion.data.countdown.CountdownItem
import com.hfutplus.companion.data.countdown.CountdownStore
import com.hfutplus.companion.data.countdown.ExamEventMapper
import com.hfutplus.companion.data.repository.CourseRepository
import com.hfutplus.companion.data.repository.TodoRepository
import com.hfutplus.companion.data.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class AgendaUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val today: LocalDate = LocalDate.now(),
    val weekDates: List<LocalDate> = emptyList(),
    val selectedWeek: Int = 1,
    val totalWeeks: Int = 20,
    val semesterName: String = "",
    val entries: List<ScheduleEntry> = emptyList(),
    val dayTodos: List<TodoItem> = emptyList(),
    val overdueTodos: List<TodoItem> = emptyList(),
    val classDates: Set<LocalDate> = emptySet(),
    val todoDates: Set<LocalDate> = emptySet(),
    val monthGridDates: List<LocalDate> = emptyList(),
    val monthClassDates: Set<LocalDate> = emptySet(),
    val countdownDates: Set<LocalDate> = emptySet(),
    val countdowns: List<CountdownItem> = emptyList(),
    val exams: List<ExamEvent> = emptyList(),
    val isLoading: Boolean = true,
)

class AgendaViewModel(
    courseRepository: CourseRepository,
    private val todoRepository: TodoRepository,
    settingsRepository: SettingsRepository,
    private val countdownStore: CountdownStore,
) : ViewModel() {
    private val selectedDate = MutableStateFlow(LocalDate.now())

    val uiState = combine(
        courseRepository.sessions,
        todoRepository.todos,
        settingsRepository.settings,
        selectedDate,
        countdownStore.items,
    ) { sessions, todos, settings, date, countdowns ->
        val week = TimeUtils.weekOfDate(settings.semesterStart, date)
        val weekDates = TimeUtils.weekDates(settings.semesterStart, week)
        val activeSessions = sessions.filter { it.weeks.isActive(week) }
        val entries = activeSessions
            .filter { it.dayOfWeek == date.dayOfWeek.value }
            .mapNotNull { session ->
                val start = CampusSchedule.forPeriod(session.startPeriod)?.start ?: return@mapNotNull null
                val end = CampusSchedule.forPeriod(session.endPeriod)?.end ?: return@mapNotNull null
                ScheduleEntry(session, start, end)
            }
            .sortedBy { it.start }

        val classDates = weekDates.mapIndexedNotNull { index, dayDate ->
            dayDate.takeIf { activeSessions.any { session -> session.dayOfWeek == index + 1 } }
        }.toSet()

        val gridDates = monthGridDates(YearMonth.from(date))
        val monthClassDates = gridDates.filter { gridDate ->
            if (gridDate < settings.semesterStart) {
                false
            } else {
                val week = TimeUtils.weekOfDate(settings.semesterStart, gridDate)
                week in 1..settings.totalWeeks && sessions.any { session ->
                    session.dayOfWeek == gridDate.dayOfWeek.value && session.weeks.isActive(week)
                }
            }
        }.toSet()
        val countdownDates = countdowns.mapNotNull { item ->
            TimeUtils.parseIsoOrNull(item.date)
        }.toSet()
        val exams = ExamEventMapper.fromCountdowns(countdowns)
            .filter { it.date == date }
            .sortedBy { it.startTime }
        val scheduledTodos = todos.filter { it.bucket == TodoBucket.TODO }

        AgendaUiState(
            selectedDate = date,
            today = LocalDate.now(),
            weekDates = weekDates,
            selectedWeek = week,
            totalWeeks = settings.totalWeeks,
            semesterName = settings.semesterName,
            entries = entries,
            dayTodos = scheduledTodos.filter { it.dueDate == date },
            overdueTodos = scheduledTodos.filter { todo ->
                !todo.isDone && todo.dueDate != null && todo.dueDate < date
            },
            classDates = classDates,
            todoDates = scheduledTodos.mapNotNull { it.dueDate }.toSet(),
            monthGridDates = gridDates,
            monthClassDates = monthClassDates,
            countdownDates = countdownDates,
            countdowns = countdowns,
            exams = exams,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AgendaUiState(),
    )

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
    }

    fun shiftDay(delta: Long) {
        selectedDate.value = selectedDate.value.plusDays(delta)
    }

    fun shiftWeek(delta: Long) {
        selectedDate.value = selectedDate.value.plusWeeks(delta)
    }

    fun shiftMonth(delta: Long) {
        selectedDate.value = shiftMonthKeepingDay(selectedDate.value, delta)
    }

    fun goToday() {
        selectedDate.value = LocalDate.now()
    }

    fun toggleTodo(todo: TodoItem) {
        viewModelScope.launch { todoRepository.setDone(todo, !todo.isDone) }
    }

    companion object {
        fun factory(
            courseRepository: CourseRepository,
            todoRepository: TodoRepository,
            settingsRepository: SettingsRepository,
            countdownStore: CountdownStore,
        ) = viewModelFactory {
            initializer {
                AgendaViewModel(
                    courseRepository,
                    todoRepository,
                    settingsRepository,
                    countdownStore,
                )
            }
        }
    }
}
