package com.auratv.launcher

import com.auratv.launcher.data.AppCategorizer
import com.auratv.launcher.model.BuiltInCategories
import org.junit.Assert.assertEquals
import org.junit.Test

class AppCategorizerTest {

    @Test
    fun `detects streaming video apps accurately`() {
        assertEquals(BuiltInCategories.STREAMING, AppCategorizer.inferCategory("com.netflix.ninja", "Netflix", false))
        assertEquals(BuiltInCategories.STREAMING, AppCategorizer.inferCategory("com.google.android.youtube.tv", "YouTube", false))
        assertEquals(BuiltInCategories.STREAMING, AppCategorizer.inferCategory("com.stremio.one", "Stremio", false))
        assertEquals(BuiltInCategories.STREAMING, AppCategorizer.inferCategory("org.jellyfin.androidtv", "Jellyfin", false))
        assertEquals(BuiltInCategories.STREAMING, AppCategorizer.inferCategory("org.xbmc.kodi", "Kodi", false))
        assertEquals(BuiltInCategories.STREAMING, AppCategorizer.inferCategory("com.liskovsoft.smarttubetv.beta", "SmartTube", false))
    }

    @Test
    fun `prioritizes music over generic video keywords`() {
        assertEquals(BuiltInCategories.MUSIC, AppCategorizer.inferCategory("com.spotify.tv.android", "Spotify", false))
        assertEquals(BuiltInCategories.MUSIC, AppCategorizer.inferCategory("com.google.android.youtube.tvmusic", "YouTube Music", false))
        assertEquals(BuiltInCategories.MUSIC, AppCategorizer.inferCategory("com.aspiro.tidal", "TIDAL", false))
    }

    @Test
    fun `detects games via flag and known gaming packages`() {
        assertEquals(BuiltInCategories.GAMES, AppCategorizer.inferCategory("com.example.arcade", "Arcade Racer", true))
        assertEquals(BuiltInCategories.GAMES, AppCategorizer.inferCategory("com.valvesoftware.steamlink", "Steam Link", false))
        assertEquals(BuiltInCategories.GAMES, AppCategorizer.inferCategory("com.limelight", "Moonlight", false))
        assertEquals(BuiltInCategories.GAMES, AppCategorizer.inferCategory("com.retroarch.aarch64", "RetroArch", false))
    }

    @Test
    fun `falls back to utilities for non-media apps`() {
        assertEquals(BuiltInCategories.UTILITIES, AppCategorizer.inferCategory("com.android.tv.settings", "Settings", false))
        assertEquals(BuiltInCategories.UTILITIES, AppCategorizer.inferCategory("com.lonelycatgames.Xplore", "X-plore", false))
        assertEquals(BuiltInCategories.UTILITIES, AppCategorizer.inferCategory("org.mozilla.tv.firefox", "Firefox", false))
    }
}
