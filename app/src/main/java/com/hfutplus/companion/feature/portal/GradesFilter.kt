package com.hfutplus.companion.feature.portal

import com.hfutplus.companion.data.portal.PortalGradeCourse

enum class GradeStatusFilter(val label: String) {
    ALL("全部"),
    GRADED("已出分"),
    PENDING("未出分"),
}

enum class GradeSort(val label: String) {
    DEFAULT("默认排序"),
    SCORE_DESC("成绩从高到低"),
    SCORE_ASC("成绩从低到高"),
    CREDIT_DESC("学分从高到低"),
}

/**
 * 成绩单的本地筛选/排序。与 HFUTBox 的行为一致：只有数字成绩参与成绩排序，
 * 未出分或文字等级排在末尾；默认保持教务页面顺序。
 */
fun filterAndSortGrades(
    courses: List<PortalGradeCourse>,
    query: String,
    status: GradeStatusFilter,
    sort: GradeSort,
): List<PortalGradeCourse> {
    val text = query.trim().lowercase()
    val filtered = courses.filter { course ->
        val statusMatches = when (status) {
            GradeStatusFilter.ALL -> true
            GradeStatusFilter.GRADED -> !course.isPending
            GradeStatusFilter.PENDING -> course.isPending
        }
        val queryMatches = text.isEmpty() ||
            course.name.lowercase().contains(text) ||
            course.code.lowercase().contains(text)
        statusMatches && queryMatches
    }
    return when (sort) {
        GradeSort.DEFAULT -> filtered
        GradeSort.SCORE_DESC -> filtered.sortedWith(compareByDescending<PortalGradeCourse> {
            it.numericGrade ?: Double.NEGATIVE_INFINITY
        })
        GradeSort.SCORE_ASC -> filtered.sortedWith(compareBy<PortalGradeCourse> {
            it.numericGrade ?: Double.POSITIVE_INFINITY
        })
        GradeSort.CREDIT_DESC -> filtered.sortedByDescending { it.credit }
    }
}
