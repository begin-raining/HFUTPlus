package com.hfutplus.companion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hfutplus.companion.core.design.HFUTPlusTheme
import com.hfutplus.companion.core.model.ThemeMode
import com.hfutplus.companion.data.campuscard.CampusCardSyncScheduler
import com.hfutplus.companion.data.settings.SettingsRepository
import com.hfutplus.companion.data.weather.WeatherSyncScheduler
import com.hfutplus.companion.widget.WidgetUpdateScheduler

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as HFUTPlusApplication).container
        setContent {
            val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = SettingsRepository.defaultSettings(),
            )
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
            HFUTPlusTheme(darkTheme = darkTheme, accent = settings.themeAccent) {
                HFUTPlusApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        (application as HFUTPlusApplication).container.updateRepository.checkForUpdatesIfDue()
        WidgetUpdateScheduler.updateNow(this)
        CampusCardSyncScheduler.syncNow(this)
        WeatherSyncScheduler.syncNow(this)
    }
}
