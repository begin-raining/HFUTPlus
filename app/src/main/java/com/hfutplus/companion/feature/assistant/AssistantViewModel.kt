package com.hfutplus.companion.feature.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hfutplus.companion.core.model.AssistantAction
import com.hfutplus.companion.core.model.AssistantContext
import com.hfutplus.companion.core.model.AssistantGateway
import com.hfutplus.companion.core.model.TodoItem
import com.hfutplus.companion.data.assistant.AssistantContextBuilder
import com.hfutplus.companion.data.assistant.AssistantKeyStore
import com.hfutplus.companion.data.repository.TodoRepository
import com.hfutplus.companion.data.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AssistantRole { USER, ASSISTANT }

data class AssistantMessage(
    val id: Long,
    val role: AssistantRole,
    val content: String,
    val isLocal: Boolean = false,
    val provider: String = "",
)

data class AssistantUiState(
    val messages: List<AssistantMessage> = emptyList(),
    val isLoading: Boolean = false,
    val modelConfigured: Boolean = false,
    val modelEnabled: Boolean = false,
    val contextSummary: String = "",
    val contextPreview: String = "",
    val pendingActions: List<AssistantAction> = emptyList(),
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
) : ViewModel() {
    private val _state = MutableStateFlow(
        AssistantUiState(modelConfigured = keyStore.hasAnyKey()),
    )
    val state: StateFlow<AssistantUiState> = _state.asStateFlow()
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

    fun send(raw: String) {
        val text = raw.trim()
        if (text.isEmpty() || _state.value.isLoading) return
        _state.update {
            it.copy(
                messages = it.messages + AssistantMessage(nextId++, AssistantRole.USER, text),
                isLoading = true,
                error = null,
            )
        }
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            val useModel = settings.assistantEnabled && keyStore.hasAnyKey()
            val context = if (useModel) contextBuilder.buildForModel() else contextBuilder.build()
            _state.update {
                it.copy(
                    contextSummary = LocalAssistant.summary(context),
                    contextPreview = LocalAssistant.preview(context),
                )
            }
            val result = if (useModel) gateway.chat(text, context) else null
            val reply = when {
                result == null -> LocalAssistant.answer(text, context)
                result.isSuccess -> result.getOrThrow().content
                else -> LocalAssistant.answer(text, context) +
                    "\n\n（模型暂时不可用，已切换本地规则回答）"
            }
            val actions = result?.getOrNull()?.actions.orEmpty()
            _state.update {
                it.copy(
                    messages = it.messages + AssistantMessage(
                        id = nextId++,
                        role = AssistantRole.ASSISTANT,
                        content = reply,
                        isLocal = result == null || result.isFailure,
                        provider = result?.getOrNull()?.provider.orEmpty(),
                    ),
                    pendingActions = actions,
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
            actions.forEach { action ->
                when (action) {
                    is AssistantAction.AddTodo -> {
                        val id = todoRepository.add(
                            TodoItem(
                                id = 0,
                                title = action.title,
                                notes = action.notes,
                                dueDate = action.dueDate,
                                priority = action.priority,
                                isDone = false,
                                createdAtEpochDay = java.time.LocalDate.now().toEpochDay(),
                            ),
                        )
                        if (id > 0) done += "已添加待办：${action.title}"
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
        }
    }

    private fun findTodo(todos: List<TodoItem>, id: Long?, title: String?): TodoItem? =
        todos.firstOrNull { id != null && it.id == id }
            ?: todos.firstOrNull { !title.isNullOrBlank() && it.title == title }

    fun clearChat() {
        _state.update { it.copy(messages = emptyList(), pendingActions = emptyList(), error = null) }
    }

    companion object {
        fun factory(
            gateway: AssistantGateway,
            contextBuilder: AssistantContextBuilder,
            keyStore: AssistantKeyStore,
            settingsRepository: SettingsRepository,
            todoRepository: TodoRepository,
        ) = viewModelFactory {
            initializer {
                AssistantViewModel(
                    gateway,
                    contextBuilder,
                    keyStore,
                    settingsRepository,
                    todoRepository,
                )
            }
        }
    }
}
