package com.hfutplus.companion.feature.yun

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hfutplus.companion.data.yun.YunCrypto
import com.hfutplus.companion.data.yun.YunRepository
import com.hfutplus.companion.data.yun.YunScheduleScheduler
import com.hfutplus.companion.data.yun.YunSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class YunRunViewModel(private val repository: YunRepository) : ViewModel() {
    val settings = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = YunSettings(),
    )

    private val _hasToken = MutableStateFlow(repository.hasToken())
    val hasToken = _hasToken.asStateFlow()

    private val _running = MutableStateFlow(false)
    val running = _running.asStateFlow()

    private val _message = MutableStateFlow("")
    val message = _message.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs = _logs.asStateFlow()

    fun saveSettings(settings: YunSettings) {
        viewModelScope.launch {
            repository.saveSettings(settings)
            _message.value = if (settings.scheduleEnabled) {
                "已保存；下次：${YunScheduleScheduler.describeNext(settings)}"
            } else {
                "已保存；自动跑步未开启"
            }
        }
    }

    fun saveToken(token: String, deviceId: String, uuid: String) {
        viewModelScope.launch {
            val id = deviceId.trim().ifBlank { YunCrypto.generateDeviceId() }
            val realUuid = uuid.trim().ifBlank { id }
            repository.saveToken(token, id, realUuid)
            _hasToken.value = repository.hasToken()
            _message.value = if (_hasToken.value) "Token 已保存" else "Token 为空，未保存"
        }
    }

    fun login(username: String, password: String) {
        if (username.isBlank() || password.isBlank()) {
            _message.value = "请输入学号和密码"
            return
        }
        viewModelScope.launch {
            _running.value = true
            runCatching { repository.login(username, password) }
                .onSuccess {
                    _hasToken.value = true
                    _message.value = "登录成功，已保存 token 与设备信息"
                }
                .onFailure {
                    _message.value = "登录失败：${it.message ?: it.javaClass.simpleName}"
                }
            _running.value = false
        }
    }

    fun testConnection() {
        viewModelScope.launch {
            _running.value = true
            runCatching { repository.testConnection() }
                .onSuccess { _message.value = it }
                .onFailure { _message.value = "连接失败：${it.message ?: it.javaClass.simpleName}" }
            _running.value = false
        }
    }

    fun runNow() {
        if (_running.value) return
        viewModelScope.launch {
            _running.value = true
            _logs.value = emptyList()
            val result = repository.runNow { line ->
                _logs.value = (_logs.value + line).takeLast(80)
            }
            _message.value = result.fold(
                onSuccess = { "跑步完成：${it.take(200)}" },
                onFailure = { "跑步失败：${it.message ?: it.javaClass.simpleName}" },
            )
            _running.value = false
        }
    }

    fun clearCredentials() {
        repository.clear()
        _hasToken.value = false
        _message.value = "已清除云运动凭证"
    }

    companion object {
        fun factory(repository: YunRepository) = viewModelFactory {
            initializer { YunRunViewModel(repository) }
        }
    }
}
