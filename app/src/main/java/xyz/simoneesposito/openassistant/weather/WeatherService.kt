/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.weather

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import xyz.simoneesposito.openassistant.R
import java.net.HttpURLConnection
import java.net.URI
import java.io.IOException
import java.net.URLEncoder

data class WeatherResult(
    val temperature: Double,
    val windSpeed: Double,
    val weatherCode: Int,
    val description: String,
    val city: String
)

object WeatherService {
    private const val TIMEOUT_MS = 5000
    private const val MAX_RESPONSE_BYTES = 524_288 // 512 KB

    private fun readBounded(connection: HttpURLConnection): String {
        return connection.inputStream.bufferedReader().use { reader ->
            val sb = StringBuilder()
            val buffer = CharArray(8192)
            var totalRead = 0
            var charsRead: Int
            while (reader.read(buffer).also { charsRead = it } != -1) {
                totalRead += charsRead
                if (totalRead > MAX_RESPONSE_BYTES) throw IOException("Response exceeds size limit")
                sb.appendRange(buffer, 0, charsRead)
            }
            sb.toString()
        }
    }

    suspend fun getWeather(context: Context, location: String): WeatherResult? = withContext(Dispatchers.IO) {
        try {
            val (lat, lon, cityName) = geocode(location) ?: return@withContext null
            if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return@withContext null
            val url = URI.create("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current_weather=true").toURL()
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
            }
            val json = JSONObject(readBounded(connection))
            val current = json.getJSONObject("current_weather")

            WeatherResult(
                temperature = current.optDouble("temperature", Double.NaN).takeIf { !it.isNaN() } ?: return@withContext null,
                windSpeed = current.optDouble("windspeed", 0.0),
                weatherCode = current.optInt("weathercode", -1),
                description = weatherCodeToDescription(context, current.getInt("weathercode")),
                city = cityName
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun geocode(location: String): Triple<Double, Double, String>? {
        val encoded = URLEncoder.encode(location, "UTF-8")
        val url = URI.create("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1").toURL()
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
        }
        val json = JSONObject(readBounded(connection))
        val results = json.optJSONArray("results") ?: return null
        if (results.length() == 0) return null
        val first = results.getJSONObject(0)
        return Triple(first.getDouble("latitude"), first.getDouble("longitude"), first.getString("name"))
    }

    private fun weatherCodeToDescription(context: Context, code: Int): String = when (code) {
        0 -> context.getString(R.string.weather_clear_sky)
        1 -> context.getString(R.string.weather_mainly_clear)
        2 -> context.getString(R.string.weather_partly_cloudy)
        3 -> context.getString(R.string.weather_overcast)
        45, 48 -> context.getString(R.string.weather_foggy)
        51, 53, 55 -> context.getString(R.string.weather_drizzle)
        56, 57 -> context.getString(R.string.weather_freezing_drizzle)
        61, 63, 65 -> context.getString(R.string.weather_rain)
        66, 67 -> context.getString(R.string.weather_freezing_rain)
        71, 73, 75 -> context.getString(R.string.weather_snowfall)
        77 -> context.getString(R.string.weather_snow_grains)
        80, 81, 82 -> context.getString(R.string.weather_rain_showers)
        85, 86 -> context.getString(R.string.weather_snow_showers)
        95 -> context.getString(R.string.weather_thunderstorm)
        96, 99 -> context.getString(R.string.weather_thunderstorm_hail)
        else -> context.getString(R.string.weather_unknown)
    }
}
