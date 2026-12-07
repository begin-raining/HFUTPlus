package com.hfutplus.companion

import android.app.Application
import com.hfutplus.companion.data.campuscard.CampusCardNotifier
import com.hfutplus.companion.data.campuscard.CampusCardSyncScheduler
import com.hfutplus.companion.data.weather.WeatherSyncScheduler
import com.hfutplus.companion.data.yun.YunRunNotifier
import com.hfutplus.companion.data.yun.YunScheduleScheduler
import com.hfutplus.companion.widget.WidgetUpdateScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class HFUTPlusApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        CampusCardNotifier(this).ensureChannel()
        YunRunNotifier(this).ensureChannel()
        WidgetUpdateScheduler.schedule(this)
        CampusCardSyncScheduler.schedule(this)
        WeatherSyncScheduler.schedule(this)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val yunSettings = container.yunRepository.settings.first()
            YunScheduleScheduler.schedule(this@HFUTPlusApplication, yunSettings)
        }
    }
}
