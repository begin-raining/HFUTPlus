package com.hfutplus.companion.data.yun

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hfutplus.companion.HFUTPlusApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class YunAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != YunScheduleScheduler.ACTION_RUN) return
        val pending = goAsync()
        val app = context.applicationContext as? HFUTPlusApplication
        if (app == null) {
            pending.finish()
            return
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val settings = app.container.yunRepository.settings.first()
                YunScheduleScheduler.schedule(context, settings)
                YunRunWorker.enqueue(context)
            } finally {
                pending.finish()
            }
        }
    }
}

class YunBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        val app = context.applicationContext as? HFUTPlusApplication
        if (app == null) {
            pending.finish()
            return
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val settings = app.container.yunRepository.settings.first()
                YunScheduleScheduler.schedule(context, settings)
            } finally {
                pending.finish()
            }
        }
    }
}
