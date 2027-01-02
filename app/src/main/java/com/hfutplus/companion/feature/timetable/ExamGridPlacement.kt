package com.hfutplus.companion.feature.timetable

import com.hfutplus.companion.core.model.CampusSchedule
import com.hfutplus.companion.core.model.ExamEvent
import com.hfutplus.companion.core.model.PeriodTime
import kotlin.math.abs

/**
 * 把考试的真实起止时间映射到课表已有的 12 节网格。
 * 考试结束后（如 12:20）可能落在午休区间，这里映射到最近的网格边界；
 * 块上仍显示考试的真实时间，避免为了适配网格而改写考试时间。
 */
internal fun ExamEvent.gridPeriodRange(
    periods: List<PeriodTime> = CampusSchedule.periods,
): IntRange {
    if (periods.isEmpty()) return 1..1
    val startPeriod = periods.minByOrNull { period ->
        abs(period.start.toSecondOfDay() - startTime.toSecondOfDay())
    }?.index ?: 1
    val endPeriod = periods.minByOrNull { period ->
        abs(period.end.toSecondOfDay() - endTime.toSecondOfDay())
    }?.index ?: startPeriod
    return startPeriod..maxOf(startPeriod, endPeriod)
}
