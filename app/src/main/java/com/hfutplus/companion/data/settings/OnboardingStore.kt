package com.hfutplus.companion.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 新手引导只看一次。这里用 SharedPreferences 同步读取，保证冷启动第一帧不会先闪一下
 * 首页再跳引导；数据本身不敏感，也不涉及账号密码。
 *
 * 引导拆成两段：
 * - completed：初次打开时的功能介绍与隐私说明；
 * - setupGuideCompleted：介绍后面的“账号与常用设置”分步指南。
 * 两段都允许跳过，跳过后不再自动出现，但可以从“我的”重新打开。
 */
class OnboardingStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )
    private val _completed = MutableStateFlow(prefs.getBoolean(KEY_COMPLETED, false))
    val completed: StateFlow<Boolean> = _completed.asStateFlow()
    private val _setupGuideCompleted = MutableStateFlow(
        prefs.getBoolean(KEY_SETUP_GUIDE_COMPLETED, false),
    )
    val setupGuideCompleted: StateFlow<Boolean> = _setupGuideCompleted.asStateFlow()

    fun complete() {
        _completed.value = true
        prefs.edit().putBoolean(KEY_COMPLETED, true).apply()
    }

    fun completeSetupGuide() {
        _setupGuideCompleted.value = true
        prefs.edit().putBoolean(KEY_SETUP_GUIDE_COMPLETED, true).apply()
    }

    /** 跳过整个首次引导：两段都标记完成，之后不再自动打扰。 */
    fun skipAll() {
        _completed.value = true
        _setupGuideCompleted.value = true
        prefs.edit()
            .putBoolean(KEY_COMPLETED, true)
            .putBoolean(KEY_SETUP_GUIDE_COMPLETED, true)
            .apply()
    }

    fun reset() {
        _completed.value = false
        _setupGuideCompleted.value = false
        prefs.edit()
            .putBoolean(KEY_COMPLETED, false)
            .putBoolean(KEY_SETUP_GUIDE_COMPLETED, false)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "onboarding"
        const val KEY_COMPLETED = "completed"
        const val KEY_SETUP_GUIDE_COMPLETED = "setup_guide_completed"
    }
}
