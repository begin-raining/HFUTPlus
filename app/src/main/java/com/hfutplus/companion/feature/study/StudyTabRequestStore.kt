package com.hfutplus.companion.feature.study

import com.hfutplus.companion.core.model.StudyTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 从首页 / AI 管家 / 我的进入教学平台时，直接落到某个页签。 */
class StudyTabRequestStore {
    private val _request = MutableStateFlow<StudyTab?>(null)
    val request: StateFlow<StudyTab?> = _request.asStateFlow()

    fun request(tab: StudyTab) {
        _request.value = tab
    }

    fun consume() {
        _request.value = null
    }
}
