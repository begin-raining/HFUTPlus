package com.hfutplus.companion.feature.yun

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hfutplus.companion.data.yun.YunAccount
import com.hfutplus.companion.data.yun.YunCrypto
import com.hfutplus.companion.data.yun.YunRepository
import com.hfutplus.companion.data.yun.YunRouteItem
import com.hfutplus.companion.data.yun.YunScheduleScheduler
import com.hfutplus.companion.data.yun.YunSchool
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
    val logs = repository.logs

    private val _accounts = MutableStateFlow(repository.accounts())
    val accounts = _accounts.asStateFlow()

    private val _routes = MutableStateFlow(repository.routes())
    val routes = _routes.asStateFlow()

    private val _running = MutableStateFlow(false)
    val running = _running.asStateFlow()

    private val _verifyingAll = MutableStateFlow(false)
    val verifyingAll = _verifyingAll.asStateFlow()

    private val _message = MutableStateFlow("")
    val message = _message.asStateFlow()

    fun refreshAccounts() {
        _accounts.value = repository.accounts()
    }

    fun refreshRoutes() {
        _routes.value = repository.routes()
    }

    fun activeAccount(settings: YunSettings): YunAccount? =
        repository.activeAccount(settings)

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

    fun selectAccount(settings: YunSettings, account: YunAccount) {
        viewModelScope.launch {
            repository.setActiveAccount(settings, account)
            _message.value = "当前账号：${account.label}"
        }
    }

    fun saveToken(label: String, token: String, deviceId: String, uuid: String) {
        viewModelScope.launch {
            val id = deviceId.trim().ifBlank { YunCrypto.generateDeviceId() }
            val realUuid = uuid.trim().ifBlank { id }
            val account = repository.upsertTokenAccount(
                label = label,
                token = token,
                deviceId = id,
                uuid = realUuid,
            )
            refreshAccounts()
            _message.value = "Token 已保存：${account.label}"
        }
    }

    fun login(label: String, username: String, password: String) {
        if (username.isBlank() || password.isBlank()) {
            _message.value = "请输入学号和密码"
            return
        }
        viewModelScope.launch {
            _running.value = true
            val settings = settings.value
            runCatching { repository.login(settings, label, username, password) }
                .onSuccess {
                    repository.setActiveAccount(settings, it)
                    refreshAccounts()
                    _message.value = "登录成功：${it.label}"
                }
                .onFailure {
                    val raw = it.message ?: it.javaClass.simpleName
                    _message.value = if (
                        raw.contains("Failed to connect", ignoreCase = true) ||
                        raw.contains("timeout", ignoreCase = true) ||
                        raw.contains("ConnectException", ignoreCase = true) ||
                        raw.contains("No route to host", ignoreCase = true) ||
                        raw.contains("EHOSTUNREACH", ignoreCase = true)
                    ) {
                        "登录失败：无法连接学校服务器，请连接校园网/学校 VPN 后重试"
                    } else {
                        "登录失败：$raw"
                    }
                }
            _running.value = false
        }
    }

    fun verify(account: YunAccount) {
        viewModelScope.launch {
            _running.value = true
            val result = repository.verifyAccount(settings.value, account)
            refreshAccounts()
            _message.value = "${result.account.label}：${result.message}"
            _running.value = false
        }
    }

    fun verifyAll() {
        if (_verifyingAll.value) return
        viewModelScope.launch {
            _verifyingAll.value = true
            _running.value = true
            val results = repository.verifyAll(settings.value)
            refreshAccounts()
            val ok = results.count { it.ok }
            _message.value = "验证完成：$ok/${results.size} 个 token 有效"
            _running.value = false
            _verifyingAll.value = false
        }
    }

    fun testConnectivity() {
        viewModelScope.launch {
            _running.value = true
            val result = repository.testConnectivity(settings.value)
            _message.value = result.message
            _running.value = false
        }
    }

    fun runActive() {
        if (_running.value) return
        viewModelScope.launch {
            _running.value = true
            val result = repository.runActive(settings.value) { line ->
                repository.logs.value.let { }
            }
            _message.value = result.fold(
                onSuccess = { "跑步完成：${it.take(200)}" },
                onFailure = { "跑步失败：${it.message ?: it.javaClass.simpleName}" },
            )
            _running.value = false
            refreshAccounts()
        }
    }

    fun runAll() {
        if (_running.value) return
        viewModelScope.launch {
            _running.value = true
            val result = repository.runAll(settings.value) { }
            _message.value = result.fold(
                onSuccess = { it.take(300) },
                onFailure = { "批量跑步失败：${it.message ?: it.javaClass.simpleName}" },
            )
            _running.value = false
            refreshAccounts()
        }
    }

    fun deleteAccount(account: YunAccount) {
        viewModelScope.launch {
            repository.deleteAccount(account)
            refreshAccounts()
            _message.value = "已删除：${account.label}"
        }
    }

    fun clearAccounts() {
        viewModelScope.launch {
            repository.clearAccounts()
            refreshAccounts()
            _message.value = "已清除全部账号"
        }
    }

    fun captureLatestRoute() {
        val account = activeAccount(settings.value) ?: run {
            _message.value = "请先选择账号"
            return
        }
        viewModelScope.launch {
            _running.value = true
            runCatching {
                repository.captureLatestRoute(settings.value, account) { line ->
                    repository.logs.value.let { }
                }
            }.onSuccess {
                refreshRoutes()
                _message.value = "已抓取路线：${it.route.name}"
            }.onFailure {
                _message.value = "抓取失败：${it.message ?: it.javaClass.simpleName}"
            }
            _running.value = false
        }
    }

    fun deleteRoute(route: YunRouteItem) {
        if (route.builtin) {
            _message.value = "内置路线不可删除"
            return
        }
        val ok = repository.deleteRoute(route.id)
        refreshRoutes()
        _message.value = if (ok) "已删除路线：${route.name}" else "删除失败"
    }

    fun selectRoute(settings: YunSettings, route: YunRouteItem) {
        viewModelScope.launch {
            repository.saveSettings(settings.copy(routeId = route.id))
            _message.value = "当前路线：${route.name}"
        }
    }

    fun selectSchool(settings: YunSettings, school: YunSchool) {
        viewModelScope.launch {
            repository.saveSettings(
                settings.copy(
                    host = school.host,
                    schoolName = school.name,
                    schoolId = school.schoolId,
                    loginUrl = school.loginUrl,
                ),
            )
            _message.value = "学校：${school.name}（${school.host}）"
        }
    }

    fun clearLogs() {
        repository.clearLogs()
    }

    companion object {
        fun factory(repository: YunRepository) = viewModelFactory {
            initializer { YunRunViewModel(repository) }
        }
    }
}
