package com.hfutplus.companion.data.assistant

import com.hfutplus.companion.core.model.AssistantContext
import com.hfutplus.companion.core.model.AssistantGateway
import com.hfutplus.companion.core.model.AssistantImage
import com.hfutplus.companion.core.model.AssistantReply
import com.hfutplus.companion.data.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class AssistantApiException(message: String) : Exception(message)

/**
 * OpenAI 兼容聊天接口。主用 DeepSeek，失败时尝试备用 MiMo。
 * 不流式输出；模型返回 reply + actions，写操作和模型提出的页面动作都必须由 UI 确认。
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

    override suspend fun chat(
        message: String,
        context: AssistantContext,
        image: AssistantImage?,
    ): Result<AssistantReply> =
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
                            image = image,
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
                            image = image,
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
        image: AssistantImage?,
    ): AssistantReply {
        val base = baseUrl.trim().trimEnd('/')
        val endpoint = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val payload = AssistantRequestFactory.buildPayload(model, message, context, image)
        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $key")
            .header("Content-Type", "application/json")
            .header("Accept-Encoding", "identity")
            .header("User-Agent", "HFUTPlus/0.22 Android")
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
            return AssistantReplyParser.parse(content).copy(provider = providerLabel(base))
        }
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
    }
}
