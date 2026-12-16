package com.auratv.launcher

import com.auratv.launcher.model.DayPeriod
import com.auratv.launcher.model.LauncherConfig
import com.auratv.launcher.model.TimeOfDayThemeResolver
import com.auratv.launcher.model.WallpaperThemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeOfDayThemeTest {

    @Test
    fun `auto time of day theme is enabled by default`() {
        val defaultConfig = LauncherConfig()
        assertTrue(defaultConfig.autoThemeByTimeOfDay)
    }

    @Test
    fun `maps hours to day, evening, and late night periods accurately`() {
        assertEquals(DayPeriod.NIGHT, TimeOfDayThemeResolver.periodForHour(0))
        assertEquals(DayPeriod.NIGHT, TimeOfDayThemeResolver.periodForHour(5))
        assertEquals(DayPeriod.DAY, TimeOfDayThemeResolver.periodForHour(6))
        assertEquals(DayPeriod.DAY, TimeOfDayThemeResolver.periodForHour(12))
        assertEquals(DayPeriod.DAY, TimeOfDayThemeResolver.periodForHour(17))
        assertEquals(DayPeriod.EVENING, TimeOfDayThemeResolver.periodForHour(18))
        assertEquals(DayPeriod.EVENING, TimeOfDayThemeResolver.periodForHour(21))
        assertEquals(DayPeriod.NIGHT, TimeOfDayThemeResolver.periodForHour(22))
        assertEquals(DayPeriod.NIGHT, TimeOfDayThemeResolver.periodForHour(23))
    }

    @Test
    fun `resolves configured period themes when enabled and manual theme when disabled`() {
        val autoCfg = LauncherConfig(
            autoThemeByTimeOfDay = true,
            themeId = WallpaperThemes.CRIMSON_NOIR.id,
            dayThemeId = WallpaperThemes.EMERALD_MIST.id,
            eveningThemeId = WallpaperThemes.CINEMA_AMBER.id,
            nightThemeId = WallpaperThemes.CARBON_OLED.id,
        )
        assertEquals(WallpaperThemes.EMERALD_MIST.id, TimeOfDayThemeResolver.resolveThemeId(autoCfg, 10))
        assertEquals(WallpaperThemes.CINEMA_AMBER.id, TimeOfDayThemeResolver.resolveThemeId(autoCfg, 19))
        assertEquals(WallpaperThemes.CARBON_OLED.id, TimeOfDayThemeResolver.resolveThemeId(autoCfg, 23))

        val manualCfg = autoCfg.copy(autoThemeByTimeOfDay = false)
        assertEquals(WallpaperThemes.CRIMSON_NOIR.id, TimeOfDayThemeResolver.resolveThemeId(manualCfg, 10))
        assertEquals(WallpaperThemes.CRIMSON_NOIR.id, TimeOfDayThemeResolver.resolveThemeId(manualCfg, 19))
        assertEquals(WallpaperThemes.CRIMSON_NOIR.id, TimeOfDayThemeResolver.resolveThemeId(manualCfg, 23))
    }
}
