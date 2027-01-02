package com.hfutplus.companion.data.portal

import kotlin.math.round

/** EAMS5 成绩单里的学期。id 是教务系统的学期主键，不是学号。 */
data class PortalGradeSemester(
    val id: String,
    val name: String,
)

/** 教务成绩单里的一个学期；只保存课程名/成绩等必要字段，不持久化。 */
data class PortalGradeSemesterList(
    val dataId: String,
    val semesters: List<PortalGradeSemester>,
)

data class PortalGradeCourse(
    val name: String,
    val code: String = "",
    val className: String = "",
    val credit: Double = 0.0,
    val gradePoint: Double? = null,
    val grade: String? = null,
    val detail: String = "",
) {
    val isPending: Boolean get() = grade == null
    val hasGradePoint: Boolean get() = gradePoint != null
    val numericGrade: Double? get() = grade?.toDoubleOrNull()?.takeIf { it.isFinite() }
}

/**
 * 与 HFUTBox 同样的统计口径：
 * - 总学分：已出分且学分大于 0 的课程（含不计绩点课程）
 * - 加权均分：有绩点、成绩为数字且有学分的课程
 * - 平均绩点：有绩点且有学分的课程（绩点 0 也算有效）
 */
data class PortalGradeStats(
    val gradedCount: Int = 0,
    val pendingCount: Int = 0,
    val totalCredits: Double = 0.0,
    val weightedAverage: Double? = null,
    val gpa: Double? = null,
) {
    companion object {
        val Empty = PortalGradeStats()

        fun from(courses: List<PortalGradeCourse>): PortalGradeStats {
            val graded = courses.filter { !it.isPending && it.credit > 0.0 }
            val withPoint = graded.filter { it.hasGradePoint }
            val scored = withPoint.filter { it.numericGrade != null }
            val scoredCredits = scored.sumOf { it.credit }
            val pointCredits = withPoint.sumOf { it.credit }
            val average = if (scoredCredits > 0.0) {
                round(scored.sumOf { it.numericGrade!! * it.credit } / scoredCredits * 10.0) / 10.0
            } else {
                null
            }
            val gpa = if (pointCredits > 0.0) {
                round(withPoint.sumOf { it.gradePoint!! * it.credit } / pointCredits * 100.0) / 100.0
            } else {
                null
            }
            return PortalGradeStats(
                gradedCount = graded.size,
                pendingCount = courses.count { it.isPending },
                totalCredits = round(graded.sumOf { it.credit } * 10.0) / 10.0,
                weightedAverage = average,
                gpa = gpa,
            )
        }
    }
}

data class PortalGradeSheet(
    val courses: List<PortalGradeCourse>,
    val stats: PortalGradeStats = PortalGradeStats.from(courses),
)
