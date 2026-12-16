package com.auratv.launcher.model

import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt

enum class WeatherVisual {
    CLEAR_DAY,
    CLEAR_NIGHT,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    RAIN,
    SNOW,
    STORM,
}

@Immutable
data class WeatherSnapshot(
    val temperatureC: Double,
    val weatherCode: Int,
    val cityName: String,
    val fetchedAtMs: Long,
    val isDay: Boolean = true,
) {
    fun formattedTemperature(useFahrenheit: Boolean): String {
        val value = if (useFahrenheit) (temperatureC * 9.0 / 5.0) + 32.0 else temperatureC
        val unit = if (useFahrenheit) "°F" else "°C"
        return "${value.roundToInt()}$unit"
    }

    val conditionLabel: String
        get() = WeatherCodeMapper.labelFor(weatherCode)

    val visual: WeatherVisual
        get() = WeatherCodeMapper.visualFor(weatherCode, isDay)
}

@Immutable
data class GeocodingCity(
    val name: String,
    val country: String,
    val admin1: String?,
    val latitude: Double,
    val longitude: Double,
) {
    val displayLabel: String
        get() = listOfNotNull(name, admin1?.takeIf { it.isNotBlank() }, country.takeIf { it.isNotBlank() })
            .distinct()
            .joinToString(", ")
}

object WeatherCodeMapper {
    fun labelFor(wmoCode: Int): String = when (wmoCode) {
        0 -> "Clear"
        1 -> "Mostly Clear"
        2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing Drizzle"
        61, 63, 65 -> "Rain"
        66, 67 -> "Freezing Rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Showers"
        85, 86 -> "Snow Showers"
        95 -> "Thunderstorm"
        96, 99 -> "Storm & Hail"
        else -> "Ambient"
    }

    fun visualFor(wmoCode: Int, isDay: Boolean = true): WeatherVisual = when (wmoCode) {
        0, 1 -> if (isDay) WeatherVisual.CLEAR_DAY else WeatherVisual.CLEAR_NIGHT
        2 -> WeatherVisual.PARTLY_CLOUDY
        3 -> WeatherVisual.CLOUDY
        45, 48 -> WeatherVisual.FOG
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> WeatherVisual.RAIN
        71, 73, 75, 77, 85, 86 -> WeatherVisual.SNOW
        95, 96, 99 -> WeatherVisual.STORM
        else -> if (isDay) WeatherVisual.PARTLY_CLOUDY else WeatherVisual.CLEAR_NIGHT
    }
}
