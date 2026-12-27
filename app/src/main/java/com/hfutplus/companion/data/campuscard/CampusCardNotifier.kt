package com.hfutplus.companion.data.campuscard

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.hfutplus.companion.MainActivity
import com.hfutplus.companion.R
import com.hfutplus.companion.core.model.UtilityKind
import java.util.Locale

class CampusCardNotifier(private val context: Context) {
    fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "校园卡余额提醒",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "余额低于设定阈值时提醒"
        }
        manager.createNotificationChannel(channel)
        manager.createNotificationChannel(
            NotificationChannel(
                UTILITY_CHANNEL_ID,
                "生活缴费提醒",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "电费、水控余额低于阈值时提醒"
            },
        )
    }

    @SuppressLint("MissingPermission")
    fun notifyLowBalance(balance: Double, threshold: Double): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        ensureChannel()
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = String.format(
            Locale.CHINA,
            "余额 ¥%.2f，低于阈值 ¥%.2f",
            balance,
            threshold,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("校园卡余额不足")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        return true
    }

    @SuppressLint("MissingPermission")
    fun notifyUtilityLow(kind: UtilityKind, balance: Double, threshold: Double): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        ensureChannel()
        val text = String.format(
            Locale.CHINA,
            "剩余 %.2f %s，低于阈值 %.2f %s",
            balance,
            kind.unit,
            threshold,
            kind.unit,
        )
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, UTILITY_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("${kind.label}余额不足")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()
        val id = when (kind) {
            UtilityKind.ELECTRICITY -> ELECTRICITY_NOTIFICATION_ID
            UtilityKind.WATER -> WATER_NOTIFICATION_ID
            UtilityKind.WASHER -> WASHER_NOTIFICATION_ID
        }
        NotificationManagerCompat.from(context).notify(id, notification)
        return true
    }

    private companion object {
        const val CHANNEL_ID = "campus_card_low_balance"
        const val UTILITY_CHANNEL_ID = "utility_low_balance"
        const val NOTIFICATION_ID = 4101
        const val ELECTRICITY_NOTIFICATION_ID = 4102
        const val WATER_NOTIFICATION_ID = 4103
        const val WASHER_NOTIFICATION_ID = 4104
    }
}
