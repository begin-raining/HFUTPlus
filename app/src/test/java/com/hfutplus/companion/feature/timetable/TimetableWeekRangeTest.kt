package com.hfutplus.companion.feature.timetable

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class TimetableWeekRangeTest {
    private val semesterStart = LocalDate.of(2026, 9, 7)

    @Test
    fun extendsRangeToTheLatestExamWeekBeyondTeachingWeeks() {
        val examDate = semesterStart.plusWeeks(19).plusDays(1)

        assertEquals(20, lastTimetableWeek(semesterStart, 19, listOf(examDate)))
    }

    @Test
    fun keepsConfiguredSemesterWeeksWhenExamsAreInsideTheSemester() {
        val examDate = semesterStart.plusWeeks(17).plusDays(2)

        assertEquals(19, lastTimetableWeek(semesterStart, 19, listOf(examDate)))
    }

    @Test
    fun usesSemesterWeeksWhenThereAreNoExams() {
        assertEquals(19, lastTimetableWeek(semesterStart, 19, emptyList()))
        assertEquals(1, lastTimetableWeek(semesterStart, 0, emptyList()))
    }
}
