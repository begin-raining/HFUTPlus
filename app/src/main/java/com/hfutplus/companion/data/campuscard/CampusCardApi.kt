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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

data class CampusCardSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochMillis: Long,
)

class CampusCardAuthException(message: String) : Exception(message)

class CampusCardApiException(message: String) : Exception(message)

class CampusPaymentPendingException(
    val orderId: String,
    message: String,
) : Exception(message)

data class RechargeRequest(
    val url: String,
    val headers: Map<String, String>,
)

data class PaymentOrder(
    val orderId: String,
    val payTypeId: String,
)

data class PaymentResult(
    val orderId: String,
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
        val modern = runCatching { loginSnoNew(username, password) }
        if (modern.isSuccess) return@withContext modern.getOrThrow()
        // 兼容旧版 sno：部分账号/旧服务仍可用；新接口成功时不会走到这里。
        val legacy = runCatching { loginLegacy(username, password) }
        legacy.getOrElse {
            throw modern.exceptionOrNull() ?: it
        }
    }

    private fun loginSnoNew(username: String, password: String): CampusCardSession {
        val numeric = password.isNotEmpty() && password.all(Char::isDigit)
        val keyboardType = if (numeric) "Number" else "Standard"
        val keyboardRequest = Request.Builder()
            .url("$baseUrl/berserker-secure/keyboard?type=$keyboardType&order=0")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        val keyboardRoot = client.newCall(keyboardRequest).execute().use { response ->
            if (!response.isSuccessful) throw CampusCardAuthException("登录安全键盘获取失败（HTTP ${response.code}）")
            runCatching { parserJson.parseToJsonElement(response.body?.string().orEmpty()).jsonObject }
                .getOrElse { throw CampusCardApiException("安全键盘响应无法解析") }
        }
        val keyboard = keyboardRoot["data"]?.jsonObject
            ?: throw CampusCardApiException("安全键盘响应缺少 data")
        val encodedPassword = encodeKeyboardPassword(keyboard, password)
        return requestToken(username, encodedPassword, "snoNew")
    }

    private fun loginLegacy(username: String, password: String): CampusCardSession =
        requestToken(username, password, "sno")

    private fun requestToken(
        username: String,
        password: String,
        loginType: String,
    ): CampusCardSession {
        val form = FormBody.Builder()
            .add("username", username)
            .add("password", password)
            .add("grant_type", "password")
            .add("scope", "all")
            .add("loginFrom", "app")
            .add("logintype", loginType)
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
            return CampusCardSession(
                accessToken = dto.accessToken,
                refreshToken = dto.refreshToken,
                expiresAtEpochMillis = System.currentTimeMillis() +
                    (dto.expiresIn.coerceAtLeast(60) * 1000),
            )
        }
    }

    private fun encodeKeyboardPassword(keyboard: JsonObject, password: String): String {
        val number = keyboard["numberKeyboard"]?.jsonPrimitive?.content.orEmpty()
        val lower = keyboard["lowerLetterKeyboard"]?.jsonPrimitive?.content.orEmpty()
        val upper = keyboard["upperLetterKeyboard"]?.jsonPrimitive?.content.orEmpty()
        val symbol = keyboard["symbolKeyboard"]?.jsonPrimitive?.content.orEmpty()
        val uuid = keyboard["uuid"]?.jsonPrimitive?.content
            ?: throw CampusCardApiException("安全键盘缺少 uuid")
        val lowerOrder = "qwertyuiopasdfghjklzxcvbnm"
        val upperOrder = "QWERTYUIOPASDFGHJKLZXCVBNM"
        val symbols = "*\\-[]{} /! ,<>?~&@#.:+|`%'\$;^\"_".replace(" ", "")
        val out = buildString {
            password.forEach { ch ->
                when {
                    ch.isDigit() -> append(number.getOrNull(ch - '0'))
                    ch in lower -> append(lower.getOrNull(lowerOrder.indexOf(ch)))
                    ch in upper -> append(upper.getOrNull(upperOrder.indexOf(ch)))
                    else -> {
                        val index = symbols.indexOf(ch)
                        if (index < 0) throw CampusCardApiException("密码包含安全键盘不支持的字符")
                        append(symbol.getOrNull(index))
                    }
                }
            }
            append("\$1\$").append(uuid)
        }
        if (out.length <= 3) throw CampusCardApiException("安全键盘编码失败")
        return out
    }

    suspend fun queryCard(session: CampusCardSession): CampusCardSnapshot = withContext(Dispatchers.IO) {
        val primary = runCatching {
            getWithBearer(
                "/berserker-app/ykt/tsm/getCampusCards",
                session,
            ).let(::parseQueryCard)
        }
        if (primary.isSuccess) return@withContext primary.getOrThrow()
        // 旧服务/旧账号回退到 queryCard。
        val fallback = runCatching {
            getWithBearer(
                "/berserker-app/ykt/tsm/queryCard?synAccessSource=app",
                session,
            ).let(::parseQueryCard)
        }
        fallback.getOrElse { throw primary.exceptionOrNull() ?: it }
    }

    /**
     * 为本人校园卡获取一批动态付款码。服务端一次返回多个 20 位码，由客户端轮换展示；
     * 这里只读取，不缓存、不打印明文码。
     */
    suspend fun fetchPaymentCodeBatch(session: CampusCardSession): CampusPaymentCodeBatch =
        withContext(Dispatchers.IO) {
            val account = fetchCardAccount(session)
            val encoded = URLEncoder.encode(account, Charsets.UTF_8.name())
            val body = getWithBearer(
                "/berserker-app/ykt/tsm/batchGetBarCodeGet" +
                    "?account=$encoded&payacc=$encoded&paytype=$CAMPUS_PAYMENT_PAYTYPE",
                session,
            )
            parsePaymentCodeBatch(body, System.currentTimeMillis())
        }

    private fun fetchCardAccount(session: CampusCardSession): String {
        val body = getWithBearer("/berserker-app/ykt/tsm/getCampusCards", session)
        val root = runCatching { parserJson.parseToJsonElement(body).jsonObject }
            .getOrElse { throw CampusCardApiException("校园卡账户响应无法解析") }
        val code = root["code"]?.jsonPrimitive?.intOrNull
        val success = root["success"]?.jsonPrimitive?.booleanOrNull
        val message = root["msg"]?.jsonPrimitive?.contentOrNull
        if (code == 401) throw CampusCardAuthException("校园卡会话已过期")
        if (success == false || (code != null && code != 200 && code != 0)) {
            throw CampusCardApiException(message ?: "校园卡账户查询失败（${code ?: "未知错误"}）")
        }
        val data = root["data"] ?: throw CampusCardApiException("校园卡账户响应缺少 data")
        val card = when (data) {
            is JsonArray -> data.firstOrNull()?.jsonObject
            is JsonObject -> data["card"]?.jsonArray?.firstOrNull()?.jsonObject
                ?: data.takeIf { it["account"] != null }
            else -> null
        } ?: throw CampusCardApiException("未找到可用的校园卡账户")
        return card["account"]?.jsonPrimitive?.contentOrNull
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: throw CampusCardApiException("校园卡账户缺少 account")
    }

    private fun getWithBearer(path: String, session: CampusCardSession): String {
        val request = Request.Builder()
            .url("$baseUrl$path")
            .header("synjones-auth", "bearer ${session.accessToken}")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (response.code == 401) throw CampusCardAuthException("校园卡会话已过期")
            if (!response.isSuccessful) throw CampusCardApiException("查询失败（HTTP ${response.code}）")
            return response.body?.string().orEmpty()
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

    suspend fun fetchElectricity(
        session: CampusCardSession,
        campus: String,
        building: String,
        room: String,
        label: String,
    ): UtilityReading = withContext(Dispatchers.IO) {
        val config = getCharge("/feeitem/singleFeeitem?feeitemid=408", session)
        val root = parserJson.parseToJsonElement(config).jsonObject
        val feeitem = root["feeitem"]?.jsonObject
        val impl = feeitem?.get("feeitemImplBean")?.jsonObject
        val implValue = impl?.get("value")?.jsonPrimitive?.content.orEmpty()
        val threshold = Regex("\"electricwarn\"\\s*:\\s*\"([0-9.]+)\"")
            .find(implValue)?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 10.0
        val body = postCharge(
            path = "/feeitem/getThirdData",
            form = mapOf(
                "feeitemid" to "408",
                "type" to "IEC",
                "level" to "3",
                "campus" to campus,
                "building" to building,
                "room" to room,
            ),
            session = session,
        )
        val map = chargeMap(body)
        val balance = map["surplusCharge"]?.jsonPrimitive?.content?.toDoubleOrNull()
            ?: firstNumber(map["showData"]?.jsonObject)
            ?: throw CampusCardApiException("没有找到剩余电量")
        UtilityReading(
            kind = UtilityKind.ELECTRICITY,
            label = label,
            balance = balance,
            threshold = threshold,
            updatedAt = System.currentTimeMillis(),
            rawData = map["data"]?.toString(),
        )
    }

    suspend fun fetchWater(session: CampusCardSession, phone: String): UtilityReading =
        withContext(Dispatchers.IO) {
            if (phone.isBlank()) throw CampusCardApiException("请先设置水控手机号")
            val body = postCharge(
                path = "/feeitem/getThirdData",
                form = mapOf(
                    "feeitemid" to "448",
                    "type" to "IEC",
                    "level" to "0",
                    "telPhone" to phone,
                ),
                session = session,
            )
            val map = chargeMap(body)
            val data = map["data"]?.jsonObject
            val balance = data?.let {
                val money = it["accountMoney"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0
                val given = it["accountGivenMoney"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 0.0
                if (money > 0 || given > 0) (money + given) / 1000.0 else null
            } ?: firstNumber(map["showData"]?.jsonObject)
                ?: throw CampusCardApiException("没有找到浴室余额")
            UtilityReading(
                kind = UtilityKind.WATER,
                label = "浴室热水 · 凯路水控",
                balance = balance,
                threshold = 5.0,
                updatedAt = System.currentTimeMillis(),
                rawData = data?.toString(),
            )
        }

    suspend fun fetchWasher(session: CampusCardSession, phone: String): UtilityReading =
        withContext(Dispatchers.IO) {
            if (phone.isBlank()) throw CampusCardApiException("请先设置洗衣机手机号")
            val body = postCharge(
                path = "/feeitem/getThirdData",
                form = mapOf(
                    "feeitemid" to "416",
                    "type" to "IEC",
                    "level" to "0",
                    "telPhone" to phone,
                ),
                session = session,
            )
            val map = chargeMap(body)
            val data = map["data"]?.jsonObject
            val balance = data?.get("balance")?.jsonPrimitive?.content?.toDoubleOrNull()
                ?: firstNumber(map["showData"]?.jsonObject)
                ?: throw CampusCardApiException("没有找到洗衣机余额")
            UtilityReading(
                kind = UtilityKind.WASHER,
                label = "洗衣机 · 智慧笑联",
                balance = balance,
                threshold = 5.0,
                updatedAt = System.currentTimeMillis(),
                rawData = data?.toString(),
            )
        }

    suspend fun payWithCampusCard(
        session: CampusCardSession,
        feeitemId: Int,
        amount: Double,
        thirdParty: String,
        password: String,
    ): PaymentResult = withContext(Dispatchers.IO) {
        val amountText = if (amount % 1.0 == 0.0) amount.toLong().toString() else amount.toString()
        val step1 = postPayForm(
            form = mapOf(
                "feeitemid" to feeitemId.toString(),
                "tranamt" to amountText,
                "flag" to "choose",
                "paystep" to "0",
                "third_party" to thirdParty,
            ),
            session = session,
        )
        val orderData = step1["data"]?.jsonObject
            ?: throw CampusCardApiException(step1["msg"]?.jsonPrimitive?.content ?: "下单失败")
        val orderId = orderData["orderid"]?.jsonPrimitive?.content
            ?: orderData["orderId"]?.jsonPrimitive?.content
            ?: throw CampusCardApiException("下单失败，未返回订单号")
        val payList = orderData["payList"]?.jsonArray.orEmpty()
        val cardPay = payList.firstOrNull { it.jsonObject["pay_type_code"]?.jsonPrimitive?.content == "CARDTSM" }
            ?: payList.firstOrNull()
            ?: throw CampusCardApiException("未找到校园卡支付方式")
        val payTypeId = cardPay.jsonObject["id"]?.jsonPrimitive?.content
            ?: throw CampusCardApiException("支付方式缺少 id")

        val step2 = postPayForm(
            form = mapOf(
                "paystep" to "2",
                "orderid" to orderId,
                "paytype" to "CARDTSM",
                "paytypeid" to payTypeId,
            ),
            session = session,
        )
        val passwordMap = step2["data"]?.jsonObject?.get("passwordMap")?.jsonObject
            ?: throw CampusCardApiException("获取支付凭据失败")
        val uuid = passwordMap.keys.firstOrNull()
            ?: throw CampusCardApiException("支付凭据为空")
        val passwordKey = passwordMap[uuid]?.jsonPrimitive?.content.orEmpty()
        val encoded = buildString {
            password.forEach { ch ->
                val index = passwordKey.indexOf(ch)
                if (index < 0) throw CampusCardApiException("支付密码与凭据不匹配")
                append(index)
            }
        }
        val step3 = runCatching {
            postPayForm(
                form = mapOf(
                    "paystep" to "2",
                    "orderid" to orderId,
                    "paytype" to "CARDTSM",
                    "paytypeid" to payTypeId,
                    "password" to encoded,
                    "uuid" to uuid,
                    "isWX" to "0",
                ),
                session = session,
            )
        }.getOrElse {
            throw CampusPaymentPendingException(orderId, it.message ?: "支付结果待确认")
        }
        if (step3["success"]?.jsonPrimitive?.booleanOrNull != true) {
            throw CampusCardApiException(step3["msg"]?.jsonPrimitive?.content ?: "支付失败")
        }
        PaymentResult(orderId)
    }

    private fun postPayForm(form: Map<String, String>, session: CampusCardSession): JsonObject {
        // 学校 H5 的 blade-pay 客户端签名：APP_ID + TIMESTAMP + SIGN_TYPE + NONCE，
        // 对除 SIGN/SECRET_KEY 外的字段按 key 排序后拼接，末尾加 SECRET_KEY 再做 SHA256。
        val timestamp = LocalDateTime.now().format(
            DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS", Locale.CHINA),
        )
        val nonce = (1..10).map { NONCE_ALPHABET.random() }.joinToString("")
        val payload = form.toMutableMap().apply {
            put("APP_ID", "56321")
            put("TIMESTAMP", timestamp)
            put("SIGN_TYPE", "SHA256")
            put("NONCE", nonce)
        }
        val raw = payload
            .filterKeys { it != "SIGN" && it != "SECRET_KEY" }
            .filterValues { it.isNotBlank() }
            .toSortedMap()
            .entries
            .joinToString("&") { "${it.key}=${it.value}" } + "&SECRET_KEY=$PAY_SECRET_KEY"
        val signature = MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02X".format(it) }
        payload["SIGN"] = signature
        val body = FormBody.Builder().apply {
            payload.forEach { (key, value) -> add(key, value) }
        }.build()
        val request = Request.Builder()
            .url("$baseUrl/blade-pay/pay")
            .header("Authorization", CHARGE_BASIC_AUTH)
            .header("synjones-auth", "bearer ${session.accessToken}")
            .header("User-Agent", USER_AGENT)
            .post(body)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw CampusCardApiException("支付失败（HTTP ${response.code}）")
            return runCatching {
                parserJson.parseToJsonElement(response.body?.string().orEmpty()).jsonObject
            }.getOrElse { throw CampusCardApiException("支付响应无法解析") }
        }
    }

    private fun chargeMap(body: String): JsonObject = parserJson.parseToJsonElement(body)
        .jsonObject["map"]?.jsonObject ?: throw CampusCardApiException("缴费响应缺少 map")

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
        private const val PAY_SECRET_KEY = "0osTIhce7uPvDKHz6aa67bhCukaKoYl4"
        private const val NONCE_ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789"

        private val parserJson = Json { ignoreUnknownKeys = true }

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()

        internal fun parsePaymentCodeBatch(
            body: String,
            fetchedAtMillis: Long,
        ): CampusPaymentCodeBatch {
            val root = runCatching { parserJson.parseToJsonElement(body).jsonObject }
                .getOrElse { throw CampusCardApiException("付款码响应无法解析") }
            val outerCode = root["code"]?.let { element ->
                runCatching { element.jsonPrimitive.intOrNull }.getOrNull()
            }
            val outerSuccess = root["success"]?.let { element ->
                runCatching { element.jsonPrimitive.booleanOrNull }.getOrNull()
            }
            val outerMessage = root["msg"]?.let { element ->
                runCatching { element.jsonPrimitive.contentOrNull }.getOrNull()
            }
            if (outerCode == 401) throw CampusCardAuthException("校园卡会话已过期")
            if (outerSuccess == false || (outerCode != null && outerCode != 200 && outerCode != 0)) {
                throw CampusCardApiException(
                    outerMessage ?: "付款码获取失败（${outerCode ?: "未知错误"}）",
                )
            }

            val payload = (root["data"] as? JsonObject) ?: root
            val retcode = payload["retcode"]?.let { element ->
                runCatching { element.jsonPrimitive.contentOrNull }.getOrNull()
            }
            val message = listOf("errmsg", "msg", "message")
                .firstNotNullOfOrNull { key ->
                    payload[key]?.let { element ->
                        runCatching { element.jsonPrimitive.contentOrNull }.getOrNull()
                    }
                }
            if (retcode == "401") throw CampusCardAuthException("校园卡会话已过期")
            if (retcode != null && retcode != "0" && retcode != "200") {
                throw CampusCardApiException(message ?: "付款码获取失败（retcode=$retcode）")
            }

            val array = (payload["barcode"] as? JsonArray)
                ?: (payload["barcodes"] as? JsonArray)
            val codes = array.orEmpty().mapNotNull { element ->
                runCatching { element.jsonPrimitive.contentOrNull }
                    .getOrNull()
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            }
            if (codes.isEmpty()) {
                throw CampusCardApiException(message ?: "未获取到动态付款码")
            }
            val expires = payload["expires"]?.let { element ->
                runCatching { element.jsonPrimitive.contentOrNull?.toLongOrNull() }.getOrNull()
            } ?: 0L
            return CampusPaymentCodeBatch(
                codes = codes,
                expiresSeconds = expires.coerceAtLeast(0L),
                fetchedAtMillis = fetchedAtMillis,
            )
        }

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
