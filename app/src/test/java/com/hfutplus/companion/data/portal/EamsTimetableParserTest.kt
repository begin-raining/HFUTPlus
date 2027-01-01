package com.hfutplus.companion.data.portal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class EamsTimetableParserTest {
    private val semesterJson = """[
        {"id":374,"nameZh":"2026-2027学年第二学期","startDate":"2027-02-22","endDate":"2027-07-04"},
        {"id":354,"nameZh":"2026-2027学年第一学期","startDate":"2026-09-07","endDate":"2027-01-17"},
        {"id":334,"nameZh":"2025-2026学年第二学期","startDate":"2026-03-02","endDate":"2026-07-12"}
    ]""".trimIndent()

    private fun metaHtml(): String {
        // 页面把 JSON 藏在 JS 单引号字符串里，双引号被转义；这里模拟同样的形态。
        val literal = semesterJson
            .replace("\\", "\\\\")
            .replace("\n", "\\n")
            .replace("\"", "\\\"")
            .replace("'", "\\'")
        return """
            <html><title>课表</title><script>
            var dataId = 190584;
            var studentId = "S12345";
            var semesters = JSON.parse('$literal');
            </script></html>
        """.trimIndent()
    }

    private fun meta(): PortalMeta = EamsTimetableParser.parseMeta(metaHtml())

    private fun unitsJson(): String {
        val units = listOf(
            Triple(1, 800, 845), Triple(2, 855, 940),
            Triple(3, 1000, 1045), Triple(4, 1055, 1140),
            Triple(5, 1400, 1445), Triple(6, 1455, 1540),
            Triple(7, 1550, 1635), Triple(8, 1645, 1730),
            Triple(9, 1900, 1945), Triple(10, 1955, 2040),
            Triple(11, 2050, 2135), Triple(12, 2145, 2230),
        ).joinToString(",") { (index, start, end) ->
            """{"indexNo":$index,"startTime":$start,"endTime":$end}"""
        }
        return """{"result":{"courseUnitList":[$units]}}"""
    }

    private fun getDataJson(): String {
        val weeks = (1..19).joinToString(",")
        return """
            {
              "timeTableLayoutId": 122,
              "weekIndices": [$weeks],
              "currentWeek": 17,
              "lessonIds": [101,102,103],
              "lessons": [
                {"id":101,"nameZh":"软件测试","code":"CS101","teacherAssignmentList":[{"name":"张三"}]},
                {"id":102,"nameZh":"离散数学","code":"CS102","teacherAssignmentList":[{"name":"李四"},{"name":"王五"}]},
                {"id":103,"nameZh":"无排课课程","code":"CS103","teacherAssignmentList":[]}
              ]
            }
        """.trimIndent()
    }

    private fun scheduleItem(
        lessonId: Long,
        weekday: Int,
        startTime: Int,
        endTime: Int,
        room: String,
        weekIndex: Int? = null,
        date: String? = null,
    ): String {
        val dateField = if (date != null) ""","date":"$date"""" else ""
        val weekField = if (weekIndex != null) ""","weekIndex":$weekIndex""" else ""
        return """{"lessonId":$lessonId,"weekday":$weekday,"startTime":$startTime,"endTime":$endTime,"periods":2,"personName":"测试教师","room":{"nameZh":"$room"}$dateField$weekField}"""
    }

    private fun datumJson(): String {
        val entries = mutableListOf<String>()
        for (week in 1..4) entries += scheduleItem(101, 1, 800, 940, "三教204", week)
        for (week in 5..6) entries += scheduleItem(101, 1, 800, 940, "七教205", week)
        for (week in 3..4) entries += scheduleItem(101, 3, 1920, 2100, "三教204", week)
        // 没有 weekIndex，但带了日期，应该由学期开始日期反推教学周。
        entries += scheduleItem(101, 2, 1000, 1140, "九教101", date = "2026-09-15")
        entries += scheduleItem(101, 2, 1000, 1140, "九教101", date = "2026-09-29")
        for (week in listOf(1, 3, 5, 6)) entries += scheduleItem(102, 4, 800, 940, "二教101", week)
        // room 和 customPlace 都是 JSON null 时，不能把 "null" 当成教室显示。
        entries += """{"lessonId":102,"weekday":5,"startTime":1400,"endTime":1540,"periods":2,"personName":"李四","room":null,"customPlace":null,"weekIndex":7}"""
        return """
            {"result":{
              "lessonList":[
                {"id":101,"courseName":"软件测试","code":"CS101","teacherAssignmentList":[{"name":"张三"}]},
                {"id":102,"courseName":"离散数学","code":"CS102","teacherAssignmentList":[{"name":"李四"},{"name":"王五"}]}
              ],
              "scheduleList":[${entries.joinToString(",")}]
            }}
        """.trimIndent()
    }

    @Test
    fun parsesMetaAndChoosesSemesterByDate() {
        val meta = meta()
        assertEquals("190584", meta.dataId)
        assertEquals("S12345", meta.studentId)
        assertEquals(3, meta.semesters.size)
        assertEquals(354L, EamsTimetableParser.chooseSemester(meta, LocalDate.of(2027, 1, 1)).id)
        // 寒假期间优先选修下一个即将开始的学期。
        assertEquals(374L, EamsTimetableParser.chooseSemester(meta, LocalDate.of(2027, 1, 18)).id)
        // 所有学期都结束或尚未结束时，取最近结束的学期。
        assertEquals(374L, EamsTimetableParser.chooseSemester(meta, LocalDate.of(2027, 8, 1)).id)
    }

    @Test
    fun buildsCoursesAndGroupsWeeksAndPeriods() {
        val meta = meta()
        val semester = EamsTimetableParser.chooseSemester(meta, LocalDate.of(2027, 1, 1))
        val result = EamsTimetableParser.parseTimetable(
            meta = meta,
            semester = semester,
            getDataJson = getDataJson(),
            layoutJson = unitsJson(),
            datumJson = datumJson(),
        )

        assertEquals("2026-2027学年第一学期", result.timetable.semesterName)
        assertEquals(LocalDate.of(2026, 9, 7), result.timetable.semesterStart)
        assertEquals(19, result.timetable.totalWeeks)
        assertEquals(17, result.currentWeek)
        // 无排课的课程被跳过：只保留有具体时间段的 2 门课。
        assertEquals(2, result.timetable.courses.size)
        assertTrue(result.timetable.courses.none { it.name == "无排课课程" })

        val software = result.timetable.courses.first { it.name == "软件测试" }
        assertEquals("CS101", software.code)
        assertEquals("张三", software.teacher)
        assertEquals(4, software.sessions.size)

        val morningA = software.sessions.first {
            it.dayOfWeek == 1 && it.room == "三教204"
        }
        assertEquals("1-4", morningA.weeks)
        assertEquals(1, morningA.startPeriod)
        assertEquals(2, morningA.endPeriod)
        assertTrue(software.sessions.any {
            it.dayOfWeek == 1 && it.room == "七教205" && it.weeks == "5-6"
        })
        // 19:20-21:00 与标准节次边界有偏差，不能丢掉；应映射到最接近的第 9-10 节。
        assertTrue(software.sessions.any {
            it.dayOfWeek == 3 && it.room == "三教204" &&
                it.weeks == "3-4" && it.startPeriod == 9 && it.endPeriod == 10
        })
        // weekIndex 缺失时用 date 反推周次（日期分别是第 2、4 周）。
        assertTrue(software.sessions.any {
            it.dayOfWeek == 2 && it.room == "九教101" && it.weeks == "2,4"
        })

        val discrete = result.timetable.courses.first { it.name == "离散数学" }
        assertEquals("李四、王五", discrete.teacher)
        assertEquals(2, discrete.sessions.size)
        assertTrue(discrete.sessions.any { it.weeks == "1,3,5-6" && it.room == "二教101" })
        assertTrue(discrete.sessions.any { it.weeks == "7" && it.room.isEmpty() })
        assertEquals(6, result.sessionCount)
        assertTrue(software.colorIndex in 0..5)
        // 两门课在周次上重叠，应使用不同颜色（最多 6 门并行课程）。
        assertTrue(software.colorIndex != discrete.colorIndex)
    }

    @Test
    fun fallsBackToBuiltInPeriodsWhenLayoutIsMissing() {
        val meta = meta()
        val semester = EamsTimetableParser.chooseSemester(meta, LocalDate.of(2027, 1, 1))
        val result = EamsTimetableParser.parseTimetable(
            meta = meta,
            semester = semester,
            getDataJson = getDataJson(),
            layoutJson = """{"result":{"courseUnitList":[]}}""",
            datumJson = datumJson(),
        )
        val morning = result.timetable.courses.first { it.name == "软件测试" }.sessions
            .first { it.dayOfWeek == 1 && it.room == "三教204" }
        assertEquals(1, morning.startPeriod)
        assertEquals(2, morning.endPeriod)
    }

    @Test
    fun compressesWeekRanges() {
        assertEquals("1-3,5-6,8", EamsTimetableParser.compressWeeks(listOf(1, 2, 3, 5, 6, 8)))
        assertEquals("7", EamsTimetableParser.compressWeeks(listOf(7, 7)))
        assertEquals("", EamsTimetableParser.compressWeeks(emptyList()))
    }

    @Test
    fun rejectsEmptySchedule() {
        val meta = meta()
        val semester = EamsTimetableParser.chooseSemester(meta, LocalDate.of(2027, 1, 1))
        val failure = assertThrows(PortalParseException::class.java) {
            EamsTimetableParser.parseTimetable(
                meta = meta,
                semester = semester,
                getDataJson = getDataJson(),
                layoutJson = unitsJson(),
                datumJson = """{"result":{"lessonList":[],"scheduleList":[]}}""",
            )
        }
        assertNotNull(failure.message)
    }
}
