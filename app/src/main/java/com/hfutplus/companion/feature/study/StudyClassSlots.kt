package com.hfutplus.companion.feature.study

import com.hfutplus.companion.core.model.CampusSchedule
import com.hfutplus.companion.core.model.CourseSession
import com.hfutplus.companion.core.model.StudyClassSlot
import com.hfutplus.companion.core.util.TimeUtils
import com.hfutplus.companion.data.study.YuketangManualLogStore
import java.time.LocalDate

/** 把课表过滤成“今天的课程”，并把本机手动签到勾选合并进来。纯函数，便于单测。 */
internal fun buildStudyClassSlots(
    sessions: List<CourseSession>,
    semesterStart: LocalDate,
    totalWeeks: Int,
    today: LocalDate,
    marks: Set<String>,
): List<StudyClassSlot> {
    val week = TimeUtils.weekOfDate(semesterStart, today)
    if (week !in 1..totalWeeks) return emptyList()
    return sessions
        .filter {
            it.dayOfWeek == today.dayOfWeek.value && it.weeks.isActive(week)
        }
        .mapNotNull { session ->
            val start = CampusSchedule.forPeriod(session.startPeriod)?.start
                ?: return@mapNotNull null
            val end = CampusSchedule.forPeriod(session.endPeriod)?.end
                ?: return@mapNotNull null
            StudyClassSlot(
                sessionId = session.id,
                courseName = session.courseName,
                room = session.room,
                teacher = session.teacher,
                start = start,
                end = end,
                startPeriod = session.startPeriod,
                endPeriod = session.endPeriod,
                manualMarked = YuketangManualLogStore.key(session.id, today) in marks,
            )
        }
        .sortedWith(compareBy({ it.start }, { it.startPeriod }))
}
