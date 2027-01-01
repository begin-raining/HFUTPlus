package com.hfutplus.companion.data.yun

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

class YunApiException(message: String) : Exception(message)

data class YunSession(
    val token: String,
    val deviceId: String,
    val uuid: String,
    val deviceName: String,
    val sysEdition: String,
)

/**
 * 云运动 HTTP 客户端。请求体与 APK 的 YunApi.default_post 保持一致。
 */
class YunApi(
    private val host: String,
    private val loginUrl: String,
    private val appEdition: String,
    private val token: String,
    private val deviceId: String,
    private val deviceName: String,
    private val uuid: String,
    private val sysEdition: String,
    private val schoolId: String = "100",
    private val publicKey: String = YunCrypto.DEFAULT_PUBLIC_KEY_B64,
    private val md5Key: String = YunCrypto.DEFAULT_MD5_KEY,
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun login(username: String, password: String): YunSession {
        val body = JSONObject()
            .put("password", password)
            .put("schoolId", schoolId.ifBlank { "100" })
            .put("userName", username)
            .put("type", "1")
            .toString()
        val raw = defaultPost(
            router = "/login/$loginUrl",
            data = body.toByteArray(Charsets.UTF_8),
            tokenOverride = "",
            userAgent = "okhttp/3.12.0",
        )
        val json = parseJson(raw, "登录")
        if (json.optInt("code", -1) != 200) {
            throw YunApiException(json.optString("msg", "登录失败"))
        }
        val data = json.optJSONObject("data")
            ?: throw YunApiException("登录返回缺少 data")
        val newToken = data.optString("token")
        if (newToken.isBlank()) throw YunApiException("登录返回缺少 token")
        return YunSession(
            token = newToken,
            deviceId = deviceId,
            uuid = uuid,
            deviceName = deviceName,
            sysEdition = sysEdition,
        )
    }

    fun getHomeRunInfo(): JSONObject = parseJson(
        defaultPost("/run/getHomeRunInfo", "".toByteArray(Charsets.UTF_8)),
        "getHomeRunInfo",
    )

    fun getStudentInfo(): JSONObject = parseJson(
        defaultPost("/login/getStudentInfo", "".toByteArray(Charsets.UTF_8)),
        "getStudentInfo",
    )

    fun startRun(raType: String, raId: String, raRunArea: String): JSONObject {
        val body = JSONObject()
            .put("raRunArea", raRunArea)
            .put("raType", raType)
            .put("raId", raId)
            .toString()
        val json = parseJson(
            defaultPost("/run/start", body.toByteArray(Charsets.UTF_8)),
            "run/start",
        )
        if (json.optInt("code", -1) != 200) {
            throw YunApiException(json.optString("msg", "开始跑步失败"))
        }
        return json.optJSONObject("data")
            ?: throw YunApiException("开始跑步返回缺少 data")
    }

    fun sendSplit(payload: JSONObject): String {
        val compressed = YunCrypto.gzip(payload.toString().toByteArray(Charsets.UTF_8))
        return defaultPost("/run/splitPointCheating", compressed)
    }

    fun finishRun(payload: JSONObject): String {
        return defaultPost(
            "/run/finish",
            payload.toString().toByteArray(Charsets.UTF_8),
        )
    }

    /**
     * 历史明细是 gzip(SM4(JSON))，需要拿解密后的原始 bytes，不能先按 UTF-8
     * 解码。普通 API 使用 [defaultPost] 即可。
     */
    fun postBytes(router: String, data: ByteArray): ByteArray {
        return performPost(router, data)
    }

    private fun defaultPost(
        router: String,
        data: ByteArray,
        tokenOverride: String? = null,
        userAgent: String = "okhttp/4.9.1",
    ): String {
        return String(
            performPost(router, data, tokenOverride, userAgent),
            Charsets.UTF_8,
        )
    }

    private fun performPost(
        router: String,
        data: ByteArray,
        tokenOverride: String? = null,
        userAgent: String = "okhttp/4.9.1",
    ): ByteArray {
        val baseHost = host.trim().trimEnd('/')
        if (baseHost.isBlank()) throw YunApiException("学校服务器未配置")
        val utc = System.currentTimeMillis() / 1000L
        val sign = YunCrypto.md5Sign(utc, uuid, "android", md5Key)
        val authToken = tokenOverride ?: token
        if (authToken.isBlank() && !router.startsWith("/login/")) {
            throw YunApiException("没有 token，请先导入或登录")
        }

        val sm4Key = YunCrypto.randomSm4KeyB64()
        val cipherKey = YunCrypto.sm2Encrypt(sm4Key, publicKey)
        val content = YunCrypto.sm4EncryptToBase64(data, sm4Key)
        val body = JSONObject()
            .put("cipherKey", cipherKey)
            .put("content", content)
            .toString()

        val request = Request.Builder()
            .url(baseHost + router)
            .post(body.toRequestBody(jsonMediaType))
            .header("token", authToken)
            .header("isApp", "app")
            .header("deviceId", deviceId)
            .header("deviceName", deviceName)
            .header("version", appEdition)
            .header("platform", "android")
            .header("Content-Type", "application/json; charset=utf-8")
            .header("Connection", "Keep-Alive")
            // 不手动设置 Accept-Encoding：让 OkHttp 在透明 gzip 模式下自动解压响应。
            // 如果手动写 Accept-Encoding: gzip，OkHttp 不会替我们解压，登录等接口就会得到二进制响应。
            .header("User-Agent", userAgent)
            .header("utc", utc.toString())
            .header("uuid", uuid)
            .header("sign", sign)
            .build()

        client.newCall(request).execute().use { response ->
            val rawBytes = response.body?.bytes() ?: ByteArray(0)
            val preview = rawBytes.toString(Charsets.UTF_8).trim().take(300)
            if (!response.isSuccessful) {
                throw YunApiException("HTTP ${response.code}: $preview")
            }
            return decodeResponse(rawBytes, sm4Key)
        }
    }

    private fun decodeResponse(raw: ByteArray, sm4Key: String): ByteArray {
        // 兜底：即使服务端无视 OkHttp 的协商仍然返回了 gzip，也先解开外层压缩。
        val unwrapped = if (
            raw.size > 2 &&
            (raw[0].toInt() and 0xFF) == 0x1F &&
            (raw[1].toInt() and 0xFF) == 0x8B
        ) {
            GZIPInputStream(ByteArrayInputStream(raw)).use { it.readBytes() }
        } else {
            raw
        }
        val text = unwrapped.toString(Charsets.UTF_8).trim()
        if (text.startsWith("{") || text.startsWith("[")) return unwrapped
        if (text.isBlank()) return unwrapped
        return runCatching {
            YunCrypto.sm4DecryptFromBase64(text, sm4Key)
        }.getOrElse {
            throw YunApiException("响应解密失败：${text.take(180)}")
        }
    }

    private fun parseJson(raw: String, label: String): JSONObject {
        val text = raw.trim()
        return runCatching { JSONObject(text) }.getOrElse {
            throw YunApiException("$label 返回非 JSON：${text.take(300)}")
        }
    }
}
