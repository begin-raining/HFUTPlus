package com.hfutplus.companion.feature.agenda

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class MonthCalendarTest {
    @Test
    fun december2026GridStartsOnMondayAndHas42Days() {
        val dates = monthGridDates(YearMonth.of(2026, 12))

        assertEquals(42, dates.size)
        assertEquals(LocalDate.of(2026, 11, 30), dates.first())
        assertEquals(DayOfWeek.MONDAY, dates.first().dayOfWeek)
        assertEquals(LocalDate.of(2027, 1, 10), dates.last())
        assertTrue(dates.contains(LocalDate.of(2026, 12, 1)))
        assertTrue(dates.contains(LocalDate.of(2026, 12, 31)))
    }

    @Test
    fun february2027GridContainsEveryDayOfMonth() {
        val month = YearMonth.of(2027, 2)
        val dates = monthGridDates(month)

        assertEquals(42, dates.size)
        assertEquals(LocalDate.of(2027, 2, 1), dates.first())
        for (day in 1..month.lengthOfMonth()) {
            assertTrue(dates.contains(LocalDate.of(2027, 2, day)))
        }
    }

    @Test
    fun shiftingMonthKeepsDayOrClampsToMonthEnd() {
        assertEquals(
            LocalDate.of(2027, 2, 28),
            shiftMonthKeepingDay(LocalDate.of(2027, 1, 31), 1),
        )
        assertEquals(
            LocalDate.of(2027, 6, 30),
            shiftMonthKeepingDay(LocalDate.of(2027, 5, 31), 1),
        )
        assertEquals(
            LocalDate.of(2027, 2, 28),
            shiftMonthKeepingDay(LocalDate.of(2027, 3, 31), -1),
        )
        assertEquals(
            LocalDate.of(2027, 1, 13),
            shiftMonthKeepingDay(LocalDate.of(2026, 12, 13), 1),
        )
    }

    @Test
    fun daysFromTodayIsSigned() {
        val today = LocalDate.of(2026, 12, 29)
        assertEquals(15, daysFromToday(today, LocalDate.of(2027, 1, 13)))
        assertEquals(0, daysFromToday(today, today))
        assertEquals(-1, daysFromToday(today, LocalDate.of(2026, 12, 28)))
    }
}
