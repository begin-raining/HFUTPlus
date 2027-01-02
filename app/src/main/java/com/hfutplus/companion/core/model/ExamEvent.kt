package com.hfutplus.companion.core.model

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 从教务考试倒数日派生出的结构化考试安排，供课表叠加层和日程时间线使用。
 * 它不另外持久化，来源仍是 CountdownStore 中 source=PORTAL_EXAM 的条目。
 */
data class ExamEvent(
    val id: String,
    val title: String,
    val date: LocalDate,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val venue: String = "",
    val colorHex: String = "#FF9F0A",
) {
    val timeRange: String
        get() = "${startTime.format(TIME_FORMAT)}–${endTime.format(TIME_FORMAT)}"

    companion object {
        private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
    }
}
