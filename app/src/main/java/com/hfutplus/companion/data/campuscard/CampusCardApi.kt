package com.hfutplus.companion.data.campuscard

import com.hfutplus.companion.core.model.CampusBill
import com.hfutplus.companion.core.model.CampusCardSnapshot
import com.hfutplus.companion.core.model.UtilityKind
import com.hfutplus.companion.core.model.UtilityReading
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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

data class RechargeRequest(
    val url: String,
    val headers: Map<String, String>,
)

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

@Serializable
private data class BillResponse(
    val code: Int = 0,
    val success: Boolean = false,
    val data: BillPage? = null,
    val msg: String? = null,
)

@Serializable
private data class BillPage(
    val records: List<BillDto> = emptyList(),
    val total: Int = 0,
    val pages: Int = 0,
)

@Serializable
private data class BillDto(
    val orderId: String = "",
    val tranamt: Long = 0,
    val typeFrom: String = "2",
    val turnoverType: String = "",
    val resume: String = "",
    val jndatetimeStr: String = "",
    val effectdateStr: String = "",
    val icon: String = "",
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

    suspend fun fetchBills(
        session: CampusCardSession,
        pageSize: Int = 50,
        maxPages: Int = 4,
    ): List<CampusBill> = withContext(Dispatchers.IO) {
        val result = mutableListOf<CampusBill>()
        var current = 1
        var pages = 1
        while (current <= pages && current <= maxPages) {
            val request = Request.Builder()
                .url("$baseUrl/berserker-search/search/personal/turnover?size=$pageSize&current=$current")
                .header("synjones-auth", "bearer ${session.accessToken}")
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (response.code == 401) throw CampusCardAuthException("校园卡会话已过期")
                if (!response.isSuccessful) {
                    throw CampusCardApiException("账单查询失败（HTTP ${response.code}）")
                }
                val body = response.body?.string().orEmpty()
                val dto = runCatching { parserJson.decodeFromString<BillResponse>(body) }
                    .getOrElse { throw CampusCardApiException("账单响应无法解析") }
                if (dto.code != 200 || !dto.success) {
                    throw CampusCardApiException(dto.msg ?: "账单查询失败（${dto.code}）")
                }
                val page = dto.data
                if (page == null) {
                    pages = 0
                } else {
                    pages = page.pages.coerceAtLeast(1)
                    result += page.records.mapNotNull { bill ->
                        if (bill.orderId.isBlank()) return@mapNotNull null
                        CampusBill(
                            orderId = bill.orderId,
                            amountCents = bill.tranamt,
                            isIncome = bill.typeFrom == "1",
                            type = bill.turnoverType,
                            merchant = bill.resume,
                            occurredAt = bill.effectdateStr.ifBlank { bill.jndatetimeStr },
                            icon = bill.icon,
                        )
                    }
                    current++
                }
            }
        }
        result
    }

    suspend fun fetchElectricity(session: CampusCardSession): UtilityReading =
        withContext(Dispatchers.IO) {
            val config = getCharge("/feeitem/singleFeeitem?feeitemid=1", session)
            val root = parserJson.parseToJsonElement(config).jsonObject
            val feeitem = root["feeitem"]?.jsonObject
            val scene = root["sceneinfo"]?.jsonPrimitive?.content.orEmpty()
            val impl = feeitem?.get("feeitemImplBean")?.jsonObject
            val implValue = impl?.get("value")?.jsonPrimitive?.content.orEmpty()
            val threshold = Regex("\"electricwarn\"\\s*:\\s*\"([0-9.]+)\"")
                .find(implValue)?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 10.0
            val campus = Regex("campus:([^#;]+)").find(scene)?.groupValues?.getOrNull(1)
                ?: throw CampusCardApiException("缺少校区信息")
            val building = Regex("building:([^#;]+)").find(scene)?.groupValues?.getOrNull(1)
                ?: throw CampusCardApiException("缺少楼栋信息")
            val room = Regex("room:([^#;]+)").find(scene)?.groupValues?.getOrNull(1)
                ?: throw CampusCardApiException("缺少房间信息")
            val body = postCharge(
                path = "/feeitem/getThirdData",
                form = mapOf(
                    "feeitemid" to "1",
                    "type" to "IEC",
                    "level" to "3",
                    "campus" to campus,
                    "building" to building,
                    "room" to room,
                ),
                session = session,
            )
            val map = parserJson.parseToJsonElement(body).jsonObject["map"]?.jsonObject
                ?: throw CampusCardApiException("电费响应缺少 map")
            val balance = map["surplusCharge"]?.jsonPrimitive?.content?.toDoubleOrNull()
                ?: firstNumber(map["showData"]?.jsonObject)
                ?: throw CampusCardApiException("没有找到剩余电量")
            UtilityReading(
                kind = UtilityKind.ELECTRICITY,
                label = "翡翠湖8号楼北楼照明",
                balance = balance,
                threshold = threshold,
                updatedAt = System.currentTimeMillis(),
            )
        }

    suspend fun fetchWater(session: CampusCardSession): UtilityReading =
        withContext(Dispatchers.IO) {
            val config = getCharge("/feeitem/singleFeeitem?feeitemid=222", session)
            val root = parserJson.parseToJsonElement(config).jsonObject
            val scene = root["sceneinfo"]?.jsonPrimitive?.content.orEmpty()
            val phone = Regex("telPhone:([0-9]+)").find(scene)?.groupValues?.getOrNull(1)
                ?: throw CampusCardApiException("缺少水控手机号")
            val body = postCharge(
                path = "/feeitem/getThirdData",
                form = mapOf(
                    "feeitemid" to "222",
                    "type" to "IEC",
                    "level" to "1",
                    "telPhone" to phone,
                ),
                session = session,
            )
            val map = parserJson.parseToJsonElement(body).jsonObject["map"]?.jsonObject
                ?: throw CampusCardApiException("水控响应缺少 map")
            val balanceCents = map["data"]?.jsonObject?.get("accountMoney")?.jsonPrimitive?.content
                ?.toDoubleOrNull()
            val balance = balanceCents?.div(1000.0)
                ?: firstNumber(map["showData"]?.jsonObject)
                ?: throw CampusCardApiException("没有找到水控余额")
            UtilityReading(
                kind = UtilityKind.WATER,
                label = "水控 · 浴池",
                balance = balance,
                threshold = 5.0,
                updatedAt = System.currentTimeMillis(),
            )
        }

    private fun getCharge(path: String, session: CampusCardSession): String {
        val request = Request.Builder()
            .url("$baseUrl/charge$path")
            .header("Authorization", CHARGE_BASIC_AUTH)
            .header("synjones-auth", "bearer ${session.accessToken}")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw CampusCardApiException("缴费查询失败（HTTP ${response.code}）")
            return response.body?.string().orEmpty()
        }
    }

    private fun postCharge(
        path: String,
        form: Map<String, String>,
        session: CampusCardSession,
    ): String {
        val body = FormBody.Builder().apply {
            form.forEach { (key, value) -> add(key, value) }
        }.build()
        val request = Request.Builder()
            .url("$baseUrl/charge$path")
            .header("Authorization", CHARGE_BASIC_AUTH)
            .header("synjones-auth", "bearer ${session.accessToken}")
            .header("User-Agent", USER_AGENT)
            .post(body)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw CampusCardApiException("缴费查询失败（HTTP ${response.code}）")
            return response.body?.string().orEmpty()
        }
    }

    private fun firstNumber(obj: kotlinx.serialization.json.JsonObject?): Double? {
        if (obj == null) return null
        for (value in obj.values) {
            val text = runCatching { value.jsonPrimitive.content }.getOrNull() ?: continue
            val number = text.replace("¥", "").replace("元", "").replace("度", "").trim()
                .toDoubleOrNull()
            if (number != null) return number
        }
        return null
    }

    fun rechargeRequest(session: CampusCardSession, feeitemId: Int): RechargeRequest =
        RechargeRequest(
            url = "$baseUrl/charge/feeitem/toAppitem?feeitemid=$feeitemId",
            headers = mapOf(
                "Authorization" to CHARGE_BASIC_AUTH,
                "synjones-auth" to "bearer ${session.accessToken}",
            ),
        )

    companion object {
        const val DEFAULT_BASE_URL = "http://121.251.19.62"
        private const val USER_AGENT = "HFUTPlus/0.1 Android"
        private const val BASIC_AUTH =
            "Basic bW9iaWxlX3NlcnZpY2VfcGxhdGZvcm06bW9iaWxlX3NlcnZpY2VfcGxhdGZvcm1fc2VjcmV0"
        private const val CHARGE_BASIC_AUTH = "Basic Y2hhcmdlOmNoYXJnZV9zZWNyZXQ="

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
