package com.hfutplus.companion.data.portal

import com.hfutplus.companion.data.import.ImportedTimetable
import java.time.LocalDate

/** 教务系统里的一个学期。id 是 EAMS5 自己的数字主键，不是学号。 */
data class PortalSemester(
    val id: Long,
    val name: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
)

/** 教务课表页里的会话元信息；只用于登录后的当次抓取，不持久化。 */
data class PortalMeta(
    val dataId: String,
    val studentId: String,
    val semesters: List<PortalSemester>,
)

/**
 * 从教务系统抓取并整理好的课表候选。用户确认后才会写 Room。
 * semesterEnd 仅用于预览；currentWeek 是教务给出的当前教学周。
 */
data class PortalTimetableCandidate(
    val timetable: ImportedTimetable,
    val semesterId: Long,
    val currentWeek: Int,
    val semesterEnd: LocalDate,
    val sessionCount: Int,
)

/** 统一身份认证图片验证码。dynamicCodeRequired 暂时不支持自动处理。 */
data class PortalCaptcha(
    val image: ByteArray,
    val dynamicCodeRequired: Boolean = false,
)

/** 设置页和同步页共用的登录状态摘要；禁止包含 Cookie、密码或 Token。 */
data class PortalSessionInfo(
    val hasSession: Boolean = false,
    val username: String = "",
    val lastSyncAtMillis: Long? = null,
    val lastSemesterName: String? = null,
    val lastCourseCount: Int? = null,
    val lastExamSyncAtMillis: Long? = null,
    val lastExamCount: Int? = null,
)

class PortalAuthException(message: String) : Exception(message)

class PortalSessionExpiredException :
    Exception("学校登录会话已过期，请重新登录")

class PortalNetworkException(message: String) : Exception(message)

class PortalParseException(message: String) : Exception(message)
