package com.auratv.launcher

import com.auratv.launcher.data.LauncherConfigCodec
import com.auratv.launcher.model.AppCustomizationPresets
import com.auratv.launcher.model.AppItem
import com.auratv.launcher.model.BuiltInCategories
import com.auratv.launcher.model.LauncherConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCustomizationTest {

    @Test
    fun `resolves custom banner presets glyphs and image references`() {
        val banner = AppCustomizationPresets.bannerPresetByToken("preset:cinema_gold")
        assertNotNull(banner)
        assertEquals("Cinema Gold", banner!!.name)
        assertNull(AppCustomizationPresets.bannerPresetByToken("https://example.com/banner.png"))

        assertEquals("movie", AppCustomizationPresets.iconGlyphId("glyph:movie"))
        assertNull(AppCustomizationPresets.iconGlyphId("/sdcard/AuraTV/icons/app.png"))

        assertTrue(AppCustomizationPresets.isImageReference("https://cdn.example.com/art.jpg"))
        assertTrue(AppCustomizationPresets.isImageReference("/sdcard/AuraTV/banners/com.netflix.ninja.png"))
        assertFalse(AppCustomizationPresets.isImageReference("preset:neon_cyber"))
        assertFalse(AppCustomizationPresets.isImageReference("glyph:tv"))
    }

    @Test
    fun `round trips custom icons banners names and living room toggles`() {
        val original = LauncherConfig(
            showWatchNextRow = true,
            showNowPlayingPill = true,
            focusSoundEffects = true,
            oledCalmMode = true,
            customAppNames = mapOf("com.liskovsoft.smarttubetv.beta" to "YouTube"),
            customAppBanners = mapOf("com.liskovsoft.smarttubetv.beta" to "preset:crimson_stage"),
            customAppIcons = mapOf("com.liskovsoft.smarttubetv.beta" to "glyph:play"),
            customAppAccentColors = mapOf("com.liskovsoft.smarttubetv.beta" to 0xFFEF4444.toInt()),
        )

        val encoded = LauncherConfigCodec.encode(original)
        val decoded = LauncherConfigCodec.decodeOrNull(encoded)
        assertEquals(original, decoded)

        val app = AppItem(
            packageName = "com.liskovsoft.smarttubetv.beta",
            label = "SmartTube Beta",
            activityName = "Main",
            isTvApp = true,
            isGame = false,
            isSystemApp = false,
            defaultCategoryId = BuiltInCategories.STREAMING,
            accentColorArgb = 0xFF112233.toInt(),
            hasBanner = true,
        )
        assertEquals("YouTube", decoded!!.effectiveLabel(app))
        assertEquals(0xFFEF4444.toInt(), decoded.effectiveAccentArgb(app))
    }

    @Test
    fun `sanitizes blank custom app names and banners`() {
        val messy = LauncherConfig(
            customAppNames = mapOf("a" to "   ", "b" to "  Cinema  "),
            customAppBanners = mapOf("a" to "", "b" to "  preset:neon_cyber  "),
        )
        val clean = LauncherConfigCodec.sanitize(messy)
        assertFalse("a" in clean.customAppNames)
        assertEquals("Cinema", clean.customAppNames["b"])
        assertFalse("a" in clean.customAppBanners)
        assertEquals("preset:neon_cyber", clean.customAppBanners["b"])
    }
}
