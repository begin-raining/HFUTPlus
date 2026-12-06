package com.hfutplus.companion.feature.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hfutplus.companion.core.model.AssistantContext
import com.hfutplus.companion.core.model.AssistantGateway
import com.hfutplus.companion.data.assistant.AssistantContextBuilder
import com.hfutplus.companion.data.assistant.AssistantKeyStore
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
)

data class AssistantUiState(
    val messages: List<AssistantMessage> = emptyList(),
    val isLoading: Boolean = false,
    val modelConfigured: Boolean = false,
    val modelEnabled: Boolean = false,
    val contextSummary: String = "",
    val contextPreview: String = "",
    val error: String? = null,
) {
    val isModelReady: Boolean get() = modelConfigured && modelEnabled
}

class AssistantViewModel(
    private val gateway: AssistantGateway,
    private val contextBuilder: AssistantContextBuilder,
    private val keyStore: AssistantKeyStore,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(
        AssistantUiState(modelConfigured = keyStore.hasKey()),
    )
    val state: StateFlow<AssistantUiState> = _state.asStateFlow()
    private var nextId = 1L

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _state.update {
                    it.copy(
                        modelConfigured = keyStore.hasKey(),
                        modelEnabled = settings.assistantEnabled,
                    )
                }
            }
        }
        refreshContext()
    }

    fun refreshModelStatus() {
        _state.update { it.copy(modelConfigured = keyStore.hasKey()) }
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
            val useModel = settings.assistantEnabled && keyStore.hasKey()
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
            _state.update {
                it.copy(
                    messages = it.messages + AssistantMessage(
                        id = nextId++,
                        role = AssistantRole.ASSISTANT,
                        content = reply,
                        isLocal = result == null || result.isFailure,
                    ),
                    isLoading = false,
                    error = result?.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun clearChat() {
        _state.update { it.copy(messages = emptyList(), error = null) }
    }

    companion object {
        fun factory(
            gateway: AssistantGateway,
            contextBuilder: AssistantContextBuilder,
            keyStore: AssistantKeyStore,
            settingsRepository: SettingsRepository,
        ) = viewModelFactory {
            initializer {
                AssistantViewModel(gateway, contextBuilder, keyStore, settingsRepository)
            }
        }
    }
}
