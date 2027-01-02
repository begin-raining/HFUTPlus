package com.hfutplus.companion.data.countdown

import com.hfutplus.companion.core.model.ExamEvent
import java.time.LocalDate
import java.time.LocalTime

/**
 * v0.20.0 把考试保存在倒数日里，subtitle 形如
 * “考试 · 14:00–16:00 · 翡翠湖校区 · 翠一教201”。
 * 这里反向解析出结构化考试事件，让课表/日程无需等下一次教务同步。
 */
object ExamEventMapper {
    private val timeRange = Regex("""(\d{1,2}):(\d{2})\s*[~～–—-]\s*(\d{1,2}):(\d{2})""")

    fun fromCountdowns(items: List<CountdownItem>): List<ExamEvent> =
        items.mapNotNull(::fromCountdown)
            .sortedWith(compareBy<ExamEvent> { it.date }.thenBy { it.startTime })

    fun fromCountdown(item: CountdownItem): ExamEvent? {
        if (item.source != CountdownSource.PORTAL_EXAM) return null
        val date = runCatching { LocalDate.parse(item.date) }.getOrNull() ?: return null
        val match = timeRange.find(item.subtitle) ?: return null
        val start = parseTime(match.groupValues[1], match.groupValues[2]) ?: return null
        val end = parseTime(match.groupValues[3], match.groupValues[4]) ?: return null
        if (!start.isBefore(end)) return null
        val venue = item.subtitle
            .substring(match.range.last + 1)
            .trim()
            .trimStart('·', ' ')
            .trim()
        return ExamEvent(
            id = item.id,
            title = item.title,
            date = date,
            startTime = start,
            endTime = end,
            venue = venue,
            colorHex = item.color,
        )
    }

    private fun parseTime(hour: String, minute: String): LocalTime? =
        runCatching { LocalTime.of(hour.toInt(), minute.toInt()) }.getOrNull()
}
