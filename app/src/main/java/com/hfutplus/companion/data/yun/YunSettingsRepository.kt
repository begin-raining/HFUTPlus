package com.hfutplus.companion.data.yun

import android.content.Context
import android.os.Build
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.yunDataStore by preferencesDataStore(name = "yun_settings")

data class YunSettings(
    val host: String = YunCrypto.DEFAULT_SCHOOL_HOST,
    val schoolName: String = "合肥工业大学",
    val schoolId: String = "100",
    val loginUrl: String = YunCrypto.DEFAULT_LOGIN_URL,
    val appEdition: String = YunCrypto.DEFAULT_APP_EDITION,
    val deviceName: String = "Xiaomi",
    val sysEdition: String = "14",
    val scheduleEnabled: Boolean = false,
    val weekdays: Set<Int> = setOf(1, 3, 5),
    val hour: Int = 7,
    val minute: Int = 30,
    val mode: String = "route",
    val routeId: String = "asset:yun/tasklist_1.json",
    val activeAccountId: String = "",
    val targetMileage: Double = 3.0,
    val pace: Double = 5.3,
    val lastRunAt: Long = 0L,
    val lastResult: String = "",
)

class YunSettingsRepository(private val context: Context) {
    private object Keys {
        val host = stringPreferencesKey("host")
        val schoolName = stringPreferencesKey("school_name")
        val schoolId = stringPreferencesKey("school_id")
        val loginUrl = stringPreferencesKey("login_url")
        val appEdition = stringPreferencesKey("app_edition")
        val deviceName = stringPreferencesKey("device_name")
        val sysEdition = stringPreferencesKey("sys_edition")
        val scheduleEnabled = booleanPreferencesKey("schedule_enabled")
        val weekdays = stringPreferencesKey("weekdays")
        val hour = intPreferencesKey("hour")
        val minute = intPreferencesKey("minute")
        val mode = stringPreferencesKey("mode")
        val routeId = stringPreferencesKey("route_id")
        val activeAccountId = stringPreferencesKey("active_account_id")
        val targetMileage = stringPreferencesKey("target_mileage")
        val pace = stringPreferencesKey("pace")
        val lastRunAt = longPreferencesKey("last_run_at")
        val lastResult = stringPreferencesKey("last_result")
    }

    val settings: Flow<YunSettings> = context.yunDataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw error
            }
        }
        .map(::toSettings)

    private fun toSettings(preferences: androidx.datastore.preferences.core.Preferences): YunSettings {
        val defaults = defaults()
        val weekdays = preferences[Keys.weekdays]
            ?.split(',')
            ?.mapNotNull(String::toIntOrNull)
            ?.filter { it in 1..7 }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: defaults.weekdays
        return YunSettings(
            host = YunCrypto.migrateLegacyHost(preferences[Keys.host]) ?: defaults.host,
            schoolName = preferences[Keys.schoolName] ?: defaults.schoolName,
            schoolId = preferences[Keys.schoolId] ?: defaults.schoolId,
            loginUrl = preferences[Keys.loginUrl] ?: defaults.loginUrl,
            appEdition = preferences[Keys.appEdition] ?: defaults.appEdition,
            deviceName = preferences[Keys.deviceName] ?: defaults.deviceName,
            sysEdition = preferences[Keys.sysEdition] ?: defaults.sysEdition,
            scheduleEnabled = preferences[Keys.scheduleEnabled] ?: defaults.scheduleEnabled,
            weekdays = weekdays,
            hour = (preferences[Keys.hour] ?: defaults.hour).coerceIn(0, 23),
            minute = (preferences[Keys.minute] ?: defaults.minute).coerceIn(0, 59),
            mode = preferences[Keys.mode] ?: defaults.mode,
            routeId = preferences[Keys.routeId] ?: defaults.routeId,
            activeAccountId = preferences[Keys.activeAccountId] ?: defaults.activeAccountId,
            targetMileage = (preferences[Keys.targetMileage]?.toDoubleOrNull()
                ?: defaults.targetMileage).coerceIn(0.5, 20.0),
            pace = (preferences[Keys.pace]?.toDoubleOrNull() ?: defaults.pace)
                .coerceIn(3.0, 15.0),
            lastRunAt = preferences[Keys.lastRunAt] ?: defaults.lastRunAt,
            lastResult = preferences[Keys.lastResult] ?: defaults.lastResult,
        )
    }

    suspend fun save(settings: YunSettings) {
        context.yunDataStore.edit { preferences ->
            preferences[Keys.host] = settings.host.trim().ifBlank { YunCrypto.DEFAULT_SCHOOL_HOST }
            preferences[Keys.schoolName] = settings.schoolName.trim().ifBlank { "合肥工业大学" }
            preferences[Keys.schoolId] = settings.schoolId.trim().ifBlank { "100" }
            preferences[Keys.loginUrl] = settings.loginUrl.trim().ifBlank { YunCrypto.DEFAULT_LOGIN_URL }
            preferences[Keys.appEdition] = settings.appEdition.trim().ifBlank { YunCrypto.DEFAULT_APP_EDITION }
            preferences[Keys.deviceName] = settings.deviceName.trim().ifBlank { "Xiaomi" }
            preferences[Keys.sysEdition] = settings.sysEdition.trim().ifBlank { "14" }
            preferences[Keys.scheduleEnabled] = settings.scheduleEnabled
            preferences[Keys.weekdays] = settings.weekdays.sorted().joinToString(",")
            preferences[Keys.hour] = settings.hour.coerceIn(0, 23)
            preferences[Keys.minute] = settings.minute.coerceIn(0, 59)
            preferences[Keys.mode] = if (settings.mode == "quick") "quick" else "route"
            preferences[Keys.routeId] = settings.routeId.ifBlank { "asset:yun/tasklist_1.json" }
            preferences[Keys.activeAccountId] = settings.activeAccountId
            preferences[Keys.targetMileage] = settings.targetMileage.toString()
            preferences[Keys.pace] = settings.pace.toString()
        }
    }

    suspend fun markRun(result: String) {
        context.yunDataStore.edit {
            it[Keys.lastRunAt] = System.currentTimeMillis()
            it[Keys.lastResult] = result.take(500)
        }
    }

    fun defaults(): YunSettings = YunSettings(
        host = YunCrypto.DEFAULT_SCHOOL_HOST,
        schoolName = "合肥工业大学",
        schoolId = "100",
        loginUrl = YunCrypto.DEFAULT_LOGIN_URL,
        appEdition = YunCrypto.DEFAULT_APP_EDITION,
        deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "Xiaomi" },
        sysEdition = Build.VERSION.RELEASE.substringBefore('.').ifBlank { "14" },
        scheduleEnabled = false,
        weekdays = setOf(1, 3, 5),
        hour = 7,
        minute = 30,
        mode = "route",
        routeId = "asset:yun/tasklist_1.json",
        activeAccountId = "",
        targetMileage = 3.0,
        pace = 5.3,
    )
}
