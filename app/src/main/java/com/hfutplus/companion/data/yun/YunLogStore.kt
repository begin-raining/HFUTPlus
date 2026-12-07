package com.hfutplus.companion.data.yun

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 运行日志：只保存最近 300 行，不含 token/密码。用普通 SharedPreferences，
 * 因为日志不是敏感数据；账号凭证仍在 Keystore 加密存储。
 */
class YunLogStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _logs = MutableStateFlow(load())
    val logs = _logs.asStateFlow()

    @Synchronized
    fun append(line: String) {
        if (line.isBlank()) return
        val entry = "${time()} ${line.take(500)}"
        val next = (_logs.value + entry).takeLast(MAX_LINES)
        _logs.value = next
        save(next)
    }

    @Synchronized
    fun clear() {
        _logs.value = emptyList()
        prefs.edit().remove(KEY_LOGS).apply()
    }

    private fun load(): List<String> {
        val raw = prefs.getString(KEY_LOGS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val line = obj.optString("line")
                    if (line.isNotBlank()) add(line)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun save(lines: List<String>) {
        val array = JSONArray()
        lines.forEach { array.put(JSONObject().put("line", it)) }
        prefs.edit().putString(KEY_LOGS, array.toString()).apply()
    }

    private fun time(): String =
        SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA).format(Date())

    private companion object {
        const val PREFS_NAME = "yun_logs"
        const val KEY_LOGS = "lines"
        const val MAX_LINES = 300
    }
}
