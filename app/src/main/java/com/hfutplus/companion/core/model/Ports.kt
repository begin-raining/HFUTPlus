package com.hfutplus.companion.core.model

import java.time.Instant
import java.time.LocalDate

/**
 * 这些接口是后续三个方向的“插座”。MVP 只提供本地实现/空实现，
 * 不让未经验证的学校接口或模型调用污染主业务。
 */

data class CampusUsage(
    val label: String,
    val value: String,
)

data class CampusCardSnapshot(
    val balance: Double?,
    val usages: List<CampusUsage> = emptyList(),
    val updatedAt: Instant? = null,
)

interface CampusCardGateway {
    val isConfigured: Boolean
    suspend fun fetchSnapshot(): Result<CampusCardSnapshot>
    fun rechargeDeepLink(): String?
}

data class LedgerEntry(
    val externalId: String,
    val amount: Double,
    val category: String,
    val note: String,
    val occurredAt: Instant,
)

interface LedgerGateway {
    suspend fun fetchSince(since: Instant): Result<List<LedgerEntry>>
}

data class AssistantContext(
    val courses: List<CourseSession>,
    val todos: List<TodoItem>,
    val campusCardBalance: Double?,
    val electricity: UtilityReading?,
    val water: UtilityReading?,
    val weather: WeatherSnapshot?,
    val semesterName: String,
    val week: Int,
    val now: Instant,
)

sealed interface AssistantAction {
    data class AddTodo(
        val title: String,
        val notes: String = "",
        val dueDate: LocalDate? = null,
        val priority: TodoPriority = TodoPriority.MEDIUM,
        val bucket: TodoBucket = TodoBucket.TODO,
    ) : AssistantAction

    data class SetTodoDue(
        val todoId: Long?,
        val title: String?,
        val dueDate: LocalDate?,
    ) : AssistantAction

    data class CompleteTodo(
        val todoId: Long?,
        val title: String?,
    ) : AssistantAction

    data class AddCountdown(
        val title: String,
        val date: LocalDate,
    ) : AssistantAction

    data class OpenPage(
        val page: AssistantPage,
    ) : AssistantAction
}

class AssistantImage(
    val bytes: ByteArray,
    val mimeType: String = "image/jpeg",
)

data class AssistantReply(
    val content: String,
    val actions: List<AssistantAction> = emptyList(),
    val provider: String = "",
)

interface AssistantGateway {
    val isConfigured: Boolean
    suspend fun chat(
        message: String,
        context: AssistantContext,
        image: AssistantImage? = null,
    ): Result<AssistantReply>
}

data class DshTask(
    val title: String,
    val detail: String,
)

interface DshBridgeGateway {
    val isConfigured: Boolean
    suspend fun submit(task: DshTask): Result<String>
    suspend fun status(taskId: String): Result<String>
}
