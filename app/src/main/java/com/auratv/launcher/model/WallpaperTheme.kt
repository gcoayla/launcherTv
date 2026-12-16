package com.auratv.launcher.model

import androidx.compose.runtime.Immutable

@Immutable
data class WallpaperTheme(
    val id: String,
    val name: String,
    val description: String,
    val backgroundTopArgb: Long,
    val backgroundMidArgb: Long,
    val backgroundBottomArgb: Long,
    val primaryGlowArgb: Long,
    val secondaryGlowArgb: Long,
    val accentArgb: Long,
)

object WallpaperThemes {
    val MIDNIGHT_AURORA = WallpaperTheme(
        id = "midnight_aurora",
        name = "Midnight Aurora",
        description = "Deep obsidian indigo with luminous cyan & violet glow",
        backgroundTopArgb = 0xFF060A14,
        backgroundMidArgb = 0xFF0D162B,
        backgroundBottomArgb = 0xFF14112B,
        primaryGlowArgb = 0xFF38BDF8,
        secondaryGlowArgb = 0xFFA855F7,
        accentArgb = 0xFF38BDF8,
    )

    val CINEMA_AMBER = WallpaperTheme(
        id = "cinema_amber",
        name = "Cinema Amber",
        description = "Warm theater charcoal with soft golden spotlight",
        backgroundTopArgb = 0xFF0C0908,
        backgroundMidArgb = 0xFF1A130E,
        backgroundBottomArgb = 0xFF21160F,
        primaryGlowArgb = 0xFFF59E0B,
        secondaryGlowArgb = 0xFFEA580C,
        accentArgb = 0xFFFBBF24,
    )

    val OCEANIC_DUSK = WallpaperTheme(
        id = "oceanic_dusk",
        name = "Oceanic Dusk",
        description = "Abyssal teal & slate twilight",
        backgroundTopArgb = 0xFF050D12,
        backgroundMidArgb = 0xFF0B1F2A,
        backgroundBottomArgb = 0xFF0E2938,
        primaryGlowArgb = 0xFF2DD4BF,
        secondaryGlowArgb = 0xFF0EA5E9,
        accentArgb = 0xFF2DD4BF,
    )

    val CRIMSON_NOIR = WallpaperTheme(
        id = "crimson_noir",
        name = "Crimson Noir",
        description = "Velvet dark plum with subtle rose cinema light",
        backgroundTopArgb = 0xFF0D060B,
        backgroundMidArgb = 0xFF1E0D18,
        backgroundBottomArgb = 0xFF260F1C,
        primaryGlowArgb = 0xFFFB7185,
        secondaryGlowArgb = 0xFFC084FC,
        accentArgb = 0xFFFB7185,
    )

    val EMERALD_MIST = WallpaperTheme(
        id = "emerald_mist",
        name = "Emerald Mist",
        description = "Quiet forest obsidian with soft jade luminescence",
        backgroundTopArgb = 0xFF060D0A,
        backgroundMidArgb = 0xFF0D2018,
        backgroundBottomArgb = 0xFF10281F,
        primaryGlowArgb = 0xFF34D399,
        secondaryGlowArgb = 0xFF22D3EE,
        accentArgb = 0xFF34D399,
    )

    val CARBON_OLED = WallpaperTheme(
        id = "carbon_oled",
        name = "Carbon OLED",
        description = "True-black OLED canvas with crisp silver focus",
        backgroundTopArgb = 0xFF000000,
        backgroundMidArgb = 0xFF080A0E,
        backgroundBottomArgb = 0xFF0E1117,
        primaryGlowArgb = 0xFF94A3B8,
        secondaryGlowArgb = 0xFF475569,
        accentArgb = 0xFFE2E8F0,
    )

    val all: List<WallpaperTheme> = listOf(
        MIDNIGHT_AURORA,
        CINEMA_AMBER,
        OCEANIC_DUSK,
        CRIMSON_NOIR,
        EMERALD_MIST,
        CARBON_OLED,
    )

    fun byId(id: String): WallpaperTheme = all.firstOrNull { it.id == id } ?: MIDNIGHT_AURORA
}
