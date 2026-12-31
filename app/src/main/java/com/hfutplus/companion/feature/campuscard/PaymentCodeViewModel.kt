package com.hfutplus.companion.feature.campuscard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hfutplus.companion.data.campuscard.CampusCardApiException
import com.hfutplus.companion.data.campuscard.CampusCardAuthException
import com.hfutplus.companion.data.campuscard.CampusCardRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PaymentCodeUiState(
    val isLoading: Boolean = true,
    val code: String? = null,
    val secondsRemaining: Int = ROTATE_SECONDS,
    val error: String? = null,
) {
    /** 避免任何调试输出或崩溃报告里意外带出付款码明文。 */
    override fun toString(): String =
        "PaymentCodeUiState(isLoading=$isLoading, hasCode=${code != null}, " +
            "secondsRemaining=$secondsRemaining, hasError=${error != null})"
}

/**
 * 付款码只活在当前页面的内存状态里。
 *
 * - 服务端一批下发多个码，页面每 60 秒切换下一个，发完自动重新获取；
 * - 页面暂停/离开时停止轮换并清空当前码；
 * - 不写数据库、不写偏好设置，也不打印日志。
 */
class PaymentCodeViewModel(
    private val repository: CampusCardRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(PaymentCodeUiState())
    val state: StateFlow<PaymentCodeUiState> = _state.asStateFlow()
    private var loopJob: Job? = null

    fun start() {
        if (loopJob?.isActive == true) return
        launchLoop()
    }

    fun refresh() {
        launchLoop()
    }

    fun stop() {
        loopJob?.cancel()
        loopJob = null
        _state.value = PaymentCodeUiState(isLoading = false)
    }

    private fun launchLoop() {
        loopJob?.cancel()
        loopJob = viewModelScope.launch {
            while (currentCoroutineContext().isActive) {
                _state.value = PaymentCodeUiState(isLoading = true)
                val batch = repository.fetchPaymentCodes().getOrElse { error ->
                    if (currentCoroutineContext().isActive) {
                        _state.value = PaymentCodeUiState(
                            isLoading = false,
                            error = error.userMessage(),
                        )
                    }
                    return@launch
                }
                if (!currentCoroutineContext().isActive) return@launch
                for (code in batch.codes) {
                    if (!currentCoroutineContext().isActive) return@launch
                    _state.value = PaymentCodeUiState(
                        isLoading = false,
                        code = code,
                        secondsRemaining = ROTATE_SECONDS,
                    )
                    repeat(ROTATE_SECONDS) {
                        delay(1_000)
                        if (!currentCoroutineContext().isActive) return@launch
                        _state.update { current ->
                            current.copy(secondsRemaining = (current.secondsRemaining - 1).coerceAtLeast(0))
                        }
                    }
                }
            }
        }
    }

    private fun Throwable.userMessage(): String = when (this) {
        is CampusCardAuthException -> "登录已失效，请回到“我的”重新连接慧新易校"
        is CampusCardApiException -> message ?: "获取付款码失败"
        else -> if (message.isNullOrBlank()) "获取付款码失败，请检查网络后重试"
        else "获取付款码失败：$message"
    }

    companion object {
        fun factory(repository: CampusCardRepository) = viewModelFactory {
            initializer { PaymentCodeViewModel(repository) }
        }
    }
}

const val ROTATE_SECONDS = 60
