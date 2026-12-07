package com.hfutplus.companion.data.yun

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

object YunScheduleScheduler {
    const val ACTION_RUN = "com.hfutplus.companion.YUN_SCHEDULED_RUN"
    private const val REQUEST_CODE = 4107

    fun schedule(context: Context, settings: YunSettings) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val pendingIntent = pendingIntent(context)
        alarmManager.cancel(pendingIntent)
        if (!settings.scheduleEnabled || settings.weekdays.isEmpty()) return

        val trigger = nextTrigger(settings) ?: return
        val millis = trigger.toInstant().toEpochMilli()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !alarmManager.canScheduleExactAlarms()
        ) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pendingIntent)
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pendingIntent)
        }
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(pendingIntent(context))
    }

    fun nextTrigger(
        settings: YunSettings,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault()),
    ): ZonedDateTime? {
        if (settings.weekdays.isEmpty()) return null
        for (offset in 0..7) {
            val date = now.toLocalDate().plusDays(offset.toLong())
            val day = date.dayOfWeek.value
            if (day !in settings.weekdays) continue
            val candidate = date.atTime(settings.hour, settings.minute)
                .atZone(ZoneId.systemDefault())
            if (candidate.isAfter(now.plusSeconds(10))) return candidate
        }
        return null
    }

    fun describeNext(settings: YunSettings): String {
        val next = nextTrigger(settings) ?: return "未设置"
        return "${next.monthValue}月${next.dayOfMonth}日 " +
            "${next.dayOfWeek.chinese()} " +
            "%02d:%02d".format(next.hour, next.minute)
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, YunAlarmReceiver::class.java).setAction(ACTION_RUN)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun DayOfWeek.chinese(): String = when (this) {
        DayOfWeek.MONDAY -> "周一"
        DayOfWeek.TUESDAY -> "周二"
        DayOfWeek.WEDNESDAY -> "周三"
        DayOfWeek.THURSDAY -> "周四"
        DayOfWeek.FRIDAY -> "周五"
        DayOfWeek.SATURDAY -> "周六"
        DayOfWeek.SUNDAY -> "周日"
    }
}
