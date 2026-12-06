package com.hfutplus.companion.data.weather

import android.content.Context
import com.hfutplus.companion.core.model.WeatherSnapshot
import com.hfutplus.companion.data.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import java.time.LocalDate

class WeatherRepository(
    context: Context,
    private val settingsRepository: SettingsRepository,
    private val api: WeatherApi = WeatherApi(),
    private val notifier: WeatherNotifier = WeatherNotifier(context),
) {
    private val cache = WeatherCache(context)
    private val _state = MutableStateFlow(cache.load())
    val state: StateFlow<WeatherSnapshot?> = _state.asStateFlow()
    private var lastAttempt = 0L

    suspend fun refresh(): Result<WeatherSnapshot> {
        val now = System.currentTimeMillis()
        if (_state.value != null && now - lastAttempt < 15 * 60 * 1000L) {
            return Result.success(_state.value!!)
        }
        lastAttempt = now
        return runCatching {
            val snapshot = api.fetch()
            _state.value = snapshot
            cache.save(snapshot)
            val settings = settingsRepository.settings.first()
            val today = LocalDate.now().toEpochDay()
            if (settings.weatherNotifyEnabled &&
                snapshot.willRain &&
                settings.lastRainNotifiedEpochDay != today
            ) {
                if (notifier.notifyRain(snapshot.description, snapshot.rainProbability)) {
                    settingsRepository.markRainNotified(today)
                }
            }
            snapshot
        }
    }
}

private class WeatherCache(context: Context) {
    private val prefs = context.getSharedPreferences("weather_cache", Context.MODE_PRIVATE)

    fun save(snapshot: WeatherSnapshot) {
        prefs.edit()
            .putLong("temperature_x10", (snapshot.temperatureC * 10).toLong())
            .putInt("weather_code", snapshot.weatherCode)
            .putString("description", snapshot.description)
            .putLong("high_x10", (snapshot.highC * 10).toLong())
            .putLong("low_x10", (snapshot.lowC * 10).toLong())
            .putInt("rain_probability", snapshot.rainProbability)
            .putBoolean("will_rain", snapshot.willRain)
            .putLong("updated_at", snapshot.updatedAtEpochMillis)
            .apply()
    }

    fun load(): WeatherSnapshot? {
        if (!prefs.contains("updated_at")) return null
        return WeatherSnapshot(
            temperatureC = prefs.getLong("temperature_x10", 0) / 10.0,
            weatherCode = prefs.getInt("weather_code", 0),
            description = prefs.getString("description", "天气未知").orEmpty(),
            highC = prefs.getLong("high_x10", 0) / 10.0,
            lowC = prefs.getLong("low_x10", 0) / 10.0,
            rainProbability = prefs.getInt("rain_probability", 0),
            willRain = prefs.getBoolean("will_rain", false),
            updatedAtEpochMillis = prefs.getLong("updated_at", 0),
        )
    }
}
