package com.hfutplus.companion.data.campuscard

import android.content.Context
import com.hfutplus.companion.core.model.CampusCardGateway
import com.hfutplus.companion.core.model.CampusCardSnapshot
import com.hfutplus.companion.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

data class CampusCardSyncState(
    val isConfigured: Boolean = false,
    val isSyncing: Boolean = false,
    val lastSyncedAtEpochMillis: Long? = null,
    val error: String? = null,
)

/**
 * 自动读取慧新易校余额：
 * 1. 首次由用户在 App 内输入学号/密码；
 * 2. 用 OAuth password grant 换 token；
 * 3. token 未过期就复用，过期或 401 时用保存的账号密码重新登录；
 * 4. 余额写入 SettingsRepository，课表/小组件/设置页共享同一个值。
 */
class CampusCardRepository(
    context: Context,
    private val settingsRepository: SettingsRepository,
    private val api: CampusCardApi = CampusCardApi(),
    private val notifier: CampusCardNotifier = CampusCardNotifier(context),
) : CampusCardGateway {
    private val store = CampusCardSessionStore(context)
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(
        CampusCardSyncState(isConfigured = store.hasCredentials()),
    )

    val state: StateFlow<CampusCardSyncState> = _state.asStateFlow()

    override val isConfigured: Boolean
        get() = store.hasCredentials()

    override suspend fun fetchSnapshot(): Result<CampusCardSnapshot> = refresh()

    override fun rechargeDeepLink(): String? = null

    suspend fun connect(username: String, password: String): Result<CampusCardSnapshot> =
        mutex.withLock {
            val cleanUsername = username.trim()
            if (cleanUsername.isBlank() || password.isBlank()) {
                return@withLock Result.failure(
                    CampusCardApiException("学号和密码不能为空"),
                )
            }
            _state.value = _state.value.copy(isSyncing = true, error = null)
            runCatching {
                val session = api.login(cleanUsername, password)
                val snapshot = api.queryCard(session)
                store.saveCredentials(CampusCredentials(cleanUsername, password))
                store.saveSession(session)
                persist(snapshot)
                _state.value = CampusCardSyncState(
                    isConfigured = true,
                    isSyncing = false,
                    lastSyncedAtEpochMillis = System.currentTimeMillis(),
                    error = null,
                )
                snapshot
            }.onFailure { error ->
                _state.value = _state.value.copy(
                    isSyncing = false,
                    error = error.userMessage(),
                )
            }
        }

    suspend fun refresh(): Result<CampusCardSnapshot> = mutex.withLock {
        val credentials = store.loadCredentials()
            ?: return@withLock Result.failure(CampusCardApiException("还没有连接慧新易校"))
        _state.value = _state.value.copy(isSyncing = true, error = null)
        runCatching {
            var session = store.loadSession()
            if (session == null || session.expiresAtEpochMillis <= System.currentTimeMillis() + 60_000) {
                session = api.login(credentials.username, credentials.password)
                store.saveSession(session)
            }
            val snapshot = try {
                api.queryCard(session)
            } catch (auth: CampusCardAuthException) {
                // token 被服务端提前失效：重新登录一次再查。
                val fresh = api.login(credentials.username, credentials.password)
                store.saveSession(fresh)
                api.queryCard(fresh)
            }
            persist(snapshot)
            _state.value = CampusCardSyncState(
                isConfigured = true,
                isSyncing = false,
                lastSyncedAtEpochMillis = System.currentTimeMillis(),
                error = null,
            )
            snapshot
        }.onFailure { error ->
            _state.value = _state.value.copy(
                isSyncing = false,
                error = error.userMessage(),
            )
        }
    }

    fun disconnect() {
        scope.launch {
            mutex.withLock {
                store.clear()
                val threshold = settingsRepository.settings.first().campusCardThreshold
                settingsRepository.setCampusCard(null, threshold)
                _state.value = CampusCardSyncState(isConfigured = false)
            }
        }
    }

    private suspend fun persist(snapshot: CampusCardSnapshot) {
        val current = settingsRepository.settings.first()
        val threshold = current.campusCardThreshold
        settingsRepository.setCampusCard(snapshot.balance, threshold)

        val balance = snapshot.balance ?: return
        if (!current.campusNotifyEnabled || balance >= threshold) return
        val today = LocalDate.now().toEpochDay()
        if (current.lastLowBalanceNotifiedEpochDay == today) return
        if (notifier.notifyLowBalance(balance, threshold)) {
            settingsRepository.markLowBalanceNotified(today)
        }
    }

    private fun Throwable.userMessage(): String = when (this) {
        is CampusCardAuthException -> "登录失效：${message ?: "请重新连接"}"
        is CampusCardApiException -> message ?: "校园卡同步失败"
        else -> "校园卡同步失败：${message ?: "网络错误"}"
    }
}
