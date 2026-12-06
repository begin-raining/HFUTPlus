package com.hfutplus.companion.core.model

import java.time.LocalDate
import java.time.LocalTime

enum class TodoPriority(val label: String, val weight: Int) {
    HIGH("高", 3),
    MEDIUM("中", 2),
    LOW("低", 1),
}

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色"),
}

data class Course(
    val id: Long,
    val name: String,
    val teacher: String,
    val colorIndex: Int,
)

data class CourseSession(
    val id: Long,
    val courseId: Long,
    val courseName: String,
    val teacher: String,
    val room: String,
    val dayOfWeek: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val weeks: WeekPattern,
    val colorIndex: Int,
) {
    val periodLabel: String
        get() = if (startPeriod == endPeriod) "第${startPeriod}节" else "第${startPeriod}-${endPeriod}节"
}

data class TodoItem(
    val id: Long,
    val title: String,
    val notes: String,
    val dueDate: LocalDate?,
    val priority: TodoPriority,
    val isDone: Boolean,
    val createdAtEpochDay: Long,
)

data class AppSettings(
    val semesterName: String,
    val semesterStart: LocalDate,
    val totalWeeks: Int,
    val campusCardBalance: Double?,
    val campusCardThreshold: Double,
    val assistantEnabled: Boolean,
    val seeded: Boolean,
    val themeMode: ThemeMode,
    val campusNotifyEnabled: Boolean = false,
    val lastLowBalanceNotifiedEpochDay: Long? = null,
)

data class PeriodTime(
    val index: Int,
    val start: LocalTime,
    val end: LocalTime,
)

data class DayColumn(
    val dayOfWeek: Int,
    val date: LocalDate,
    val sessions: List<CourseSession>,
)

data class ScheduleEntry(
    val session: CourseSession,
    val start: LocalTime,
    val end: LocalTime,
)
