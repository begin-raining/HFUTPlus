package com.hfutplus.companion.data.countdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ExamEventMapperTest {
    private fun item(
        id: String = "exam-1",
        subtitle: String = "考试 · 14:00–16:00 · 翡翠湖校区 · 翠一教201",
        source: CountdownSource = CountdownSource.PORTAL_EXAM,
        date: String = "2027-01-12",
    ) = CountdownItem(
        id = id,
        title = "数据结构",
        date = date,
        color = "#FF9F0A",
        source = source,
        sourceKey = "数据结构|$date",
        subtitle = subtitle,
    )

    @Test
    fun parsesPortalExamCountdownIntoStructuredEvent() {
        val event = ExamEventMapper.fromCountdown(item())!!

        assertEquals("exam-1", event.id)
        assertEquals("数据结构", event.title)
        assertEquals(LocalDate.of(2027, 1, 12), event.date)
        assertEquals(LocalTime.of(14, 0), event.startTime)
        assertEquals(LocalTime.of(16, 0), event.endTime)
        assertEquals("14:00–16:00", event.timeRange)
        assertEquals("翡翠湖校区 · 翠一教201", event.venue)
        assertEquals("#FF9F0A", event.colorHex)
    }

    @Test
    fun handlesMissingVenueAndShortHHmmTimes() {
        val event = ExamEventMapper.fromCountdown(
            item(subtitle = "考试 · 9:00-10:30"),
        )!!

        assertEquals("09:00–10:30", event.timeRange)
        assertEquals("", event.venue)
    }

    @Test
    fun ignoresManualCountdownEvenWhenTextLooksLikeExam() {
        assertNull(ExamEventMapper.fromCountdown(item(source = CountdownSource.MANUAL)))
    }

    @Test
    fun ignoresMalformedExamCountdowns() {
        assertNull(ExamEventMapper.fromCountdown(item(subtitle = "考试 · 待定")))
        assertNull(ExamEventMapper.fromCountdown(item(subtitle = "考试 · 25:00–26:00")))
        assertNull(ExamEventMapper.fromCountdown(item(subtitle = "考试 · 16:00–14:00")))
        assertNull(ExamEventMapper.fromCountdown(item(date = "2027/01/12")))
    }

    @Test
    fun sortsEventsByDateThenStartTime() {
        val events = ExamEventMapper.fromCountdowns(
            listOf(
                item(id = "late", subtitle = "考试 · 14:00–16:00", date = "2027-01-13"),
                item(id = "early", subtitle = "考试 · 09:00–11:00", date = "2027-01-12"),
                item(id = "same-day-late", subtitle = "考试 · 19:00–21:00", date = "2027-01-12"),
            ),
        )

        assertEquals(listOf("early", "same-day-late", "late"), events.map { it.id })
    }
}
