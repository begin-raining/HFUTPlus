package com.hfutplus.companion.core.model

import java.time.LocalTime

/**
 * 合工大作息时间占位配置。
 *
 * 2026 年前后学校调整过作息，不同校区/学期也可能不同。这里采用常见的
 * “45 分钟一节 + 10 分钟课间”结构，并在设置页允许以后替换。
 * 拿到官方作息表后，只需要改这一处数据。
 */
object CampusSchedule {
    val periods: List<PeriodTime> = listOf(
        PeriodTime(1, LocalTime.of(8, 0), LocalTime.of(8, 45)),
        PeriodTime(2, LocalTime.of(8, 55), LocalTime.of(9, 40)),
        PeriodTime(3, LocalTime.of(10, 0), LocalTime.of(10, 45)),
        PeriodTime(4, LocalTime.of(10, 55), LocalTime.of(11, 40)),
        PeriodTime(5, LocalTime.of(14, 0), LocalTime.of(14, 45)),
        PeriodTime(6, LocalTime.of(14, 55), LocalTime.of(15, 40)),
        PeriodTime(7, LocalTime.of(15, 50), LocalTime.of(16, 35)),
        PeriodTime(8, LocalTime.of(16, 45), LocalTime.of(17, 30)),
        PeriodTime(9, LocalTime.of(19, 0), LocalTime.of(19, 45)),
        PeriodTime(10, LocalTime.of(19, 55), LocalTime.of(20, 40)),
        PeriodTime(11, LocalTime.of(20, 50), LocalTime.of(21, 35)),
        PeriodTime(12, LocalTime.of(21, 45), LocalTime.of(22, 30)),
    )

    fun forPeriod(index: Int): PeriodTime? = periods.firstOrNull { it.index == index }

    fun timeLabel(startPeriod: Int, endPeriod: Int): String? {
        val start = forPeriod(startPeriod)?.start ?: return null
        val end = forPeriod(endPeriod)?.end ?: return null
        return "$start-$end"
    }
}
