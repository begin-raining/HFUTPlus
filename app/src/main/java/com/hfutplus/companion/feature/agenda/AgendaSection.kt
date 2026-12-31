package com.hfutplus.companion.feature.agenda

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 日程 Tab 内的三个分区：日历、有安排的待办、随手记的收集箱。 */
enum class AgendaSection(val label: String) {
    CALENDAR("日历"),
    TODO("待办"),
    INBOX("收集箱"),
}

/**
 * 首页等地方需要直接打开日程 Tab 的某个分区时，先调用 request()。
 * 日程页会消费一次请求并切到对应分区；之后用户在当前页内自行切换。
 */
class AgendaSectionRequestStore {
    private val _request = MutableStateFlow<AgendaSection?>(null)
    val request: StateFlow<AgendaSection?> = _request.asStateFlow()

    fun request(section: AgendaSection) {
        _request.value = section
    }

    fun consume() {
        _request.value = null
    }
}
