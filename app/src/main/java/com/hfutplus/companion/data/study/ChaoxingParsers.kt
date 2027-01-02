package com.hfutplus.companion.data.study

import com.hfutplus.companion.core.model.StudyCourse
import com.hfutplus.companion.core.model.StudyCourseware
import com.hfutplus.companion.core.model.StudyNotice
import com.hfutplus.companion.core.model.StudyWork
import com.hfutplus.companion.core.model.StudyWorkStatus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import org.jsoup.Jsoup
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 学习通只读接口的响应解析。接口文档/抓包事实来自公开协议记录（2026-11，
 * 包括 xxt-Tool 的 MIT 项目与 mini-hbut 的协议笔记）；这里独立实现并配有
 * 静态 fixture 测试，不包含任何用户会话或响应原文。
 */
object ChaoxingParsers {
    private val json = Json { ignoreUnknownKeys = true }
    private val dateTimeRegex = Regex(
        """(?:(\d{4})[-/年])?(\d{1,2})[-/月](\d{1,2})日?(?:\s*(\d{1,2}):(\d{2})(?::(\d{2}))?)?""",
    )

    data class CourseListResult(
        val success: Boolean,
        val courses: List<StudyCourse>,
    )

    data class NoticePage(
        val success: Boolean,
        val notices: List<StudyNotice>,
        val lastGetId: String?,
    )

    data class WorkDetail(
        val startAtMillis: Long?,
        val dueAtMillis: Long?,
        val score: String,
    )

    fun parseCourses(payload: String): CourseListResult {
        val root = parseRoot(payload) ?: return CourseListResult(false, emptyList())
        if (!isSuccess(root)) return CourseListResult(false, emptyList())
        val channelList = root["channelList"] as? JsonArray ?: return CourseListResult(true, emptyList())
        val out = mutableListOf<StudyCourse>()
        for (channelElement in channelList) {
            val channel = channelElement as? JsonObject ?: continue
            val content = channel["content"].asObjectOrJsonString() ?: continue
            val classId = content.text("id") ?: channel.text("key") ?: continue
            val cpi = content.text("cpi") ?: channel.text("cpi").orEmpty()
            val teacher = content.text("teacherfactor")
                ?: content.text("teacherName")
                ?: channel.text("teacherfactor").orEmpty()
            val courseObject = content["course"].asObjectOrJsonString()
            val courseData = courseObject?.get("data") as? JsonArray
            if (courseData != null && courseData.isNotEmpty()) {
                for (courseElement in courseData) {
                    val course = courseElement as? JsonObject ?: continue
                    val courseId = course.text("id") ?: continue
                    val name = course.text("name") ?: content.text("name").orEmpty()
                    out += StudyCourse(courseId, classId, name, teacher, cpi)
                }
            } else {
                val courseId = content.text("courseId") ?: courseObject?.text("id") ?: continue
                val name = content.text("name") ?: courseObject?.text("name").orEmpty()
                out += StudyCourse(courseId, classId, name, teacher, cpi)
            }
        }
        return CourseListResult(
            success = true,
            courses = out
                .filter { it.courseId.isNotBlank() && it.classId.isNotBlank() }
                .distinctBy { it.courseId + "_" + it.classId },
        )
    }

    fun parseWorkList(html: String, course: StudyCourse): List<StudyWork> {
        val doc = Jsoup.parse(html)
        return doc.select("dt[data]").mapNotNull { node ->
            val title = node.selectFirst("h3")?.text()?.trim().orEmpty()
            if (title.isEmpty()) return@mapNotNull null
            val rawUrl = node.attr("data").trim()
            val url = normalizeUrl(rawUrl).orEmpty()
            val publishText = node.selectFirst("p")?.text()?.trim().orEmpty()
            val code = node.attr("status").toIntOrNull()
            StudyWork(
                key = "work|${course.courseId}|${course.classId}|$title|$url",
                courseId = course.courseId,
                classId = course.classId,
                courseName = course.name,
                title = title,
                status = statusOf(code),
                publishAtMillis = parseDateText(publishText),
                url = url,
            )
        }
    }

    fun parseWorkDetail(html: String): WorkDetail {
        val text = Jsoup.parse(html).text()
        val start = findDateAfterLabel(
            text = text,
            labels = listOf("开始时间", "发放时间", "发布时间"),
        )
        val due = findDateAfterLabel(
            text = text,
            labels = listOf("截止时间", "结束时间", "截止日期"),
            preferFutureWithoutYear = true,
        )
        val score = Regex("(?:本次成绩|得分|成绩)[:：]?\\s*(\\d+(?:\\.\\d+)?)")
            .find(text)
            ?.groupValues
            ?.getOrNull(1)
            .orEmpty()
        return WorkDetail(start, due, score)
    }

    fun parseNotices(payload: String): NoticePage {
        val root = parseRoot(payload) ?: return NoticePage(false, emptyList(), null)
        if (!isSuccess(root)) return NoticePage(false, emptyList(), null)
        val noticesObject = root["data"]?.asObjectOrJsonString()?.get("notices")?.asObjectOrJsonString()
        val list = noticesObject?.get("list") as? JsonArray
            ?: return NoticePage(true, emptyList(), null)
        val notices = list.mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            val id = item.text("id") ?: item.text("uuid") ?: return@mapNotNull null
            val title = item.text("title")?.trim().orEmpty()
            if (title.isEmpty()) return@mapNotNull null
            val content = item.text("content").orEmpty()
                .let { if (it.contains('<')) Jsoup.parse(it).text() else it }
                .trim()
            StudyNotice(
                id = id,
                title = title,
                content = content,
                sentAt = item.text("sendTime")
                    ?: item.text("createTime")
                    ?: item.text("send_time")
                    ?: "",
                isRead = item.text("isread")?.let { it == "1" || it.equals("true", ignoreCase = true) }
                    ?: false,
            )
        }
        return NoticePage(
            success = true,
            notices = notices,
            lastGetId = noticesObject.text("lastGetId"),
        )
    }

    fun parseCourseware(payload: String, course: StudyCourse): List<StudyCourseware> {
        val root = parseRoot(payload) ?: return emptyList()
        val list = root["data"]?.asObjectOrJsonString()?.get("list") as? JsonArray ?: return emptyList()
        return list.mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            val dataId = item.text("id")
                ?: item.text("dataId")
                ?: item.text("aid")
                ?: ""
            val name = item.text("name")
                ?: item.text("title")
                ?: item.text("dataName")
                ?: "未命名"
            val fileType = item.text("type")
                ?: item.text("dataType")
                ?: item.text("extension")
                ?: ""
            val isFolder = item.text("isFolder")?.let {
                it == "1" || it.equals("true", ignoreCase = true)
            } ?: fileType.lowercase().let { it == "folder" || it == "afolder" }
            if (dataId.isEmpty() && name.isBlank()) return@mapNotNull null
            StudyCourseware(
                courseId = course.courseId,
                classId = course.classId,
                courseName = course.name,
                dataId = dataId,
                name = name.trim(),
                fileType = fileType,
                isFolder = isFolder,
                sizeLabel = item.text("size") ?: item.text("sizeLabel") ?: "",
                creator = item.text("creatorName") ?: item.text("createName") ?: "",
                createdAt = item.text("createTime") ?: item.text("updateTime") ?: "",
            )
        }
    }

    fun looksLikeLoginHtml(html: String): Boolean {
        val lower = html.lowercase()
        if (lower.contains("passport2.chaoxing.com") ||
            html.contains("用户登录") ||
            lower.contains("id=\"loginname\"") ||
            lower.contains("name=\"uname\"")
        ) {
            return true
        }
        val looksLikeDatalist = lower.contains("databody_td") ||
            lower.contains("dataname") ||
            lower.contains("dataid")
        return lower.contains("login") &&
            lower.contains("password") &&
            lower.contains("fid") &&
            !lower.contains("courseid") &&
            !looksLikeDatalist
    }

    private fun isSuccess(root: JsonObject): Boolean {
        val result = root.text("result")
        return result == "1" ||
            result.equals("true", ignoreCase = true) ||
            result.equals("success", ignoreCase = true) ||
            root.text("status")?.equals("true", ignoreCase = true) == true
    }

    private fun statusOf(code: Int?): StudyWorkStatus = when (code) {
        1 -> StudyWorkStatus.TODO
        2 -> StudyWorkStatus.EXPIRED
        3 -> StudyWorkStatus.SUBMITTED
        4 -> StudyWorkStatus.GRADED
        else -> StudyWorkStatus.UNKNOWN
    }

    private fun parseRoot(payload: String): JsonObject? {
        val text = payload.trim()
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return runCatching {
            json.parseToJsonElement(text.substring(start, end + 1)).jsonObject
        }.getOrNull()
    }

    private fun JsonElement?.asObjectOrJsonString(): JsonObject? = when (this) {
        is JsonObject -> this
        is JsonPrimitive -> if (isString) {
            val text = content
            val start = text.indexOf('{')
            val end = text.lastIndexOf('}')
            if (start < 0 || end <= start) null else runCatching {
                json.parseToJsonElement(text.substring(start, end + 1)).jsonObject
            }.getOrNull()
        } else {
            null
        }
        else -> null
    }

    private fun JsonObject.text(key: String): String? {
        val element = this[key] ?: return null
        return when (element) {
            is JsonPrimitive -> element.contentOrNull
            else -> null
        }
    }

    private fun normalizeUrl(raw: String): String? {
        val value = raw.trim()
        if (value.isEmpty()) return null
        if (value.startsWith("javascript:", ignoreCase = true)) return null
        return when {
            value.startsWith("https://") || value.startsWith("http://") -> value
            value.startsWith("/") -> "https://mooc1-api.chaoxing.com$value"
            else -> "https://mooc1-api.chaoxing.com/$value"
        }
    }

    private fun findDateAfterLabel(
        text: String,
        labels: List<String>,
        preferFutureWithoutYear: Boolean = false,
    ): Long? {
        for (label in labels) {
            var start = text.indexOf(label)
            while (start >= 0) {
                val snippetEnd = minOf(text.length, start + label.length + 56)
                val snippet = text.substring(start + label.length, snippetEnd)
                val match = dateTimeRegex.find(snippet)
                if (match != null) {
                    val millis = toMillis(match.value, preferFutureWithoutYear)
                    if (millis != null) return millis
                }
                start = text.indexOf(label, start + label.length)
            }
        }
        return null
    }

    private fun parseDateText(text: String): Long? {
        if (text.isBlank()) return null
        val match = dateTimeRegex.find(text) ?: return null
        return toMillis(match.value, preferFutureWithoutYear = false)
    }

    private fun toMillis(raw: String, preferFutureWithoutYear: Boolean): Long? {
        val match = dateTimeRegex.find(raw) ?: return null
        val yearGroup = match.groups[1]?.value
        val month = match.groups[2]?.value?.toIntOrNull() ?: return null
        val day = match.groups[3]?.value?.toIntOrNull() ?: return null
        val hour = match.groups[4]?.value?.toIntOrNull() ?: 0
        val minute = match.groups[5]?.value?.toIntOrNull() ?: 0
        val second = match.groups[6]?.value?.toIntOrNull() ?: 0
        val zone = ZoneId.systemDefault()
        val now = LocalDateTime.now(zone)
        var year = yearGroup?.toIntOrNull() ?: now.year
        var date = runCatching {
            LocalDateTime.of(year, month, day, hour, minute, second)
        }.getOrNull() ?: return null
        if (yearGroup == null && preferFutureWithoutYear &&
            date.isBefore(now.minusDays(60))
        ) {
            year += 1
            date = runCatching {
                LocalDateTime.of(year, month, day, hour, minute, second)
            }.getOrNull() ?: return null
        }
        return date.atZone(zone).toInstant().toEpochMilli()
    }
}
