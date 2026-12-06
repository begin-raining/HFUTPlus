package com.hfutplus.companion.data.weather

import com.hfutplus.companion.core.model.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

@Serializable
private data class WeatherResponse(
    val current: CurrentDto,
    val daily: DailyDto,
)

@Serializable
private data class CurrentDto(
    @SerialName("temperature_2m") val temperature: Double = 0.0,
    @SerialName("weather_code") val weatherCode: Int = 0,
)

@Serializable
private data class DailyDto(
    @SerialName("weather_code") val weatherCodes: List<Int> = emptyList(),
    @SerialName("temperature_2m_max") val highs: List<Double> = emptyList(),
    @SerialName("temperature_2m_min") val lows: List<Double> = emptyList(),
    @SerialName("precipitation_probability_max") val rainProbabilities: List<Int> = emptyList(),
)

/**
 * Open-Meteo 免费天气接口，无需 API Key。坐标使用合肥市区。
 */
class WeatherApi(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build(),
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetch(): WeatherSnapshot = withContext(Dispatchers.IO) {
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=31.8206&longitude=117.2272" +
            "&current=temperature_2m,weather_code" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&timezone=Asia%2FShanghai&forecast_days=1"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "HFUTPlus/0.3 Android")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("天气服务暂不可用（${response.code}）")
            val body = response.body?.string().orEmpty()
            val dto = runCatching { json.decodeFromString<WeatherResponse>(body) }
                .getOrElse { throw IllegalStateException("天气数据解析失败") }
            val code = dto.current.weatherCode
            val rain = dto.daily.rainProbabilities.firstOrNull() ?: 0
            WeatherSnapshot(
                temperatureC = dto.current.temperature,
                weatherCode = code,
                description = describe(code),
                highC = dto.daily.highs.firstOrNull() ?: dto.current.temperature,
                lowC = dto.daily.lows.firstOrNull() ?: dto.current.temperature,
                rainProbability = rain,
                willRain = isRainCode(code) || rain >= RAIN_ALERT_PROBABILITY,
                updatedAtEpochMillis = System.currentTimeMillis(),
            )
        }
    }

    companion object {
        const val RAIN_ALERT_PROBABILITY = 50

        fun isRainCode(code: Int): Boolean = code in setOf(
            51, 53, 55, 56, 57,
            61, 63, 65, 66, 67,
            80, 81, 82,
            95, 96, 99,
        )

        fun describe(code: Int): String = when (code) {
            0 -> "晴"
            1 -> "大部晴朗"
            2 -> "多云"
            3 -> "阴"
            45, 48 -> "雾"
            51, 53, 55 -> "毛毛雨"
            56, 57 -> "冻毛毛雨"
            61 -> "小雨"
            63 -> "中雨"
            65 -> "大雨"
            66, 67 -> "冻雨"
            71 -> "小雪"
            73 -> "中雪"
            75 -> "大雪"
            77 -> "米雪"
            80 -> "阵雨"
            81 -> "中等阵雨"
            82 -> "强阵雨"
            85, 86 -> "阵雪"
            95 -> "雷阵雨"
            96, 99 -> "雷阵雨伴冰雹"
            else -> "天气未知"
        }
    }
}
