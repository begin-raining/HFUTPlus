package com.hfutplus.companion.data.assistant

import com.hfutplus.companion.core.model.AssistantContext
import com.hfutplus.companion.core.model.AssistantGateway
import com.hfutplus.companion.core.model.AssistantReply
import com.hfutplus.companion.data.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

class AssistantApiException(message: String) : Exception(message)

/**
 * OpenAI 兼容的聊天接口。默认 DeepSeek，但 Base URL/模型都可改。
 * 第一版不流式输出，避免在移动网络下拆分 SSE 带来的复杂度。
 */
class OpenAiCompatibleAssistantGateway(
    private val settingsRepository: SettingsRepository,
    private val keyStore: AssistantKeyStore,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build(),
) : AssistantGateway {
    override val isConfigured: Boolean
        get() = keyStore.hasKey()

    override suspend fun chat(message: String, context: AssistantContext): Result<AssistantReply> =
        withContext(Dispatchers.IO) {
            runCatching {
                val key = keyStore.loadKey()
                    ?: throw AssistantApiException("还没有配置模型 API Key")
                val settings = settingsRepository.settings.first()
                val base = settings.assistantBaseUrl.trim().trimEnd('/')
                val endpoint = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
                val payload = buildJsonObject {
                    put("model", settings.assistantModel)
                    put("temperature", 0.3)
                    put("max_tokens", 900)
                    putJsonArray("messages") {
                        addJsonObject {
                            put("role", "system")
                            put("content", SYSTEM_PROMPT)
                        }
                        addJsonObject {
                            put("role", "user")
                            put("content", buildUserPrompt(message, context))
                        }
                    }
                }
                val request = Request.Builder()
                    .url(endpoint)
                    .header("Authorization", "Bearer $key")
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "HFUTPlus/0.5 Android")
                    .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw AssistantApiException(httpMessage(response.code, body))
                    }
                    val root = runCatching { parser.parseToJsonElement(body).jsonObject }
                        .getOrElse { throw AssistantApiException("模型响应不是合法 JSON") }
                    val content = root["choices"]?.jsonArray?.firstOrNull()
                        ?.jsonObject?.get("message")?.jsonObject
                        ?.get("content")?.jsonPrimitive?.content
                        ?.trim()
                    if (content.isNullOrBlank()) {
                        throw AssistantApiException("模型没有返回内容")
                    }
                    AssistantReply(content)
                }
            }
        }

    private fun buildUserPrompt(message: String, context: AssistantContext): String = buildString {
        appendLine("用户问题：$message")
        appendLine()
        appendLine("【当前上下文】")
        val localNow = context.now.atZone(ZoneId.systemDefault())
        val weekday = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")[
            localNow.dayOfWeek.value - 1
        ]
        appendLine(
            "现在：${localNow.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.CHINA))} " +
                "$weekday（Asia/Shanghai），${context.semesterName} 第 ${context.week} 周",
        )
        if (context.courses.isNotEmpty()) {
            appendLine("本周课程：")
            context.courses.take(40).forEach { session ->
                appendLine(
                    "周${session.dayOfWeek} 第${session.startPeriod}-${session.endPeriod}节 " +
                        "${session.courseName} ${session.room} ${session.teacher}",
                )
            }
        }
        if (context.todos.isNotEmpty()) {
            appendLine("未完成待办：")
            context.todos.take(20).forEach { todo ->
                appendLine(
                    "- [${todo.priority.label}] ${todo.title}" +
                        (todo.dueDate?.let { "，截止 $it" } ?: ""),
                )
            }
        }
        context.campusCardBalance?.let { appendLine("校园卡余额：$it 元") }
        context.electricity?.let {
            appendLine("电费：${it.balance} 度，提醒阈值 ${it.threshold} 度")
        }
        context.water?.let {
            appendLine("水控余额：${it.balance} 元，提醒阈值 ${it.threshold} 元")
        }
        context.weather?.let {
            appendLine(
                "天气：${it.description} ${it.temperatureC}°C，降雨概率 ${it.rainProbability}%",
            )
        }
        appendLine()
        appendLine("请用简洁中文回答；只给建议，不要声称已经修改任何数据。")
    }

    private fun httpMessage(code: Int, body: String): String = when (code) {
        401, 403 -> "API Key 无效或没有权限"
        402 -> "模型账户余额不足"
        429 -> "请求过于频繁，请稍后再试"
        else -> "模型服务错误（HTTP $code）${body.take(120)}"
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        val parser = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

        const val SYSTEM_PROMPT =
            "你是 HFUT+ 私人校园管家。你了解用户的课表、待办、校园卡、电费/水控和天气。" +
                "回答要短、具体、可执行；优先给今天/本周的安排建议。" +
                "你不能直接修改任何本地数据，也不能编造余额、课程或天气；" +
                "如果上下文没有信息，就明确说不知道。"
    }
}
