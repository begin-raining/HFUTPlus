package com.hfutplus.companion.feature.portal

import com.hfutplus.companion.data.portal.PortalGradeCourse
import org.junit.Assert.assertEquals
import org.junit.Test

class GradesFilterTest {
    private val courses = listOf(
        PortalGradeCourse(name = "数据结构", code = "CS201", credit = 4.0, gradePoint = 3.7, grade = "92"),
        PortalGradeCourse(name = "大学英语", code = "EN101", credit = 2.0, gradePoint = 3.3, grade = "良好"),
        PortalGradeCourse(name = "操作系统", code = "CS301", credit = 3.0, gradePoint = 2.0, grade = "58"),
        PortalGradeCourse(name = "体育", code = "PE101", credit = 1.0, gradePoint = null, grade = null),
    )

    @Test
    fun filtersByStatusAndQuery() {
        val pending = filterAndSortGrades(courses, "", GradeStatusFilter.PENDING, GradeSort.DEFAULT)
        assertEquals(listOf("体育"), pending.map { it.name })

        val graded = filterAndSortGrades(courses, "", GradeStatusFilter.GRADED, GradeSort.DEFAULT)
        assertEquals(listOf("数据结构", "大学英语", "操作系统"), graded.map { it.name })

        val byCode = filterAndSortGrades(courses, "cs", GradeStatusFilter.ALL, GradeSort.DEFAULT)
        assertEquals(listOf("数据结构", "操作系统"), byCode.map { it.name })

        val byName = filterAndSortGrades(courses, "英语", GradeStatusFilter.GRADED, GradeSort.DEFAULT)
        assertEquals(listOf("大学英语"), byName.map { it.name })
    }

    @Test
    fun numericSortsPutPendingAndTextGradesLast() {
        val high = filterAndSortGrades(courses, "", GradeStatusFilter.ALL, GradeSort.SCORE_DESC)
        assertEquals(listOf("数据结构", "操作系统", "大学英语", "体育"), high.map { it.name })

        val low = filterAndSortGrades(courses, "", GradeStatusFilter.ALL, GradeSort.SCORE_ASC)
        assertEquals(listOf("操作系统", "数据结构", "大学英语", "体育"), low.map { it.name })
    }

    @Test
    fun creditSortIsDescendingIncludingPendingCourses() {
        val byCredit = filterAndSortGrades(courses, "", GradeStatusFilter.ALL, GradeSort.CREDIT_DESC)
        assertEquals(listOf("数据结构", "操作系统", "大学英语", "体育"), byCredit.map { it.name })
    }
}
