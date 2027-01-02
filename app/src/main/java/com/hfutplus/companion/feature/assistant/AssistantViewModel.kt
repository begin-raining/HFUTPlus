package com.hfutplus.companion.feature.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hfutplus.companion.core.model.AssistantAction
import com.hfutplus.companion.core.model.AssistantGateway
import com.hfutplus.companion.core.model.AssistantImage
import com.hfutplus.companion.core.model.AssistantPage
import com.hfutplus.companion.core.model.TodoBucket
import com.hfutplus.companion.core.model.TodoItem
import com.hfutplus.companion.data.assistant.AssistantContextBuilder
import com.hfutplus.companion.data.assistant.AssistantKeyStore
import com.hfutplus.companion.data.countdown.CountdownStore
import com.hfutplus.companion.data.repository.TodoRepository
import com.hfutplus.companion.data.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class AssistantRole { USER, ASSISTANT }

data class AssistantMessage(
    val id: Long,
    val role: AssistantRole,
    val content: String,
    val isLocal: Boolean = false,
    val provider: String = "",
    val image: AssistantImage? = null,
)

data class AssistantUiState(
    val messages: List<AssistantMessage> = emptyList(),
    val isLoading: Boolean = false,
    val modelConfigured: Boolean = false,
    val modelEnabled: Boolean = false,
    val contextSummary: String = "",
    val contextPreview: String = "",
    val pendingActions: List<AssistantAction> = emptyList(),
    val pendingImage: AssistantImage? = null,
    val error: String? = null,
) {
    val isModelReady: Boolean get() = modelConfigured && modelEnabled
}

class AssistantViewModel(
    private val gateway: AssistantGateway,
    private val contextBuilder: AssistantContextBuilder,
    private val keyStore: AssistantKeyStore,
    private val settingsRepository: SettingsRepository,
    private val todoRepository: TodoRepository,
    private val countdownStore: CountdownStore,
) : ViewModel() {
    private val _state = MutableStateFlow(
        AssistantUiState(modelConfigured = keyStore.hasAnyKey()),
    )
    val state: StateFlow<AssistantUiState> = _state.asStateFlow()

    private val _navigationEvents = MutableSharedFlow<AssistantPage>(extraBufferCapacity = 1)
    val navigationEvents: SharedFlow<AssistantPage> = _navigationEvents.asSharedFlow()

    private var nextId = 1L

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _state.update {
                    it.copy(
                        modelConfigured = keyStore.hasAnyKey(),
                        modelEnabled = settings.assistantEnabled,
                    )
                }
            }
        }
        refreshContext()
    }

    fun refreshModelStatus() {
        _state.update { it.copy(modelConfigured = keyStore.hasAnyKey()) }
    }

    fun refreshContext() {
        viewModelScope.launch {
            val context = contextBuilder.build()
            _state.update {
                it.copy(
                    contextSummary = LocalAssistant.summary(context),
                    contextPreview = LocalAssistant.preview(context),
                )
            }
        }
    }

    fun attachImage(image: AssistantImage) {
        _state.update { it.copy(pendingImage = image, error = null) }
    }

    fun clearPendingImage() {
        _state.update { it.copy(pendingImage = null) }
    }

    fun send(raw: String) {
        val current = _state.value
        val text = raw.trim()
        val image = current.pendingImage
        if ((text.isEmpty() && image == null) || current.isLoading) return

        val localCommand = if (image == null) LocalAssistant.command(text) else null
        _state.update {
            it.copy(
                messages = it.messages + AssistantMessage(
                    id = nextId++,
                    role = AssistantRole.USER,
                    content = text,
                    image = image,
                ),
                pendingImage = null,
                pendingActions = emptyList(),
                isLoading = true,
                error = null,
            )
        }
        viewModelScope.launch {
            if (localCommand != null) {
                _state.update {
                    it.copy(
                        messages = it.messages + AssistantMessage(
                            id = nextId++,
                            role = AssistantRole.ASSISTANT,
                            content = localCommand.reply,
                            isLocal = true,
                            provider = "本地指令",
                        ),
                        pendingActions = localCommand.actions,
                        isLoading = false,
                    )
                }
                localCommand.page?.let { _navigationEvents.tryEmit(it) }
                return@launch
            }

            val settings = settingsRepository.settings.first()
            val useModel = settings.assistantEnabled && keyStore.hasAnyKey()
            val context = if (useModel) contextBuilder.buildForModel() else contextBuilder.build()
            _state.update {
                it.copy(
                    contextSummary = LocalAssistant.summary(context),
                    contextPreview = LocalAssistant.preview(context),
                )
            }
            val requestText = if (text.isEmpty() && image != null) {
                "请识别这张图片中的文字，并帮我整理重点。"
            } else {
                text
            }
            val result = if (useModel) gateway.chat(requestText, context, image) else null
            val replyResult = result?.getOrNull()
            val reply = when {
                result == null -> if (image != null) {
                    "当前未启用云端模型，图片没有发送，也无法识别。请先在“我的 → AI 管家”配置" +
                        "支持图片输入的模型；也可以把图片中的文字贴过来，我继续离线回答。"
                } else {
                    LocalAssistant.answer(text, context)
                }
                result.isFailure -> if (image != null) {
                    "图片识别没有成功：${result.exceptionOrNull()?.message ?: "模型暂时不可用"}。" +
                        "请确认所配置的模型支持 OpenAI 兼容的图片输入后重试，或把图片文字贴过来。"
                } else {
                    LocalAssistant.answer(text, context) +
                        "\n\n（模型暂时不可用，已切换本地规则回答）"
                }
                else -> replyResult?.content.orEmpty()
            }
            _state.update {
                it.copy(
                    messages = it.messages + AssistantMessage(
                        id = nextId++,
                        role = AssistantRole.ASSISTANT,
                        content = reply,
                        isLocal = result == null || result.isFailure,
                        provider = replyResult?.provider.orEmpty(),
                    ),
                    pendingActions = replyResult?.actions.orEmpty(),
                    isLoading = false,
                    error = result?.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun dismissActions() {
        _state.update { it.copy(pendingActions = emptyList()) }
    }

    fun confirmActions() {
        val actions = _state.value.pendingActions
        if (actions.isEmpty()) return
        _state.update { it.copy(pendingActions = emptyList(), isLoading = true) }
        viewModelScope.launch {
            val todos = todoRepository.todos.first()
            val done = mutableListOf<String>()
            var pageToOpen: AssistantPage? = null
            actions.forEach { action ->
                when (action) {
                    is AssistantAction.AddTodo -> {
                        val bucket = action.bucket
                        val id = todoRepository.add(
                            TodoItem(
                                id = 0,
                                title = action.title,
                                notes = action.notes,
                                dueDate = if (bucket == TodoBucket.INBOX) null else action.dueDate,
                                priority = action.priority,
                                isDone = false,
                                createdAtEpochDay = LocalDate.now().toEpochDay(),
                                bucket = bucket,
                            ),
                        )
                        if (id > 0) {
                            done += "已添加到${bucket.label}：${action.title}"
                        }
                    }
                    is AssistantAction.SetTodoDue -> {
                        val target = findTodo(todos, action.todoId, action.title)
                        val due = action.dueDate
                        if (target != null && due != null) {
                            todoRepository.update(target.copy(dueDate = due))
                            done += "已修改截止日期：${target.title} → $due"
                        } else {
                            done += "未找到要修改的待办：${action.title ?: action.todoId}"
                        }
                    }
                    is AssistantAction.CompleteTodo -> {
                        val target = findTodo(todos, action.todoId, action.title)
                        if (target != null) {
                            todoRepository.setDone(target, true)
                            done += "已完成待办：${target.title}"
                        } else {
                            done += "未找到待办：${action.title ?: action.todoId}"
                        }
                    }
                    is AssistantAction.AddCountdown -> {
                        val title = action.title.trim().take(30)
                        val date = action.date.toString()
                        if (title.isBlank()) {
                            done += "未添加倒数日：标题为空"
                        } else if (countdownStore.items.value.any { it.title == title && it.date == date }) {
                            done += "已有相同倒数日：$title（$date）"
                        } else {
                            countdownStore.add(title, action.date, COUNTDOWN_DEFAULT_COLOR, pinned = false)
                            done += "已添加倒数日：$title（$date）"
                        }
                    }
                    is AssistantAction.OpenPage -> {
                        if (pageToOpen == null) pageToOpen = action.page
                        done += "打开页面：${action.page.label}"
                    }
                }
            }
            _state.update {
                it.copy(
                    messages = it.messages + AssistantMessage(
                        id = nextId++,
                        role = AssistantRole.ASSISTANT,
                        content = if (done.isEmpty()) "没有执行任何操作。" else done.joinToString("\n"),
                        provider = "本地操作",
                    ),
                    isLoading = false,
                )
            }
            pageToOpen?.let { _navigationEvents.tryEmit(it) }
        }
    }

    private fun findTodo(todos: List<TodoItem>, id: Long?, title: String?): TodoItem? =
        todos.firstOrNull { id != null && it.id == id }
            ?: todos.firstOrNull { !title.isNullOrBlank() && it.title == title }

    fun clearChat() {
        _state.update {
            it.copy(
                messages = emptyList(),
                pendingActions = emptyList(),
                pendingImage = null,
                error = null,
            )
        }
    }

    companion object {
        private const val COUNTDOWN_DEFAULT_COLOR = "#345DD5"

        fun factory(
            gateway: AssistantGateway,
            contextBuilder: AssistantContextBuilder,
            keyStore: AssistantKeyStore,
            settingsRepository: SettingsRepository,
            todoRepository: TodoRepository,
            countdownStore: CountdownStore,
        ) = viewModelFactory {
            initializer {
                AssistantViewModel(
                    gateway,
                    contextBuilder,
                    keyStore,
                    settingsRepository,
                    todoRepository,
                    countdownStore,
                )
            }
        }
    }
}
