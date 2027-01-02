package com.hfutplus.companion.data.study

import android.content.Context
import com.hfutplus.companion.core.security.KeystoreStringCipher
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class StudyCookie(
    val host: String,
    val cookie: String,
)

/**
 * 学习通登录态：Cookie 用 Android Keystore 加密保存，不保存手机号/密码。
 * 会话只用于只读接口；退出登录会清掉 Cookie 和上次登录时间。
 */
class StudySessionStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val cipher = KeystoreStringCipher(KEY_ALIAS)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun saveCookies(cookies: List<StudyCookie>) {
        val raw = json.encodeToString(cookies)
        prefs.edit()
            .putString(KEY_COOKIES, cipher.encrypt(raw))
            .putLong(KEY_LAST_LOGIN, System.currentTimeMillis())
            .commit()
    }

    fun loadCookies(): List<StudyCookie> {
        val encrypted = prefs.getString(KEY_COOKIES, null) ?: return emptyList()
        val raw = cipher.decrypt(encrypted) ?: return emptyList()
        return runCatching { json.decodeFromString<List<StudyCookie>>(raw) }
            .getOrDefault(emptyList())
            .filter { it.host.isNotBlank() && it.cookie.isNotBlank() }
    }

    fun hasSession(): Boolean = loadCookies().isNotEmpty()

    fun lastLoginAt(): Long? = prefs.getLong(KEY_LAST_LOGIN, 0L).takeIf { it > 0L }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_COOKIES)
            .remove(KEY_LAST_LOGIN)
            .commit()
    }

    private companion object {
        const val PREFS_NAME = "study_secure"
        const val KEY_ALIAS = "hfutplus_study"
        const val KEY_COOKIES = "cookies"
        const val KEY_LAST_LOGIN = "last_login"
    }
}
