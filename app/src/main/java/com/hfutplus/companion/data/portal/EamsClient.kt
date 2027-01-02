package com.hfutplus.companion.data.portal

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate

/**
 * 教务（EAMS5）只读客户端。只拉取本人课表，不提交选课、退课或成绩操作。
 * 登录会话由 PortalCasClient 建立，这里复用同一份 Cookie 容器。
 */
class EamsClient(
    private val client: OkHttpClient,
) {
    fun fetchCurrentTimetable(today: LocalDate = LocalDate.now()): PortalTimetableCandidate {
        val tableUrl = "${PortalCasClient.EAMS_BASE}/for-std/course-table".toHttpUrl()
        val metaPage = get(tableUrl, referer = "${PortalCasClient.EAMS_BASE}/home")
        val meta = EamsTimetableParser.parseMeta(metaPage)
        val semester = EamsTimetableParser.chooseSemester(meta, today)

        val dataUrl = "${PortalCasClient.EAMS_BASE}/for-std/course-table/get-data".toHttpUrl().newBuilder()
            .addQueryParameter("bizTypeId", "2")
            .addQueryParameter("semesterId", semester.id.toString())
            .addQueryParameter("dataId", meta.dataId)
            .build()
        val getDataJson = getJson(dataUrl, referer = "${PortalCasClient.EAMS_BASE}/for-std/course-table")
        val getData = JSONObject(getDataJson)

        val layoutId = getData.optLong("timeTableLayoutId", 0L)
        val layoutJson = if (layoutId > 0) {
            val body = JSONObject().put("timeTableLayoutId", layoutId).toString()
            postJson(
                url = "${PortalCasClient.EAMS_BASE}/ws/schedule-table/timetable-layout".toHttpUrl(),
                body = body,
                referer = "${PortalCasClient.EAMS_BASE}/for-std/course-table",
                allowEmptyFallback = true,
            )
        } else {
            "{}"
        }
        val lessonIds = getData.optJSONArray("lessonIds")
            ?: throw PortalParseException("教务课表数据缺少 lessonIds")
        val datumBody = JSONObject()
            .put("lessonIds", lessonIds)
            .put("studentId", meta.studentId)
            .put("weekIndex", "")
            .toString()
        val datumJson = postJson(
            url = "${PortalCasClient.EAMS_BASE}/ws/schedule-table/datum".toHttpUrl(),
            body = datumBody,
            referer = "${PortalCasClient.EAMS_BASE}/for-std/course-table",
            allowEmptyFallback = false,
        )
        return EamsTimetableParser.parseTimetable(
            meta = meta,
            semester = semester,
            getDataJson = getDataJson,
            layoutJson = layoutJson.ifBlank { "{}" },
            datumJson = datumJson,
        )
    }

    /**
     * 当前批次考试安排。页面是 HTML 表格，不提供学期参数；教务返回的是
     * 当前学期已公布的场次（可能包含已经结束的考试）。
     */
    fun fetchExamArrangement(): PortalExamCandidate {
        val url = "${PortalCasClient.EAMS_BASE}/for-std/exam-arrange".toHttpUrl()
        val page = get(
            url = url,
            referer = "${PortalCasClient.EAMS_BASE}/home",
            failureLabel = "教务考试安排读取失败",
        )
        return EamsExamParser.parse(page)
    }

    /**
     * 成绩单学期列表。页面会 302 到 `/for-std/grade/sheet/semester-index/{dataId}`，
     * dataId 用来拼后面的成绩表地址。只读，不提交成绩。
     */
    fun fetchGradeSemesters(): PortalGradeSemesterList {
        val url = "${PortalCasClient.EAMS_BASE}/for-std/grade/sheet".toHttpUrl()
        val page = getPage(
            url = url,
            referer = "${PortalCasClient.EAMS_BASE}/home",
            failureLabel = "成绩学期读取失败",
        )
        return PortalGradeParser.parseSemesterList(page.body, page.url.toString())
    }

    /** 某学期成绩表；成绩构成等原始文本只在本次页面使用，不落盘。 */
    fun fetchGradeSheet(dataId: String, semesterId: String): PortalGradeSheet {
        val url = "${PortalCasClient.EAMS_BASE}/for-std/grade/sheet/info/$dataId".toHttpUrl()
            .newBuilder()
            .addQueryParameter("semester", semesterId)
            .build()
        val page = get(
            url = url,
            referer = "${PortalCasClient.EAMS_BASE}/for-std/grade/sheet",
            failureLabel = "成绩单读取失败",
        )
        return PortalGradeParser.parseSheet(page)
    }

    private data class EamsPage(
        val url: HttpUrl,
        val body: String,
    )

    private fun get(
        url: HttpUrl,
        referer: String?,
        failureLabel: String = "教务页面读取失败",
    ): String = getPage(url, referer, failureLabel).body

    private fun getPage(
        url: HttpUrl,
        referer: String?,
        failureLabel: String,
    ): EamsPage {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .apply { referer?.let { header("Referer", it) } }
            .get()
            .build()
        return execute(request) { response ->
            val body = response.body?.string().orEmpty()
            ensureEamsPage(response.request.url, response.code, body)
            if (response.code !in 200..299) {
                throw PortalNetworkException("$failureLabel（HTTP ${response.code}）")
            }
            EamsPage(url = response.request.url, body = body)
        }
    }

    private fun getJson(url: HttpUrl, referer: String?): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json, text/javascript, */*; q=0.01")
            .header("X-Requested-With", "XMLHttpRequest")
            .apply { referer?.let { header("Referer", it) } }
            .get()
            .build()
        return execute(request) { response ->
            val body = response.body?.string().orEmpty()
            ensureEamsPage(response.request.url, response.code, body)
            if (response.code !in 200..299) {
                throw PortalNetworkException("教务课表数据读取失败（HTTP ${response.code}）")
            }
            body
        }
    }

    private fun postJson(
        url: HttpUrl,
        body: String,
        referer: String,
        allowEmptyFallback: Boolean,
    ): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json, text/javascript, */*; q=0.01")
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Origin", PortalCasClient.EAMS_ORIGIN)
            .header("Referer", referer)
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return execute(request) { response ->
            val text = response.body?.string().orEmpty()
            ensureEamsPage(response.request.url, response.code, text)
            if (response.code !in 200..299) {
                if (allowEmptyFallback) return@execute "{}"
                throw PortalNetworkException("教务数据请求失败（HTTP ${response.code}）")
            }
            if (response.code in 200..299 && text.trimStart().startsWith("{")) {
                text
            } else if (allowEmptyFallback) {
                "{}"
            } else {
                throw PortalParseException("教务数据返回格式异常，请稍后重试")
            }
        }
    }

    private fun <T> execute(request: Request, block: (okhttp3.Response) -> T): T {
        val response = try {
            client.newCall(request).execute()
        } catch (error: IOException) {
            throw PortalNetworkException("连接学校教务系统失败，请检查网络后重试")
        }
        return response.use(block)
    }

    private fun ensureEamsPage(url: HttpUrl, code: Int, body: String) {
        if (PortalCasClient.isCasHost(url) || PortalCasClient.looksLikeEamsLogin(body)) {
            throw PortalSessionExpiredException()
        }
        if (!PortalCasClient.isEamsHost(url)) {
            throw PortalNetworkException("教务系统发生了意外跳转，请稍后重试")
        }
        if (code == 401 || code == 403) {
            throw PortalSessionExpiredException()
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
