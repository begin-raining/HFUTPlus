package com.hfutplus.companion.core.util

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object TimeUtils {
    private val monthDay = DateTimeFormatter.ofPattern("MM/dd")
    private val fullDate = DateTimeFormatter.ofPattern("M月d日")
    private val isoDate = DateTimeFormatter.ISO_LOCAL_DATE

    val weekdayLabels = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    fun currentWeekOrNull(start: LocalDate, totalWeeks: Int, today: LocalDate = LocalDate.now()): Int? {
        if (totalWeeks <= 0) return null
        val days = ChronoUnit.DAYS.between(start, today)
        if (days < 0) return null
        val week = (days / 7).toInt() + 1
        return week.takeIf { it in 1..totalWeeks }
    }

    fun dateFor(start: LocalDate, week: Int, dayOfWeek: Int): LocalDate =
        start.plusWeeks((week - 1).toLong()).plusDays((dayOfWeek - 1).toLong())

    fun weekDates(start: LocalDate, week: Int): List<LocalDate> =
        (1..7).map { dateFor(start, week, it) }

    fun weekOfDate(start: LocalDate, date: LocalDate): Int =
        (ChronoUnit.DAYS.between(start, date) / 7).toInt() + 1

    fun isSameWeek(start: LocalDate, week: Int, date: LocalDate): Boolean =
        weekOfDate(start, date) == week

    fun formatMonthDay(date: LocalDate): String = date.format(monthDay)

    fun formatFullDate(date: LocalDate): String = date.format(fullDate)

    fun formatIso(date: LocalDate): String = date.format(isoDate)

    fun parseIsoOrNull(value: String): LocalDate? = runCatching {
        LocalDate.parse(value.trim(), isoDate)
    }.getOrNull()

    fun todayLabel(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
        today -> "今天"
        today.minusDays(1) -> "昨天"
        today.plusDays(1) -> "明天"
        else -> formatFullDate(date)
    }
}
