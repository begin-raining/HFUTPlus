package com.hfutplus.companion.data.portal

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * 教务同步的会话与网络入口。密码只在 login 调用期间留在内存中，不写入
 * SharedPreferences、DataStore、Room 或日志；会话 Cookie 用 Keystore 加密。
 */
class PortalRepository(context: Context) {
    private val sessionStore = PortalSessionStore(context.applicationContext)
    private val cookieJar = PortalCookieJar().apply {
        replaceAll(sessionStore.loadCookies())
    }

    private val http = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", USER_AGENT)
                .build()
            chain.proceed(request)
        }
        .build()

    private val casClient = PortalCasClient(http, cookieJar)
    private val eamsClient = EamsClient(http)

    private val _info = MutableStateFlow(loadInfo())
    val info: StateFlow<PortalSessionInfo> = _info.asStateFlow()

    /** 打开登录表单时调用；clears 之前未完成的 CAS 会话。 */
    suspend fun startLogin(): PortalCaptcha = withContext(Dispatchers.IO) {
        sessionStore.clearCookies()
        casClient.startLogin()
    }

    /** 用户点“换一张验证码”，保留本次 CAS 会话。 */
    suspend fun refreshCaptcha(): PortalCaptcha = withContext(Dispatchers.IO) {
        if (casClient.hasPendingCaptcha()) casClient.refreshCaptcha() else {
            sessionStore.clearCookies()
            casClient.startLogin()
        }
    }

    suspend fun login(username: String, password: String, captcha: String) =
        withContext(Dispatchers.IO) {
            casClient.login(username.trim(), password, captcha.trim())
            sessionStore.saveUsername(username)
            sessionStore.saveCookies(cookieJar.snapshot())
            _info.value = loadInfo().copy(
                hasSession = true,
                username = username.trim(),
                lastSyncAtMillis = _info.value.lastSyncAtMillis,
                lastSemesterName = _info.value.lastSemesterName,
                lastCourseCount = _info.value.lastCourseCount,
            )
        }

    suspend fun fetchTimetable(today: LocalDate = LocalDate.now()): PortalTimetableCandidate =
        withContext(Dispatchers.IO) {
            try {
                casClient.ensureEamsSession()
                sessionStore.saveCookies(cookieJar.snapshot())
                val candidate = eamsClient.fetchCurrentTimetable(today)
                sessionStore.saveCookies(cookieJar.snapshot())
                candidate
            } catch (error: PortalSessionExpiredException) {
                invalidateSession()
                throw error
            }
        }

    /** 只读取当前批次的考试安排；不提交、不改动教务数据。 */
    suspend fun fetchExams(): PortalExamCandidate = withContext(Dispatchers.IO) {
        try {
            casClient.ensureEamsSession()
            sessionStore.saveCookies(cookieJar.snapshot())
            val candidate = eamsClient.fetchExamArrangement()
            sessionStore.saveCookies(cookieJar.snapshot())
            candidate
        } catch (error: PortalSessionExpiredException) {
            invalidateSession()
            throw error
        }
    }

    /** 成绩单学期列表；只读取本人教务系统，不缓存成绩内容。 */
    suspend fun fetchGradeSemesters(): PortalGradeSemesterList = withContext(Dispatchers.IO) {
        try {
            casClient.ensureEamsSession()
            sessionStore.saveCookies(cookieJar.snapshot())
            val list = eamsClient.fetchGradeSemesters()
            sessionStore.saveCookies(cookieJar.snapshot())
            list
        } catch (error: PortalSessionExpiredException) {
            invalidateSession()
            throw error
        }
    }

    /** 某学期成绩表；只读，不保存成绩明细。 */
    suspend fun fetchGradeSheet(dataId: String, semesterId: String): PortalGradeSheet =
        withContext(Dispatchers.IO) {
            try {
                casClient.ensureEamsSession()
                sessionStore.saveCookies(cookieJar.snapshot())
                val sheet = eamsClient.fetchGradeSheet(dataId, semesterId)
                sessionStore.saveCookies(cookieJar.snapshot())
                sheet
            } catch (error: PortalSessionExpiredException) {
                invalidateSession()
                throw error
            }
        }

    /** 导入成功后由 ViewModel 调用，记录“上次同步”摘要。 */
    fun markSynced(semesterName: String, courseCount: Int) {
        val now = System.currentTimeMillis()
        sessionStore.saveLastSync(now, semesterName, courseCount)
        _info.value = _info.value.copy(
            hasSession = cookieJar.snapshot().isNotEmpty(),
            lastSyncAtMillis = now,
            lastSemesterName = semesterName,
            lastCourseCount = courseCount,
        )
    }

    /** 考试安排导入成功后记录时间与场次数；密码和考试明细都不保存到设置。 */
    fun markExamSynced(examCount: Int) {
        val now = System.currentTimeMillis()
        sessionStore.saveLastExamSync(now, examCount)
        _info.value = _info.value.copy(
            hasSession = cookieJar.snapshot().isNotEmpty(),
            lastExamSyncAtMillis = now,
            lastExamCount = examCount,
        )
    }

    /**
     * 退出登录：清掉会话 Cookie，但保留学号和上次导入时间。后者是本地课表的
     * 导入历史，退出登录并不会删除课表，显示成“尚未导入”反而会误导。
     */
    fun logout() {
        cookieJar.clear()
        casClient.clearPending()
        sessionStore.clearCookies()
        _info.value = loadInfo().copy(hasSession = false)
    }

    private fun invalidateSession() {
        cookieJar.clear()
        casClient.clearPending()
        sessionStore.clearCookies()
        _info.value = loadInfo().copy(hasSession = false)
    }

    private fun loadInfo(): PortalSessionInfo {
        val cookies = cookieJar.snapshot()
        return PortalSessionInfo(
            hasSession = cookies.isNotEmpty(),
            username = sessionStore.loadUsername(),
            lastSyncAtMillis = sessionStore.lastSyncAt(),
            lastSemesterName = sessionStore.lastSemesterName(),
            lastCourseCount = sessionStore.lastCourseCount(),
            lastExamSyncAtMillis = sessionStore.lastExamSyncAt(),
            lastExamCount = sessionStore.lastExamCount(),
        )
    }

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/126.0 Mobile Safari/537.36"
    }
}
