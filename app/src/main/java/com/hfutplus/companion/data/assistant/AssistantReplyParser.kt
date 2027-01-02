package com.hfutplus.companion.data.assistant

import com.hfutplus.companion.core.model.AssistantAction
import com.hfutplus.companion.core.model.AssistantPage
import com.hfutplus.companion.core.model.AssistantReply
import com.hfutplus.companion.core.model.TodoBucket
import com.hfutplus.companion.core.model.TodoPriority
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate

/** 解析模型返回的 reply + actions。未知动作、非法页面和坏日期一律忽略，不影响文字回答。 */
internal object AssistantReplyParser {
    private val parser = Json { ignoreUnknownKeys = true }

    fun parse(content: String): AssistantReply {
        val cleaned = content
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val json = runCatching { parser.parseToJsonElement(cleaned).jsonObject }.getOrNull()
            ?: return AssistantReply(content)
        val reply = json.string("reply")?.trim()
            ?: json.string("content")?.trim()
            ?: return AssistantReply(content)
        val actions = (json["actions"] as? JsonArray)
            ?.mapNotNull { element ->
                val obj = runCatching { element.jsonObject }.getOrNull() ?: return@mapNotNull null
                parseAction(obj)
            }
            .orEmpty()
        return AssistantReply(reply, actions)
    }

    private fun parseAction(obj: JsonObject): AssistantAction? = when (obj.string("type")) {
        "open_page" -> {
            val page = obj.string("page")?.let(AssistantPage::fromKey) ?: return null
            AssistantAction.OpenPage(page)
        }
        "add_todo" -> {
            val title = obj.string("title")?.trim().orEmpty()
            if (title.isBlank()) {
                null
            } else {
                AssistantAction.AddTodo(
                    title = title,
                    notes = obj.string("notes").orEmpty(),
                    dueDate = obj.string("due")?.let(::parseDate),
                    priority = when (obj.string("priority")?.uppercase()) {
                        "HIGH" -> TodoPriority.HIGH
                        "LOW" -> TodoPriority.LOW
                        else -> TodoPriority.MEDIUM
                    },
                    bucket = when (obj.string("bucket")?.uppercase()) {
                        "INBOX" -> TodoBucket.INBOX
                        else -> TodoBucket.TODO
                    },
                )
            }
        }
        "due_todo" -> AssistantAction.SetTodoDue(
            todoId = obj.string("todo_id")?.toLongOrNull(),
            title = obj.string("title"),
            dueDate = obj.string("due")?.let(::parseDate),
        )
        "complete_todo" -> AssistantAction.CompleteTodo(
            todoId = obj.string("todo_id")?.toLongOrNull(),
            title = obj.string("title"),
        )
        "add_countdown" -> {
            val title = obj.string("title")?.trim().orEmpty()
            val date = obj.string("date")?.let(::parseDate)
            if (title.isBlank() || date == null) null
            else AssistantAction.AddCountdown(title = title, date = date)
        }
        else -> null
    }

    private fun JsonObject.string(key: String): String? =
        runCatching { this[key]?.jsonPrimitive?.content }.getOrNull()

    private fun parseDate(value: String): LocalDate? = runCatching {
        LocalDate.parse(value.take(10))
    }.getOrNull()
}
