package com.hfutplus.companion.data.import

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class TimetableJsonImporterTest {
    private val importer = TimetableJsonImporter()

    @Test
    fun parsesComplexWeekPattern() {
        val json = """
            {
              "semester": {"name": "测试学期", "startDate": "2026-09-07", "totalWeeks": 20},
              "courses": [
                {
                  "name": "大学体育（3）",
                  "colorIndex": 2,
                  "sessions": [
                    {"dayOfWeek": 5, "startPeriod": 5, "endPeriod": 6, "room": "", "weeks": "2-6,8-18"},
                    {"dayOfWeek": 7, "startPeriod": 5, "endPeriod": 6, "room": "风雨操场", "weeks": "6-8双"}
                  ]
                }
              ]
            }
        """.trimIndent()

        val result = importer.parse(json)

        assertEquals("测试学期", result.semesterName)
        assertEquals(LocalDate.of(2026, 9, 7), result.semesterStart)
        assertEquals(2, result.courses.single().sessions.size)
        assertEquals("2-6,8-18", result.courses.single().sessions[0].weeks)
        assertEquals("6-8双", result.courses.single().sessions[1].weeks)
    }

    @Test
    fun rejectsInvalidPeriod() {
        val json = """
            {
              "semester": {"name": "测试学期", "startDate": "2026-09-07", "totalWeeks": 20},
              "courses": [
                {
                  "name": "坏数据",
                  "sessions": [
                    {"dayOfWeek": 1, "startPeriod": 13, "endPeriod": 14, "weeks": "1-16"}
                  ]
                }
              ]
            }
        """.trimIndent()

        assertThrows(IllegalArgumentException::class.java) { importer.parse(json) }
    }
}
