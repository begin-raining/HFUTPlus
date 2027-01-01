package com.hfutplus.companion.data.portal

import com.hfutplus.companion.core.model.CampusSchedule
import com.hfutplus.companion.core.model.WeekPattern
import com.hfutplus.companion.data.import.ImportedCourse
import com.hfutplus.companion.data.import.ImportedSession
import com.hfutplus.companion.data.import.ImportedTimetable
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * EAMS5 课表页/接口的纯解析器。
 *
 * 数据来源与字段顺序参考了 HFUTBox 的 WebVPN/EAMS 行为（只参考协议事实）：
 * - 课表页 HTML 中的 dataId / studentId / semesters；
 * - get-data 返回 lessonIds / weekIndices / currentWeek；
 * - timetable-layout 返回节次时间；
 * - datum 返回 lessonList / scheduleList（按周展开）。
 *
 * 不访问网络、不写数据库，方便用固定 JSON 做回归测试。真实学生的课表
 * 数据只在运行时进入内存，不能写进仓库里的测试数据。
 */
object EamsTimetableParser {
    private const val MAX_PERIODS = 12
    private const val MAX_WEEKS = 30
    private const val COLOR_COUNT = 6

    private data class UnitTime(val index: Int, val start: Int, val end: Int)

    private data class LessonInfo(
        val name: String = "",
        val teacher: String = "",
        val code: String = "",
    )

    private data class PatternKey(
        val lessonId: Long,
        val weekday: Int,
        val startTime: Int,
        val endTime: Int,
        val room: String,
        val periods: Int,
    )

    private data class PatternGroup(
        val weeks: MutableSet<Int> = mutableSetOf(),
        var fallbackTeacher: String = "",
    )

    private data class BuiltPattern(
        val weekday: Int,
        val startPeriod: Int,
        val endPeriod: Int,
        val room: String,
        val weeks: Set<Int>,
        val fallbackTeacher: String,
    )

    fun parseMeta(html: String): PortalMeta {
        val dataId = Regex("""var\s+dataId\s*=\s*["']?([^;"'\s]+)["']?\s*;""")
            .find(html)?.groupValues?.get(1)?.trim().orEmpty()
        val studentId = Regex("""var\s+studentId\s*=\s*["']?([^;"'\s]+)["']?\s*;""")
            .find(html)?.groupValues?.get(1)?.trim().orEmpty()
        if (dataId.isBlank() || studentId.isBlank()) {
            throw PortalParseException("教务课表页解析失败，登录会话可能已失效")
        }
        val json = extractJavascriptJsonArray(html, "semesters")
            ?: throw PortalParseException("教务课表页缺少学期列表，页面结构可能已变化")
        val semesters = buildList {
            for (i in 0 until json.length()) {
                val item = json.optJSONObject(i) ?: continue
                val id = item.optLong("id", 0L)
                val name = item.optText("nameZh")
                    .ifBlank { item.optText("name") }
                    .ifBlank { item.optText("nameEn") }
                val start = parseDate(item.optText("startDate")) ?: continue
                val end = parseDate(item.optText("endDate")) ?: continue
                if (id > 0 && name.isNotEmpty()) {
                    add(PortalSemester(id = id, name = name, startDate = start, endDate = end))
                }
            }
        }
        if (semesters.isEmpty()) {
            throw PortalParseException("教务系统没有可用的学期信息")
        }
        return PortalMeta(dataId = dataId, studentId = studentId, semesters = semesters)
    }

    /**
     * 优先当前学期；放假期间优先下一个即将开始的学期；都没有时取最近结束的学期。
     * 选择结果会直接写进“我的 → 学期设置”，所以不能随便拿列表第一项。
     */
    fun chooseSemester(meta: PortalMeta, today: LocalDate = LocalDate.now()): PortalSemester {
        val semesters = meta.semesters
        if (semesters.isEmpty()) throw PortalParseException("教务系统没有学期")
        val current = semesters
            .filter { !today.isBefore(it.startDate) && !today.isAfter(it.endDate) }
            .maxByOrNull { it.startDate }
        if (current != null) return current
        return semesters.filter { it.startDate.isAfter(today) }.minByOrNull { it.startDate }
            ?: semesters.filter { it.endDate.isBefore(today) }.maxByOrNull { it.endDate }
            ?: semesters.maxByOrNull { it.startDate }!!
    }

    fun parseTimetable(
        meta: PortalMeta,
        semester: PortalSemester,
        getDataJson: String,
        layoutJson: String,
        datumJson: String,
    ): PortalTimetableCandidate {
        val getData = runCatching { JSONObject(getDataJson) }.getOrElse {
            throw PortalParseException("教务课表数据格式异常（get-data）")
        }
        val layout = runCatching { JSONObject(layoutJson) }.getOrElse {
            throw PortalParseException("教务节次信息格式异常（timetable-layout）")
        }
        val datum = runCatching { JSONObject(datumJson) }.getOrElse {
            throw PortalParseException("教务课程明细格式异常（datum）")
        }

        val units = buildUnits(layout)
        val dataLessons = getData.optJSONArray("lessons")
        val datumResult = datum.optJSONObject("result")
        val datumLessons = datumResult?.optJSONArray("lessonList")
        val scheduleList = datumResult?.optJSONArray("scheduleList")
            ?: throw PortalParseException("教务课程明细缺少 scheduleList")

        val lessonInfo = mutableMapOf<Long, LessonInfo>()
        fun addLesson(obj: JSONObject, datumStyle: Boolean) {
            val id = obj.optLong("id", 0L).takeIf { it > 0 } ?: return
            val name = if (datumStyle) {
                obj.optText("courseName")
                    .ifBlank { obj.optText("nameZh") }
                    .ifBlank { obj.optText("name") }
            } else {
                obj.optText("nameZh")
                    .ifBlank { obj.optText("name") }
                    .ifBlank { obj.optText("courseName") }
            }
            val teachers = teacherNames(obj)
            val code = obj.optText("code").ifBlank { obj.optText("courseCode") }
            val old = lessonInfo[id]
            lessonInfo[id] = LessonInfo(
                name = name.trim().ifBlank { old?.name.orEmpty() },
                teacher = teachers.ifBlank { old?.teacher.orEmpty() },
                code = code.trim().ifBlank { old?.code.orEmpty() },
            )
        }
        if (dataLessons != null) {
            for (i in 0 until dataLessons.length()) {
                dataLessons.optJSONObject(i)?.let { addLesson(it, datumStyle = false) }
            }
        }
        if (datumLessons != null) {
            for (i in 0 until datumLessons.length()) {
                datumLessons.optJSONObject(i)?.let { addLesson(it, datumStyle = true) }
            }
        }

        val patterns = LinkedHashMap<PatternKey, PatternGroup>()
        var maxScheduleWeek = 0
        for (i in 0 until scheduleList.length()) {
            val entry = scheduleList.optJSONObject(i) ?: continue
            val lessonId = entry.optLong("lessonId", 0L).takeIf { it > 0 } ?: continue
            val weekday = entry.optInt("weekday", 0)
            if (weekday !in 1..7) continue
            val startTime = entry.optIntOrNull("startTime") ?: continue
            val endTime = entry.optIntOrNull("endTime") ?: continue
            if (startTime <= 0 || endTime <= 0) continue
            val week = entry.optIntOrNull("weekIndex")?.takeIf { it > 0 }
                ?: weekFromDate(entry.optText("date"), semester.startDate)
                ?: continue
            if (week > MAX_WEEKS * 2) continue
            val room = entry.optJSONObject("room")?.optText("nameZh").orEmpty()
                .ifBlank { entry.optText("customPlace") }
                .ifBlank { entry.optText("roomName") }
            val key = PatternKey(
                lessonId = lessonId,
                weekday = weekday,
                startTime = startTime,
                endTime = endTime,
                room = room,
                periods = entry.optInt("periods", 0),
            )
            val group = patterns.getOrPut(key) { PatternGroup() }
            group.weeks += week
            if (group.fallbackTeacher.isBlank()) {
                group.fallbackTeacher = entry.optText("personName")
            }
            if (week > maxScheduleWeek) maxScheduleWeek = week
        }
        if (patterns.isEmpty()) {
            throw PortalParseException("教务系统没有返回任何有上课时间的课程")
        }

        val weekIndices = getData.optJSONArray("weekIndices")
        var maxWeekIndex = 0
        if (weekIndices != null) {
            for (i in 0 until weekIndices.length()) {
                val week = weekIndices.optInt(i, 0)
                if (week > maxWeekIndex) maxWeekIndex = week
            }
        }
        val totalWeeks = maxOf(
            weeksBetween(semester.startDate, semester.endDate),
            maxWeekIndex,
            maxScheduleWeek,
            1,
        ).coerceAtMost(MAX_WEEKS)

        // 先按 lessonId 汇总星期、节次、教室和教学周。
        val builtByLesson = mutableMapOf<Long, MutableList<BuiltPattern>>()
        for ((key, group) in patterns) {
            val weeks = group.weeks.filter { it in 1..totalWeeks }.toSet()
            if (weeks.isEmpty()) continue
            val period = nearestPeriod(
                startTime = key.startTime,
                endTime = key.endTime,
                periods = key.periods,
                units = units,
            ) ?: continue
            builtByLesson.getOrPut(key.lessonId) { mutableListOf() }.add(
                BuiltPattern(
                    weekday = key.weekday,
                    startPeriod = period.first,
                    endPeriod = period.second,
                    room = key.room,
                    weeks = weeks,
                    fallbackTeacher = group.fallbackTeacher,
                ),
            )
        }

        val courses = builtByLesson.mapNotNull { (lessonId, built) ->
            val info = lessonInfo[lessonId]
            val name = info?.name?.trim().orEmpty().ifBlank { "课程 $lessonId" }
            val teacher = info?.teacher?.trim()?.takeIf { it.isNotEmpty() }
                ?: built.firstNotNullOfOrNull { it.fallbackTeacher.trim().ifBlank { null } }.orEmpty()
            val sessions = built.map { pattern ->
                ImportedSession(
                    dayOfWeek = pattern.weekday,
                    startPeriod = pattern.startPeriod,
                    endPeriod = pattern.endPeriod,
                    room = pattern.room.trim(),
                    weeks = compressWeeks(pattern.weeks),
                )
            }.filter { it.weeks.isNotBlank() }
                .distinct()
                .sortedWith(compareBy<ImportedSession> { it.dayOfWeek }
                    .thenBy { it.startPeriod }
                    .thenBy { it.endPeriod }
                    .thenBy { it.room })
            if (sessions.isEmpty()) return@mapNotNull null
            ImportedCourse(
                code = info?.code.orEmpty().trim(),
                name = name,
                teacher = teacher,
                colorIndex = 0,
                sessions = sessions,
            )
        }.sortedBy { it.name }.let(::assignColors)

        if (courses.isEmpty()) {
            throw PortalParseException("教务课表里没有可导入的课程")
        }

        val timetable = ImportedTimetable(
            semesterName = semester.name,
            semesterStart = semester.startDate,
            totalWeeks = totalWeeks,
            courses = courses,
        )
        return PortalTimetableCandidate(
            timetable = timetable,
            semesterId = semester.id,
            currentWeek = getData.optInt("currentWeek", 0),
            semesterEnd = semester.endDate,
            sessionCount = courses.sumOf { it.sessions.size },
        )
    }

    /**
     * 同一周内重叠的课程尽量不共用颜色；学期不重叠的课程可以复用。
     * 先按开课周排序，再记录已经占用的颜色，行为接近 HFUTBox 的配色策略。
     */
    private fun assignColors(courses: List<ImportedCourse>): List<ImportedCourse> {
        if (courses.isEmpty()) return courses
        data class Span(val index: Int, val start: Int, val end: Int)

        val spans = courses.mapIndexed { index, course ->
            val activeWeeks = course.sessions.asSequence()
                .flatMap { session ->
                    val pattern = WeekPattern(session.weeks)
                    (1..MAX_WEEKS).asSequence().filter { pattern.isActive(it) }
                }
                .toSet()
            Span(
                index = index,
                start = activeWeeks.minOrNull() ?: 1,
                end = activeWeeks.maxOrNull() ?: MAX_WEEKS,
            )
        }.sortedWith(compareBy<Span> { it.start }.thenBy { it.end }.thenBy { it.index })

        val active = mutableListOf<Pair<Int, Int>>() // 结束周 to 颜色号
        val colors = IntArray(courses.size)
        for (span in spans) {
            active.removeAll { it.first < span.start }
            val counts = IntArray(COLOR_COUNT)
            active.forEach { counts[it.second]++ }
            val pick = counts.indexOfFirst { it == 0 }.takeIf { it >= 0 }
                ?: counts.indices.minByOrNull { counts[it] } ?: 0
            colors[span.index] = pick
            active += span.end to pick
        }
        return courses.mapIndexed { index, course -> course.copy(colorIndex = colors[index]) }
    }

    fun compressWeeks(weeks: Collection<Int>): String {
        val sorted = weeks.filter { it > 0 }.distinct().sorted()
        if (sorted.isEmpty()) return ""
        val parts = mutableListOf<String>()
        var start = sorted.first()
        var previous = start
        fun flush() {
            parts += if (start == previous) "$start" else "$start-$previous"
        }
        for (week in sorted.drop(1)) {
            if (week == previous + 1) {
                previous = week
            } else {
                flush()
                start = week
                previous = week
            }
        }
        flush()
        return parts.joinToString(",")
    }

    private fun extractJavascriptJsonArray(html: String, variable: String): JSONArray? {
        // 例如 var semesters = JSON.parse('[…\\"id\\":354…]');
        // 不能用带嵌套量词的大正则扫整个 200KB+ 的课表页：会回溯到栈溢出。
        // 这里只定位开头，再线性扫描到未转义的结束单引号。
        val startMatch = Regex(
            "var\\s+" + Regex.escape(variable) + "\\s*=\\s*JSON\\.parse\\(\\s*'",
        ).find(html) ?: return null
        val literal = StringBuilder()
        var index = startMatch.range.last + 1
        var escaped = false
        while (index < html.length) {
            val ch = html[index++]
            if (escaped) {
                literal.append(ch)
                escaped = false
            } else if (ch == '\\') {
                literal.append(ch)
                escaped = true
            } else if (ch == '\'') {
                break
            } else {
                literal.append(ch)
            }
        }
        if (index > html.length) return null
        return runCatching {
            // 页面把 JSON 藏进 JS 字符串：先像 JS 一样把外层单引号字符串
            // 还原成文本，再按 JSON 解析。
            val decoded = JSONTokener("\"$literal\"").nextValue() as String
            JSONArray(decoded)
        }.getOrNull()
    }

    private fun buildUnits(layout: JSONObject): List<UnitTime> {
        val list = layout.optJSONObject("result")?.optJSONArray("courseUnitList")
        val units = mutableListOf<UnitTime>()
        if (list != null) {
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                val index = item.optInt("indexNo", i + 1)
                val start = item.optInt("startTime", 0)
                val end = item.optInt("endTime", 0)
                if (index in 1..MAX_PERIODS && start > 0 && end > 0) {
                    units += UnitTime(index, start, end)
                }
            }
        }
        if (units.isNotEmpty()) return units.distinctBy { it.index }.sortedBy { it.index }
        // 接口没有给节次表时退回应用内置作息，至少保证课表还能显示。
        return CampusSchedule.periods.take(MAX_PERIODS).map {
            UnitTime(
                index = it.index,
                start = it.start.hour * 100 + it.start.minute,
                end = it.end.hour * 100 + it.end.minute,
            )
        }
    }

    /**
     * 把教务的 HHmm 时间映射到本应用的 1..12 节。起止时间不要求完全相等；
     * 有“连上几节”时优先用它保持块高度，避免 19:20-21:00 这类偏移被
     * 映射到更晚的节次。没有 periods 时才退回最近的结束节次。
     */
    private fun nearestPeriod(
        startTime: Int,
        endTime: Int,
        periods: Int,
        units: List<UnitTime>,
    ): Pair<Int, Int>? {
        if (units.isEmpty()) return null
        val start = units.minByOrNull { kotlin.math.abs(it.start - startTime) } ?: return null
        val startPeriod = start.index.coerceIn(1, MAX_PERIODS)
        val endPeriod = if (periods > 0) {
            (startPeriod + periods - 1).coerceIn(startPeriod, MAX_PERIODS)
        } else {
            val end = units.minByOrNull { kotlin.math.abs(it.end - endTime) } ?: start
            end.index.coerceIn(startPeriod, MAX_PERIODS)
        }
        return startPeriod to endPeriod
    }

    private fun teacherNames(lesson: JSONObject): String {
        val names = linkedSetOf<String>()
        val assignments = lesson.optJSONArray("teacherAssignmentList")
        if (assignments != null) {
            for (i in 0 until assignments.length()) {
                val name = assignments.optJSONObject(i)?.optText("name").orEmpty()
                if (name.isNotEmpty()) names += name
            }
        }
        if (names.isEmpty()) {
            lesson.optText("teacherAssignmentName")
                .split('、', ',', '，', '/')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach(names::add)
        }
        return names.joinToString("、")
    }

    private fun weekFromDate(date: String, semesterStart: LocalDate): Int? {
        val parsed = parseDate(date) ?: return null
        if (parsed.isBefore(semesterStart)) return null
        val days = ChronoUnit.DAYS.between(semesterStart, parsed)
        return (days / 7).toInt() + 1
    }

    private fun weeksBetween(start: LocalDate, end: LocalDate): Int {
        if (end.isBefore(start)) return 0
        val inclusiveDays = ChronoUnit.DAYS.between(start, end) + 1
        return ((inclusiveDays + 6) / 7).toInt()
    }

    private fun parseDate(value: String): LocalDate? =
        runCatching { LocalDate.parse(value.trim()) }.getOrNull()

    private fun JSONObject.optIntOrNull(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        return optInt(key, Int.MIN_VALUE).takeIf { it != Int.MIN_VALUE }
    }

    /**
     * org.json 在部分 Android 版本上会把 JSON null 的 optString 结果返回成
     * 字符串 "null"。教师、教室等字段为空时不能把这个字面量显示给用户。
     */
    private fun JSONObject.optText(key: String): String {
        if (!has(key) || isNull(key)) return ""
        val text = optString(key).trim()
        return if (text.equals("null", ignoreCase = true) ||
            text.equals("undefined", ignoreCase = true)
        ) {
            ""
        } else {
            text
        }
    }
}
