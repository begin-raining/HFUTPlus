package com.hfutplus.companion.data.portal

import com.hfutplus.companion.core.model.CourseSession
import com.hfutplus.companion.core.model.WeekPattern
import com.hfutplus.companion.data.import.ImportedCourse
import com.hfutplus.companion.data.import.ImportedSession
import com.hfutplus.companion.data.import.ImportedTimetable
import com.hfutplus.companion.data.settings.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PortalTimetableDiffTest {
    private val settings = SettingsRepository.defaultSettings().copy(
        semesterName = "2026-2027 学年第一学期",
        semesterStart = LocalDate.of(2026, 9, 7),
        totalWeeks = 19,
    )

    private val current = listOf(
        CourseSession(
            id = 1, courseId = 1, courseName = "软件测试", teacher = "张三", room = "三教204",
            dayOfWeek = 1, startPeriod = 1, endPeriod = 2,
            weeks = WeekPattern("1-4"), colorIndex = 0,
        ),
        CourseSession(
            id = 2, courseId = 1, courseName = "软件测试", teacher = "张三", room = "三教204",
            dayOfWeek = 3, startPeriod = 9, endPeriod = 10,
            weeks = WeekPattern("1,2,3,4"), colorIndex = 0,
        ),
        CourseSession(
            id = 3, courseId = 2, courseName = "离散数学", teacher = "李四", room = "二教101",
            dayOfWeek = 4, startPeriod = 1, endPeriod = 2,
            weeks = WeekPattern("1,3,5-6"), colorIndex = 1,
        ),
        CourseSession(
            id = 4, courseId = 3, courseName = "旧课程", teacher = "王五", room = "九教101",
            dayOfWeek = 5, startPeriod = 3, endPeriod = 4,
            weeks = WeekPattern("1-4"), colorIndex = 2,
        ),
    )

    private fun targetValid(teacherOfDiscrete: String = "李四", extra: Boolean = false): ImportedTimetable {
        val courses = buildList {
            add(
                ImportedCourse(
                    code = "CS101",
                    name = "软件测试",
                    teacher = "张三",
                    colorIndex = 0,
                    sessions = listOf(
                        ImportedSession(1, 1, 2, "三教204", "1-4"),
                        ImportedSession(3, 9, 10, "三教204", "1,2,3,4"),
                    ),
                ),
            )
            add(
                ImportedCourse(
                    code = "CS102",
                    name = "离散数学",
                    teacher = teacherOfDiscrete,
                    colorIndex = 1,
                    sessions = listOf(ImportedSession(4, 1, 2, "二教101", "1,3,5,6")),
                ),
            )
            if (extra) {
                add(
                    ImportedCourse(
                        code = "CS199",
                        name = "新课程",
                        teacher = "赵六",
                        colorIndex = 3,
                        sessions = listOf(ImportedSession(2, 5, 6, "十教101", "1-8")),
                    ),
                )
            }
        }
        return ImportedTimetable(
            semesterName = "2026-2027学年第一学期",
            semesterStart = LocalDate.of(2026, 9, 7),
            totalWeeks = 19,
            courses = courses,
        )
    }

    @Test
    fun ignoresEquivalentWeekExpressionAndWhitespaceInSemesterName() {
        val baseline = targetValid().copy(
            courses = targetValid().courses + ImportedCourse(
                code = "",
                name = "旧课程",
                teacher = "王五",
                colorIndex = 2,
                sessions = listOf(ImportedSession(5, 3, 4, "九教101", "1-4")),
            ),
        )
        val diff = buildPortalTimetableDiff(current, settings, baseline)
        assertFalse(diff.hasChanges)
        assertFalse(diff.semesterNameChanged)
        assertFalse(diff.hasCourseChanges)
        assertEquals(3, diff.currentCourseCount)
        assertEquals(3, diff.targetCourseCount)
        assertEquals(emptyList<String>(), diff.removedCourses)
        assertEquals(emptyList<String>(), diff.addedCourses)
        assertEquals(emptyList<String>(), diff.changedCourses)
    }

    @Test
    fun reportsAddedRemovedAndChangedCourses() {
        val diff = buildPortalTimetableDiff(current, settings, targetValid("李四、赵六", extra = true))
        assertTrue(diff.hasChanges)
        assertEquals(listOf("新课程"), diff.addedCourses)
        assertEquals(listOf("旧课程"), diff.removedCourses)
        assertEquals(listOf("离散数学"), diff.changedCourses)
        assertEquals(4, diff.targetSessionCount)
        assertFalse(diff.semesterStartChanged)
        assertFalse(diff.totalWeeksChanged)
        assertFalse(diff.hasSemesterChanges)
    }

    @Test
    fun reportsSemesterChanges() {
        val target = targetValid().copy(
            semesterName = "2026-2027学年第二学期",
            semesterStart = LocalDate.of(2027, 2, 22),
            totalWeeks = 19,
        )
        val diff = buildPortalTimetableDiff(current, settings, target)
        assertTrue(diff.semesterNameChanged)
        assertTrue(diff.semesterStartChanged)
        assertFalse(diff.totalWeeksChanged)
        assertTrue(diff.hasChanges)
    }
}
