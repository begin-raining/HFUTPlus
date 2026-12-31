package com.hfutplus.companion.widget

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hfutplus.companion.HFUTPlusApplication
import com.hfutplus.companion.MainActivity
import com.hfutplus.companion.core.design.palette
import com.hfutplus.companion.core.model.CampusSchedule
import com.hfutplus.companion.core.model.ThemeAccent
import com.hfutplus.companion.core.model.ThemeMode
import com.hfutplus.companion.core.model.TodoBucket
import com.hfutplus.companion.core.util.TimeUtils
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class WidgetSnapshot(
    val dateLabel: String,
    val sessions: List<WidgetSession>,
    val todoCount: Int,
    val inboxCount: Int,
    val overdueCount: Int,
    val lowBalance: Boolean,
    val accent: ThemeAccent,
    val dark: Boolean,
)

data class WidgetSession(
    val time: String,
    val name: String,
    val room: String,
)

class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadSnapshot(context)
        provideContent {
            WidgetContent(snapshot = snapshot, context = context)
        }
    }

    private suspend fun loadSnapshot(context: Context): WidgetSnapshot {
        val container = (context.applicationContext as HFUTPlusApplication).container
        val settings = container.settingsRepository.settings.first()
        val sessions = container.courseRepository.sessions.first()
        val todos = container.todoRepository.todos.first()
        val today = LocalDate.now()
        val week = TimeUtils.currentWeekOrNull(settings.semesterStart, settings.totalWeeks, today)
        val todaySessions = if (week == null) {
            emptyList()
        } else {
            sessions
                .filter { it.dayOfWeek == today.dayOfWeek.value && it.weeks.isActive(week) }
                .sortedBy { it.startPeriod }
                .map { session ->
                    val start = CampusSchedule.forPeriod(session.startPeriod)
                    val end = CampusSchedule.forPeriod(session.endPeriod)
                    WidgetSession(
                        time = if (start != null && end != null) {
                            "${start.start.format(DateTimeFormatter.ofPattern("HH:mm"))}-${
                                end.end.format(DateTimeFormatter.ofPattern("HH:mm"))
                            }"
                        } else {
                            "第${session.startPeriod}节"
                        },
                        name = session.courseName,
                        room = session.room,
                    )
                }
        }
        val openTodos = todos.filterNot { it.isDone }
        val systemDark = (context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val dark = when (settings.themeMode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
        return WidgetSnapshot(
            dateLabel = "${today.monthValue}月${today.dayOfMonth}日 ${
                TimeUtils.weekdayLabels[today.dayOfWeek.value - 1]
            }",
            sessions = todaySessions,
            todoCount = openTodos.count {
                it.bucket == TodoBucket.TODO && (it.dueDate == today || it.dueDate == null)
            },
            inboxCount = openTodos.count { it.bucket == TodoBucket.INBOX },
            overdueCount = openTodos.count {
                it.bucket == TodoBucket.TODO && it.dueDate != null && it.dueDate < today
            },
            lowBalance = settings.campusCardBalance != null &&
                settings.campusCardBalance < settings.campusCardThreshold,
            accent = settings.themeAccent,
            dark = dark,
        )
    }
}

@Composable
private fun WidgetContent(snapshot: WidgetSnapshot, context: Context) {
    val palette = snapshot.accent.palette
    val ink = ColorProvider(if (snapshot.dark) Color(0xFFF3F6FF) else Color(0xFF2C2A26))
    val muted = ColorProvider(if (snapshot.dark) Color(0xFFA3AFC7) else Color(0xFF7A756B))
    val accent = ColorProvider(if (snapshot.dark) palette.night else palette.solid)
    val danger = ColorProvider(if (snapshot.dark) Color(0xFFFFB4AB) else Color(0xFFB3261E))
    val background = ColorProvider(if (snapshot.dark) Color(0xFF101622) else palette.paper)
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(background)
            .padding(12.dp)
            .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "HFUT+",
                style = TextStyle(color = accent, fontSize = 14.sp, fontWeight = FontWeight.Bold),
            )
            Spacer(GlanceModifier.width(8.dp))
            Text(
                text = snapshot.dateLabel,
                style = TextStyle(color = muted, fontSize = 11.sp),
            )
        }
        Spacer(GlanceModifier.height(6.dp))
        Text(
            text = if (snapshot.sessions.isEmpty()) "今天没有课" else "今天 ${snapshot.sessions.size} 节课",
            style = TextStyle(color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        Spacer(GlanceModifier.height(4.dp))
        snapshot.sessions.take(2).forEach { session ->
            Row(
                modifier = GlanceModifier.fillMaxWidth().padding(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = session.time,
                    style = TextStyle(color = accent, fontSize = 10.sp, fontWeight = FontWeight.Medium),
                    modifier = GlanceModifier.width(68.dp),
                    maxLines = 1,
                )
                Text(
                    text = "${session.name} · ${session.room}",
                    style = TextStyle(color = ink, fontSize = 11.sp),
                    maxLines = 1,
                )
            }
        }
        Spacer(GlanceModifier.height(4.dp))
        val summary = buildString {
            append("待办 ${snapshot.todoCount} 项")
            if (snapshot.inboxCount > 0) append(" · 收集箱 ${snapshot.inboxCount} 项")
            if (snapshot.overdueCount > 0) append(" · 逾期 ${snapshot.overdueCount} 项")
            if (snapshot.lowBalance) append(" · 校园卡余额偏低")
        }
        Text(
            text = summary,
            style = TextStyle(
                color = if (snapshot.lowBalance || snapshot.overdueCount > 0) danger else muted,
                fontSize = 10.sp,
            ),
            maxLines = 1,
        )
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

class WidgetUpdateWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        TodayWidget().updateAll(applicationContext)
        return Result.success()
    }
}
