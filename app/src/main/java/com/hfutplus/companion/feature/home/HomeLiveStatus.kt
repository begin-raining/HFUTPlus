package com.hfutplus.companion.feature.home

import com.hfutplus.companion.core.model.CampusSchedule
import com.hfutplus.companion.core.model.CourseSession
import java.time.Duration
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class HomeClassStatus(
    val label: String,
    val ongoing: Boolean,
)

/**
 * 首页顶部实时状态胶囊：进行中/下一节课程。
 * 只根据本地课表和当前时间计算，不访问网络，不改变课程状态。
 */
fun homeClassStatus(
    sessions: List<CourseSession>,
    time: LocalTime,
): HomeClassStatus {
    data class Bound(val session: CourseSession, val start: LocalTime, val end: LocalTime)

    val bounds = sessions.mapNotNull { session ->
        val start = CampusSchedule.forPeriod(session.startPeriod)?.start ?: return@mapNotNull null
        val end = CampusSchedule.forPeriod(session.endPeriod)?.end ?: start
        Bound(session, start, end)
    }
    val ongoing = bounds.firstOrNull { bound ->
        !time.isBefore(bound.start) && !time.isAfter(bound.end)
    }
    if (ongoing != null) {
        return HomeClassStatus(
            label = "正在上课 · ${ongoing.session.courseName}",
            ongoing = true,
        )
    }
    val next = bounds
        .filter { it.start.isAfter(time) }
        .minByOrNull { it.start }
        ?: return HomeClassStatus(
            label = if (sessions.isNotEmpty()) "今日课程已结束" else "今天没有课",
            ongoing = false,
        )
    val minutes = Duration.between(time, next.start).toMinutes().coerceAtLeast(0).toInt()
    val whenText = if (minutes in 1..60) {
        "$minutes 分钟后"
    } else {
        next.start.format(DateTimeFormatter.ofPattern("HH:mm"))
    }
    return HomeClassStatus(
        label = "$whenText · ${next.session.courseName}",
        ongoing = false,
    )
}
