package com.hfutplus.companion.feature.study

import com.hfutplus.companion.core.model.CourseSession
import com.hfutplus.companion.core.model.WeekPattern
import com.hfutplus.companion.data.study.YuketangManualLogStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class StudyClassSlotsTest {
    private val semesterStart = LocalDate.of(2026, 9, 7)
    private val monday = LocalDate.of(2027, 1, 4)

    private fun session(
        id: Long,
        day: Int = 1,
        weeks: String = "1-19",
        startPeriod: Int = 3,
        endPeriod: Int = 4,
    ) = CourseSession(
        id = id,
        courseId = id,
        courseName = "数据结构",
        teacher = "张老师",
        room = "翠三教204",
        dayOfWeek = day,
        startPeriod = startPeriod,
        endPeriod = endPeriod,
        weeks = WeekPattern(weeks),
        colorIndex = 0,
    )

    @Test
    fun buildsTodayClassesAndMergesManualMarks() {
        val mark = YuketangManualLogStore.key(7, monday)
        val classes = buildStudyClassSlots(
            sessions = listOf(
                session(7),
                session(8, day = 2),
                session(9, weeks = "1-17"),
            ),
            semesterStart = semesterStart,
            totalWeeks = 19,
            today = monday,
            marks = setOf(mark),
        )

        assertEquals(1, classes.size)
        val slot = classes.single()
        assertEquals(7, slot.sessionId)
        assertEquals("数据结构", slot.courseName)
        assertEquals(LocalTime.of(10, 0), slot.start)
        assertEquals(LocalTime.of(11, 40), slot.end)
        assertTrue(slot.manualMarked)
    }

    @Test
    fun sortsByStartAndRespectsUnmarkedClasses() {
        val classes = buildStudyClassSlots(
            sessions = listOf(
                session(2, startPeriod = 7, endPeriod = 8),
                session(1, startPeriod = 1, endPeriod = 2),
            ),
            semesterStart = semesterStart,
            totalWeeks = 19,
            today = monday,
            marks = emptySet(),
        )

        assertEquals(listOf(1L, 2L), classes.map { it.sessionId })
        assertFalse(classes.first().manualMarked)
    }

    @Test
    fun returnsEmptyOutsideSemester() {
        val classes = buildStudyClassSlots(
            sessions = listOf(session(1)),
            semesterStart = semesterStart,
            totalWeeks = 19,
            today = semesterStart.plusWeeks(20),
            marks = emptySet(),
        )

        assertTrue(classes.isEmpty())
    }
}
