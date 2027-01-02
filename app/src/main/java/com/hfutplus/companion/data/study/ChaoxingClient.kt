package com.hfutplus.companion.data.study

import com.hfutplus.companion.core.model.StudyCourse
import com.hfutplus.companion.core.model.StudyCourseware
import com.hfutplus.companion.core.model.StudyNotice
import com.hfutplus.companion.core.model.StudyWork
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

class StudySessionExpiredException(message: String) : Exception(message)
class StudyApiException(message: String) : Exception(message)

/**
 * 学习通只读客户端。使用用户在 App 内 WebView 登录后收割的 Cookie；
 * 不发送密码、不修改任何学习通数据，仅执行课程/作业/通知/课件查询。
 * 登录页 HTML 会统一转换为 StudySessionExpiredException，提示重新登录。
 */
class ChaoxingClient(
    private val cookies: List<StudyCookie>,
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(40, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build(),
) {
    fun fetchCourseList(): ChaoxingParsers.CourseListResult {
        val body = getText(
            url = "$MOOC/mycourse/backclazzdata?view=json&getTchClazzType=1&mcode=",
            referer = "https://i.chaoxing.com",
            acceptJson = true,
        )
        return ChaoxingParsers.parseCourses(body)
    }

    fun fetchCourses(): List<StudyCourse> {
        val result = fetchCourseList()
        if (!result.success) {
            throw StudySessionExpiredException("学习通会话已失效，请重新登录")
        }
        return result.courses
    }

    fun fetchWorks(course: StudyCourse): List<StudyWork> {
        val url = "$MOOC/phone/moocAnalysis/workList" +
            "?courseId=${encode(course.courseId)}&classId=${encode(course.classId)}"
        val body = getText(url, referer = "$WEB/", acceptJson = false)
        return ChaoxingParsers.parseWorkList(body, course)
    }

    fun fetchWorkDetail(work: StudyWork): ChaoxingParsers.WorkDetail {
        if (work.url.isBlank()) {
            return ChaoxingParsers.WorkDetail(null, null, "")
        }
        val body = getText(work.url, referer = "$WEB/", acceptJson = false)
        return ChaoxingParsers.parseWorkDetail(body)
    }

    fun fetchNotices(maxPages: Int = 3, pageSize: Int = 50): List<StudyNotice> {
        val out = mutableListOf<StudyNotice>()
        val seenIds = mutableSetOf<String>()
        var lastGetId: String? = null
        var previousCursor: String? = null
        repeat(maxPages.coerceAtLeast(1)) {
            val cursorPart = lastGetId
                ?.takeIf { it.isNotBlank() }
                ?.let { "&lastGetId=${encode(it)}" }
                .orEmpty()
            val url = "$NOTICE/apis/other/getNoticeList" +
                "?type=2&crossOrigin=true&pageSize=$pageSize$cursorPart"
            val body = getText(url, referer = "$NOTICE/", acceptJson = true)
            val page = ChaoxingParsers.parseNotices(body)
            if (!page.success) {
                throw StudySessionExpiredException("学习通会话已失效，请重新登录")
            }
            val fresh = page.notices.filter { seenIds.add(it.id) }
            out += fresh
            val nextCursor = page.lastGetId
            if (page.notices.isEmpty() || nextCursor.isNullOrBlank() ||
                nextCursor == previousCursor || fresh.isEmpty()
            ) {
                return out
            }
            previousCursor = nextCursor
            lastGetId = nextCursor
        }
        return out
    }

    fun fetchCourseware(
        course: StudyCourse,
        parentFolderId: String = "0",
    ): List<StudyCourseware> {
        val parent = parentFolderId.trim().ifEmpty { "0" }
        val url = "$MOBILE/v2/apis/activePlan/getStudentCourseWareList" +
            "?DB_STRATEGY=COURSEID&STRATEGY_PARA=courseId" +
            "&classId=${encode(course.classId)}&courseId=${encode(course.courseId)}" +
            "&page=1&pageSize=50&parentFolderId=${encode(parent)}" +
            "&keyWord=&search=0&createUid=-1&orderByCreateTime=-1&_=${System.currentTimeMillis()}"
        val body = getText(url, referer = "$MOBILE/", acceptJson = true)
        return ChaoxingParsers.parseCourseware(body, course)
    }

    private fun getText(
        url: String,
        referer: String,
        acceptJson: Boolean,
    ): String {
        val parsed = url.toHttpUrlOrNull() ?: throw StudyApiException("学习通接口地址无效")
        val builder = Request.Builder()
            .url(parsed)
            .header("User-Agent", BROWSER_UA)
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            .header("Referer", referer)
            .header(
                "Accept",
                if (acceptJson) "application/json, text/plain, */*"
                else "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
            )
        cookieHeader(parsed)?.let { builder.header("Cookie", it) }
        http.newCall(builder.build()).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (response.code == 401 || response.code == 403) {
                throw StudySessionExpiredException("学习通会话无效或无权限")
            }
            if (!response.isSuccessful) {
                throw StudyApiException("学习通接口请求失败（HTTP ${response.code}）")
            }
            if (ChaoxingParsers.looksLikeLoginHtml(body)) {
                throw StudySessionExpiredException("学习通会话已失效，请重新登录")
            }
            if (body.contains("滑动完成拼图") || body.contains("访问过于频繁")) {
                throw StudyApiException("学习通要求安全验证，请稍后再试")
            }
            return body
        }
    }

    private fun cookieHeader(url: HttpUrl): String? {
        val host = url.host
        cookies.firstOrNull { entry ->
            entry.host.removePrefix("https://")
                .removePrefix("http://")
                .trimEnd('/')
                .equals(host, ignoreCase = true)
        }?.let { return it.cookie }

        val merged = LinkedHashMap<String, String>()
        cookies.forEach { entry ->
            entry.cookie.split(';').forEach { part ->
                val index = part.indexOf('=')
                if (index > 0) {
                    val name = part.substring(0, index).trim()
                    if (name.isNotEmpty()) merged.putIfAbsent(name, part.substring(index + 1).trim())
                }
            }
        }
        return if (merged.isEmpty()) null else merged.entries.joinToString("; ") {
            "${it.key}=${it.value}"
        }
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    private companion object {
        const val MOOC = "https://mooc1-api.chaoxing.com"
        const val WEB = "https://mooc1.chaoxing.com"
        const val MOBILE = "https://mobilelearn.chaoxing.com"
        const val NOTICE = "https://notice.chaoxing.com"
        const val BROWSER_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 6) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    }
}
