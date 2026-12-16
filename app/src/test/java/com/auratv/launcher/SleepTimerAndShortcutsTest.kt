package com.auratv.launcher

import android.view.KeyEvent
import com.auratv.launcher.data.LauncherConfigCodec
import com.auratv.launcher.model.LauncherConfig
import com.auratv.launcher.model.RemoteShortcutButton
import com.auratv.launcher.model.RemoteShortcutTokens
import com.auratv.launcher.model.SleepTimerAction
import com.auratv.launcher.model.SleepTimerState
import com.auratv.launcher.model.WallpaperThemes
import com.auratv.launcher.model.WeatherCodeMapper
import com.auratv.launcher.model.WeatherVisual
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerAndShortcutsTest {

    @Test
    fun `sleep timer formats minutes, hours, seconds and final warning cleanly`() {
        val off = SleepTimerState()
        assertEquals("", off.formattedCompact())
        assertEquals("Off", off.formattedDetailed())
        assertFalse(off.isFinalWarning)

        val ninetyMin = SleepTimerState(isActive = true, remainingSeconds = 90 * 60, totalMinutes = 90)
        assertEquals("1h 30m", ninetyMin.formattedCompact())
        assertEquals("1h 30m left", ninetyMin.formattedDetailed())
        assertFalse(ninetyMin.isFinalWarning)

        val sixtyMin = SleepTimerState(isActive = true, remainingSeconds = 60 * 60, totalMinutes = 60)
        assertEquals("1h", sixtyMin.formattedCompact())
        assertEquals("1h left", sixtyMin.formattedDetailed())

        val warn = SleepTimerState(isActive = true, remainingSeconds = 45, totalMinutes = 15, action = SleepTimerAction.POWER_OFF)
        assertEquals("45s", warn.formattedCompact())
        assertEquals("45s left", warn.formattedDetailed())
        assertTrue(warn.isFinalWarning)
    }

    @Test
    fun `remote shortcuts map keycodes and app tokens accurately`() {
        assertEquals(RemoteShortcutButton.RED, RemoteShortcutButton.fromKeyCode(KeyEvent.KEYCODE_PROG_RED))
        assertEquals(RemoteShortcutButton.GREEN, RemoteShortcutButton.fromKeyCode(KeyEvent.KEYCODE_PROG_GREEN))
        assertEquals(RemoteShortcutButton.YELLOW, RemoteShortcutButton.fromKeyCode(KeyEvent.KEYCODE_PROG_YELLOW))
        assertEquals(RemoteShortcutButton.BLUE, RemoteShortcutButton.fromKeyCode(KeyEvent.KEYCODE_PROG_BLUE))
        assertEquals(RemoteShortcutButton.CHANNEL_UP, RemoteShortcutButton.fromKeyCode(KeyEvent.KEYCODE_CHANNEL_UP))
        assertEquals(RemoteShortcutButton.BOOKMARK, RemoteShortcutButton.fromKeyCode(KeyEvent.KEYCODE_BOOKMARK))
        assertEquals(RemoteShortcutButton.MENU, RemoteShortcutButton.fromKeyCode(KeyEvent.KEYCODE_MENU))
        assertNull(RemoteShortcutButton.fromKeyCode(KeyEvent.KEYCODE_DPAD_UP))
        assertEquals(RemoteShortcutTokens.APP_OPTIONS, RemoteShortcutTokens.defaultBindings[RemoteShortcutButton.MENU.id])

        val appToken = RemoteShortcutTokens.appActionToken("com.netflix.ninja")
        assertEquals("com.netflix.ninja", RemoteShortcutTokens.extractAppPackage(appToken))
        assertNull(RemoteShortcutTokens.extractAppPackage(RemoteShortcutTokens.QUICK_CONTROLS))
        assertEquals(
            "Launch Netflix",
            RemoteShortcutTokens.displayLabelFor(appToken) { if (it == "com.netflix.ninja") "Netflix" else null },
        )
        assertEquals("Start Ambient Mode", RemoteShortcutTokens.displayLabelFor(RemoteShortcutTokens.AMBIENT_MODE))
    }

    @Test
    fun `weather visual maps day, night, rain, snow, fog, and storm accurately`() {
        assertEquals(WeatherVisual.CLEAR_DAY, WeatherCodeMapper.visualFor(0, isDay = true))
        assertEquals(WeatherVisual.CLEAR_NIGHT, WeatherCodeMapper.visualFor(0, isDay = false))
        assertEquals(WeatherVisual.PARTLY_CLOUDY, WeatherCodeMapper.visualFor(2, isDay = true))
        assertEquals(WeatherVisual.CLOUDY, WeatherCodeMapper.visualFor(3, isDay = true))
        assertEquals(WeatherVisual.FOG, WeatherCodeMapper.visualFor(45, isDay = true))
        assertEquals(WeatherVisual.RAIN, WeatherCodeMapper.visualFor(63, isDay = true))
        assertEquals(WeatherVisual.SNOW, WeatherCodeMapper.visualFor(73, isDay = true))
        assertEquals(WeatherVisual.STORM, WeatherCodeMapper.visualFor(95, isDay = true))
    }

    @Test
    fun `decodes legacy v1_1 config json seamlessly with v1_2 defaults`() {
        val legacyJson = """
            {
              "configVersion": 1,
              "layoutMode": "CINEMATIC",
              "themeId": "midnight_aurora",
              "greetingText": "Living Room",
              "weatherCity": "Lima"
            }
        """.trimIndent()

        val decoded = LauncherConfigCodec.decodeOrNull(legacyJson)
        assertNotNull(decoded)
        assertEquals("Living Room", decoded!!.greetingText)
        assertEquals("Lima", decoded.weatherCity)
        assertTrue(decoded.autoThemeByTimeOfDay)
        assertEquals(SleepTimerAction.AMBIENT_MODE, decoded.sleepTimerAction)
        assertEquals(RemoteShortcutTokens.defaultBindings, decoded.remoteShortcuts)
    }

    @Test
    fun `sanitizes invalid theme ids back to safe defaults`() {
        val broken = LauncherConfig(
            themeId = "nonexistent_theme",
            dayThemeId = "bad_day",
            eveningThemeId = "bad_evening",
            nightThemeId = "bad_night",
        )
        val clean = LauncherConfigCodec.sanitize(broken)
        assertEquals(WallpaperThemes.MIDNIGHT_AURORA.id, clean.themeId)
        assertEquals(WallpaperThemes.OCEANIC_DUSK.id, clean.dayThemeId)
        assertEquals(WallpaperThemes.CINEMA_AMBER.id, clean.eveningThemeId)
        assertEquals(WallpaperThemes.CARBON_OLED.id, clean.nightThemeId)
    }
}
