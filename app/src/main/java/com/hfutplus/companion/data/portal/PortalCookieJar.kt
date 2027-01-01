package com.hfutplus.companion.data.portal

import kotlinx.serialization.Serializable
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

@Serializable
data class StoredPortalCookie(
    val name: String,
    val value: String,
    val domain: String,
    val path: String,
    val expiresAt: Long = Long.MAX_VALUE,
    val secure: Boolean = false,
    val httpOnly: Boolean = false,
    val hostOnly: Boolean = true,
)

/**
 * 进程内的 Cookie 容器。统一身份认证、教务系统和会话都共享它；需要跨进程
 * 保留时由 PortalSessionStore 用 Keystore 加密保存。不要打印其中的值。
 */
class PortalCookieJar : CookieJar {
    private val cookies = mutableListOf<Cookie>()

    @Synchronized
    fun replaceAll(stored: List<StoredPortalCookie>) {
        cookies.clear()
        cookies.addAll(stored.mapNotNull(::toCookie))
    }

    @Synchronized
    fun snapshot(): List<StoredPortalCookie> {
        val now = System.currentTimeMillis()
        cookies.removeAll { it.expiresAt <= now }
        return cookies.map(::toStored)
    }

    @Synchronized
    fun clear() {
        cookies.clear()
    }

    @Synchronized
    fun valueFor(url: HttpUrl, name: String): String? =
        cookies.asSequence()
            .filter { it.name == name && it.matches(url) }
            .sortedByDescending { it.path.length }
            .firstOrNull()
            ?.value

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val now = System.currentTimeMillis()
        this.cookies.removeAll { it.expiresAt <= now }
        for (cookie in cookies) {
            val index = this.cookies.indexOfFirst {
                it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path
            }
            if (index >= 0) this.cookies[index] = cookie else this.cookies += cookie
        }
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        cookies.removeAll { it.expiresAt <= now }
        return cookies.filter { it.matches(url) }
    }

    private fun toCookie(value: StoredPortalCookie): Cookie? = runCatching {
        val builder = Cookie.Builder()
            .name(value.name)
            .value(value.value)
            .path(value.path.ifBlank { "/" })
            .apply {
                if (value.hostOnly) hostOnlyDomain(value.domain)
                else domain(value.domain)
            }
        if (value.secure) builder.secure()
        if (value.httpOnly) builder.httpOnly()
        if (value.expiresAt != Long.MAX_VALUE) builder.expiresAt(value.expiresAt)
        builder.build()
    }.getOrNull()

    private fun toStored(cookie: Cookie): StoredPortalCookie = StoredPortalCookie(
        name = cookie.name,
        value = cookie.value,
        domain = cookie.domain,
        path = cookie.path,
        expiresAt = cookie.expiresAt,
        secure = cookie.secure,
        httpOnly = cookie.httpOnly,
        hostOnly = cookie.hostOnly,
    )
}
