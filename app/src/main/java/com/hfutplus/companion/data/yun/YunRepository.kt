package com.hfutplus.companion.data.yun

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class YunRepository(
    private val context: Context,
    private val settingsRepository: YunSettingsRepository,
    private val credentialStore: YunCredentialStore,
) {
    val settings = settingsRepository.settings
    fun hasToken(): Boolean = credentialStore.hasToken()

    fun loadCredentials(): YunCredentials? = credentialStore.loadSession()

    suspend fun saveSettings(settings: YunSettings) {
        settingsRepository.save(settings)
        YunScheduleScheduler.schedule(context, settings)
    }

    suspend fun saveToken(token: String, deviceId: String, uuid: String) {
        credentialStore.saveSession(token, deviceId, uuid)
    }

    suspend fun login(username: String, password: String): YunSession = withContext(Dispatchers.IO) {
        val settings = settingsRepository.settings.first()
        val identity = credentialStore.loadSession()
        val deviceId = identity?.deviceId?.takeIf { it.isNotBlank() }
            ?: YunCrypto.generateDeviceId()
        val uuid = identity?.uuid?.takeIf { it.isNotBlank() } ?: deviceId
        val api = YunApi(
            host = settings.host,
            loginUrl = settings.loginUrl,
            appEdition = settings.appEdition,
            token = "",
            deviceId = deviceId,
            deviceName = settings.deviceName,
            uuid = uuid,
            sysEdition = settings.sysEdition,
        )
        val session = api.login(username, password)
        credentialStore.saveLogin(username, password)
        credentialStore.saveSession(session.token, session.deviceId, session.uuid)
        session
    }

    suspend fun testConnection(): String = withContext(Dispatchers.IO) {
        val settings = settingsRepository.settings.first()
        val credentials = credentialStore.loadSession()
            ?: throw YunApiException("还没有导入 token")
        val api = api(settings, credentials)
        val home = api.getHomeRunInfo()
        if (home.optInt("code", -1) != 200) {
            throw YunApiException(home.optString("msg", "连接失败"))
        }
        val info = home.optJSONObject("data")
            ?.optJSONArray("cralist")
            ?.optJSONObject(0)
        if (info == null) {
            "token 有效，但当前没有进行中的跑步活动"
        } else {
            "连接成功：${info.optString("raType")} · id=${info.opt("id")}"
        }
    }

    suspend fun runNow(onLog: (String) -> Unit): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val settings = settingsRepository.settings.first()
            val credentials = credentialStore.loadSession()
                ?: throw YunApiException("还没有导入 token，无法跑步")
            val task = if (settings.mode == "route") {
                YunTaskLoader.load(context)
            } else {
                null
            }
            onLog("开始执行 ${if (settings.mode == "route") "路线" else "快速"} 模式")
            val result = YunRunEngine(settings, credentials).run(task, onLog)
            settingsRepository.markRun("成功：${result.take(200)}")
            result
        }.onFailure {
            settingsRepository.markRun("失败：${it.message ?: it.javaClass.simpleName}")
        }
    }

    fun clear() {
        credentialStore.clear()
    }

    private fun api(settings: YunSettings, credentials: YunCredentials) = YunApi(
        host = settings.host,
        loginUrl = settings.loginUrl,
        appEdition = settings.appEdition,
        token = credentials.token,
        deviceId = credentials.deviceId,
        deviceName = settings.deviceName,
        uuid = credentials.uuid,
        sysEdition = settings.sysEdition,
    )
}
