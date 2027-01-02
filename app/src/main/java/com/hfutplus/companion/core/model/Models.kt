package com.hfutplus.companion.core.model

import java.time.LocalDate
import java.time.LocalTime

enum class TodoPriority(val label: String, val weight: Int) {
    HIGH("高", 3),
    MEDIUM("中", 2),
    LOW("低", 1),
}

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色"),
}

/**
 * 待办的两个入口：有安排的任务留在“待办”，随手记的想法放进“收集箱”。
 * 收集箱不是“没有截止日期的待办”，而是用户明确选择的一个草稿篮。
 */
enum class TodoBucket(val label: String) {
    TODO("待办"),
    INBOX("收集箱"),
}

/**
 * 可切换的界面主色。色值集中放在 design/Theme.kt，设置里只保存枚举名，
 * 避免业务模型依赖 Compose 的 Color。
 */
enum class ThemeAccent(val label: String) {
    SKY("晴空"),
    JADE("翡翠湖"),
    OCEAN("深海"),
    IRIS("鸢尾"),
    ROSE("海棠"),
    SUNSET("落日"),
}

data class Course(
    val id: Long,
    val name: String,
    val teacher: String,
    val colorIndex: Int,
)

data class CourseSession(
    val id: Long,
    val courseId: Long,
    val courseName: String,
    val teacher: String,
    val room: String,
    val dayOfWeek: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val weeks: WeekPattern,
    val colorIndex: Int,
) {
    val periodLabel: String
        get() = if (startPeriod == endPeriod) "第${startPeriod}节" else "第${startPeriod}-${endPeriod}节"
}

data class TodoItem(
    val id: Long,
    val title: String,
    val notes: String,
    val dueDate: LocalDate?,
    val priority: TodoPriority,
    val isDone: Boolean,
    val createdAtEpochDay: Long,
    val bucket: TodoBucket = TodoBucket.TODO,
)

data class AppSettings(
    val semesterName: String,
    val semesterStart: LocalDate,
    val totalWeeks: Int,
    val campusCardBalance: Double?,
    val campusCardThreshold: Double,
    val assistantEnabled: Boolean,
    val seeded: Boolean,
    val themeMode: ThemeMode,
    val themeAccent: ThemeAccent = ThemeAccent.SKY,
    val campusNotifyEnabled: Boolean = false,
    val lastLowBalanceNotifiedEpochDay: Long? = null,
    val lastElectricityNotifiedEpochDay: Long? = null,
    val lastWaterNotifiedEpochDay: Long? = null,
    val lastWasherNotifiedEpochDay: Long? = null,
    val weatherNotifyEnabled: Boolean = true,
    val lastRainNotifiedEpochDay: Long? = null,
    val electricityThreshold: Double = 10.0,
    val waterThreshold: Double = 5.0,
    val washerThreshold: Double = 5.0,
    val utilityPhone: String = "",
    val elecCampus: String = "1sh",
    val elecBuilding: String = "226",
    val elecRoom: String = "8169",
    val elecLabel: String = "翡翠湖8号楼北楼照明",
    val assistantBaseUrl: String = "https://api.deepseek.com",
    val assistantModel: String = "deepseek-chat",
    val assistantFallbackBaseUrl: String = "https://api.xiaomimimo.com/v1",
    val assistantFallbackModel: String = "mimo-v2.6-pro",
    val assistantFallbackEnabled: Boolean = true,
    val assistantSendCourses: Boolean = true,
    val assistantSendTodos: Boolean = true,
    val assistantSendBalance: Boolean = true,
    val assistantSendWeather: Boolean = true,
    val studyNotifyEnabled: Boolean = false,
    /** 首页余额是否打码；只影响显示，不改变已保存的数据。 */
    val hideBalances: Boolean = false,
)

data class PeriodTime(
    val index: Int,
    val start: LocalTime,
    val end: LocalTime,
)

data class DayColumn(
    val dayOfWeek: Int,
    val date: LocalDate,
    val sessions: List<CourseSession>,
    val exams: List<ExamEvent> = emptyList(),
)

data class ScheduleEntry(
    val session: CourseSession,
    val start: LocalTime,
    val end: LocalTime,
)

data class CampusBill(
    val orderId: String,
    val amountCents: Long,
    val isIncome: Boolean,
    val type: String,
    val merchant: String,
    val occurredAt: String,
    val icon: String,
) {
    val amountYuan: Double get() = amountCents / 100.0
}

enum class UtilityKind(val label: String, val unit: String) {
    ELECTRICITY("电费", "度"),
    WATER("水控", "元"),
    WASHER("洗衣机", "元"),
}

data class UtilityReading(
    val kind: UtilityKind,
    val label: String,
    val balance: Double,
    val threshold: Double,
    val updatedAt: Long,
    val rawData: String? = null,
) {
    val unit: String get() = kind.unit
    val isLow: Boolean get() = balance <= threshold
}

data class CampusUtilityState(
    val electricity: UtilityReading? = null,
    val water: UtilityReading? = null,
    val washer: UtilityReading? = null,
    val isSyncing: Boolean = false,
    val error: String? = null,
)

data class WeatherSnapshot(
    val temperatureC: Double,
    val weatherCode: Int,
    val description: String,
    val highC: Double,
    val lowC: Double,
    val rainProbability: Int,
    val willRain: Boolean,
    val updatedAtEpochMillis: Long,
)
