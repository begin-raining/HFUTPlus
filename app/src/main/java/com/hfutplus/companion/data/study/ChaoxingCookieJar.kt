package com.hfutplus.companion.data.study

import android.webkit.CookieManager

/**
 * 学习通登录页运行在 App 内 WebView 中。登录后从 CookieManager 收割各域名 Cookie，
 * 后续 OkHttp 只读请求使用同一份会话。日志和界面都不展示 Cookie 值。
 */
class ChaoxingCookieJar {
    fun harvest(): List<StudyCookie> {
        val manager = CookieManager.getInstance()
        return HOSTS.mapNotNull { host ->
            val cookie = runCatching { manager.getCookie(host) }.getOrNull()?.trim()
            if (cookie.isNullOrEmpty()) null else StudyCookie(host = host, cookie = cookie)
        }
    }

    fun looksLoggedIn(cookies: List<StudyCookie>): Boolean =
        cookies.any { entry ->
            namesOf(entry.cookie).any { it == "_uid" || it == "_d" || it == "uf" }
        }

    fun clear() {
        runCatching {
            val manager = CookieManager.getInstance()
            manager.removeAllCookies(null)
            manager.flush()
        }
    }

    private fun namesOf(header: String): List<String> =
        header.split(';').mapNotNull { part ->
            val index = part.indexOf('=')
            if (index <= 0) null else part.substring(0, index).trim()
        }

    companion object {
        val HOSTS = listOf(
            "https://chaoxing.com",
            "https://i.chaoxing.com",
            "https://mooc1.chaoxing.com",
            "https://mooc1-api.chaoxing.com",
            "https://mooc2-ans.chaoxing.com",
            "https://passport2.chaoxing.com",
            "https://passport2-api.chaoxing.com",
            "https://mobilelearn.chaoxing.com",
            "https://notice.chaoxing.com",
        )
        const val LOGIN_URL =
            "https://passport2.chaoxing.com/login?fid=&newversion=true&refer=https%3A%2F%2Fi.chaoxing.com"
    }
}
