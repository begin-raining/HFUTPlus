package com.hfutplus.companion.data.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hfutplus.companion.core.model.AppSettings
import com.hfutplus.companion.core.model.ThemeAccent
import com.hfutplus.companion.core.model.ThemeMode
import com.hfutplus.companion.core.util.TimeUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.LocalDate

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val semesterName = stringPreferencesKey("semester_name")
        val semesterStart = stringPreferencesKey("semester_start")
        val totalWeeks = intPreferencesKey("total_weeks")
        val campusBalance = doublePreferencesKey("campus_balance")
        val campusThreshold = doublePreferencesKey("campus_threshold")
        val assistantEnabled = booleanPreferencesKey("assistant_enabled")
        val seeded = booleanPreferencesKey("seeded")
        val themeMode = stringPreferencesKey("theme_mode")
        val themeAccent = stringPreferencesKey("theme_accent")
        val campusNotifyEnabled = booleanPreferencesKey("campus_notify_enabled")
        val lastLowBalanceNotified = longPreferencesKey("last_low_balance_notified")
        val lastElectricityNotified = longPreferencesKey("last_electricity_notified")
        val lastWaterNotified = longPreferencesKey("last_water_notified")
        val lastWasherNotified = longPreferencesKey("last_washer_notified")
        val weatherNotifyEnabled = booleanPreferencesKey("weather_notify_enabled")
        val lastRainNotified = longPreferencesKey("last_rain_notified")
        val electricityThreshold = doublePreferencesKey("electricity_threshold")
        val waterThreshold = doublePreferencesKey("water_threshold")
        val washerThreshold = doublePreferencesKey("washer_threshold")
        val utilityPhone = stringPreferencesKey("utility_phone")
        val elecCampus = stringPreferencesKey("elec_campus")
        val elecBuilding = stringPreferencesKey("elec_building")
        val elecRoom = stringPreferencesKey("elec_room")
        val elecLabel = stringPreferencesKey("elec_label")
        val assistantBaseUrl = stringPreferencesKey("assistant_base_url")
        val assistantModel = stringPreferencesKey("assistant_model")
        val assistantFallbackBaseUrl = stringPreferencesKey("assistant_fallback_base_url")
        val assistantFallbackModel = stringPreferencesKey("assistant_fallback_model")
        val assistantFallbackEnabled = booleanPreferencesKey("assistant_fallback_enabled")
        val assistantSendCourses = booleanPreferencesKey("assistant_send_courses")
        val assistantSendTodos = booleanPreferencesKey("assistant_send_todos")
        val assistantSendBalance = booleanPreferencesKey("assistant_send_balance")
        val assistantSendWeather = booleanPreferencesKey("assistant_send_weather")
        val studyNotifyEnabled = booleanPreferencesKey("study_notify_enabled")
        val hideBalances = booleanPreferencesKey("hide_balances")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data
        .catch { error ->
            if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw error
        }
        .map(::toSettings)

    private fun toSettings(preferences: Preferences): AppSettings {
        val defaults = defaultSettings()
        return AppSettings(
            semesterName = preferences[Keys.semesterName] ?: defaults.semesterName,
            semesterStart = preferences[Keys.semesterStart]
                ?.let(TimeUtils::parseIsoOrNull)
                ?: defaults.semesterStart,
            totalWeeks = (preferences[Keys.totalWeeks] ?: defaults.totalWeeks).coerceIn(1, 30),
            campusCardBalance = preferences[Keys.campusBalance],
            campusCardThreshold = preferences[Keys.campusThreshold] ?: defaults.campusCardThreshold,
            assistantEnabled = preferences[Keys.assistantEnabled] ?: defaults.assistantEnabled,
            seeded = preferences[Keys.seeded] ?: defaults.seeded,
            themeMode = preferences[Keys.themeMode]
                ?.let { value -> ThemeMode.entries.firstOrNull { it.name == value } }
                ?: defaults.themeMode,
            themeAccent = preferences[Keys.themeAccent]
                ?.let { value -> ThemeAccent.entries.firstOrNull { it.name == value } }
                ?: defaults.themeAccent,
            campusNotifyEnabled = preferences[Keys.campusNotifyEnabled]
                ?: defaults.campusNotifyEnabled,
            lastLowBalanceNotifiedEpochDay = preferences[Keys.lastLowBalanceNotified],
            lastElectricityNotifiedEpochDay = preferences[Keys.lastElectricityNotified],
            lastWaterNotifiedEpochDay = preferences[Keys.lastWaterNotified],
            lastWasherNotifiedEpochDay = preferences[Keys.lastWasherNotified],
            weatherNotifyEnabled = preferences[Keys.weatherNotifyEnabled]
                ?: defaults.weatherNotifyEnabled,
            lastRainNotifiedEpochDay = preferences[Keys.lastRainNotified],
            electricityThreshold = preferences[Keys.electricityThreshold]
                ?: defaults.electricityThreshold,
            waterThreshold = preferences[Keys.waterThreshold]
                ?: defaults.waterThreshold,
            washerThreshold = preferences[Keys.washerThreshold]
                ?: defaults.washerThreshold,
            utilityPhone = preferences[Keys.utilityPhone] ?: defaults.utilityPhone,
            elecCampus = preferences[Keys.elecCampus] ?: defaults.elecCampus,
            elecBuilding = preferences[Keys.elecBuilding] ?: defaults.elecBuilding,
            elecRoom = preferences[Keys.elecRoom] ?: defaults.elecRoom,
            elecLabel = preferences[Keys.elecLabel] ?: defaults.elecLabel,
            assistantBaseUrl = preferences[Keys.assistantBaseUrl]
                ?: defaults.assistantBaseUrl,
            assistantModel = preferences[Keys.assistantModel]
                ?: defaults.assistantModel,
            assistantFallbackBaseUrl = preferences[Keys.assistantFallbackBaseUrl]
                ?: defaults.assistantFallbackBaseUrl,
            assistantFallbackModel = preferences[Keys.assistantFallbackModel]
                ?: defaults.assistantFallbackModel,
            assistantFallbackEnabled = preferences[Keys.assistantFallbackEnabled]
                ?: defaults.assistantFallbackEnabled,
            assistantSendCourses = preferences[Keys.assistantSendCourses]
                ?: defaults.assistantSendCourses,
            assistantSendTodos = preferences[Keys.assistantSendTodos]
                ?: defaults.assistantSendTodos,
            assistantSendBalance = preferences[Keys.assistantSendBalance]
                ?: defaults.assistantSendBalance,
            assistantSendWeather = preferences[Keys.assistantSendWeather]
                ?: defaults.assistantSendWeather,
            studyNotifyEnabled = preferences[Keys.studyNotifyEnabled]
                ?: defaults.studyNotifyEnabled,
            hideBalances = preferences[Keys.hideBalances] ?: defaults.hideBalances,
        )
    }

    suspend fun setSemester(name: String, start: LocalDate, totalWeeks: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[Keys.semesterName] = name.trim().ifBlank { defaultSettings().semesterName }
            preferences[Keys.semesterStart] = TimeUtils.formatIso(start)
            preferences[Keys.totalWeeks] = totalWeeks.coerceIn(1, 30)
        }
    }

    suspend fun setCampusCard(balance: Double?, threshold: Double) {
        context.settingsDataStore.edit { preferences ->
            if (balance == null) preferences.remove(Keys.campusBalance)
            else preferences[Keys.campusBalance] = balance
            preferences[Keys.campusThreshold] = threshold.coerceAtLeast(0.0)
        }
    }

    suspend fun setAssistantEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.assistantEnabled] = enabled }
    }

    suspend fun setSeeded() {
        context.settingsDataStore.edit { it[Keys.seeded] = true }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.themeMode] = mode.name }
    }

    suspend fun setThemeAccent(accent: ThemeAccent) {
        context.settingsDataStore.edit { it[Keys.themeAccent] = accent.name }
    }

    suspend fun setCampusNotifyEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.campusNotifyEnabled] = enabled }
    }

    suspend fun markLowBalanceNotified(epochDay: Long) {
        context.settingsDataStore.edit { it[Keys.lastLowBalanceNotified] = epochDay }
    }

    suspend fun markElectricityNotified(epochDay: Long) {
        context.settingsDataStore.edit { it[Keys.lastElectricityNotified] = epochDay }
    }

    suspend fun markWaterNotified(epochDay: Long) {
        context.settingsDataStore.edit { it[Keys.lastWaterNotified] = epochDay }
    }

    suspend fun markWasherNotified(epochDay: Long) {
        context.settingsDataStore.edit { it[Keys.lastWasherNotified] = epochDay }
    }

    suspend fun setWasherThreshold(value: Double) {
        context.settingsDataStore.edit { it[Keys.washerThreshold] = value }
    }

    suspend fun setUtilityPhone(phone: String) {
        context.settingsDataStore.edit { it[Keys.utilityPhone] = phone.trim() }
    }

    suspend fun setElectricityBinding(
        campus: String,
        building: String,
        room: String,
        label: String,
    ) {
        context.settingsDataStore.edit {
            it[Keys.elecCampus] = campus.trim().ifBlank { "1sh" }
            it[Keys.elecBuilding] = building.trim()
            it[Keys.elecRoom] = room.trim()
            it[Keys.elecLabel] = label.trim().ifBlank { "电费" }
        }
    }

    suspend fun setWeatherNotifyEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.weatherNotifyEnabled] = enabled }
    }

    suspend fun markRainNotified(epochDay: Long) {
        context.settingsDataStore.edit { it[Keys.lastRainNotified] = epochDay }
    }

    suspend fun setElectricityThreshold(value: Double) {
        context.settingsDataStore.edit { it[Keys.electricityThreshold] = value }
    }

    suspend fun setWaterThreshold(value: Double) {
        context.settingsDataStore.edit { it[Keys.waterThreshold] = value }
    }

    suspend fun setAssistantConfig(
        baseUrl: String,
        model: String,
        fallbackBaseUrl: String,
        fallbackModel: String,
        fallbackEnabled: Boolean,
    ) {
        context.settingsDataStore.edit {
            it[Keys.assistantBaseUrl] = baseUrl.trim().ifBlank { "https://api.deepseek.com" }
            it[Keys.assistantModel] = model.trim().ifBlank { "deepseek-chat" }
            it[Keys.assistantFallbackBaseUrl] =
                fallbackBaseUrl.trim().ifBlank { "https://api.xiaomimimo.com/v1" }
            it[Keys.assistantFallbackModel] =
                fallbackModel.trim().ifBlank { "mimo-v2.6-pro" }
            it[Keys.assistantFallbackEnabled] = fallbackEnabled
        }
    }

    suspend fun setStudyNotifyEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.studyNotifyEnabled] = enabled }
    }

    /** 首页余额遮罩；只保存显示偏好，不改余额和账单。 */
    suspend fun setHideBalances(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.hideBalances] = enabled }
    }

    suspend fun setAssistantPrivacy(
        courses: Boolean,
        todos: Boolean,
        balance: Boolean,
        weather: Boolean,
    ) {
        context.settingsDataStore.edit {
            it[Keys.assistantSendCourses] = courses
            it[Keys.assistantSendTodos] = todos
            it[Keys.assistantSendBalance] = balance
            it[Keys.assistantSendWeather] = weather
        }
    }

    companion object {
        fun defaultSettings(): AppSettings = AppSettings(
            semesterName = "2026-2027 学年第一学期",
            semesterStart = LocalDate.of(2026, 9, 7),
            totalWeeks = 20,
            campusCardBalance = null,
            campusCardThreshold = 30.0,
            assistantEnabled = false,
            seeded = false,
            themeMode = ThemeMode.LIGHT,
            themeAccent = ThemeAccent.SKY,
            campusNotifyEnabled = false,
            lastLowBalanceNotifiedEpochDay = null,
            lastElectricityNotifiedEpochDay = null,
            lastWaterNotifiedEpochDay = null,
            lastWasherNotifiedEpochDay = null,
            weatherNotifyEnabled = true,
            lastRainNotifiedEpochDay = null,
            electricityThreshold = 10.0,
            waterThreshold = 5.0,
            washerThreshold = 5.0,
            utilityPhone = "",
            elecCampus = "1sh",
            elecBuilding = "226",
            elecRoom = "8169",
            elecLabel = "翡翠湖8号楼北楼照明",
            assistantBaseUrl = "https://api.deepseek.com",
            assistantModel = "deepseek-chat",
            assistantFallbackBaseUrl = "https://api.xiaomimimo.com/v1",
            assistantFallbackModel = "mimo-v2.6-pro",
            assistantFallbackEnabled = true,
            assistantSendCourses = true,
            assistantSendTodos = true,
            assistantSendBalance = true,
            assistantSendWeather = true,
            studyNotifyEnabled = false,
            hideBalances = false,
        )
    }
}
