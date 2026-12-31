package com.hfutplus.companion.data.assistant

import com.hfutplus.companion.core.model.AssistantContext
import com.hfutplus.companion.core.model.TodoBucket
import com.hfutplus.companion.core.util.TimeUtils
import com.hfutplus.companion.data.campuscard.CampusCardRepository
import com.hfutplus.companion.data.repository.CourseRepository
import com.hfutplus.companion.data.repository.TodoRepository
import com.hfutplus.companion.data.settings.SettingsRepository
import com.hfutplus.companion.data.weather.WeatherRepository
import kotlinx.coroutines.flow.first
import java.time.Instant

class AssistantContextBuilder(
    private val courseRepository: CourseRepository,
    private val todoRepository: TodoRepository,
    private val settingsRepository: SettingsRepository,
    private val campusCardRepository: CampusCardRepository,
    private val weatherRepository: WeatherRepository,
) {
    suspend fun build(): AssistantContext {
        val settings = settingsRepository.settings.first()
        val sessions = courseRepository.sessions.first()
        val todos = todoRepository.todos.first()
            .filter { !it.isDone && it.bucket == TodoBucket.TODO }
        val week = TimeUtils.currentWeekOrNull(settings.semesterStart, settings.totalWeeks) ?: 1
        val utility = campusCardRepository.utilityState.value
        return AssistantContext(
            courses = sessions.filter { it.weeks.isActive(week) }
                .sortedWith(compareBy({ it.dayOfWeek }, { it.startPeriod })),
            todos = todos.sortedWith(
                compareByDescending<com.hfutplus.companion.core.model.TodoItem> { it.priority.weight }
                    .thenBy { it.dueDate ?: java.time.LocalDate.MAX },
            ),
            campusCardBalance = settings.campusCardBalance,
            electricity = utility.electricity,
            water = utility.water,
            weather = weatherRepository.state.value,
            semesterName = settings.semesterName,
            week = week,
            now = Instant.now(),
        )
    }

    /** 按设置页的隐私开关裁剪，只发送用户允许的内容。 */
    suspend fun buildForModel(): AssistantContext {
        val settings = settingsRepository.settings.first()
        val full = build()
        return full.copy(
            courses = if (settings.assistantSendCourses) full.courses else emptyList(),
            todos = if (settings.assistantSendTodos) full.todos else emptyList(),
            campusCardBalance = if (settings.assistantSendBalance) full.campusCardBalance else null,
            electricity = if (settings.assistantSendBalance) full.electricity else null,
            water = if (settings.assistantSendBalance) full.water else null,
            weather = if (settings.assistantSendWeather) full.weather else null,
        )
    }
}
