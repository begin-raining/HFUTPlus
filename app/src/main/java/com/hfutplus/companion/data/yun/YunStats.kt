package com.hfutplus.companion.data.yun

import org.json.JSONObject

/** 云运动首页“运动次数 / 任务次数 / 有效次数”的汇总。 */
data class YunMovementStats(
    val runCount: Int? = null,
    val targetCount: Int? = null,
    val validCount: Int? = null,
    val totalMileageKm: Double? = null,
    val todayMileageKm: Double? = null,
    val termLabel: String? = null,
    val partialError: String? = null,
)

data class YunHomeStats(
    val validCount: Int?,
    val targetCount: Int?,
    val totalMileageKm: Double?,
    val todayMileageKm: Double?,
)

data class YunTermSummary(
    val runCount: Int?,
    val totalMileageKm: Double?,
)

/**
 * getHomeRunInfo 的 data。任务次数在不同学校/版本里可能放在 data 或 cralist[0]，
 * 这里两处都兼容；字段缺失返回 null，不用 0 假装有数据。
 */
fun parseYunHomeStats(data: JSONObject): YunHomeStats {
    val task = data.optJSONArray("cralist")?.optJSONObject(0)
    return YunHomeStats(
        validCount = data.optIntOrNull("qualifiedCount")
            ?: task?.optIntOrNull("qualifiedCount"),
        targetCount = data.optIntOrNull("raTargetNum")
            ?: task?.optIntOrNull("raTargetNum"),
        totalMileageKm = data.optDoubleOrNull("totalMileage")
            ?: data.optDoubleOrNull("totalMileageNum"),
        todayMileageKm = data.optDoubleOrNull("distance")
            ?: data.optDoubleOrNull("dayKm")
            ?: task?.optDoubleOrNull("dayKm"),
    )
}

/** crsReocordInfoList 的 data：当前学期累计次数与公里数。 */
fun parseYunTermSummary(data: JSONObject): YunTermSummary = YunTermSummary(
    runCount = data.optIntOrNull("sumNumber")
        ?: data.optIntOrNull("runCount"),
    totalMileageKm = data.optDoubleOrNull("sumKm")
        ?: data.optDoubleOrNull("totalMileage"),
)
