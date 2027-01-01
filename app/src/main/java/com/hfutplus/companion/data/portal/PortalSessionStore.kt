package com.hfutplus.companion.data.portal

import android.content.Context
import com.hfutplus.companion.core.security.KeystoreStringCipher
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 教务登录会话只保存在本机。Cookie 与学号用 Keystore 加密，
 * 明文密码从不落盘。退出登录只清 Cookie，保留学号与上次导入摘要；
 * clearSession() 才会连同导入摘要一起清掉。
 */
class PortalSessionStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val cipher = KeystoreStringCipher(KEY_ALIAS)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun saveCookies(cookies: List<StoredPortalCookie>) {
        val raw = json.encodeToString(cookies)
        // 登录后马上可能被系统杀进程：会话写入用同步提交，确保真机重启还能用。
        prefs.edit().putString(KEY_COOKIES, cipher.encrypt(raw)).commit()
    }

    fun loadCookies(): List<StoredPortalCookie> {
        val encrypted = prefs.getString(KEY_COOKIES, null) ?: return emptyList()
        val raw = cipher.decrypt(encrypted) ?: return emptyList()
        return runCatching { json.decodeFromString<List<StoredPortalCookie>>(raw) }
            .getOrDefault(emptyList())
            .filter { it.expiresAt > System.currentTimeMillis() }
    }

    fun saveUsername(username: String) {
        prefs.edit().putString(KEY_USERNAME, cipher.encrypt(username.trim())).commit()
    }

    fun loadUsername(): String {
        val encrypted = prefs.getString(KEY_USERNAME, null) ?: return ""
        return cipher.decrypt(encrypted)?.trim().orEmpty()
    }

    fun saveLastSync(millis: Long, semesterName: String, courseCount: Int) {
        prefs.edit()
            .putLong(KEY_LAST_SYNC, millis)
            .putString(KEY_LAST_SEMESTER, semesterName)
            .putInt(KEY_LAST_COURSE_COUNT, courseCount)
            .apply()
    }

    fun lastSyncAt(): Long? = prefs.getLong(KEY_LAST_SYNC, 0L).takeIf { it > 0L }

    fun lastSemesterName(): String? = prefs.getString(KEY_LAST_SEMESTER, null)

    fun lastCourseCount(): Int? = prefs.getInt(KEY_LAST_COURSE_COUNT, -1).takeIf { it >= 0 }

    fun saveLastExamSync(millis: Long, examCount: Int) {
        prefs.edit()
            .putLong(KEY_LAST_EXAM_SYNC, millis)
            .putInt(KEY_LAST_EXAM_COUNT, examCount)
            .apply()
    }

    fun lastExamSyncAt(): Long? = prefs.getLong(KEY_LAST_EXAM_SYNC, 0L).takeIf { it > 0L }

    fun lastExamCount(): Int? = prefs.getInt(KEY_LAST_EXAM_COUNT, -1).takeIf { it >= 0 }

    /** 只清 Cookie，保留“上次导入”摘要；会话过期时使用。 */
    fun clearCookies() {
        prefs.edit().remove(KEY_COOKIES).commit()
    }

    /** 清掉会话与同步信息；保留学号（非机密，仅用于输入预填）。 */
    fun clearSession() {
        prefs.edit()
            .remove(KEY_COOKIES)
            .remove(KEY_LAST_SYNC)
            .remove(KEY_LAST_SEMESTER)
            .remove(KEY_LAST_COURSE_COUNT)
            .remove(KEY_LAST_EXAM_SYNC)
            .remove(KEY_LAST_EXAM_COUNT)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "portal_secure"
        const val KEY_ALIAS = "hfutplus_portal"
        const val KEY_COOKIES = "cookies"
        const val KEY_USERNAME = "username"
        const val KEY_LAST_SYNC = "last_sync"
        const val KEY_LAST_SEMESTER = "last_semester"
        const val KEY_LAST_COURSE_COUNT = "last_course_count"
        const val KEY_LAST_EXAM_SYNC = "last_exam_sync"
        const val KEY_LAST_EXAM_COUNT = "last_exam_count"
    }
}
