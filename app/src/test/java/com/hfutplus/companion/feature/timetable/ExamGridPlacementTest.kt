package com.hfutplus.companion.feature.timetable

import com.hfutplus.companion.core.model.ExamEvent
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ExamGridPlacementTest {
    private fun exam(start: LocalTime, end: LocalTime) = ExamEvent(
        id = "exam",
        title = "数据结构",
        date = LocalDate.of(2027, 1, 12),
        startTime = start,
        endTime = end,
    )

    @Test
    fun mapsCommonExamSlotsOntoTheTwelvePeriodGrid() {
        assertEquals(
            3..4,
            exam(LocalTime.of(10, 20), LocalTime.of(12, 20)).gridPeriodRange(),
        )
        assertEquals(
            5..6,
            exam(LocalTime.of(14, 0), LocalTime.of(16, 0)).gridPeriodRange(),
        )
        assertEquals(
            9..10,
            exam(LocalTime.of(19, 0), LocalTime.of(21, 0)).gridPeriodRange(),
        )
        assertEquals(
            1..2,
            exam(LocalTime.of(8, 0), LocalTime.of(10, 0)).gridPeriodRange(),
        )
    }

    @Test
    fun neverProducesInvertedRangeWhenTimesAreShort() {
        assertEquals(
            3..3,
            exam(LocalTime.of(10, 20), LocalTime.of(10, 25)).gridPeriodRange(),
        )
    }
}
