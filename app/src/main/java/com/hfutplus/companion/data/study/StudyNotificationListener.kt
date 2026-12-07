package com.hfutplus.companion.data.study

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.hfutplus.companion.HFUTPlusApplication
import com.hfutplus.companion.core.model.TodoItem
import com.hfutplus.companion.core.model.TodoPriority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * 只读取学习通的系统通知，转成待办；不登录学习通、不读取收件箱接口。
 * 需要用户在系统“通知使用权”里手动授权。
 */
class StudyNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName !in STUDY_PACKAGES) return
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)
            )?.toString()?.trim().orEmpty()
        if (title.isBlank() && text.isBlank()) return
        val app = applicationContext as? HFUTPlusApplication ?: return
        val hash = "$title|$text"
        scope.launch {
            val settings = app.container.settingsRepository.settings.first()
            if (!settings.studyNotifyEnabled) return@launch
            val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
            val seen = prefs.getStringSet(KEY_SEEN, emptySet()).orEmpty()
            if (hash in seen) return@launch
            val cleanText = text.take(2000)
            val todoTitle = when {
                title.isNotBlank() && title != "学习通" -> title.take(80)
                cleanText.isNotBlank() -> cleanText.lineSequence().first().take(80)
                else -> "学习通通知"
            }
            app.container.todoRepository.add(
                TodoItem(
                    id = 0,
                    title = todoTitle,
                    notes = "来自学习通通知\n$cleanText",
                    dueDate = null,
                    priority = TodoPriority.MEDIUM,
                    isDone = false,
                    createdAtEpochDay = LocalDate.now().toEpochDay(),
                ),
            )
            val next = (seen + hash).toList().takeLast(200).toSet()
            prefs.edit().putStringSet(KEY_SEEN, next).apply()
        }
    }

    private companion object {
        val STUDY_PACKAGES = setOf("com.chaoxing.mobile", "com.chaoxing.mobile.student")
        const val PREFS = "study_notice_seen"
        const val KEY_SEEN = "seen"
    }
}
