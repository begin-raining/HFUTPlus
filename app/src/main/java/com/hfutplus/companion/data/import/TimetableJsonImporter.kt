package com.hfutplus.companion.data.import

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

@Serializable
data class TimetableFileDto(
    val semester: SemesterDto,
    val courses: List<CourseDto>,
)

@Serializable
data class SemesterDto(
    val name: String,
    val startDate: String,
    val totalWeeks: Int,
)

@Serializable
data class CourseDto(
    val code: String = "",
    val name: String,
    val teacher: String = "",
    val colorIndex: Int = 0,
    val sessions: List<SessionDto> = emptyList(),
)

@Serializable
data class SessionDto(
    val dayOfWeek: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val room: String = "",
    val weeks: String = "",
)

data class ImportedTimetable(
    val semesterName: String,
    val semesterStart: LocalDate,
    val totalWeeks: Int,
    val courses: List<ImportedCourse>,
)

data class ImportedCourse(
    val code: String,
    val name: String,
    val teacher: String,
    val colorIndex: Int,
    val sessions: List<ImportedSession>,
)

data class ImportedSession(
    val dayOfWeek: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val room: String,
    val weeks: String,
)

/**
 * 课表 JSON 的纯解析器。先不碰数据库，方便：
 * - 单测；
 * - UI 预览；
 * - 以后接 HTML/HAR 时复用同一套中间模型。
 */
class TimetableJsonImporter(
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    fun parse(raw: String): ImportedTimetable {
        val dto = json.decodeFromString<TimetableFileDto>(raw)
        val start = runCatching { LocalDate.parse(dto.semester.startDate) }.getOrElse {
            throw IllegalArgumentException("学期开始日期格式错误：${dto.semester.startDate}")
        }
        require(dto.semester.totalWeeks in 1..30) {
            "总周数必须在 1..30 之间"
        }
        require(dto.semester.name.isNotBlank()) { "学期名称不能为空" }
        require(dto.courses.isNotEmpty()) { "课表里没有课程" }

        val courses = dto.courses.mapIndexed { index, course ->
            val name = course.name.trim()
            require(name.isNotEmpty()) { "第 ${index + 1} 门课程缺少名称" }
            require(course.colorIndex in 0..5) { "$name 的 colorIndex 必须在 0..5" }
            require(course.sessions.isNotEmpty()) { "$name 没有时间段" }
            ImportedCourse(
                code = course.code.trim(),
                name = name,
                teacher = course.teacher.trim(),
                colorIndex = course.colorIndex,
                sessions = course.sessions.map { session ->
                    require(session.dayOfWeek in 1..7) {
                        "$name 的 dayOfWeek 必须是 1..7"
                    }
                    require(session.startPeriod in 1..12) {
                        "$name 的 startPeriod 必须在 1..12"
                    }
                    require(session.endPeriod in 1..12) {
                        "$name 的 endPeriod 必须在 1..12"
                    }
                    require(session.endPeriod >= session.startPeriod) {
                        "$name 的结束节次不能早于开始节次"
                    }
                    val weeks = session.weeks.trim().ifBlank { "1-${dto.semester.totalWeeks}" }
                    val weekNumbers = Regex("\\d+").findAll(weeks).map { it.value.toInt() }.toList()
                    require(weekNumbers.isNotEmpty() && weekNumbers.all { it in 1..dto.semester.totalWeeks }) {
                        "$name 的周次表达式看起来无效：$weeks"
                    }
                    ImportedSession(
                        dayOfWeek = session.dayOfWeek,
                        startPeriod = session.startPeriod,
                        endPeriod = session.endPeriod,
                        room = session.room.trim(),
                        weeks = weeks,
                    )
                },
            )
        }

        return ImportedTimetable(
            semesterName = dto.semester.name.trim(),
            semesterStart = start,
            totalWeeks = dto.semester.totalWeeks,
            courses = courses,
        )
    }
}
