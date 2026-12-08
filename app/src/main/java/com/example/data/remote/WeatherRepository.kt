package com.example.data.remote

import android.util.Log
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

data class WeatherForecastSummary(
    val currentTempC: Double,
    val humidityPercent: Int,
    val cloudCoverPercent: Int,
    val conditionLabel: String,
    val maxTempNext3DaysC: Double,
    val maxRainMmNext3Days: Double,
    val maxRainProbPercent: Int,
    val shouldPostponeOutdoorSprays: Boolean,
    val advisoryTitle: String?,
    val advisoryMessage: String?
)

class WeatherRepository {
    private val service: WeatherApiService by lazy {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
        Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(WeatherApiService::class.java)
    }

    suspend fun fetchForecast(latitude: Double, longitude: Double): Result<WeatherForecastSummary> {
        return try {
            val res = service.getForecast(latitude, longitude)
            val currentTemp = res.current?.temperature2m ?: 22.0
            val humidity = res.current?.relativeHumidity2m ?: 50
            val cloud = res.current?.cloudCover ?: 20
            val code = res.current?.weatherCode ?: 0

            val maxTemp = res.daily?.temperatureMax?.maxOrNull() ?: currentTemp
            val maxRain = res.daily?.precipitationSum?.maxOrNull() ?: 0.0
            val maxRainProb = res.daily?.precipitationProbMax?.maxOrNull() ?: 0

            val isHeatwave = maxTemp >= 35.0
            val isHeavyRain = maxRain >= 8.0 || maxRainProb >= 70

            val (advisoryTitle, advisoryMsg) = when {
                isHeavyRain && isHeatwave -> {
                    "Severe Rain & Heatwave Forecast" to
                        "Peak ${maxTemp.toInt()}°C & ${String.format("%.1f", maxRain)}mm rain ($maxRainProb% chance). Postpone outdoor foliar & neem sprays."
                }
                isHeavyRain -> {
                    "Heavy Rain Advisory ($maxRainProb% chance)" to
                        "Up to ${String.format("%.1f", maxRain)} mm rain predicted in the next 3 days. Rain will wash off foliar sprays—delay outdoor treatments by 48h."
                }
                isHeatwave -> {
                    "Severe Heatwave Alert (${maxTemp.toInt()}°C)" to
                        "Extreme heat increases foliar burn risk. Postpone outdoor sprays or shift application to early dawn."
                }
                else -> null to null
            }

            Result.success(
                WeatherForecastSummary(
                    currentTempC = currentTemp,
                    humidityPercent = humidity,
                    cloudCoverPercent = cloud,
                    conditionLabel = decodeWmo(code),
                    maxTempNext3DaysC = maxTemp,
                    maxRainMmNext3Days = maxRain,
                    maxRainProbPercent = maxRainProb,
                    shouldPostponeOutdoorSprays = isHeavyRain || isHeatwave,
                    advisoryTitle = advisoryTitle,
                    advisoryMessage = advisoryMsg
                )
            )
        } catch (e: Exception) {
            Log.e("WeatherRepository", "Failed fetching Open-Meteo forecast", e)
            Result.failure(e)
        }
    }

    private fun decodeWmo(code: Int): String = when (code) {
        0 -> "Clear Sky"
        1, 2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Drizzle"
        61, 63, 65 -> "Rain"
        80, 81, 82 -> "Rain Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Fair"
    }
}
