package com.auratv.launcher.model

import androidx.compose.runtime.Immutable

@Immutable
data class CustomBannerPreset(
    val id: String,
    val name: String,
    val startArgb: Long,
    val midArgb: Long,
    val endArgb: Long,
)

@Immutable
data class CustomIconGlyph(
    val id: String,
    val label: String,
)

object AppCustomizationPresets {
    const val BANNER_PREFIX = "preset:"
    const val ICON_PREFIX = "glyph:"

    val bannerPresets: List<CustomBannerPreset> = listOf(
        CustomBannerPreset("neon_cyber", "Neon Cyber", 0xFF0F172A, 0xFF1D4ED8, 0xFF06B6D4),
        CustomBannerPreset("cinema_gold", "Cinema Gold", 0xFF1C140D, 0xFFB45309, 0xFFF59E0B),
        CustomBannerPreset("crimson_stage", "Crimson Stage", 0xFF1A0911, 0xFF9F1239, 0xFFFB7185),
        CustomBannerPreset("emerald_pulse", "Emerald Pulse", 0xFF061B14, 0xFF047857, 0xFF34D399),
        CustomBannerPreset("violet_studio", "Violet Studio", 0xFF150E2A, 0xFF6D28D9, 0xFFC084FC),
        CustomBannerPreset("obsidian_carbon", "Obsidian Glass", 0xFF090B10, 0xFF1E293B, 0xFF475569),
    )

    val iconGlyphs: List<CustomIconGlyph> = listOf(
        CustomIconGlyph("tv", "Live TV"),
        CustomIconGlyph("movie", "Cinema"),
        CustomIconGlyph("play", "Streaming"),
        CustomIconGlyph("music", "Music"),
        CustomIconGlyph("gamepad", "Gaming"),
        CustomIconGlyph("sports", "Sports"),
        CustomIconGlyph("globe", "Browser"),
        CustomIconGlyph("folder", "Files"),
        CustomIconGlyph("star", "Favorite"),
        CustomIconGlyph("bolt", "Utility"),
    )

    val accentColorSwatches: List<Pair<String, Int>> = listOf(
        "Cyan" to 0xFF38BDF8.toInt(),
        "Amber" to 0xFFF59E0B.toInt(),
        "Rose" to 0xFFFB7185.toInt(),
        "Emerald" to 0xFF34D399.toInt(),
        "Violet" to 0xFFA855F7.toInt(),
        "Crimson" to 0xFFEF4444.toInt(),
        "Indigo" to 0xFF6366F1.toInt(),
        "Silver" to 0xFFCBD5E1.toInt(),
    )

    val quickRenamePresets: List<String> = listOf(
        "YouTube",
        "Movies",
        "Live TV",
        "Series",
        "Music",
        "Games",
        "Browser",
        "Files",
    )

    fun bannerPresetByToken(token: String?): CustomBannerPreset? {
        if (token == null || !token.startsWith(BANNER_PREFIX)) return null
        val id = token.removePrefix(BANNER_PREFIX)
        return bannerPresets.firstOrNull { it.id == id }
    }

    fun iconGlyphId(token: String?): String? {
        if (token == null || !token.startsWith(ICON_PREFIX)) return null
        return token.removePrefix(ICON_PREFIX)
    }

    fun isImageReference(token: String?): Boolean {
        if (token.isNullOrBlank()) return false
        return token.startsWith("http://", ignoreCase = true) ||
            token.startsWith("https://", ignoreCase = true) ||
            token.startsWith("file://", ignoreCase = true) ||
            token.startsWith("content://", ignoreCase = true) ||
            token.startsWith("/")
    }
}
