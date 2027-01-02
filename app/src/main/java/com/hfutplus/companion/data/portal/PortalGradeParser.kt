package com.hfutplus.companion.data.portal

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.jsoup.Jsoup

/**
 * EAMS5 成绩单页面的纯解析器。
 *
 * 学期页是 HTML + `var semester = JSON.parse('...')`，成绩页是 HTML 表格。
 * 只解析服务端返回的静态 HTML，不执行页面脚本；页面结构变化时抛出
 * PortalParseException，由上层显示可重试的错误。
 */
object PortalGradeParser {
    private val dataIdInUrl = Regex("""semester-index/([A-Za-z0-9_-]+)""")
    private val dataIdInHtml = Regex("""var\s+dataId\s*=\s*["']?([A-Za-z0-9_-]+)""")
    private val semesterIndexInUrl = Regex("""(\d+)""")

    fun parseSemesterList(html: String, finalUrl: String? = null): PortalGradeSemesterList {
        val semesters = parseSemesters(extractJsonVariable(html, "semester"))
            ?: throw PortalParseException("成绩学期页面解析失败，页面结构可能已变化")
        val dataId = dataIdFrom(finalUrl, html)
        if (semesters.isNotEmpty() && dataId.isNullOrBlank()) {
            throw PortalParseException("成绩学期页面缺少 dataId，页面结构可能已变化")
        }
        return PortalGradeSemesterList(
            dataId = dataId.orEmpty(),
            semesters = semesters,
        )
    }

    fun parseSheet(html: String): PortalGradeSheet {
        val document = Jsoup.parse(html)
        val table = document.select("table").firstOrNull { it.text().contains("课程名称") }
            ?: throw PortalParseException("成绩单页面解析失败，页面结构可能已变化")
        val headerRow = table.selectFirst("thead tr") ?: table.selectFirst("tr")
        val headerCells = headerRow?.select("th, td")?.map { it.text().trim() }.orEmpty()
        val hasNamedHeader = headerCells.any { it.contains("课程名称") }
        val columns = resolveColumns(headerCells)
        val dataRows = when {
            hasNamedHeader && table.selectFirst("thead tr") != null ->
                table.select("tbody tr").ifEmpty { table.select("tr").drop(1) }
            hasNamedHeader -> table.select("tr").drop(1)
            table.selectFirst("tbody tr") != null -> table.select("tbody tr")
            else -> table.select("tr")
        }
        val courses = dataRows.mapNotNull { row ->
            val cells = row.select("td, th").map { it.text().trim() }
            if (cells.all { it.isBlank() }) return@mapNotNull null
            val name = cells.getOrNull(columns.name).orEmpty()
            if (name.isBlank()) return@mapNotNull null
            PortalGradeCourse(
                name = name,
                code = cells.getOrNull(columns.code).orEmpty(),
                className = cells.getOrNull(columns.className).orEmpty(),
                credit = parseDouble(cells.getOrNull(columns.credit))?.coerceAtLeast(0.0) ?: 0.0,
                gradePoint = parseDouble(cells.getOrNull(columns.gradePoint)),
                grade = parseGrade(cells.getOrNull(columns.grade)),
                detail = cells.getOrNull(columns.detail).orEmpty(),
            )
        }
        return PortalGradeSheet(
            courses = courses,
            stats = PortalGradeStats.from(courses),
        )
    }

    private data class Columns(
        val name: Int = 0,
        val code: Int = 1,
        val className: Int = 2,
        val credit: Int = 3,
        val gradePoint: Int = 4,
        val grade: Int = 5,
        val detail: Int = 6,
    )

    private fun resolveColumns(headers: List<String>): Columns {
        fun find(vararg tokens: String): Int? = headers.indexOfFirst { header ->
            tokens.any { header.contains(it, ignoreCase = true) }
        }.takeIf { it >= 0 }

        val grade = headers.indexOfFirst { header ->
            header.contains("成绩") && !header.contains("构成")
        }.takeIf { it >= 0 }
        return Columns(
            name = find("课程名称", "课程名", "科目") ?: 0,
            code = find("课程代码", "课程编号", "课程号", "代码") ?: 1,
            className = find("教学班", "班级", "课堂") ?: 2,
            credit = find("学分") ?: 3,
            gradePoint = find("绩点") ?: 4,
            grade = grade ?: find("总评", "总成绩") ?: 5,
            detail = find("成绩构成", "构成", "明细", "备注") ?: 6,
        )
    }

    /** 页面里的 `var semester = JSON.parse('...')` 值；支持单个或双引号。 */
    private fun extractJsonVariable(html: String, name: String): JsonElement? {
        val prefix = """var\s+${Regex.escape(name)}\s*=\s*JSON\.parse\(\s*"""
        val single = Regex(prefix + """'((?:[^'\\]|\\.)*)'\s*\)""", RegexOption.DOT_MATCHES_ALL)
            .find(html)
            ?.groupValues?.get(1)
        val double = Regex(prefix + """"((?:[^"\\]|\\.)*)"\s*\)""", RegexOption.DOT_MATCHES_ALL)
            .find(html)
            ?.groupValues?.get(1)
        val raw = single ?: double ?: return null
        val decoded = decodeJsString(raw)
        return runCatching { Json.parseToJsonElement(decoded) }.getOrNull()
    }

    private fun decodeJsString(raw: String): String {
        val out = StringBuilder(raw.length)
        var index = 0
        while (index < raw.length) {
            val char = raw[index]
            if (char != '\\') {
                out.append(char)
                index++
                continue
            }
            if (index + 1 >= raw.length) break
            when (val escaped = raw[index + 1]) {
                '\\', '\'', '"', '/' -> {
                    out.append(escaped)
                    index += 2
                }
                'b' -> {
                    out.append('\b')
                    index += 2
                }
                'f' -> {
                    out.append('\u000C')
                    index += 2
                }
                'n' -> {
                    out.append('\n')
                    index += 2
                }
                'r' -> {
                    out.append('\r')
                    index += 2
                }
                't' -> {
                    out.append('\t')
                    index += 2
                }
                'v' -> {
                    out.append('\u000B')
                    index += 2
                }
                'u' -> {
                    val code = raw.substringOrNull(index + 2, index + 6)?.toIntOrNull(16)
                    if (code != null) {
                        out.append(code.toChar())
                        index += 6
                    } else {
                        out.append('u')
                        index += 2
                    }
                }
                'x' -> {
                    val code = raw.substringOrNull(index + 2, index + 4)?.toIntOrNull(16)
                    if (code != null) {
                        out.append(code.toChar())
                        index += 4
                    } else {
                        out.append('x')
                        index += 2
                    }
                }
                '\n' -> index += 2
                else -> {
                    out.append(escaped)
                    index += 2
                }
            }
        }
        return out.toString()
    }

    private fun String.substringOrNull(start: Int, end: Int): String? =
        if (start >= 0 && end <= length && start < end) substring(start, end) else null

    private fun parseSemesters(value: JsonElement?): List<PortalGradeSemester>? {
        val array = when (value) {
            is JsonArray -> value
            is JsonObject -> value.values.firstOrNull { it is JsonArray } as? JsonArray
            else -> null
        } ?: return null
        if (array.any { it !is JsonObject }) return null
        val result = array.mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            val id = item["id"].primitiveContent()?.trim().orEmpty()
            if (id.isBlank()) return@mapNotNull null
            val chinese = item["nameZh"].primitiveContent()?.trim().orEmpty()
            val english = item["nameEn"].primitiveContent()?.trim().orEmpty()
            PortalGradeSemester(
                id = id,
                name = chinese.ifBlank { english }.ifBlank { "未命名学期" },
            )
        }
        return if (array.isNotEmpty() && result.isEmpty()) null else result
    }

    private fun JsonElement?.primitiveContent(): String? = (this as? JsonPrimitive)?.contentOrNull

    private fun dataIdFrom(finalUrl: String?, html: String): String? {
        val fromUrl = finalUrl?.let { dataIdInUrl.find(it)?.groupValues?.get(1) }
            .orEmpty()
        if (fromUrl.isNotBlank()) return fromUrl
        val fromHtml = dataIdInHtml.find(html)?.groupValues?.get(1).orEmpty()
        if (fromHtml.isNotBlank()) return fromHtml
        // 少数页面只把 dataId 藏在重定向后的 /semester-index/{id} 路径里。
        return finalUrl?.let { url ->
            val tail = url.substringAfter("semester-index/", missingDelimiterValue = "")
            semesterIndexInUrl.find(tail)?.groupValues?.get(1)
        }
    }

    private fun parseDouble(raw: String?): Double? {
        val text = raw?.trim().orEmpty()
        if (text.isBlank() || text == "--" || text == "—" || text == "-") return null
        return text.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    private fun parseGrade(raw: String?): String? {
        val text = raw?.trim().orEmpty()
        return if (text.isBlank() || text == "--" || text == "—" || text == "-") null else text
    }
}
