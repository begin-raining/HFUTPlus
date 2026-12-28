package com.hfutplus.companion.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hfutplus.companion.core.model.AppSettings
import com.hfutplus.companion.core.model.ThemeAccent
import com.hfutplus.companion.core.model.ThemeMode
import com.hfutplus.companion.core.model.UtilityKind
import com.hfutplus.companion.data.assistant.AssistantKeyStore
import com.hfutplus.companion.data.campuscard.PaymentResult
import com.hfutplus.companion.data.campuscard.CampusCardRepository
import com.hfutplus.companion.data.repository.CourseRepository
import com.hfutplus.companion.data.repository.TodoRepository
import com.hfutplus.companion.data.settings.SettingsRepository
import com.hfutplus.companion.data.update.UpdateRepository
import com.hfutplus.companion.data.update.UpdateState
import com.hfutplus.companion.data.weather.WeatherRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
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
    private val updateRepository: UpdateRepository,
) : ViewModel() {
    val campusCardState = campusCardRepository.state
    val utilityState = campusCardRepository.utilityState
    val updateState: StateFlow<UpdateState> = updateRepository.state
    private val _assistantPrimaryReady = kotlinx.coroutines.flow.MutableStateFlow(
        assistantKeyStore.hasKey(AssistantKeyStore.SLOT_PRIMARY),
    )
    val assistantPrimaryReady = _assistantPrimaryReady.asStateFlow()
    private val _assistantFallbackReady = kotlinx.coroutines.flow.MutableStateFlow(
        assistantKeyStore.hasKey(AssistantKeyStore.SLOT_FALLBACK),
    )
    val assistantFallbackReady = _assistantFallbackReady.asStateFlow()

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
        primaryBaseUrl: String,
        primaryModel: String,
        primaryKey: String,
        fallbackBaseUrl: String,
        fallbackModel: String,
        fallbackKey: String,
        fallbackEnabled: Boolean,
        sendCourses: Boolean,
        sendTodos: Boolean,
        sendBalance: Boolean,
        sendWeather: Boolean,
    ) {
        viewModelScope.launch {
            settingsRepository.setAssistantConfig(
                primaryBaseUrl,
                primaryModel,
                fallbackBaseUrl,
                fallbackModel,
                fallbackEnabled,
            )
            settingsRepository.setAssistantPrivacy(sendCourses, sendTodos, sendBalance, sendWeather)
            if (primaryKey.isNotBlank()) {
                assistantKeyStore.saveKey(AssistantKeyStore.SLOT_PRIMARY, primaryKey)
                _assistantPrimaryReady.value = true
            }
            if (fallbackKey.isNotBlank()) {
                assistantKeyStore.saveKey(AssistantKeyStore.SLOT_FALLBACK, fallbackKey)
                _assistantFallbackReady.value = true
            }
        }
    }

    fun clearAssistantKeys() {
        assistantKeyStore.clearAll()
        _assistantPrimaryReady.value = false
        _assistantFallbackReady.value = false
        viewModelScope.launch { settingsRepository.setAssistantEnabled(false) }
    }

    fun setStudyNotifyEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setStudyNotifyEnabled(enabled) }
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
                UtilityKind.WASHER -> settingsRepository.setWasherThreshold(value)
            }
            campusCardRepository.refreshUtilities()
        }
    }

    fun setUtilityPhone(phone: String) {
        viewModelScope.launch {
            settingsRepository.setUtilityPhone(phone)
            campusCardRepository.refreshUtilities()
        }
    }

    fun setElectricityBinding(campus: String, building: String, room: String, label: String) {
        viewModelScope.launch {
            settingsRepository.setElectricityBinding(campus, building, room, label)
            campusCardRepository.refreshUtilities()
        }
    }

    suspend fun payUtility(
        kind: UtilityKind,
        amount: Double,
        password: String,
    ): Result<PaymentResult> = campusCardRepository.payUtility(kind, amount, password)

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

    fun setThemeAccent(accent: ThemeAccent) {
        viewModelScope.launch { settingsRepository.setThemeAccent(accent) }
    }

    fun checkForUpdates() = updateRepository.checkForUpdates()

    fun downloadUpdate() = updateRepository.downloadUpdate()

    fun installUpdate() = updateRepository.installUpdate()

    fun resumeAfterInstallPermission() = updateRepository.resumeAfterInstallPermission()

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
            updateRepository: UpdateRepository,
        ) = viewModelFactory {
            initializer {
                SettingsViewModel(
                    settingsRepository,
                    courseRepository,
                    todoRepository,
                    campusCardRepository,
                    weatherRepository,
                    assistantKeyStore,
                    updateRepository,
                )
            }
        }
    }
}
