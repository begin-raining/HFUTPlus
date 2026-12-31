package com.hfutplus.companion.data.yun

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class YunRouteTask(
    val recordMileage: Double,
    val recodePace: Double,
    val recodeCadence: Int,
    val recodeDislikes: Int,
    val duration: Int,
    val points: List<JSONObject>,
    val manageList: List<JSONObject>,
)

object YunTaskLoader {
    fun load(context: Context, assetName: String = "yun/tasklist_1.json"): YunRouteTask {
        val text = context.assets.open(assetName).bufferedReader(Charsets.UTF_8).use { it.readText() }
        return loadFromText(text)
    }

    fun loadFromText(text: String): YunRouteTask {
        val root = JSONObject(text)
        val data = root.optJSONObject("data") ?: throw YunApiException("路线文件缺少 data")
        val points = data.optJSONArray("pointsList").toObjectList()
        val manage = data.optJSONArray("manageList").toObjectList()
        if (points.isEmpty()) throw YunApiException("路线文件没有 pointsList")
        return YunRouteTask(
            recordMileage = data.optDoubleFlexible("recordMileage"),
            recodePace = data.optDoubleFlexible("recodePace"),
            recodeCadence = data.optIntFlexible("recodeCadence", 180),
            recodeDislikes = data.optIntFlexible("recodeDislikes", 0),
            duration = data.optIntFlexible("duration", 0),
            points = points,
            manageList = manage,
        )
    }
}

fun JSONArray?.toObjectList(): List<JSONObject> {
    if (this == null) return emptyList()
    return buildList {
        for (index in 0 until length()) {
            optJSONObject(index)?.let(::add)
        }
    }
}

fun JSONObject.optDoubleFlexible(name: String, fallback: Double = 0.0): Double {
    val value = opt(name) ?: return fallback
    return when (value) {
        is Number -> value.toDouble()
        is String -> value.toDoubleOrNull() ?: fallback
        else -> fallback
    }
}

fun JSONObject.optIntFlexible(name: String, fallback: Int = 0): Int {
    val value = opt(name) ?: return fallback
    return when (value) {
        is Number -> value.toInt()
        is String -> value.toDoubleOrNull()?.toInt() ?: fallback
        else -> fallback
    }
}

fun JSONObject.optStringFlexible(name: String, fallback: String = ""): String {
    val value = opt(name) ?: return fallback
    return value.toString()
}

fun JSONObject.optIntOrNull(name: String): Int? {
    val value = opt(name) ?: return null
    return when (value) {
        is Number -> value.toInt()
        is String -> value.toDoubleOrNull()?.toInt()
        else -> null
    }
}

fun JSONObject.optDoubleOrNull(name: String): Double? {
    val value = opt(name) ?: return null
    return when (value) {
        is Number -> value.toDouble()
        is String -> value.toDoubleOrNull()
        else -> null
    }
}
