package com.hfutplus.companion.data.yun

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.hfutplus.companion.MainActivity
import com.hfutplus.companion.R

class YunRunNotifier(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun ensureChannel() {
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "云运动自动跑步",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "每周定时跑步的执行结果"
            },
        )
    }

    fun notifyResult(success: Boolean, message: String) {
        ensureChannel()
        val intent = Intent(context, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (success) "云运动已完成" else "云运动执行失败")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        runCatching {
            manager.notify(System.currentTimeMillis().toInt(), notification)
        }
    }

    private companion object {
        const val CHANNEL_ID = "yun_run"
    }
}
