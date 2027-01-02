package com.hfutplus.companion.core.model

import java.time.LocalTime

enum class StudyTab(val label: String) {
    WORKS("作业"),
    NOTICES("通知"),
    COURSEWARE("课件"),
    YUKETANG("雨课堂"),
}

data class StudyCourse(
    val courseId: String,
    val classId: String,
    val name: String,
    val teacher: String = "",
    val cpi: String = "",
)

enum class StudyWorkStatus(val label: String) {
    TODO("未交"),
    EXPIRED("已过期"),
    SUBMITTED("待批阅"),
    GRADED("已完成"),
    UNKNOWN("未知"),
}

data class StudyWork(
    val key: String,
    val courseId: String,
    val classId: String,
    val courseName: String,
    val title: String,
    val status: StudyWorkStatus = StudyWorkStatus.UNKNOWN,
    val publishAtMillis: Long? = null,
    val dueAtMillis: Long? = null,
    val score: String = "",
    val url: String = "",
)

data class StudyNotice(
    val id: String,
    val title: String,
    val content: String,
    val sentAt: String,
    val isRead: Boolean,
)

data class StudyCourseware(
    val courseId: String,
    val classId: String,
    val courseName: String,
    val dataId: String,
    val name: String,
    val fileType: String = "",
    val isFolder: Boolean = false,
    val sizeLabel: String = "",
    val creator: String = "",
    val createdAt: String = "",
)

/** 雨课堂安全助手用的当天课程。manualMarked 只反映本机手动勾选，不是官方出勤记录。 */
data class StudyClassSlot(
    val sessionId: Long,
    val courseName: String,
    val room: String,
    val teacher: String,
    val start: LocalTime,
    val end: LocalTime,
    val startPeriod: Int,
    val endPeriod: Int,
    val manualMarked: Boolean,
)
