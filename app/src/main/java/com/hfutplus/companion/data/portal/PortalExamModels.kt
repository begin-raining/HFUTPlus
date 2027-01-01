package com.hfutplus.companion.data.portal

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 教务系统公布的一场考试。只保存在内存中或转换为倒数日；页面上的学生姓名、
 * 学号等字段不进入数据结构，也不写日志。
 */
data class PortalExam(
    val name: String,
    val date: LocalDate,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val room: String = "",
    val building: String = "",
    val campus: String = "",
) {
    /** 倒数日标题只用课程名，避免“课程名（考试）”在卡片里被挤到截断。 */
    val countdownTitle: String
        get() = name.trim()

    val timeRange: String
        get() = "${startTime.format(TIME_FORMAT)}–${endTime.format(TIME_FORMAT)}"

    /** 校区 · 楼宇 · 考场；考场本身带楼宇名时不再重复。 */
    val venue: String
        get() {
            val roomText = room.trim()
            val buildingText = building.trim()
            return buildList {
                campus.trim().takeIf { it.isNotEmpty() }?.let(::add)
                if (buildingText.isNotEmpty() &&
                    !roomText.startsWith(buildingText) &&
                    roomText != buildingText
                ) {
                    add(buildingText)
                }
                roomText.takeIf { it.isNotEmpty() }?.let(::add)
            }.distinct().joinToString(" · ")
        }

    val subtitle: String
        get() = listOf(timeRange, venue).filter { it.isNotBlank() }.joinToString(" · ")

    /** 倒数日里带上“考试”标记，首页和月历只展示标题/副标题时也能看懂。 */
    val countdownSubtitle: String
        get() = listOf("考试", timeRange, venue).filter { it.isNotBlank() }.joinToString(" · ")

    companion object {
        private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
    }
}

/**
 * 一次考试安排读取结果。skippedRows 是在页面上看到了、但日期时间无法可靠
 * 解析而没有导入的行数；界面必须显示这个数字，不能静默丢考试。
 */
data class PortalExamCandidate(
    val exams: List<PortalExam>,
    val skippedRows: Int = 0,
)
