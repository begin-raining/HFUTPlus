package com.hfutplus.companion.data.portal

import com.hfutplus.companion.core.model.AppSettings
import com.hfutplus.companion.core.model.CourseSession
import com.hfutplus.companion.core.model.WeekPattern
import com.hfutplus.companion.data.import.ImportedTimetable

/**
 * 导入前的差异预览。比较的是用户能感知的课程名、教师、教室、星期、
 * 节次和有效周次，不比较颜色、内部 id 或周次表达式的写法差异。
 */
data class PortalTimetableDiff(
    val currentCourseCount: Int,
    val targetCourseCount: Int,
    val currentSessionCount: Int,
    val targetSessionCount: Int,
    val addedCourses: List<String>,
    val removedCourses: List<String>,
    val changedCourses: List<String>,
    val semesterNameChanged: Boolean,
    val semesterStartChanged: Boolean,
    val totalWeeksChanged: Boolean,
    val currentSemesterName: String,
    val targetSemesterName: String,
    val currentStartDate: String,
    val targetStartDate: String,
    val currentTotalWeeks: Int,
    val targetTotalWeeks: Int,
) {
    val hasCourseChanges: Boolean
        get() = addedCourses.isNotEmpty() || removedCourses.isNotEmpty() || changedCourses.isNotEmpty()

    val hasSemesterChanges: Boolean
        get() = semesterNameChanged || semesterStartChanged || totalWeeksChanged

    val hasChanges: Boolean get() = hasCourseChanges || hasSemesterChanges
}

private const val COMPARE_WEEKS = 30

fun buildPortalTimetableDiff(
    currentSessions: List<CourseSession>,
    currentSettings: AppSettings,
    target: ImportedTimetable,
): PortalTimetableDiff {
    val current = courseSignatures(currentSessions)
    val incoming = targetSignatures(target)
    val currentNames = current.keys
    val targetNames = incoming.keys

    val added = targetNames.filterNot { it in currentNames }.sorted()
    val removed = currentNames.filterNot { it in targetNames }.sorted()
    val changed = currentNames.intersect(targetNames)
        .filter { current[it] != incoming[it] }
        .sorted()

    return PortalTimetableDiff(
        currentCourseCount = currentNames.size,
        targetCourseCount = targetNames.size,
        currentSessionCount = currentSessions.size,
        targetSessionCount = target.sessions(),
        addedCourses = added,
        removedCourses = removed,
        changedCourses = changed,
        semesterNameChanged = normalizeName(currentSettings.semesterName) !=
            normalizeName(target.semesterName),
        semesterStartChanged = currentSettings.semesterStart != target.semesterStart,
        totalWeeksChanged = currentSettings.totalWeeks != target.totalWeeks,
        currentSemesterName = currentSettings.semesterName,
        targetSemesterName = target.semesterName,
        currentStartDate = currentSettings.semesterStart.toString(),
        targetStartDate = target.semesterStart.toString(),
        currentTotalWeeks = currentSettings.totalWeeks,
        targetTotalWeeks = target.totalWeeks,
    )
}

private fun courseSignatures(sessions: List<CourseSession>): Map<String, Set<String>> =
    sessions.groupBy { normalizeName(it.courseName) }.mapValues { (_, items) ->
        items.map { it.signature() }.toSet()
    }

private fun targetSignatures(target: ImportedTimetable): Map<String, Set<String>> =
    target.courses.groupBy { normalizeName(it.name) }.mapValues { (_, courses) ->
        courses.flatMap { course ->
            course.sessions.map { session ->
                signature(
                    teacher = course.teacher,
                    dayOfWeek = session.dayOfWeek,
                    startPeriod = session.startPeriod,
                    endPeriod = session.endPeriod,
                    room = session.room,
                    weeks = session.weeks,
                )
            }
        }.toSet()
    }

private fun CourseSession.signature(): String = signature(
    teacher = teacher,
    dayOfWeek = dayOfWeek,
    startPeriod = startPeriod,
    endPeriod = endPeriod,
    room = room,
    weeks = weeks.raw,
)

private fun signature(
    teacher: String,
    dayOfWeek: Int,
    startPeriod: Int,
    endPeriod: Int,
    room: String,
    weeks: String,
): String {
    val active = WeekPattern(weeks)
        .let { pattern ->
            (1..COMPARE_WEEKS).joinToString("") { week ->
                if (pattern.isActive(week)) "1" else "0"
            }
        }
    return "$dayOfWeek|$startPeriod|$endPeriod|${normalizeText(room)}|" +
        "${normalizeTeacher(teacher)}|$active"
}

private fun ImportedTimetable.sessions() = courses.sumOf { it.sessions.size }

private fun normalizeName(value: String): String =
    normalizeText(value).replace(" ", "")

private fun normalizeText(value: String): String =
    value.trim().replace(Regex("\\s+"), " ")

private fun normalizeTeacher(value: String): String =
    normalizeText(value).replace("，", "、").replace(",", "、")
