package com.hfutplus.companion.data.portal

import org.jsoup.Jsoup
import java.time.LocalDate
import java.time.LocalTime

/**
 * EAMS5 考试安排页（/for-std/exam-arrange）的纯解析器。
 *
 * 真实页面是一张 id=exams 的表格，列依次为课程名称、日期时间、考场、楼宇、校区。
 * 列标题用于定位列；标题顺序变化或某列缺失时回退到页面原始顺序。
 * 只使用 Jsoup 解析静态 HTML，不执行脚本、不访问网络。
 */
object EamsExamParser {
    private data class Columns(
        val name: Int = 0,
        val time: Int = 1,
        val room: Int = 2,
        val building: Int = 3,
        val campus: Int = 4,
    )

    private val timePattern = Regex(
        """(20\d{2})[-/.年](\d{1,2})[-/.月](\d{1,2})日?\s+""" +
            """(\d{1,2}):(\d{2})\s*[~～–—至到\-]\s*(\d{1,2}):(\d{2})""",
    )

    fun parse(html: String): PortalExamCandidate {
        val document = Jsoup.parse(html)
        val table = document.selectFirst("table#exams")
            ?: document.select("table").firstOrNull { it.text().contains("课程名称") }
            ?: throw PortalParseException("教务考试安排页面解析失败，页面结构可能已变化")
        val headerRow = table.selectFirst("thead tr")
        val allRows = table.select("tr")
        val headerCells = (headerRow ?: allRows.firstOrNull())?.select("th, td").orEmpty()
        val columns = resolveColumns(headerCells.map { it.text().trim() })
        val dataRows = if (headerRow != null) {
            table.select("tbody tr").ifEmpty { allRows.drop(1) }
        } else {
            allRows.drop(1)
        }

        var skippedRows = 0
        val exams = buildList {
            for (row in dataRows) {
                val cells = row.select("td, th").map { it.text().trim() }
                if (cells.all { it.isBlank() }) continue
                val name = cells.getOrNull(columns.name).orEmpty()
                val timeText = cells.getOrNull(columns.time).orEmpty()
                val parsedTime = parseTime(timeText)
                if (name.isBlank() || parsedTime == null) {
                    skippedRows++
                    continue
                }
                add(
                    PortalExam(
                        name = name,
                        date = parsedTime.date,
                        startTime = parsedTime.start,
                        endTime = parsedTime.end,
                        room = cells.getOrNull(columns.room).orEmpty(),
                        building = cells.getOrNull(columns.building).orEmpty(),
                        campus = cells.getOrNull(columns.campus).orEmpty(),
                    ),
                )
            }
        }.sortedWith(
            compareBy<PortalExam> { it.date }
                .thenBy { it.startTime }
                .thenBy { it.endTime }
                .thenBy { it.name },
        )
        return PortalExamCandidate(exams = exams, skippedRows = skippedRows)
    }

    private fun resolveColumns(headers: List<String>): Columns {
        fun find(vararg tokens: String): Int? = headers
            .indexOfFirst { header -> tokens.any { header.contains(it, ignoreCase = true) } }
            .takeIf { it >= 0 }

        return Columns(
            name = find("课程名称", "课程", "科目") ?: 0,
            time = find("日期时间", "考试时间", "时间", "日期") ?: 1,
            room = find("考场", "地点") ?: 2,
            building = find("楼宇", "教学楼", "建筑") ?: 3,
            campus = find("校区") ?: 4,
        )
    }

    private data class ParsedTime(
        val date: LocalDate,
        val start: LocalTime,
        val end: LocalTime,
    )

    private fun parseTime(raw: String): ParsedTime? {
        val normalized = raw.replace('：', ':').replace('　', ' ').trim()
        val match = timePattern.find(normalized) ?: return null
        return runCatching {
            val date = LocalDate.of(
                match.groupValues[1].toInt(),
                match.groupValues[2].toInt(),
                match.groupValues[3].toInt(),
            )
            val start = LocalTime.of(
                match.groupValues[4].toInt(),
                match.groupValues[5].toInt(),
            )
            val end = LocalTime.of(
                match.groupValues[6].toInt(),
                match.groupValues[7].toInt(),
            )
            require(start.isBefore(end)) { "考试开始时间必须早于结束时间" }
            ParsedTime(date = date, start = start, end = end)
        }.getOrNull()
    }
}
