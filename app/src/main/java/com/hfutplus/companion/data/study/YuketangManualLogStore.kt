package com.hfutplus.companion.data.study

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/**
 * 雨课堂“已手动签到”的本地勾选记录。它不是学校/雨课堂后台的出勤记录，
 * 仅用于用户自己确认“我已去官方页面手动完成”，每天每节课一条。
 */
class YuketangManualLogStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _marks = MutableStateFlow(
        prefs.getStringSet(KEY_MARKS, emptySet()).orEmpty().toSet(),
    )
    val marks: StateFlow<Set<String>> = _marks.asStateFlow()

    fun toggle(sessionId: Long, date: LocalDate) {
        val key = key(sessionId, date)
        val next = _marks.value.toMutableSet()
        if (!next.add(key)) next.remove(key)
        _marks.value = next
        prefs.edit().putStringSet(KEY_MARKS, next).apply()
    }

    companion object {
        fun key(sessionId: Long, date: LocalDate): String = "${date.toEpochDay()}:$sessionId"
        private const val PREFS_NAME = "study_yuketang_manual"
        private const val KEY_MARKS = "marks"
    }
}
