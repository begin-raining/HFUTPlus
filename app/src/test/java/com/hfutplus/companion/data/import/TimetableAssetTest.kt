package com.hfutplus.companion.data.import

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class TimetableAssetTest {
    @Test
    fun bundledTimetableParsesAndCoversWeek13() {
        val file = File("src/main/assets/timetable_2026_1.json")
        assertTrue("asset 不存在: ${file.absolutePath}", file.exists())

        val timetable = TimetableJsonImporter().parse(file.readText(Charsets.UTF_8))

        assertEquals(LocalDate.of(2026, 9, 7), timetable.semesterStart)
        assertEquals(20, timetable.totalWeeks)
        assertEquals(16, timetable.courses.size)
        assertEquals(30, timetable.courses.sumOf { it.sessions.size })

        val week13Thursday = timetable.courses.flatMap { course ->
            course.sessions.map { session -> course to session }
        }.filter { (_, session) ->
            session.dayOfWeek == 4 && session.weeks.isNotBlank()
        }
        assertTrue(
            "第 13 周周四应有课程",
            week13Thursday.any { (_, session) ->
                com.hfutplus.companion.core.model.WeekPattern(session.weeks).isActive(13)
            },
        )
    }
}
