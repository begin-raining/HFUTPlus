package com.hfutplus.companion.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hfutplus.companion.core.model.AppSettings
import com.hfutplus.companion.core.model.ThemeMode
import com.hfutplus.companion.core.model.UtilityKind
import com.hfutplus.companion.data.assistant.AssistantKeyStore
import com.hfutplus.companion.data.campuscard.CampusCardRepository
import com.hfutplus.companion.data.repository.CourseRepository
import com.hfutplus.companion.data.repository.TodoRepository
import com.hfutplus.companion.data.settings.SettingsRepository
import com.hfutplus.companion.data.weather.WeatherRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val courseRepository: CourseRepository,
    private val todoRepository: TodoRepository,
    private val campusCardRepository: CampusCardRepository,
    private val weatherRepository: WeatherRepository,
    private val assistantKeyStore: AssistantKeyStore,
) : ViewModel() {
    val campusCardState = campusCardRepository.state
    val utilityState = campusCardRepository.utilityState
    private val _assistantKeyReady = kotlinx.coroutines.flow.MutableStateFlow(assistantKeyStore.hasKey())
    val assistantKeyReady = _assistantKeyReady.asStateFlow()

    val settings = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsRepository.defaultSettings(),
    )

    fun updateSemester(name: String, start: LocalDate, totalWeeks: Int) {
        viewModelScope.launch { settingsRepository.setSemester(name, start, totalWeeks) }
    }

    fun updateCampusCard(balance: Double?, threshold: Double) {
        viewModelScope.launch { settingsRepository.setCampusCard(balance, threshold) }
    }

    fun connectCampusCard(username: String, password: String) {
        viewModelScope.launch { campusCardRepository.connect(username, password) }
    }

    fun refreshCampusCard() {
        viewModelScope.launch { campusCardRepository.refresh() }
    }

    fun refreshUtilities() {
        viewModelScope.launch { campusCardRepository.refreshUtilities() }
    }

    fun saveAssistantConfig(
        baseUrl: String,
        model: String,
        key: String,
        sendCourses: Boolean,
        sendTodos: Boolean,
        sendBalance: Boolean,
        sendWeather: Boolean,
    ) {
        viewModelScope.launch {
            settingsRepository.setAssistantConfig(baseUrl, model)
            settingsRepository.setAssistantPrivacy(sendCourses, sendTodos, sendBalance, sendWeather)
            if (key.isNotBlank()) {
                assistantKeyStore.saveKey(key)
                _assistantKeyReady.value = true
            }
        }
    }

    fun clearAssistantKey() {
        assistantKeyStore.clear()
        _assistantKeyReady.value = false
        viewModelScope.launch { settingsRepository.setAssistantEnabled(false) }
    }

    fun setWeatherNotifyEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setWeatherNotifyEnabled(enabled)
            if (enabled) weatherRepository.refresh()
        }
    }

    fun setUtilityThreshold(kind: UtilityKind, value: Double) {
        if (value <= 0) return
        viewModelScope.launch {
            when (kind) {
                UtilityKind.ELECTRICITY -> settingsRepository.setElectricityThreshold(value)
                UtilityKind.WATER -> settingsRepository.setWaterThreshold(value)
            }
            campusCardRepository.refreshUtilities()
        }
    }

    fun setCampusNotifyEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setCampusNotifyEnabled(enabled)
            if (enabled && campusCardRepository.isConfigured) {
                campusCardRepository.refresh()
            }
        }
    }

    fun disconnectCampusCard() {
        campusCardRepository.disconnect()
    }

    fun setAssistantEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAssistantEnabled(enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun clearAllData(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            courseRepository.clearAll()
            todoRepository.clearAll()
            onDone()
        }
    }

    fun currentSettings(): AppSettings = settings.value

    companion object {
        fun factory(
            settingsRepository: SettingsRepository,
            courseRepository: CourseRepository,
            todoRepository: TodoRepository,
            campusCardRepository: CampusCardRepository,
            weatherRepository: WeatherRepository,
            assistantKeyStore: AssistantKeyStore,
        ) = viewModelFactory {
            initializer {
                SettingsViewModel(
                    settingsRepository,
                    courseRepository,
                    todoRepository,
                    campusCardRepository,
                    weatherRepository,
                    assistantKeyStore,
                )
            }
        }
    }
}
