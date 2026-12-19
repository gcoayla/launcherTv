package com.auratv.launcher.data

import com.auratv.launcher.model.GeocodingCity
import com.auratv.launcher.model.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

@Serializable
private data class OpenMeteoForecastResponse(
    val current: OpenMeteoCurrent? = null,
)

@Serializable
private data class OpenMeteoCurrent(
    @SerialName("temperature_2m") val temperature2m: Double? = null,
    @SerialName("weather_code") val weatherCode: Int? = null,
    @SerialName("is_day") val isDay: Int? = null,
)

@Serializable
private data class OpenMeteoGeocodingResponse(
    val results: List<OpenMeteoGeoItem>? = null,
)

@Serializable
private data class OpenMeteoGeoItem(
    val name: String = "",
    val country: String = "",
    val admin1: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
)

class WeatherRepository {
    private val json = Json { ignoreUnknownKeys = true }

    val quickPresetCities: List<GeocodingCity> = listOf(
        GeocodingCity("Lima", "Peru", "Lima", -12.0464, -77.0428),
        GeocodingCity("New York", "United States", "New York", 40.7128, -74.0060),
        GeocodingCity("Miami", "United States", "Florida", 25.7617, -80.1918),
        GeocodingCity("Madrid", "Spain", "Madrid", 40.4168, -3.7038),
        GeocodingCity("Mexico City", "Mexico", "CDMX", 19.4326, -99.1332),
        GeocodingCity("Bogota", "Colombia", "Bogota", 4.7110, -74.0721),
        GeocodingCity("Buenos Aires", "Argentina", "Buenos Aires", -34.6037, -58.3816),
        GeocodingCity("London", "United Kingdom", "England", 51.5072, -0.1276),
        GeocodingCity("Tokyo", "Japan", "Tokyo", 35.6762, 139.6503),
    )

    suspend fun fetchWeather(
        cityName: String,
        latitude: Double,
        longitude: Double,
    ): WeatherSnapshot? = withContext(Dispatchers.IO) {
        runCatching {
            val endpoint = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$latitude&longitude=$longitude&current=temperature_2m,weather_code,is_day&timezone=auto"
            val body = httpGet(endpoint) ?: return@runCatching null
            val parsed = json.decodeFromString<OpenMeteoForecastResponse>(body)
            val current = parsed.current ?: return@runCatching null
            val temp = current.temperature2m ?: return@runCatching null
            WeatherSnapshot(
                temperatureC = temp,
                weatherCode = current.weatherCode ?: 0,
                cityName = cityName,
                fetchedAtMs = System.currentTimeMillis(),
                isDay = (current.isDay ?: 1) != 0,
            )
        }.getOrNull()
    }

    suspend fun searchCities(query: String): List<GeocodingCity> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()
        runCatching {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val endpoint = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=6&language=en&format=json"
            val body = httpGet(endpoint) ?: return@runCatching emptyList()
            val parsed = json.decodeFromString<OpenMeteoGeocodingResponse>(body)
            parsed.results.orEmpty()
                .map {
                    GeocodingCity(
                        name = it.name,
                        country = it.country,
                        admin1 = it.admin1,
                        latitude = it.latitude,
                        longitude = it.longitude,
                    )
                }
                .distinctBy { "${it.name.lowercase()}|${it.admin1.orEmpty().lowercase()}|${it.country.lowercase()}" }
        }.getOrDefault(emptyList())
    }

    private fun httpGet(urlString: String): String? {
        val connection = (URL(urlString).openConnection() as? HttpURLConnection) ?: return null
        return try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 4000
            connection.readTimeout = 5000
            connection.setRequestProperty("User-Agent", "AuraTvLauncher/1.2")
            if (connection.responseCode in 200..299) {
                val maxBytes = MAX_RESPONSE_BYTES
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                connection.inputStream.use { stream ->
                    while (true) {
                        val read = stream.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > maxBytes) return null
                        out.write(buf, 0, read)
                    }
                }
                out.toString(Charsets.UTF_8.name())
            } else {
                null
            }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val MAX_RESPONSE_BYTES = 256 * 1024
    }
}
