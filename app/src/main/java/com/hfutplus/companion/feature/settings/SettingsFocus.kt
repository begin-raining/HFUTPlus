package com.hfutplus.companion.feature.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * “我的”页里卡片的固定顺序。SettingsScreen 按这个顺序生成 LazyColumn，
 * 因此 ordinal 就是滚动目标的下标；新增 / 调整卡片时只改这里。
 */
enum class SettingsSection {
    HEADER,
    PROFILE,
    SETUP_STATUS,
    APPEARANCE,
    SEMESTER,
    PORTAL,
    LEARNING,
    CAMPUS_CARD,
    UTILITY,
    BILLS,
    COUNTDOWN,
    WEATHER,
    NOTIFICATIONS,
    ASSISTANT,
    STUDY_NOTIFY,
    PRIVACY,
    UPDATE,
    ABOUT,
}

/** 从新手设置指南跳转到“我的”页时要定位的卡片。 */
enum class SettingsFocus(val section: SettingsSection) {
    SEMESTER(SettingsSection.SEMESTER),
    CAMPUS_CARD(SettingsSection.CAMPUS_CARD),
    UTILITY(SettingsSection.UTILITY),
    NOTIFICATIONS(SettingsSection.NOTIFICATIONS),
    ASSISTANT(SettingsSection.ASSISTANT),
}

/**
 * 跨页面的“滚到某张设置卡片”请求。设置页消费后清空，避免下次进入时再次滚动。
 * 与日程/待办的 AgendaSectionRequestStore 保持同一模式。
 */
class SettingsFocusRequestStore {
    private val _request = MutableStateFlow<SettingsFocus?>(null)
    val request: StateFlow<SettingsFocus?> = _request.asStateFlow()

    fun request(focus: SettingsFocus) {
        _request.value = focus
    }

    fun consume(focus: SettingsFocus) {
        _request.compareAndSet(focus, null)
    }
}
