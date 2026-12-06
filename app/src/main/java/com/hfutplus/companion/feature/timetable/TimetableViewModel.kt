package com.hfutplus.companion.feature.timetable

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hfutplus.companion.core.model.DayColumn
import com.hfutplus.companion.core.util.TimeUtils
import com.hfutplus.companion.data.repository.CourseRepository
import com.hfutplus.companion.data.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class TimetableUiState(
    val week: Int = 1,
    val currentWeek: Int? = null,
    val totalWeeks: Int = 20,
    val semesterName: String = "",
    val semesterStart: LocalDate = LocalDate.of(2026, 9, 7),
    val days: List<DayColumn> = emptyList(),
    val isLoading: Boolean = true,
) {
    val isCurrentWeek: Boolean get() = currentWeek != null && week == currentWeek
}

class TimetableViewModel(
    courseRepository: CourseRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {
    private val selectedWeek = MutableStateFlow<Int?>(null)

    val uiState = combine(
        courseRepository.sessions,
        settingsRepository.settings,
        selectedWeek,
    ) { sessions, settings, requestedWeek ->
        val currentWeek = TimeUtils.currentWeekOrNull(settings.semesterStart, settings.totalWeeks)
        val week = (requestedWeek ?: currentWeek ?: 1).coerceIn(1, settings.totalWeeks)
        val days = (1..7).map { day ->
            DayColumn(
                dayOfWeek = day,
                date = TimeUtils.dateFor(settings.semesterStart, week, day),
                sessions = sessions
                    .filter { it.dayOfWeek == day && it.weeks.isActive(week) }
                    .sortedBy { it.startPeriod },
            )
        }
        TimetableUiState(
            week = week,
            currentWeek = currentWeek,
            totalWeeks = settings.totalWeeks,
            semesterName = settings.semesterName,
            semesterStart = settings.semesterStart,
            days = days,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TimetableUiState(),
    )

    fun shiftWeek(delta: Int) {
        val state = uiState.value
        selectedWeek.value = (state.week + delta).coerceIn(1, state.totalWeeks)
    }

    fun goToCurrentWeek() {
        selectedWeek.value = null
    }

    fun selectWeek(week: Int) {
        selectedWeek.value = week.coerceIn(1, uiState.value.totalWeeks)
    }

    companion object {
        fun factory(
            courseRepository: CourseRepository,
            settingsRepository: SettingsRepository,
        ) = viewModelFactory {
            initializer {
                TimetableViewModel(courseRepository, settingsRepository)
            }
        }
    }
}
