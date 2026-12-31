package com.hfutplus.companion.data.yun

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.zip.GZIPInputStream

data class YunTerm(
    val value: String,
    val label: String,
)

data class YunRunSummary(
    val id: String,
    val label: String,
    val mileage: Double,
    val pace: Double,
)

data class YunRouteCaptureResult(
    val route: YunRouteItem,
    val term: YunTerm,
    val run: YunRunSummary,
)

/**
 * 历史记录 → 路线。对应 APK 的 history_fetch_routes：
 * 学期列表 → 记录列表 → crsReocordInfo（gzip + SM4）→ tasklist 文件。
 */
class YunHistoryRepository(
    private val context: Context,
    private val routeStore: YunRouteStore,
    private val logStore: YunLogStore,
) {
    fun listTerms(settings: YunSettings, account: YunAccount): List<YunTerm> {
        val api = api(settings, account)
        val raw = api.postBytes(
            "/run/listXnYearXqByStudentId",
            "".toByteArray(Charsets.UTF_8),
        )
        val json = jsonFromRaw(raw, "学期列表获取失败")
        val array = json.optJSONArray("data") ?: JSONArray()
        return buildList {
            for (i in 0 until array.length()) {
                val term = array.optJSONObject(i) ?: continue
                val value = term.optString("value")
                if (value.isBlank()) continue
                add(
                    YunTerm(
                        value = value,
                        label = term.optString("key", value),
                    ),
                )
            }
        }
    }

    fun listRuns(settings: YunSettings, account: YunAccount, term: YunTerm): List<YunRunSummary> {
        val api = api(settings, account)
        val json = fetchRecordList(api, term)
        val months = json.optJSONObject("data")?.optJSONArray("rank") ?: JSONArray()
        return buildList {
            for (m in 0 until months.length()) {
                val month = months.optJSONObject(m) ?: continue
                val runs = month.optJSONArray("rankList") ?: continue
                for (i in 0 until runs.length()) {
                    val run = runs.optJSONObject(i) ?: continue
                    val id = run.opt("id")?.toString().orEmpty()
                    if (id.isBlank()) continue
                    val mileage = run.optDoubleFlexible("recordMileage")
                    val pace = run.optDoubleFlexible("recodePace")
                    add(
                        YunRunSummary(
                            id = id,
                            label = "${run.optString("runYearMonth", "")} · " +
                                "%.2f km · %.2f min/km".format(mileage, pace),
                            mileage = mileage,
                            pace = pace,
                        ),
                    )
                }
            }
        }
    }

    fun fetchDetail(
        settings: YunSettings,
        account: YunAccount,
        term: YunTerm,
        run: YunRunSummary,
    ): String {
        val api = api(settings, account)
        val body = JSONObject()
            .put("id", run.id)
            .put("tableName", term.value)
            .toString()
        val raw = api.postBytes(
            "/run/crsReocordInfo",
            body.toByteArray(Charsets.UTF_8),
        )
        val decompressed = gunzip(raw)
        val detail = JSONObject(String(decompressed, Charsets.UTF_8))
        if (detail.optInt("code", -1) != 200) {
            throw YunApiException(detail.optString("msg", "历史明细获取失败"))
        }
        val data = detail.optJSONObject("data") ?: JSONObject()
        data.optJSONArray("pointsList")?.let { points ->
            for (i in 0 until points.length()) {
                points.optJSONObject(i)?.remove("ts")
            }
        }
        val filtered = JSONObject()
        FIELDS_TO_KEEP.forEach { key ->
            if (data.has(key)) filtered.put(key, data.get(key))
        }
        detail.put("data", filtered)
        return detail.toString(4)
    }

    fun captureLatest(settings: YunSettings, account: YunAccount): YunRouteCaptureResult {
        val terms = listTerms(settings, account)
        val term = terms.firstOrNull() ?: throw YunApiException("没有可用学期")
        val runs = listRuns(settings, account, term)
        val run = runs.firstOrNull() ?: throw YunApiException("当前学期没有历史跑步记录")
        logStore.append("开始抓取历史路线：${term.label} / ${run.label}")
        val detail = fetchDetail(settings, account, term, run)
        val route = routeStore.saveDetail(detail, "历史_${run.id}")
        logStore.append("历史路线已保存：${route.name}（${route.detail}）")
        return YunRouteCaptureResult(route, term, run)
    }

    /**
     * 云运动首页/官方小程序展示的三项计数：
     * - 运动次数：当前学期历史记录里的 sumNumber；
     * - 任务次数：getHomeRunInfo 的 raTargetNum；
     * - 有效次数：getHomeRunInfo 的 qualifiedCount。
     * 统计字段和学期历史都来自本人账号，写入日志时不包含密码或 Token。
     */
    fun fetchMovementStats(settings: YunSettings, account: YunAccount): YunMovementStats {
        val api = api(settings, account)
        val home = api.getHomeRunInfo()
        if (home.optInt("code", -1) != 200) {
            throw YunApiException(home.optString("msg", "运动统计获取失败"))
        }
        val homeStats = parseYunHomeStats(home.optJSONObject("data") ?: JSONObject())
        var termLabel: String? = null
        var termSummary: YunTermSummary? = null
        var partialError: String? = null
        val termsResult = runCatching { listTerms(settings, account) }
        termsResult.onFailure {
            partialError = friendlyYunError(it.message ?: it.javaClass.simpleName)
        }
        val term = termsResult.getOrNull()?.firstOrNull()
        if (term != null) {
            termLabel = term.label
            val summaryResult = runCatching {
                val list = fetchRecordList(api, term)
                parseYunTermSummary(list.optJSONObject("data") ?: JSONObject())
            }
            summaryResult.onSuccess { termSummary = it }
            summaryResult.onFailure {
                partialError = friendlyYunError(it.message ?: it.javaClass.simpleName)
            }
        } else if (partialError == null) {
            partialError = "没有可用的学期历史记录"
        }
        partialError?.let { logStore.append("运动次数未获取：$it") }
        val stats = YunMovementStats(
            runCount = termSummary?.runCount,
            targetCount = homeStats.targetCount,
            validCount = homeStats.validCount,
            totalMileageKm = homeStats.totalMileageKm ?: termSummary?.totalMileageKm,
            todayMileageKm = homeStats.todayMileageKm,
            termLabel = termLabel,
            partialError = partialError,
        )
        logStore.append(
            "统计：运动 ${stats.runCount ?: "-"} 次 · 任务 ${stats.targetCount ?: "-"} 次 · " +
                "有效 ${stats.validCount ?: "-"} 次",
        )
        return stats
    }

    private fun fetchRecordList(api: YunApi, term: YunTerm): JSONObject {
        val body = JSONObject().put("tableName", term.value).toString()
        val raw = api.postBytes(
            "/run/crsReocordInfoList",
            body.toByteArray(Charsets.UTF_8),
        )
        return jsonFromRaw(raw, "历史记录获取失败")
    }

    /** 有些响应在 SM4 解密后仍是 gzip；如果首字节是 gzip magic，先解压再解析。 */
    private fun jsonFromRaw(raw: ByteArray, errorMessage: String): JSONObject {
        val unwrapped = if (
            raw.size > 2 &&
            (raw[0].toInt() and 0xFF) == 0x1F &&
            (raw[1].toInt() and 0xFF) == 0x8B
        ) {
            gunzip(raw)
        } else {
            raw
        }
        val json = JSONObject(String(unwrapped, Charsets.UTF_8))
        if (json.optInt("code", -1) != 200) {
            throw YunApiException(json.optString("msg", errorMessage))
        }
        return json
    }

    private fun api(settings: YunSettings, account: YunAccount) = YunApi(
        host = settings.host,
        loginUrl = settings.loginUrl,
        appEdition = settings.appEdition,
        token = account.token,
        deviceId = account.deviceId,
        deviceName = settings.deviceName,
        uuid = account.uuid,
        sysEdition = settings.sysEdition,
        schoolId = settings.schoolId,
    )

    private fun gunzip(raw: ByteArray): ByteArray {
        return GZIPInputStream(ByteArrayInputStream(raw)).use { it.readBytes() }
    }

    private companion object {
        val FIELDS_TO_KEEP = listOf(
            "recordMileage",
            "recodePace",
            "recodeCadence",
            "recodeDislikes",
            "duration",
            "pointsList",
            "schoolId",
            "manageList",
        )
    }
}
