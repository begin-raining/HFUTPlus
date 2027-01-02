package com.hfutplus.companion.feature.home

import com.hfutplus.companion.core.model.CourseSession
import com.hfutplus.companion.core.model.WeekPattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class HomeLiveStatusTest {
    private fun session(id: Long, startPeriod: Int, endPeriod: Int) = CourseSession(
        id = id,
        courseId = id,
        courseName = "数据结构",
        teacher = "张老师",
        room = "翠三教204",
        dayOfWeek = 1,
        startPeriod = startPeriod,
        endPeriod = endPeriod,
        weeks = WeekPattern("1-19"),
        colorIndex = 0,
    )

    @Test
    fun reportsOngoingClass() {
        val status = homeClassStatus(listOf(session(1, 3, 4)), LocalTime.of(10, 20))
        assertTrue(status.ongoing)
        assertEquals("正在上课 · 数据结构", status.label)
    }

    @Test
    fun reportsNextClassWithinTheHourOrAtItsStartTime() {
        val sessions = listOf(session(1, 3, 4))
        assertEquals("10 分钟后 · 数据结构", homeClassStatus(sessions, LocalTime.of(9, 50)).label)
        assertEquals("10:00 · 数据结构", homeClassStatus(sessions, LocalTime.of(8, 50)).label)
        assertFalse(homeClassStatus(sessions, LocalTime.of(9, 50)).ongoing)
    }

    @Test
    fun reportsEndedOrEmptyDay() {
        assertEquals("今日课程已结束", homeClassStatus(listOf(session(1, 1, 2)), LocalTime.of(12, 0)).label)
        assertEquals("今天没有课", homeClassStatus(emptyList(), LocalTime.of(12, 0)).label)
    }
}
