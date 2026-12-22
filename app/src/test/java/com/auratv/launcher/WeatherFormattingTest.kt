package com.auratv.launcher

import com.auratv.launcher.data.WeatherRepository
import com.auratv.launcher.model.GeocodingCity
import com.auratv.launcher.model.WeatherCodeMapper
import com.auratv.launcher.model.WeatherSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

    @Test
    fun `parses GeoJS and ipwho_is IP geolocation payloads safely`() {
        val repo = WeatherRepository()

        val geoJsJson = """
            {"city":"Arequipa","country":"Peru","region":"Arequipa","latitude":"-16.4014","longitude":"-71.5343"}
        """.trimIndent()
        val geoCity = repo.parseGeoJsOrNull(geoJsJson)
        assertNotNull(geoCity)
        assertEquals("Arequipa", geoCity!!.name)
        assertEquals("Peru", geoCity.country)
        assertEquals(-16.4014, geoCity.latitude, 0.0001)
        assertEquals(-71.5343, geoCity.longitude, 0.0001)

        val ipWhoIsJson = """
            {"success":true,"city":"Arequipa","country":"Peru","region":"Arequipa","latitude":-16.3989,"longitude":-71.5374}
        """.trimIndent()
        val whoCity = repo.parseIpWhoIsOrNull(ipWhoIsJson)
        assertNotNull(whoCity)
        assertEquals("Arequipa", whoCity!!.name)
        assertEquals(-16.3989, whoCity.latitude, 0.0001)

        // Reject error responses, invalid coordinates, and blank cities
        assertNull(repo.parseIpWhoIsOrNull("""{"success":false,"city":"Arequipa","latitude":-16.4,"longitude":-71.5}"""))
        assertNull(repo.parseGeoJsOrNull("""{"city":"","latitude":"-16.4","longitude":"-71.5"}"""))
        assertNull(repo.parseGeoJsOrNull("""{"city":"Nowhere","latitude":"999.0","longitude":"-71.5"}"""))
        assertNull(repo.parseGeoJsOrNull("""{"city":"NullIsland","latitude":"0.0","longitude":"0.0"}"""))
        assertNull(repo.parseGeoJsOrNull("{broken"))
    }
}
