package com.auratv.launcher

import com.auratv.launcher.data.LauncherConfigCodec
import com.auratv.launcher.model.CardSize
import com.auratv.launcher.model.CardStyle
import com.auratv.launcher.model.CustomCategory
import com.auratv.launcher.model.LabelDisplayMode
import com.auratv.launcher.model.LauncherConfig
import com.auratv.launcher.model.LayoutMode
import com.auratv.launcher.model.WallpaperThemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LauncherConfigSerializationTest {

    @Test
    fun `round trips complete launcher config cleanly`() {
        val original = LauncherConfig(
            layoutMode = LayoutMode.MINIMAL_DOCK,
            themeId = WallpaperThemes.CINEMA_AMBER.id,
            wallpaperDimAlpha = 0.55f,
            adaptiveFocusGlow = false,
            cardStyle = CardStyle.SQUARE_TILE,
            cardSize = CardSize.LARGE,
            cardCornerRadiusDp = 24,
            labelDisplayMode = LabelDisplayMode.FOCUSED_ONLY,
            use24HourClock = true,
            weatherCity = "Lima",
            weatherLatitude = -12.0464,
            weatherLongitude = -77.0428,
            greetingText = "Living Room",
            pinnedPackages = listOf("com.netflix.ninja", "com.spotify.tv.android"),
            hiddenPackages = setOf("com.bloat.app"),
            customCategories = listOf(CustomCategory("custom_anime", "Anime")),
        )

        val encoded = LauncherConfigCodec.encode(original)
        val decoded = LauncherConfigCodec.decodeOrNull(encoded)

        assertNotNull(decoded)
        assertEquals(original, decoded)
    }

    @Test
    fun `handles corrupted json safely without crashing`() {
        assertNull(LauncherConfigCodec.decodeOrNull(""))
        assertNull(LauncherConfigCodec.decodeOrNull("{broken json"))
        assertNull(LauncherConfigCodec.decodeOrNull("12345"))
    }

    @Test
    fun `sanitizes out of bounds values safely`() {
        val unsafe = LauncherConfig(
            wallpaperDimAlpha = 5.0f,
            cardCornerRadiusDp = -10,
            greetingText = "   ",
            pinnedPackages = listOf("a", "a", "b"),
        )
        val clean = LauncherConfigCodec.sanitize(unsafe)

        assertEquals(0.88f, clean.wallpaperDimAlpha, 0.001f)
        assertEquals(4, clean.cardCornerRadiusDp)
        assertEquals("Aura TV", clean.greetingText)
        assertEquals(listOf("a", "b"), clean.pinnedPackages)
    }
}
