package com.hfutplus.companion.data.yun

import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * 跑步执行器：start -> splitPointCheating（路线模式）-> finish。
 *
 * 字段名与 APK 的 RunActivity.split / finish 保持一致；定时任务默认使用
 * route 模式，直接把内置 tasklist 的 10 点分组上报，避免依赖高德 key。
 */
class YunRunEngine(
    private val settings: YunSettings,
    private val account: YunAccount,
) {
    private val api = YunApi(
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

    suspend fun run(
        task: YunRouteTask?,
        onLog: (String) -> Unit,
    ): String {
        val home = api.getHomeRunInfo()
        if (home.optInt("code", -1) != 200) {
            throw YunApiException(home.optString("msg", "getHomeRunInfo 失败"))
        }
        val cralist = home.optJSONObject("data")?.optJSONArray("cralist")
        val info = cralist?.optJSONObject(0)
            ?: throw YunApiException("当前没有进行中的跑步活动（cralist 为空）")

        val raType = info.optString("raType")
        val raId = info.opt("id")?.toString().orEmpty()
        val raRunArea = info.optString("raRunArea")
        val schoolId = info.opt("schoolId")?.toString().orEmpty()
        val cadenceMin = info.optIntFlexible("raCadenceMin", 160) + 30
        val cadenceMax = info.optIntFlexible("raCadenceMax", 190) - 150
        val strides = 0.8

        onLog("活动：raType=$raType raId=$raId")
        val started = api.startRun(raType, raId, raRunArea)
        val recordId = started.opt("id")?.toString().orEmpty()
        val recordStartTime = started.optString("recordStartTime")
        val userName = started.optString("studentId")
        onLog("任务已创建，记录 id=$recordId")

        if (settings.mode == "quick" || task == null) {
            val mileage = settings.targetMileage.coerceIn(0.5, 20.0)
            val duration = (mileage * settings.pace * 60).roundToInt()
            val payload = finishPayload(
                recordMileage = format(mileage),
                recodeCadence = cadence(cadenceMin, cadenceMax).toString(),
                recodePace = format(settings.pace),
                deviceName = settings.deviceName,
                sysEdition = settings.sysEdition,
                appEdition = settings.appEdition,
                raRunArea = raRunArea,
                recodeDislikes = "0",
                raId = raId,
                raType = raType,
                recordId = recordId,
                duration = duration.toString(),
                recordStartTime = recordStartTime,
                manageList = JSONArray(),
            )
            val result = api.finishRun(payload)
            onLog("快速模式完成：$result")
            return result
        }

        val groups = task.points.chunked(10).map { group ->
            // 服务端按 10 点一组处理；不足 10 点用最后一个点补齐。
            if (group.size in 1..9) group + List(10 - group.size) { group.last() } else group
        }
        groups.forEachIndexed { index, group ->
            if (group.isEmpty()) return@forEachIndexed
            val payload = splitPayload(
                group = group,
                schoolId = schoolId,
                recordId = recordId,
                userName = userName,
                cadenceMin = cadenceMin,
                cadenceMax = cadenceMax,
                strides = strides,
                pace = task.recodePace.takeIf { it > 0 } ?: settings.pace,
            )
            val response = api.sendSplit(payload)
            onLog("点位 ${index + 1}/${groups.size} 上报完成：${response.take(120)}")
            delay(80)
        }

        val payload = finishPayload(
            recordMileage = format(task.recordMileage),
            recodeCadence = task.recodeCadence.toString(),
            recodePace = format(task.recodePace.takeIf { it > 0 } ?: settings.pace),
            deviceName = settings.deviceName,
            sysEdition = settings.sysEdition,
            appEdition = settings.appEdition,
            raRunArea = raRunArea,
            recodeDislikes = task.recodeDislikes.toString(),
            raId = raId,
            raType = raType,
            recordId = recordId,
            duration = task.duration.toString(),
            recordStartTime = recordStartTime,
            manageList = JSONArray(task.manageList),
        )
        val result = api.finishRun(payload)
        onLog("路线模式完成：$result")
        return result
    }

    private fun splitPayload(
        group: List<JSONObject>,
        schoolId: String,
        recordId: String,
        userName: String,
        cadenceMin: Int,
        cadenceMax: Int,
        strides: Double,
        pace: Double,
    ): JSONObject {
        val first = group.first()
        val last = group.last()
        val mileageDelta = last.optDoubleFlexible("runMileage") -
            first.optDoubleFlexible("runMileage")
        val timeDelta = last.optDoubleFlexible("runTime") -
            first.optDoubleFlexible("runTime")
        val cardPointList = JSONArray()
        group.forEach { point ->
            cardPointList.put(
                JSONObject()
                    .put("point", point.optStringFlexible("point"))
                    .put("runStatus", "1")
                    .put("speed", point.optStringFlexible("speed", format(pace)))
                    .put("isFence", "Y")
                    .put("isMock", false)
                    .put("runMileage", point.optDoubleFlexible("runMileage"))
                    .put("runTime", point.optStringFlexible("runTime"))
                    .put("ts", System.currentTimeMillis() / 1000L),
            )
        }
        return JSONObject()
            .put("StepNumber", mileageDelta.toInt() / strides)
            .put("a", 0)
            .put("b", JSONObject.NULL)
            .put("c", JSONObject.NULL)
            .put("mileage", mileageDelta)
            .put("orientationNum", 0)
            .put("runSteps", cadence(cadenceMin, cadenceMax))
            .put("cardPointList", cardPointList)
            .put("simulateNum", 0)
            .put("time", timeDelta)
            .put("crsRunRecordId", recordId)
            .put("speeds", format(pace))
            .put("schoolId", schoolId)
            .put("strides", strides)
            .put("userName", userName)
    }

    private fun finishPayload(
        recordMileage: String,
        recodeCadence: String,
        recodePace: String,
        deviceName: String,
        sysEdition: String,
        appEdition: String,
        raRunArea: String,
        recodeDislikes: String,
        raId: String,
        raType: String,
        recordId: String,
        duration: String,
        recordStartTime: String,
        manageList: JSONArray,
    ): JSONObject = JSONObject()
        .put("recordMileage", recordMileage)
        .put("recodeCadence", recodeCadence)
        .put("recodePace", recodePace)
        .put("deviceName", deviceName)
        .put("sysEdition", sysEdition)
        .put("appEdition", appEdition)
        .put("raIsStartPoint", "Y")
        .put("raIsEndPoint", "Y")
        .put("raRunArea", raRunArea)
        .put("recodeDislikes", recodeDislikes)
        .put("raId", raId)
        .put("raType", raType)
        .put("id", recordId)
        .put("duration", duration)
        .put("recordStartTime", recordStartTime)
        .put("manageList", manageList)
        .put("remake", "1")

    private fun cadence(min: Int, max: Int): Int {
        val low = min.coerceAtLeast(120)
        val high = max.coerceAtLeast(low + 1)
        return Random.nextInt(low, high)
    }

    private fun format(value: Double): String = String.format(Locale.US, "%.2f", value)
}
