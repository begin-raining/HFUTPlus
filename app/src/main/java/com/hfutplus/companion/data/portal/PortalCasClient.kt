package com.hfutplus.companion.data.portal

import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException

/**
 * 统一身份认证（CAS）与 EAMS5 的会话建立。
 *
 * 登录页当前使用 AES-ECB 提交密码，密钥放在 LOGIN_FLAVORING Cookie 中；
 * 验证码必须由用户输入。这里不保存密码，只保留 CAS 颁发的会话 Cookie。
 */
class PortalCasClient(
    private val client: OkHttpClient,
    private val cookies: PortalCookieJar,
) {
    private var pendingExecution: String? = null
    private var pendingLoginUrl: HttpUrl? = null

    /** 开始一次新登录：清除旧 Cookie，获取登录页和验证码。 */
    fun startLogin(): PortalCaptcha {
        cookies.clear()
        pendingExecution = null
        pendingLoginUrl = null
        return fetchLoginPageAndCaptcha()
    }

    /** 登录失败后换一张验证码，保留当前 CAS 会话和 execution。 */
    fun refreshCaptcha(): PortalCaptcha = fetchLoginPageAndCaptcha()

    /** 用已抓取的验证码提交登录；成功后已跟随到教务首页。 */
    fun login(username: String, password: String, captcha: String) {
        val loginUrl = pendingLoginUrl
            ?: throw PortalAuthException("验证码已失效，请刷新验证码后重试")
        val execution = pendingExecution
            ?: throw PortalAuthException("验证码已失效，请刷新验证码后重试")
        val key = cookies.valueFor(loginUrl, "LOGIN_FLAVORING")
            ?: throw PortalAuthException("学校登录页缺少加密参数，请刷新验证码后重试")
        val encrypted = runCatching { PortalPasswordCipher.encrypt(password, key) }.getOrElse {
            throw PortalAuthException(it.message ?: "学校登录加密参数异常")
        }
        pendingExecution = null

        checkIdentity(loginUrl, username, encrypted, captcha)

        val form = FormBody.Builder()
            .add("username", username.trim())
            .add("password", encrypted)
            .add("execution", execution)
            .add("_eventId", "submit")
            .add("capcha", captcha.trim())
            .add("dynamicCapcha", "")
            .add("geolocation", "")
            .add("codeRandom", "")
            .build()
        val postUrl = loginUrl.newBuilder()
            .setQueryParameter("service", EAMS_SSO_SERVICE)
            .build()
        val request = Request.Builder()
            .url(postUrl)
            .header("Referer", postUrl.toString())
            .header("Origin", CAS_ORIGIN)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .post(form)
            .build()
        val response = try {
            client.newCall(request).execute()
        } catch (error: IOException) {
            throw PortalNetworkException("连接学校统一身份认证失败，请检查网络后重试")
        }
        response.use { res ->
            val finalUrl = res.request.url
            if (!isEamsHost(finalUrl) || res.code !in 200..299) {
                val body = res.body?.string()
                val message = loginErrorMessage(body) ?: when {
                    res.code == 401 -> "账号、密码或验证码不正确"
                    else -> "统一身份认证登录失败，请重试"
                }
                throw PortalAuthException(message)
            }
            if (looksLikeEamsLogin(res.body?.string().orEmpty())) {
                throw PortalAuthException("统一认证已通过，但教务系统未建立登录态，请重试")
            }
        }
        if (cookies.valueFor("$CAS_ORIGIN/cas/login".toHttpUrl(), "TGC").isNullOrBlank()) {
            throw PortalAuthException("统一身份认证未返回有效会话，请重试")
        }
        // 登录成功后，CAS 页面需要用户再进入教务时一般已由 302 完成；
        // 这里只确认真实跳转成功，不把密码或验证码写进日志。
    }

    /**
     * 使用已保存的会话重新为教务签发一次服务票据。没有有效 TGC 时抛
     * PortalSessionExpiredException，让 UI 回到登录表单。
     */
    fun ensureEamsSession() {
        val casCheckUrl = "$CAS_ORIGIN/cas/login".toHttpUrl()
        if (cookies.valueFor(casCheckUrl, "TGC").isNullOrBlank()) {
            throw PortalSessionExpiredException()
        }
        val ssoUrl = "$CAS_ORIGIN/cas/login".toHttpUrl().newBuilder()
            .addQueryParameter("service", EAMS_SSO_SERVICE)
            .build()
        val request = Request.Builder()
            .url(ssoUrl)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .get()
            .build()
        val response = try {
            client.newCall(request).execute()
        } catch (error: IOException) {
            throw PortalNetworkException("连接学校教务系统失败，请检查网络后重试")
        }
        response.use { res ->
            val finalUrl = res.request.url
            val body = res.body?.string().orEmpty()
            if (isCasHost(finalUrl) || looksLikeEamsLogin(body) || res.code !in 200..299) {
                throw PortalSessionExpiredException()
            }
            if (!isEamsHost(finalUrl)) {
                throw PortalSessionExpiredException()
            }
        }
    }

    /** 当前登录表单是否已经有验证码。 */
    fun hasPendingCaptcha(): Boolean = pendingExecution != null && pendingLoginUrl != null

    /** 丢弃正在进行的登录会话（验证码、execution）但不清已保存的会话。 */
    fun clearPending() {
        pendingExecution = null
        pendingLoginUrl = null
    }

    private fun fetchLoginPageAndCaptcha(): PortalCaptcha {
        val loginUrl = "$CAS_ORIGIN/cas/login".toHttpUrl().newBuilder()
            .addQueryParameter("service", EAMS_SSO_SERVICE)
            .build()
        val pageRequest = Request.Builder()
            .url(loginUrl)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .get()
            .build()
        val page = try {
            client.newCall(pageRequest).execute()
        } catch (error: IOException) {
            throw PortalNetworkException("连接学校统一身份认证失败，请检查网络后重试")
        }
        val loginHtml = page.use { res ->
            if (res.code !in 200..299) {
                throw PortalNetworkException("学校统一身份认证暂时不可用（HTTP ${res.code}）")
            }
            res.body?.string().orEmpty()
        }
        val execution = Regex("""name=["']execution["']\s+value=["']([^"']+)["']""")
            .find(loginHtml)?.groupValues?.get(1)
            ?: throw PortalAuthException("登录页解析失败，请重试")
        pendingExecution = execution
        pendingLoginUrl = loginUrl
        val init = try {
            val initRequest = Request.Builder()
                .url("$CAS_ORIGIN/cas/checkInitParams")
                .header("Accept", "application/json, text/javascript, */*; q=0.01")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Referer", loginUrl.toString())
                .get()
                .build()
            val initResponse = client.newCall(initRequest).execute()
            initResponse.use { res ->
                if (res.code !in 200..299) {
                    throw PortalNetworkException("学校登录参数获取失败（HTTP ${res.code}）")
                }
                JSONObject(res.body?.string().orEmpty())
            }
        } catch (error: PortalNetworkException) {
            throw error
        } catch (error: Exception) {
            throw PortalNetworkException("学校登录参数获取失败，请重试")
        }
        if (init.optBoolean("dynamicVercode", false)) {
            throw PortalAuthException("学校要求手机动态验证码，当前版本暂不支持，请先用浏览器完成认证")
        }
        val timestamp = System.currentTimeMillis()
        val captchaUrl = "$CAS_ORIGIN/cas/vercode?time=$timestamp".toHttpUrl()
        val captchaRequest = Request.Builder()
            .url(captchaUrl)
            .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
            .header("Referer", loginUrl.toString())
            .get()
            .build()
        val captcha = try {
            client.newCall(captchaRequest).execute()
        } catch (error: IOException) {
            throw PortalNetworkException("验证码获取失败，请检查网络后重试")
        }
        captcha.use { res ->
            if (res.code !in 200..299) {
                throw PortalNetworkException("验证码获取失败（HTTP ${res.code}）")
            }
            val bytes = res.body?.bytes() ?: ByteArray(0)
            if (bytes.isEmpty()) {
                throw PortalNetworkException("验证码为空，请重试")
            }
            return PortalCaptcha(image = bytes)
        }
    }

    private fun checkIdentity(
        loginUrl: HttpUrl,
        username: String,
        encryptedPassword: String,
        captcha: String,
    ) {
        val url = "$CAS_ORIGIN/cas/policy/checkUserIdenty".toHttpUrl().newBuilder()
            .addQueryParameter("username", username.trim())
            .addQueryParameter("password", encryptedPassword)
            .addQueryParameter("capcha", captcha.trim())
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json, text/javascript, */*; q=0.01")
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Referer", loginUrl.toString())
            .header("Origin", CAS_ORIGIN)
            .get()
            .build()
        val result = try {
            val response = client.newCall(request).execute()
            response.use { res ->
                val body = res.body?.string().orEmpty()
                if (res.code !in 200..299) {
                    throw PortalAuthException("统一身份认证暂时不可用（HTTP ${res.code}）")
                }
                runCatching { JSONObject(body) }.getOrElse {
                    throw PortalAuthException(
                        loginErrorMessage(body) ?: "统一身份认证返回异常，请重试",
                    )
                }
            }
        } catch (error: PortalAuthException) {
            throw error
        } catch (error: IOException) {
            throw PortalNetworkException("统一身份认证校验失败，请检查网络后重试")
        }
        if (result.optInt("code", 0) != 1) {
            throw PortalAuthException(
                result.optString("msg").ifBlank { "账号、密码或验证码不正确" },
            )
        }
        val data = result.optJSONObject("data")
        if (data != null) {
            // authFlag 只表示“可以/需要进入资料信息采集流程”，单独为 true 时
            // 浏览器仍会正常提交登录；只有手机号或邮箱被标成必填才阻止。
            val needsInfo = data.optBoolean("phoneRequired", false) ||
                data.optBoolean("mailRequired", false)
            if (needsInfo) {
                throw PortalAuthException("统一身份认证要求先补全手机号或邮箱，请先在信息门户完成后再登录")
            }
            val needsPasswordChange = data.optBoolean("updatePwdRequired", false) ||
                data.optBoolean("needUpdatePwd", false) ||
                data.optBoolean("regularUpdatePwdRequired", false) ||
                data.optBoolean("regularUpdatePwd", false)
            if (needsPasswordChange) {
                throw PortalAuthException("统一身份认证要求修改初始或过期密码，请先在学校官网处理后再登录")
            }
        }
    }

    private fun loginErrorMessage(html: String?): String? {
        if (html.isNullOrBlank()) return null
        val withoutScripts = html
            .replace(Regex("(?is)<script.*?</script>"), " ")
            .replace(Regex("(?is)<style.*?</style>"), " ")
        val errorNode = Regex(
            """<(?:\w+)[^>]*\bid=["']errorpassword["'][^>]*>(.*?)</(?:\w+)>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        ).find(withoutScripts)?.groupValues?.get(1)
        val fromNode = errorNode?.let(::htmlText)
        if (!fromNode.isNullOrBlank()) return fromNode.take(120)
        val text = htmlText(withoutScripts)
        return Regex(
            "(用户名或密码错误|验证码错误|账号已冻结[^。\\n<]{0,20}|账号已锁定[^。\\n<]{0,20}|密码错误|登录失败[^。\\n<]{0,20})",
        ).find(text)?.value?.trim()?.take(120)
    }

    private fun htmlText(html: String): String =
        html.replace(Regex("(?is)<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("\\s+"), " ")
            .trim()

    companion object {
        const val CAS_ORIGIN = "https://cas.hfut.edu.cn"
        const val EAMS_ORIGIN = "http://jxglstu.hfut.edu.cn"
        const val EAMS_BASE = "$EAMS_ORIGIN/eams5-student"
        const val EAMS_SSO_SERVICE = "$EAMS_BASE/neusoft-sso/login"

        fun isEamsHost(url: HttpUrl): Boolean =
            url.host.equals("jxglstu.hfut.edu.cn", ignoreCase = true)

        fun isCasHost(url: HttpUrl): Boolean =
            url.host.equals("cas.hfut.edu.cn", ignoreCase = true)

        fun looksLikeEamsLogin(html: String): Boolean =
            html.contains("登入页面") || html.contains("name=\"username\"")
    }
}
