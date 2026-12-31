package com.hfutplus.companion.data.yun

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.UUID

data class YunVerifyResult(
    val account: YunAccount,
    val status: String,
    val message: String,
) {
    val ok: Boolean get() = status == "ok" || status == "no_activity"
}

/**
 * 云运动业务总入口：多账号、验证、连通性、跑步、历史路线。
 */
class YunRepository(
    private val context: Context,
    private val settingsRepository: YunSettingsRepository,
    private val accountStore: YunAccountStore,
    private val credentialStore: YunCredentialStore,
    val routeStore: YunRouteStore,
    private val logStore: YunLogStore,
) {
    val settings: Flow<YunSettings> = settingsRepository.settings
    val logs = logStore.logs

    init {
        migrateLegacy()
    }

    private fun migrateLegacy() {
        if (accountStore.list().isNotEmpty()) return
        val legacy = credentialStore.loadSession() ?: return
        val account = YunAccount(
            id = UUID.randomUUID().toString(),
            label = legacy.username.ifBlank { "默认账号" },
            token = legacy.token,
            deviceId = legacy.deviceId,
            uuid = legacy.uuid,
            username = legacy.username,
            password = legacy.password,
            status = "unknown",
        )
        accountStore.upsert(account)
        logStore.append("已迁移旧版单账号 token")
    }

    fun accounts(): List<YunAccount> = accountStore.list()

    fun activeAccount(settings: YunSettings): YunAccount? {
        val all = accounts()
        return all.firstOrNull { it.id == settings.activeAccountId }
            ?: all.firstOrNull { it.enabled }
            ?: all.firstOrNull()
    }

    fun hasAccounts(): Boolean = accounts().any { it.hasToken }

    fun hasToken(): Boolean = hasAccounts()

    fun loadCredentials(): YunCredentials? = activeAccount(YunSettings())?.let {
        YunCredentials(it.token, it.deviceId, it.uuid, it.username, it.password)
    }

    suspend fun saveSettings(settings: YunSettings) {
        settingsRepository.save(settings)
        YunScheduleScheduler.schedule(context, settings)
    }

    suspend fun setActiveAccount(settings: YunSettings, account: YunAccount) {
        settingsRepository.save(settings.copy(activeAccountId = account.id))
    }

    suspend fun upsertTokenAccount(
        label: String,
        token: String,
        deviceId: String,
        uuid: String,
        username: String = "",
        password: String = "",
    ): YunAccount {
        val id = deviceId.takeIf { it.isNotBlank() }?.let { "dev:$it" }
            ?: UUID.randomUUID().toString()
        val account = YunAccount(
            id = id,
            label = label.trim().ifBlank { username.ifBlank { "云运动账号" } },
            token = token.trim(),
            deviceId = deviceId.trim().ifBlank { YunCrypto.generateDeviceId() },
            uuid = uuid.trim().ifBlank { deviceId.trim() },
            username = username.trim(),
            password = password,
            status = "unknown",
        )
        val saved = accountStore.upsert(account)
        logStore.append("已保存账号 ${saved.label}")
        return saved
    }

    suspend fun updateAccount(account: YunAccount): YunAccount {
        val saved = accountStore.upsert(account)
        return saved
    }

    suspend fun deleteAccount(account: YunAccount) {
        accountStore.remove(account.id)
        logStore.append("已删除账号 ${account.label}")
    }

    suspend fun clearAccounts() {
        accountStore.clear()
        credentialStore.clear()
        logStore.append("已清除全部云运动账号")
    }

    suspend fun login(
        settings: YunSettings,
        label: String,
        username: String,
        password: String,
    ): YunAccount = withContext(Dispatchers.IO) {
        val current = accounts().firstOrNull { it.label == label || it.username == username }
        val deviceId = current?.deviceId?.takeIf { it.isNotBlank() }
            ?: YunCrypto.generateDeviceId()
        val uuid = current?.uuid?.takeIf { it.isNotBlank() } ?: deviceId
        val api = YunApi(
            host = settings.host,
            loginUrl = settings.loginUrl,
            appEdition = settings.appEdition,
            token = "",
            deviceId = deviceId,
            deviceName = settings.deviceName,
            uuid = uuid,
            sysEdition = settings.sysEdition,
            schoolId = settings.schoolId,
        )
        logStore.append("开始学号登录 ${username.ifBlank { label }}")
        try {
            val session = api.login(username, password)
            val account = YunAccount(
                id = current?.id ?: "user:$username",
                label = label.trim().ifBlank { username },
                token = session.token,
                deviceId = session.deviceId,
                uuid = session.uuid,
                username = username,
                password = password,
                status = "unknown",
            )
            val saved = accountStore.upsert(account)
            logStore.append("登录成功，账号 ${saved.label}")
            saved
        } catch (e: Exception) {
            logStore.append("登录失败：${e.message ?: e.javaClass.simpleName}")
            throw e
        }
    }

    suspend fun verifyAccount(settings: YunSettings, account: YunAccount): YunVerifyResult =
        withContext(Dispatchers.IO) {
            val result = runCatching {
                val home = api(settings, account).getHomeRunInfo()
                if (home.optInt("code", -1) != 200) {
                    YunVerifyResult(
                        account,
                        "invalid",
                        home.optString("msg", "token 无效"),
                    )
                } else {
                    val info = home.optJSONObject("data")
                        ?.optJSONArray("cralist")
                        ?.optJSONObject(0)
                    if (info == null) {
                        YunVerifyResult(
                            account,
                            "no_activity",
                            "token 有效，但当前没有进行中的跑步活动",
                        )
                    } else {
                        YunVerifyResult(
                            account,
                            "ok",
                            "token 有效：${info.optString("raType")} · id=${info.opt("id")}",
                        )
                    }
                }
            }.getOrElse {
                YunVerifyResult(
                    account,
                    "error",
                    friendlyYunError(it.message ?: it.javaClass.simpleName),
                )
            }
            accountStore.updateStatus(account.id, result.status, result.message)
            logStore.append("验证 ${account.label}：${result.message}")
            result
        }

    suspend fun verifyAll(settings: YunSettings): List<YunVerifyResult> =
        withContext(Dispatchers.IO) {
            accounts().map { verifyAccount(settings, it) }
        }

    /**
     * 用已保存的学号/密码重新登录并验证。登录会覆盖该账号当前的 Token，
     * 也可能让官方 App 的当前会话失效；不涉及 Token 导入的账号。
     */
    suspend fun reloginAccount(settings: YunSettings, account: YunAccount): YunVerifyResult =
        withContext(Dispatchers.IO) {
            if (account.username.isBlank() || account.password.isBlank()) {
                throw YunApiException("${account.label} 没有保存学号/密码，无法重登")
            }
            logStore.append("开始重登 ${account.label}")
            val refreshed = login(settings, account.label, account.username, account.password)
            verifyAccount(settings, refreshed)
        }

    suspend fun reloginAll(settings: YunSettings): List<YunVerifyResult> =
        withContext(Dispatchers.IO) {
            accounts()
                .filter { it.username.isNotBlank() && it.password.isNotBlank() }
                .map { account ->
                    runCatching { reloginAccount(settings, account) }.getOrElse {
                        val message = "重登失败：${friendlyYunError(it.message ?: it.javaClass.simpleName)}"
                        accountStore.updateStatus(account.id, "error", message)
                        logStore.append("重登 ${account.label} 失败：$message")
                        YunVerifyResult(account, "error", message)
                    }
                }
        }

    suspend fun testConnectivity(settings: YunSettings): YunConnectivityResult =
        withContext(Dispatchers.IO) {
            val probe = YunConnectivity.probe(settings)
            if (!probe.ok) {
                logStore.append("连通性检测：${probe.message}")
                return@withContext probe
            }
            val steps = probe.steps.toMutableList()
            val account = activeAccount(settings)
            if (account == null || !account.hasToken) {
                val message = "${probe.message}；未配置 Token，接口未检查"
                logStore.append("连通性检测：$message")
                return@withContext probe.copy(message = message)
            }
            val result = runCatching {
                val home = api(settings, account).getHomeRunInfo()
                if (home.optInt("code", -1) != 200) {
                    throw YunApiException(
                        "返回 code=${home.optInt("code")}：${home.optString("msg", "接口错误")}",
                    )
                }
                val info = home.optJSONObject("data")
                    ?.optJSONArray("cralist")
                    ?.optJSONObject(0)
                val extra = if (info == null) {
                    "Token 有效，当前没有进行中的跑步活动"
                } else {
                    "接口正常：${info.optString("raType")}"
                }
                steps += YunConnectivityStep("云运动接口", true, extra)
                probe.copy(
                    message = "${probe.message}；$extra",
                    steps = steps,
                )
            }.getOrElse {
                val detail = friendlyYunError(it.message ?: it.javaClass.simpleName)
                steps += YunConnectivityStep("云运动接口", false, detail)
                probe.copy(
                    message = "${probe.message}；接口失败：$detail",
                    steps = steps,
                )
            }
            logStore.append("连通性检测：${result.message}")
            result
        }

    suspend fun runActive(settings: YunSettings, onLog: (String) -> Unit): Result<String> =
        withContext(Dispatchers.IO) {
            val account = activeAccount(settings)
                ?: return@withContext Result.failure(YunApiException("还没有云运动账号"))
            runAccount(settings, account, onLog)
        }

    suspend fun runAll(settings: YunSettings, onLog: (String) -> Unit): Result<String> =
        withContext(Dispatchers.IO) {
            val enabled = accounts().filter { it.enabled && it.hasToken }
            if (enabled.isEmpty()) {
                return@withContext Result.failure(YunApiException("没有可运行的账号"))
            }
            val errors = mutableListOf<String>()
            val success = mutableListOf<String>()
            enabled.forEachIndexed { index, account ->
                onLog("== 账号 ${index + 1}/${enabled.size}：${account.label} ==")
                val result = runAccount(settings, account, onLog)
                result.onSuccess { success.add(account.label) }
                    .onFailure { errors.add("${account.label}: ${it.message}") }
            }
            if (errors.isEmpty()) {
                Result.success("全部完成：${success.joinToString("、")}")
            } else {
                Result.failure(
                    YunApiException(
                        "成功 ${success.size} 个，失败 ${errors.size} 个：" +
                            errors.joinToString("；").take(400),
                    ),
                )
            }
        }

    suspend fun runAccount(
        settings: YunSettings,
        account: YunAccount,
        onLog: (String) -> Unit,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!account.hasToken) throw YunApiException("${account.label} 没有 token")
            logStore.append("开始执行账号 ${account.label}")
            val task = if (settings.mode == "route") routeStore.load(settings.routeId) else null
            val result = YunRunEngine(settings, account).run(
                task = task,
                onLog = { line ->
                    onLog(line)
                    logStore.append("[${account.label}] $line")
                },
            )
            settingsRepository.markRun("成功：${account.label} ${result.take(160)}")
            result
        }.onFailure {
            val message = it.message ?: it.javaClass.simpleName
            logStore.append("账号 ${account.label} 失败：$message")
            settingsRepository.markRun("失败：${account.label} $message")
        }
    }

    suspend fun fetchMovementStats(
        settings: YunSettings,
        account: YunAccount,
    ): YunMovementStats = withContext(Dispatchers.IO) {
        runCatching {
            YunHistoryRepository(context, routeStore, logStore)
                .fetchMovementStats(settings, account)
        }.onFailure {
            logStore.append("统计获取失败：${it.message ?: it.javaClass.simpleName}")
        }.getOrThrow()
    }

    suspend fun captureLatestRoute(
        settings: YunSettings,
        account: YunAccount,
        onLog: (String) -> Unit = {},
    ): YunRouteCaptureResult = withContext(Dispatchers.IO) {
        val result = YunHistoryRepository(context, routeStore, logStore)
            .captureLatest(settings, account)
        onLog("已抓取路线：${result.route.name}")
        settingsRepository.save(settings.copy(routeId = result.route.id))
        result
    }

    fun routes(): List<YunRouteItem> = routeStore.list()

    fun deleteRoute(routeId: String): Boolean = routeStore.delete(routeId)

    fun clearLogs() = logStore.clear()

    private fun api(settings: YunSettings, account: YunAccount) = YunApi(
        host = settings.host,
        loginUrl = settings.loginUrl,
        appEdition = settings.appEdition,
        token = account.token,
        deviceId = account.deviceId,
        deviceName = settings.deviceName,
        uuid = account.uuid,
        sysEdition = settings.sysEdition,
        schoolId = settings.schoolId,
    )
}
