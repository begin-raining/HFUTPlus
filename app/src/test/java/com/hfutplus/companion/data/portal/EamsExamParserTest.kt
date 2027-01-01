package com.hfutplus.companion.data.portal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class EamsExamParserTest {
    private fun html(
        headers: List<String> = listOf("课程名称", "日期时间", "考场", "楼宇", "校区"),
        rows: List<List<String>>,
    ): String {
        val head = headers.joinToString("") { "<th>$it</th>" }
        val body = rows.joinToString("") { cells ->
            "<tr>" + cells.joinToString("") { "<td>$it</td>" } + "</tr>"
        }
        return """
            <html><head><title>考试信息</title></head><body>
            <table id="exams" class="table">
              <thead><tr>$head</tr></thead>
              <tbody>$body</tbody>
            </table>
            <script>console.log('exam page');</script>
            </body></html>
        """.trimIndent()
    }

    @Test
    fun parsesColumnsAndSortsByDateTime() {
        val page = html(
            rows = listOf(
                listOf("操作系统", "2027-01-12 14:00~16:00", "二教101", "二教", "翡翠湖校区"),
                listOf("软件测试", "2027-01-10 09:00~11:00", "三教202", "三教", "翡翠湖校区"),
                listOf("软件测试", "2027-01-10 08:00～10:00", "三教203", "三教", "翡翠湖校区"),
            ),
        )
        val candidate = EamsExamParser.parse(page)
        assertEquals(3, candidate.exams.size)
        assertEquals(0, candidate.skippedRows)
        assertEquals(
            listOf("软件测试", "软件测试", "操作系统"),
            candidate.exams.map { it.name },
        )
        assertEquals(LocalTime.of(8, 0), candidate.exams[0].startTime)
        assertEquals(LocalTime.of(10, 0), candidate.exams[0].endTime)
        val software = candidate.exams.last { it.name == "软件测试" && it.startTime == LocalTime.of(9, 0) }
        assertEquals(LocalDate.of(2027, 1, 10), software.date)
        assertEquals("三教202", software.room)
        assertEquals("三教", software.building)
        assertEquals("翡翠湖校区", software.campus)
        assertEquals("软件测试", software.countdownTitle)
        assertEquals("翡翠湖校区 · 三教202", software.venue)
        assertEquals("09:00–11:00 · 翡翠湖校区 · 三教202", software.subtitle)
        assertEquals("考试 · 09:00–11:00 · 翡翠湖校区 · 三教202", software.countdownSubtitle)
    }

    @Test
    fun followsHeaderOrderInsteadOfColumnPosition() {
        val page = html(
            headers = listOf("日期时间", "考场", "课程名称", "楼宇", "校区"),
            rows = listOf(
                listOf("2027-01-15 10:20~12:20", "七教102", "数据结构", "七教", "宣城校区"),
            ),
        )
        val exam = EamsExamParser.parse(page).exams.single()
        assertEquals("数据结构", exam.name)
        assertEquals("七教102", exam.room)
        assertEquals("七教", exam.building)
        assertEquals("宣城校区", exam.campus)
        assertEquals(LocalDate.of(2027, 1, 15), exam.date)
    }

    @Test
    fun skipsUnparseableRowsAndReportsCount() {
        val page = html(
            rows = listOf(
                listOf("软件测试", "2027-01-10 09:00~11:00", "三教202", "三教", "翡翠湖校区"),
                listOf("待定考试", "时间另行通知", "", "", ""),
                listOf("倒置考试", "2027-01-11 12:00~11:00", "四教101", "四教", "翡翠湖校区"),
                listOf("空课程", "", "", "", ""),
            ),
        )
        val candidate = EamsExamParser.parse(page)
        assertEquals(listOf("软件测试"), candidate.exams.map { it.name })
        assertEquals(3, candidate.skippedRows)
    }

    @Test
    fun acceptsEmptyTableAsNoExams() {
        val candidate = EamsExamParser.parse(html(rows = emptyList()))
        assertTrue(candidate.exams.isEmpty())
        assertEquals(0, candidate.skippedRows)
    }

    @Test
    fun rejectsPageWithoutExamTable() {
        val error = assertThrows(PortalParseException::class.java) {
            EamsExamParser.parse("<html><body><div>登录页面</div></body></html>")
        }
        assertTrue(error.message.orEmpty().contains("考试安排"))
    }

    @Test
    fun countdownSubtitleIdentifiesExamAndHandlesMissingVenue() {
        val exam = PortalExam(
            name = "大学英语",
            date = LocalDate.of(2027, 1, 20),
            startTime = LocalTime.of(9, 0),
            endTime = LocalTime.of(11, 0),
        )
        assertEquals("大学英语", exam.countdownTitle)
        assertEquals("考试 · 09:00–11:00", exam.countdownSubtitle)
    }
}
