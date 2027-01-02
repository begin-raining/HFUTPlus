package com.hfutplus.companion.data.portal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PortalGradeParserTest {
    private fun semesterPage(payload: String): String = """
        <html><body>
        <script>
          var dataId = 43210;
          var semester = JSON.parse('$payload');
        </script>
        </body></html>
    """.trimIndent()

    private fun gradePage(
        headers: List<String> = listOf("课程名称", "课程代码", "教学班", "学分", "绩点", "成绩", "成绩构成"),
        rows: List<List<String>>,
    ): String {
        val head = headers.joinToString("") { "<th>$it</th>" }
        val body = rows.joinToString("") { cells ->
            "<tr>" + cells.joinToString("") { "<td>$it</td>" } + "</tr>"
        }
        return """
            <html><body>
            <table class="grade-table">
              <thead><tr>$head</tr></thead>
              <tbody>$body</tbody>
            </table>
            </body></html>
        """.trimIndent()
    }

    private fun sampleRows() = listOf(
        listOf("数据结构", "CS201", "数据结构01", "4.0", "3.7", "92", "平时:30:40 期末:60:52"),
        listOf("大学英语", "EN101", "英语02", "2.0", "3.3", "良好", "平时:30:27 期末:60:55"),
        listOf("体育", "PE101", "体育01", "1.0", "--", "--", "--"),
        listOf("劳动教育", "LAB001", "劳动01", "0.5", "--", "85", "考查"),
        listOf("零学分", "ZERO01", "零学分01", "0", "4.0", "100", ""),
    )

    @Test
    fun parsesSemesterListAndUsesDataIdFromRedirectUrl() {
        val list = PortalGradeParser.parseSemesterList(
            semesterPage("""[{"id":21,"nameZh":"2026-2027学年第一学期","nameEn":"2026-2027-1"},{"id":20,"nameZh":"","nameEn":"2025-2026学年第二学期"}]"""),
            "https://jxglstu.hfut.edu.cn/eams5-student/for-std/grade/sheet/semester-index/98765?foo=bar",
        )
        assertEquals("98765", list.dataId)
        assertEquals(
            listOf(
                PortalGradeSemester("21", "2026-2027学年第一学期"),
                PortalGradeSemester("20", "2025-2026学年第二学期"),
            ),
            list.semesters,
        )
    }

    @Test
    fun decodesEscapedJsStringsAndFallsBackToHtmlDataId() {
        val page = """
            <script>
              var dataId = 4422;
              var semester = JSON.parse('[{\"id\":7,\"nameZh\":\"2025-2026学年第二学期\",\"nameEn\":\"2025-2026-2\"}]');
            </script>
        """.trimIndent()
        val list = PortalGradeParser.parseSemesterList(page, "https://example.test/eams/grade/sheet")
        assertEquals("7", list.semesters.single().id)
        assertEquals("2025-2026学年第二学期", list.semesters.single().name)
        assertEquals("4422", list.dataId)
    }

    @Test
    fun allowsEmptySemesterListWithoutDataId() {
        val list = PortalGradeParser.parseSemesterList(
            """<script>var semester = JSON.parse('[]');</script>""",
            "https://example.test/eams/grade/sheet",
        )
        assertTrue(list.semesters.isEmpty())
        assertEquals("", list.dataId)
    }

    @Test
    fun rejectsMissingOrBrokenSemesterJson() {
        assertThrows(PortalParseException::class.java) {
            PortalGradeParser.parseSemesterList(
                "<html><body>登录页面</body></html>",
                "https://example.test/eams/grade/sheet",
            )
        }
        assertThrows(PortalParseException::class.java) {
            PortalGradeParser.parseSemesterList(
                """<script>var semester = JSON.parse('[not-json]');</script>""",
                "https://example.test/eams/grade/sheet",
            )
        }
    }

    @Test
    fun parsesCoursesAndComputesStatsSameAsHfutBox() {
        val sheet = PortalGradeParser.parseSheet(gradePage(rows = sampleRows()))
        assertEquals(5, sheet.courses.size)
        val data = sheet.courses[0]
        assertEquals("数据结构", data.name)
        assertEquals("CS201", data.code)
        assertEquals("数据结构01", data.className)
        assertEquals(4.0, data.credit, 0.0)
        assertEquals(3.7, data.gradePoint!!, 0.0)
        assertEquals("92", data.grade)
        assertEquals("平时:30:40 期末:60:52", data.detail)

        val pe = sheet.courses[2]
        assertTrue(pe.isPending)
        assertNull(pe.gradePoint)
        assertNull(pe.grade)
        assertTrue(sheet.courses[1].numericGrade == null)

        assertEquals(3, sheet.stats.gradedCount)
        assertEquals(1, sheet.stats.pendingCount)
        assertEquals(6.5, sheet.stats.totalCredits, 0.0)
        assertEquals(92.0, sheet.stats.weightedAverage!!, 0.0)
        assertEquals(3.57, sheet.stats.gpa!!, 0.0)
    }

    @Test
    fun zeroGradePointStillCountsInGpaDenominator() {
        val sheet = PortalGradeParser.parseSheet(
            gradePage(
                rows = listOf(
                    listOf("挂科课程", "FAIL01", "挂科01", "2.0", "0", "50", ""),
                    listOf("正常课程", "PASS01", "正常01", "2.0", "3.0", "80", ""),
                ),
            ),
        )
        assertEquals(2, sheet.stats.gradedCount)
        assertEquals(4.0, sheet.stats.totalCredits, 0.0)
        assertEquals(65.0, sheet.stats.weightedAverage!!, 0.0)
        assertEquals(1.5, sheet.stats.gpa!!, 0.0)
    }

    @Test
    fun followsHeaderOrderInsteadOfColumnPosition() {
        val headers = listOf("成绩", "课程名称", "学分", "绩点", "教学班", "课程代码", "成绩构成")
        val page = gradePage(
            headers = headers,
            rows = listOf(
                listOf("88", "操作系统", "3.0", "3.5", "操作系统02", "CS301", "总评"),
            ),
        )
        val course = PortalGradeParser.parseSheet(page).courses.single()
        assertEquals("操作系统", course.name)
        assertEquals("CS301", course.code)
        assertEquals("操作系统02", course.className)
        assertEquals(3.0, course.credit, 0.0)
        assertEquals(3.5, course.gradePoint!!, 0.0)
        assertEquals("88", course.grade)
        assertEquals("总评", course.detail)
    }

    @Test
    fun acceptsEmptyGradeTable() {
        val sheet = PortalGradeParser.parseSheet(gradePage(rows = emptyList()))
        assertTrue(sheet.courses.isEmpty())
        assertEquals(PortalGradeStats.Empty, sheet.stats)
        assertNull(sheet.stats.weightedAverage)
        assertNull(sheet.stats.gpa)
    }

    @Test
    fun requiresDataIdWhenSemestersExist() {
        val page = """
            <script>
              var semester = JSON.parse('[{"id":7,"nameZh":"2025-2026学年第二学期"}]');
            </script>
        """.trimIndent()
        assertThrows(PortalParseException::class.java) {
            PortalGradeParser.parseSemesterList(page, "https://example.test/eams/grade/sheet")
        }
    }

    @Test
    fun rejectsPageWithoutGradeTable() {
        assertThrows(PortalParseException::class.java) {
            PortalGradeParser.parseSheet("<html><body><div>登录页面</div></body></html>")
        }
    }
}
