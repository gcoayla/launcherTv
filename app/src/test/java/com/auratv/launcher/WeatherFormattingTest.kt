package com.auratv.launcher

import com.auratv.launcher.model.GeocodingCity
import com.auratv.launcher.model.WeatherCodeMapper
import com.auratv.launcher.model.WeatherSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherFormattingTest {

    @Test
    fun `formats celsius and fahrenheit accurately`() {
        val snap = WeatherSnapshot(
            temperatureC = 20.0,
            weatherCode = 0,
            cityName = "Lima",
            fetchedAtMs = 1_000L,
        )
        assertEquals("20°C", snap.formattedTemperature(useFahrenheit = false))
        assertEquals("68°F", snap.formattedTemperature(useFahrenheit = true))
        assertEquals("Clear", snap.conditionLabel)
    }

    @Test
    fun `maps wmo codes and deduplicates city display labels`() {
        assertEquals("Partly Cloudy", WeatherCodeMapper.labelFor(2))
        assertEquals("Rain", WeatherCodeMapper.labelFor(63))
        assertEquals("Thunderstorm", WeatherCodeMapper.labelFor(95))
        assertEquals("Ambient", WeatherCodeMapper.labelFor(999))

        val lima = GeocodingCity("Lima", "Peru", "Lima", -12.0464, -77.0428)
        assertEquals("Lima, Peru", lima.displayLabel)

        val miami = GeocodingCity("Miami", "United States", "Florida", 25.76, -80.19)
        assertEquals("Miami, Florida, United States", miami.displayLabel)
    }
}
