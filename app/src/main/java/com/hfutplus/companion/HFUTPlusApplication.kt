package com.hfutplus.companion

import android.app.Application
import com.hfutplus.companion.data.campuscard.CampusCardNotifier
import com.hfutplus.companion.data.campuscard.CampusCardSyncScheduler
import com.hfutplus.companion.data.weather.WeatherSyncScheduler
import com.hfutplus.companion.widget.WidgetUpdateScheduler

class HFUTPlusApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        CampusCardNotifier(this).ensureChannel()
        WidgetUpdateScheduler.schedule(this)
        CampusCardSyncScheduler.schedule(this)
        WeatherSyncScheduler.schedule(this)
    }
}
