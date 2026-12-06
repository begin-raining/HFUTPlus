package com.hfutplus.companion.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hfutplus.companion.core.model.AppSettings
import com.hfutplus.companion.core.model.ThemeMode
import com.hfutplus.companion.data.campuscard.CampusCardRepository
import com.hfutplus.companion.data.repository.CourseRepository
import com.hfutplus.companion.data.repository.TodoRepository
import com.hfutplus.companion.data.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val courseRepository: CourseRepository,
    private val todoRepository: TodoRepository,
    private val campusCardRepository: CampusCardRepository,
) : ViewModel() {
    val campusCardState = campusCardRepository.state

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
        ) = viewModelFactory {
            initializer {
                SettingsViewModel(
                    settingsRepository,
                    courseRepository,
                    todoRepository,
                    campusCardRepository,
                )
            }
        }
    }
}
