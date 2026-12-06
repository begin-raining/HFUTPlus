package com.hfutplus.companion.data.assistant

import com.hfutplus.companion.core.model.AssistantAction
import com.hfutplus.companion.core.model.AssistantContext
import com.hfutplus.companion.core.model.AssistantGateway
import com.hfutplus.companion.core.model.AssistantReply
import com.hfutplus.companion.core.model.TodoPriority
import com.hfutplus.companion.data.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.addJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

class AssistantApiException(message: String) : Exception(message)

/**
 * OpenAI 兼容聊天接口。主用 DeepSeek，失败时尝试备用 MiMo。
 * 第一版不流式输出；模型返回 reply + actions，写操作必须由 UI 确认。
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
        get() = keyStore.hasAnyKey()

    override suspend fun chat(message: String, context: AssistantContext): Result<AssistantReply> =
        withContext(Dispatchers.IO) {
            runCatching {
                val settings = settingsRepository.settings.first()
                val primaryKey = keyStore.loadKey(AssistantKeyStore.SLOT_PRIMARY)
                val errors = mutableListOf<String>()

                if (primaryKey != null) {
                    val result = runCatching {
                        callProvider(
                            baseUrl = settings.assistantBaseUrl,
                            model = settings.assistantModel,
                            key = primaryKey,
                            message = message,
                            context = context,
                        )
                    }
                    if (result.isSuccess) return@runCatching result.getOrThrow()
                    errors += "主用：${result.exceptionOrNull()?.message}"
                } else {
                    errors += "主用：未配置 Key"
                }

                val fallbackKey = keyStore.loadKey(AssistantKeyStore.SLOT_FALLBACK)
                if (settings.assistantFallbackEnabled && fallbackKey != null) {
                    val result = runCatching {
                        callProvider(
                            baseUrl = settings.assistantFallbackBaseUrl,
                            model = settings.assistantFallbackModel,
                            key = fallbackKey,
                            message = message,
                            context = context,
                        )
                    }
                    if (result.isSuccess) return@runCatching result.getOrThrow()
                    errors += "备用：${result.exceptionOrNull()?.message}"
                } else if (settings.assistantFallbackEnabled) {
                    errors += "备用：未配置 Key"
                }

                throw AssistantApiException(errors.joinToString("；"))
            }
        }

    private fun callProvider(
        baseUrl: String,
        model: String,
        key: String,
        message: String,
        context: AssistantContext,
    ): AssistantReply {
        val base = baseUrl.trim().trimEnd('/')
        val endpoint = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val payload = buildJsonObject {
            put("model", model)
            put("temperature", 0.25)
            put("max_tokens", 1000)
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
            .header("Accept-Encoding", "identity")
            .header("User-Agent", "HFUTPlus/0.6 Android")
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
            return parseReply(content).copy(provider = providerLabel(base))
        }
    }

    private fun parseReply(content: String): AssistantReply {
        val cleaned = content
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val json = runCatching { parser.parseToJsonElement(cleaned).jsonObject }.getOrNull()
            ?: return AssistantReply(content)
        val reply = json["reply"]?.jsonPrimitive?.content?.trim()
            ?: json["content"]?.jsonPrimitive?.content?.trim()
            ?: return AssistantReply(content)
        val actions = json["actions"]?.jsonArray?.mapNotNull { element ->
            val obj = runCatching { element.jsonObject }.getOrNull() ?: return@mapNotNull null
            parseAction(obj)
        }.orEmpty()
        return AssistantReply(reply, actions)
    }

    private fun parseAction(obj: JsonObject): AssistantAction? = when (
        obj["type"]?.jsonPrimitive?.content
    ) {
        "add_todo" -> {
            val title = obj["title"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (title.isBlank()) null else AssistantAction.AddTodo(
                title = title,
                notes = obj["notes"]?.jsonPrimitive?.content.orEmpty(),
                dueDate = obj["due"]?.jsonPrimitive?.content?.let(::parseDate),
                priority = when (obj["priority"]?.jsonPrimitive?.content?.uppercase()) {
                    "HIGH" -> TodoPriority.HIGH
                    "LOW" -> TodoPriority.LOW
                    else -> TodoPriority.MEDIUM
                },
            )
        }
        "due_todo" -> AssistantAction.SetTodoDue(
            todoId = obj["todo_id"]?.jsonPrimitive?.content?.toLongOrNull(),
            title = obj["title"]?.jsonPrimitive?.content,
            dueDate = obj["due"]?.jsonPrimitive?.content?.let(::parseDate),
        )
        "complete_todo" -> AssistantAction.CompleteTodo(
            todoId = obj["todo_id"]?.jsonPrimitive?.content?.toLongOrNull(),
            title = obj["title"]?.jsonPrimitive?.content,
        )
        else -> null
    }

    private fun parseDate(value: String): LocalDate? = runCatching {
        LocalDate.parse(value.take(10))
    }.getOrNull()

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
                        (todo.dueDate?.let { "，截止 $it" } ?: "") +
                        "（id=${todo.id}）",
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
        appendLine("只输出 JSON，不要 Markdown 代码块：")
        appendLine("""{"reply":"给用户的简洁中文回答","actions":[]}""")
        appendLine("如果需要写操作，actions 只能包含：")
        appendLine("""{"type":"add_todo","title":"...","notes":"...","due":"YYYY-MM-DD","priority":"HIGH|MEDIUM|LOW"}""")
        appendLine("""{"type":"due_todo","todo_id":123,"title":"...","due":"YYYY-MM-DD"}""")
        appendLine("""{"type":"complete_todo","todo_id":123,"title":"..."}""")
        appendLine("不要直接声称已经修改数据；写操作要等用户确认。")
    }

    private fun httpMessage(code: Int, body: String): String = when (code) {
        401, 403 -> "Key 无效或没有权限"
        402 -> "账户余额不足"
        429 -> "请求过于频繁"
        else -> "服务错误（HTTP $code）${body.take(100)}"
    }

    private fun providerLabel(baseUrl: String): String = when {
        baseUrl.contains("deepseek", ignoreCase = true) -> "DeepSeek"
        baseUrl.contains("xiaomimimo", ignoreCase = true) -> "小米 MiMo"
        else -> "自定义模型"
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        val parser = Json { ignoreUnknownKeys = true }

        const val SYSTEM_PROMPT =
            "你是 HFUT+ 私人校园管家。你了解用户的课表、待办、校园卡、电费/水控和天气。" +
                "回答要短、具体、可执行；优先给今天/本周的安排建议。" +
                "你不能直接修改任何本地数据，也不能编造余额、课程或天气；" +
                "如果上下文没有信息，就明确说不知道。" +
                "必须输出 JSON：reply 字段给用户看，actions 字段放写操作提案。"
    }
}
