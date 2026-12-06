package com.hfutplus.companion.data.campuscard

import com.hfutplus.companion.core.model.CampusCardSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.Instant
import java.util.concurrent.TimeUnit

data class CampusCardSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochMillis: Long,
)

class CampusCardAuthException(message: String) : Exception(message)

class CampusCardApiException(message: String) : Exception(message)

@Serializable
private data class OAuthResponse(
    @SerialName("access_token") val accessToken: String = "",
    @SerialName("refresh_token") val refreshToken: String = "",
    @SerialName("expires_in") val expiresIn: Long = 0,
)

@Serializable
private data class QueryCardResponse(
    val code: Int = 0,
    val success: Boolean = false,
    val data: QueryCardData? = null,
    val msg: String? = null,
)

@Serializable
private data class QueryCardData(
    val card: List<CardDto> = emptyList(),
)

@Serializable
private data class CardDto(
    @SerialName("db_balance") val dbBalance: Long = 0,
    @SerialName("unsettle_amount") val unsettleAmount: Long = 0,
    @SerialName("acc_status") val accStatus: Int = 0,
    @SerialName("cardname") val cardName: String = "",
)

/**
 * 慧新易校的只读客户端。
 *
 * 已通过本人账号验证：
 * - 登录：POST /berserker-auth/oauth/token（form，password grant）
 * - 余额：GET /berserker-app/ykt/tsm/queryCard
 *
 * 该服务目前只提供明文 HTTP，因此网络配置只对 121.251.19.62 放行。
 * 不在日志中打印账号、密码或 token。
 */
class CampusCardApi(
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val client: OkHttpClient = defaultClient(),
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun login(username: String, password: String): CampusCardSession = withContext(Dispatchers.IO) {
        val form = FormBody.Builder()
            .add("username", username)
            .add("password", password)
            .add("grant_type", "password")
            .add("scope", "all")
            .add("loginFrom", "app")
            .add("logintype", "sno")
            .add("device_token", "h5")
            .build()
        val request = Request.Builder()
            .url("$baseUrl/berserker-auth/oauth/token")
            .header("Authorization", BASIC_AUTH)
            .header("User-Agent", USER_AGENT)
            .post(form)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw CampusCardAuthException("登录失败（HTTP ${response.code}）")
            }
            val body = response.body?.string().orEmpty()
            val dto = runCatching { json.decodeFromString<OAuthResponse>(body) }
                .getOrElse { throw CampusCardApiException("登录响应无法解析") }
            if (dto.accessToken.isBlank()) {
                throw CampusCardAuthException("登录失败，未返回会话")
            }
            CampusCardSession(
                accessToken = dto.accessToken,
                refreshToken = dto.refreshToken,
                expiresAtEpochMillis = System.currentTimeMillis() +
                    (dto.expiresIn.coerceAtLeast(60) * 1000),
            )
        }
    }

    suspend fun queryCard(session: CampusCardSession): CampusCardSnapshot = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$baseUrl/berserker-app/ykt/tsm/queryCard?synAccessSource=app")
            .header("synjones-auth", "bearer ${session.accessToken}")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (response.code == 401) {
                throw CampusCardAuthException("校园卡会话已过期")
            }
            if (!response.isSuccessful) {
                throw CampusCardApiException("余额查询失败（HTTP ${response.code}）")
            }
            val body = response.body?.string().orEmpty()
            parseQueryCard(body)
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "http://121.251.19.62"
        private const val USER_AGENT = "HFUTPlus/0.1 Android"
        private const val BASIC_AUTH =
            "Basic bW9iaWxlX3NlcnZpY2VfcGxhdGZvcm06bW9iaWxlX3NlcnZpY2VfcGxhdGZvcm1fc2VjcmV0"

        private val parserJson = Json { ignoreUnknownKeys = true }

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()

        internal fun parseQueryCard(body: String): CampusCardSnapshot {
            val dto = runCatching {
                parserJson.decodeFromString<QueryCardResponse>(body)
            }.getOrElse { throw CampusCardApiException("余额响应无法解析") }
            if (dto.code != 200 || !dto.success) {
                throw CampusCardApiException(dto.msg ?: "余额查询失败（${dto.code}）")
            }
            val card = dto.data?.card?.firstOrNull()
                ?: throw CampusCardApiException("没有找到校园卡")
            val cents = card.dbBalance + card.unsettleAmount
            return CampusCardSnapshot(
                balance = cents / 100.0,
                usages = listOf(
                    com.hfutplus.companion.core.model.CampusUsage(
                        label = "账户余额",
                        value = String.format(java.util.Locale.CHINA, "¥%.2f", cents / 100.0),
                    ),
                ),
                updatedAt = Instant.now(),
            )
        }
    }
}
