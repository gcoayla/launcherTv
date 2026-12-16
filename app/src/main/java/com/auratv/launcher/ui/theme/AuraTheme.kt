package com.auratv.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.auratv.launcher.model.WallpaperTheme
import com.auratv.launcher.model.WallpaperThemes

object AuraColors {
    val GlassSurface = Color(0xCC0D1322)
    val GlassCard = Color(0x99141C2F)
    val GlassPill = Color(0x66162036)
    val GlassPillFocused = Color(0xE6F8FAFC)
    val GlassBorder = Color(0x33FFFFFF)
    val GlassBorderStrong = Color(0x66FFFFFF)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xB8E2E8F0)
    val TextMuted = Color(0x80CBD5E1)
    val FocusRing = Color(0xFFF8FAFC)
    val Success = Color(0xFF34D399)
    val Warning = Color(0xFFFBBF24)
    val Danger = Color(0xFFFB7185)
}

private val AuraTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 64.sp,
        letterSpacing = (-1.5).sp,
        color = AuraColors.TextPrimary,
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 36.sp,
        letterSpacing = (-0.5).sp,
        color = AuraColors.TextPrimary,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        letterSpacing = (-0.2).sp,
        color = AuraColors.TextPrimary,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        letterSpacing = 0.sp,
        color = AuraColors.TextPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        color = AuraColors.TextPrimary,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        color = AuraColors.TextSecondary,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.4.sp,
        color = AuraColors.TextSecondary,
    ),
)

@Composable
fun AuraTvTheme(
    wallpaperTheme: WallpaperTheme = WallpaperThemes.MIDNIGHT_AURORA,
    content: @Composable () -> Unit,
) {
    val accent = Color(wallpaperTheme.accentArgb)
    val colorScheme = darkColorScheme(
        primary = accent,
        onPrimary = Color(0xFF060A14),
        secondary = Color(wallpaperTheme.secondaryGlowArgb),
        background = Color(wallpaperTheme.backgroundTopArgb),
        surface = AuraColors.GlassSurface,
        onBackground = AuraColors.TextPrimary,
        onSurface = AuraColors.TextPrimary,
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AuraTypography,
        content = content,
    )
}
