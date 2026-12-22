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

@Serializable
private data class GeoJsResponse(
    val city: String? = null,
    val country: String? = null,
    val region: String? = null,
    val latitude: String? = null,
    val longitude: String? = null,
)

@Serializable
private data class IpWhoIsResponse(
    val success: Boolean = true,
    val city: String? = null,
    val country: String? = null,
    val region: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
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

    /**
     * Zero-permission HTTPS IP geolocation with automatic fallback across two free,
     * no-API-key providers (GeoJS -> ipwho.is). Used only when the user has not set
     * a manual city.
     */
    suspend fun detectCityByIp(): GeocodingCity? = withContext(Dispatchers.IO) {
        runCatching {
            httpGet(GEOJS_ENDPOINT)?.let { parseGeoJsOrNull(it) }
        }.getOrNull() ?: runCatching {
            httpGet(IPWHOIS_ENDPOINT)?.let { parseIpWhoIsOrNull(it) }
        }.getOrNull()
    }

    internal fun parseGeoJsOrNull(body: String): GeocodingCity? {
        return runCatching {
            val parsed = json.decodeFromString<GeoJsResponse>(body)
            val city = parsed.city?.trim().orEmpty()
            val lat = parsed.latitude?.trim()?.toDoubleOrNull()
            val lon = parsed.longitude?.trim()?.toDoubleOrNull()
            buildValidatedCity(
                name = city,
                country = parsed.country?.trim().orEmpty(),
                region = parsed.region?.trim(),
                latitude = lat,
                longitude = lon,
            )
        }.getOrNull()
    }

    internal fun parseIpWhoIsOrNull(body: String): GeocodingCity? {
        return runCatching {
            val parsed = json.decodeFromString<IpWhoIsResponse>(body)
            if (!parsed.success) return@runCatching null
            buildValidatedCity(
                name = parsed.city?.trim().orEmpty(),
                country = parsed.country?.trim().orEmpty(),
                region = parsed.region?.trim(),
                latitude = parsed.latitude,
                longitude = parsed.longitude,
            )
        }.getOrNull()
    }

    private fun buildValidatedCity(
        name: String,
        country: String,
        region: String?,
        latitude: Double?,
        longitude: Double?,
    ): GeocodingCity? {
        if (name.isBlank() || latitude == null || longitude == null) return null
        if (!latitude.isFinite() || !longitude.isFinite()) return null
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        if (latitude == 0.0 && longitude == 0.0) return null
        return GeocodingCity(
            name = name,
            country = country,
            admin1 = region?.takeIf { it.isNotBlank() },
            latitude = latitude,
            longitude = longitude,
        )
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
        private const val GEOJS_ENDPOINT = "https://get.geojs.io/v1/ip/geo.json"
        private const val IPWHOIS_ENDPOINT = "https://ipwho.is/"
    }
}
