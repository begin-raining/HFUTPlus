package com.hfutplus.companion.feature.timetable

import com.hfutplus.companion.core.util.TimeUtils
import java.time.LocalDate

/**
 * 教学周之外仍可能有考试周。课表导航需要覆盖到最晚一场考试所在周，
 * 否则教务导入的考试会因为没有对应的周页而无法显示。
 */
internal fun lastTimetableWeek(
    semesterStart: LocalDate,
    totalWeeks: Int,
    examDates: List<LocalDate>,
): Int {
    val farthestExamWeek = examDates.maxOfOrNull { examDate ->
        TimeUtils.weekOfDate(semesterStart, examDate)
    } ?: 0
    return maxOf(totalWeeks, farthestExamWeek, 1)
}
