package com.hfutplus.companion.data.campuscard

import android.content.Context
import com.hfutplus.companion.core.model.CampusBill
import com.hfutplus.companion.core.model.CampusCardGateway
import com.hfutplus.companion.core.model.CampusCardSnapshot
import com.hfutplus.companion.core.model.CampusUtilityState
import com.hfutplus.companion.core.model.UtilityKind
import com.hfutplus.companion.core.model.UtilityReading
import com.hfutplus.companion.data.local.BillDao
import com.hfutplus.companion.data.local.BillEntity
import com.hfutplus.companion.data.local.toDomain
import com.hfutplus.companion.data.settings.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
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
    private val billDao: BillDao,
    private val api: CampusCardApi = CampusCardApi(),
    private val notifier: CampusCardNotifier = CampusCardNotifier(context),
) : CampusCardGateway {
    private val store = CampusCardSessionStore(context)
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(
        CampusCardSyncState(isConfigured = store.hasCredentials()),
    )
    private val _utilityState = MutableStateFlow(CampusUtilityState())

    val state: StateFlow<CampusCardSyncState> = _state.asStateFlow()
    val utilityState: StateFlow<CampusUtilityState> = _utilityState.asStateFlow()
    val bills: Flow<List<CampusBill>> = billDao.observeAll().map { rows ->
        rows.map { it.toDomain() }
    }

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
                runCatching { syncBillsInternal(session) }
                runCatching { syncUtilitiesInternal(session) }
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
            runCatching { syncBillsInternal(session) }
            runCatching { syncUtilitiesInternal(session) }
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

    /**
     * 读取一批属于当前已连接校园卡的动态付款码。
     *
     * 不写入数据库或偏好设置；返回值只应交给当前付款码页面，在页面离开或应用退到
     * 后台后由页面状态丢弃。
     */
    suspend fun fetchPaymentCodes(): Result<CampusPaymentCodeBatch> = mutex.withLock {
        val credentials = store.loadCredentials()
            ?: return@withLock Result.failure(CampusCardApiException("还没有连接慧新易校"))
        try {
            Result.success(
                run {
                    var session = currentSession(credentials)
                    try {
                        api.fetchPaymentCodeBatch(session)
                    } catch (auth: CampusCardAuthException) {
                        session = api.login(credentials.username, credentials.password)
                        store.saveSession(session)
                        api.fetchPaymentCodeBatch(session)
                    }
                },
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            Result.failure(error)
        }
    }

    suspend fun rechargeRequest(feeitemId: Int): Result<RechargeRequest> = mutex.withLock {
        val credentials = store.loadCredentials()
            ?: return@withLock Result.failure(CampusCardApiException("还没有连接慧新易校"))
        runCatching {
            api.rechargeRequest(currentSession(credentials), feeitemId)
        }
    }

    suspend fun payUtility(
        kind: UtilityKind,
        amount: Double,
        password: String,
    ): Result<PaymentResult> = mutex.withLock {
        if (amount <= 0) return@withLock Result.failure(CampusCardApiException("充值金额必须大于 0"))
        if (password.isBlank()) return@withLock Result.failure(CampusCardApiException("请输入校园卡支付密码"))
        val credentials = store.loadCredentials()
            ?: return@withLock Result.failure(CampusCardApiException("还没有连接慧新易校"))
        val reading = when (kind) {
            UtilityKind.ELECTRICITY -> _utilityState.value.electricity
            UtilityKind.WATER -> _utilityState.value.water
            UtilityKind.WASHER -> _utilityState.value.washer
        }
        val payload = reading?.rawData
            ?: return@withLock Result.failure(CampusCardApiException("缺少账户信息，请先刷新余额"))
        val feeitemId = when (kind) {
            UtilityKind.ELECTRICITY -> 408
            UtilityKind.WATER -> 448
            UtilityKind.WASHER -> 416
        }
        runCatching {
            val session = currentSession(credentials)
            val result = api.payWithCampusCard(session, feeitemId, amount, payload, password)
            // 支付成功后刷新校园卡与生活缴费余额；失败不影响支付结果回传。
            runCatching {
                val snapshot = api.queryCard(session)
                persist(snapshot)
            }
            runCatching { syncUtilitiesInternal(session) }
            result
        }
    }

    suspend fun refreshBills(): Result<Unit> = mutex.withLock {
        val credentials = store.loadCredentials()
            ?: return@withLock Result.failure(CampusCardApiException("还没有连接慧新易校"))
        runCatching {
            val session = currentSession(credentials)
            syncBillsInternal(session)
        }
    }

    suspend fun refreshUtilities(): Result<Unit> = mutex.withLock {
        val credentials = store.loadCredentials()
            ?: return@withLock Result.failure(CampusCardApiException("还没有连接慧新易校"))
        _utilityState.value = _utilityState.value.copy(isSyncing = true, error = null)
        runCatching {
            val session = currentSession(credentials)
            syncUtilitiesInternal(session)
        }.onFailure { error ->
            _utilityState.value = _utilityState.value.copy(
                isSyncing = false,
                error = error.userMessage(),
            )
        }
    }

    fun disconnect() {
        scope.launch {
            mutex.withLock {
                store.clear()
                billDao.clear()
                _utilityState.value = CampusUtilityState()
                val threshold = settingsRepository.settings.first().campusCardThreshold
                settingsRepository.setCampusCard(null, threshold)
                _state.value = CampusCardSyncState(isConfigured = false)
            }
        }
    }

    private suspend fun currentSession(credentials: CampusCredentials): CampusCardSession {
        var session = store.loadSession()
        if (session == null || session.expiresAtEpochMillis <= System.currentTimeMillis() + 60_000) {
            session = api.login(credentials.username, credentials.password)
            store.saveSession(session)
        }
        return session
    }

    private suspend fun syncBillsInternal(session: CampusCardSession) {
        val now = System.currentTimeMillis()
        val bills = api.fetchBills(session).map { bill ->
            BillEntity(
                orderId = bill.orderId,
                amountCents = bill.amountCents,
                isIncome = bill.isIncome,
                type = bill.type,
                merchant = bill.merchant,
                occurredAt = bill.occurredAt,
                icon = bill.icon,
                cachedAtEpochMillis = now,
            )
        }
        billDao.upsertAll(bills)
    }

    private suspend fun syncUtilitiesInternal(session: CampusCardSession) {
        val settings = settingsRepository.settings.first()
        val electricity = runCatching {
            api.fetchElectricity(
                session = session,
                campus = settings.elecCampus,
                building = settings.elecBuilding,
                room = settings.elecRoom,
                label = settings.elecLabel,
            ).copy(threshold = settings.electricityThreshold)
        }
        val water = runCatching {
            api.fetchWater(session, settings.utilityPhone)
                .copy(threshold = settings.waterThreshold)
        }
        val washer = runCatching {
            api.fetchWasher(session, settings.utilityPhone)
                .copy(threshold = settings.washerThreshold)
        }
        val errors = listOfNotNull(
            electricity.exceptionOrNull()?.userMessage()?.let { "电费：$it" },
            water.exceptionOrNull()?.userMessage()?.let { "浴室：$it" },
            washer.exceptionOrNull()?.userMessage()?.let { "洗衣机：$it" },
        )
        _utilityState.value = CampusUtilityState(
            electricity = electricity.getOrNull(),
            water = water.getOrNull(),
            washer = washer.getOrNull(),
            isSyncing = false,
            error = errors.takeIf { it.isNotEmpty() }?.joinToString("；"),
        )
        electricity.getOrNull()?.let { notifyUtilityIfLow(it) }
        water.getOrNull()?.let { notifyUtilityIfLow(it) }
        washer.getOrNull()?.let { notifyUtilityIfLow(it) }
    }

    private suspend fun notifyUtilityIfLow(reading: UtilityReading) {
        val settings = settingsRepository.settings.first()
        if (!settings.campusNotifyEnabled || !reading.isLow) return
        val today = LocalDate.now().toEpochDay()
        val already = when (reading.kind) {
            UtilityKind.ELECTRICITY -> settings.lastElectricityNotifiedEpochDay
            UtilityKind.WATER -> settings.lastWaterNotifiedEpochDay
            UtilityKind.WASHER -> settings.lastWasherNotifiedEpochDay
        }
        if (already == today) return
        if (!notifier.notifyUtilityLow(reading.kind, reading.balance, reading.threshold)) return
        when (reading.kind) {
            UtilityKind.ELECTRICITY -> settingsRepository.markElectricityNotified(today)
            UtilityKind.WATER -> settingsRepository.markWaterNotified(today)
            UtilityKind.WASHER -> settingsRepository.markWasherNotified(today)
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
