package com.auratv.launcher.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class LayoutMode(val displayName: String, val subtitle: String) {
    CINEMATIC("Cinematic", "Hero spotlight with horizontal app shelves"),
    MINIMAL_DOCK("Minimal Dock", "Ambient centerpiece clock with floating dock"),
    COMPACT_GRID("Compact Grid", "High-density grid of all visible apps"),
}

@Serializable
enum class CardStyle(val displayName: String) {
    BANNER_16_9("16:9 Banner"),
    SQUARE_TILE("Square Tile"),
}

@Serializable
enum class CardSize(val displayName: String, val scaleFactor: Float) {
    COMPACT("Compact", 0.86f),
    MEDIUM("Medium", 1.0f),
    LARGE("Large", 1.16f),
}

@Serializable
enum class LabelDisplayMode(val displayName: String) {
    ALWAYS("Always"),
    FOCUSED_ONLY("Focused Only"),
    HIDDEN("Hidden"),
}

@Serializable
@Immutable
data class CustomCategory(
    val id: String,
    val title: String,
)

object BuiltInCategories {
    const val FAVORITES = "favorites"
    const val RECENT = "recent"
    const val STREAMING = "streaming"
    const val MUSIC = "music"
    const val GAMES = "games"
    const val UTILITIES = "utilities"

    val defaultCategoryOrder: List<String> = listOf(
        STREAMING,
        MUSIC,
        GAMES,
        UTILITIES,
    )

    val builtInIds: Set<String> = defaultCategoryOrder.toSet()

    val reservedRowIds: Set<String> = setOf(
        FAVORITES,
        RECENT,
        "watch_next_shelf",
        "empty_state",
    )

    fun defaultTitle(id: String): String = when (id) {
        FAVORITES -> "Favorites"
        RECENT -> "Continue & Recent"
        STREAMING -> "Streaming & Video"
        MUSIC -> "Music & Audio"
        GAMES -> "Games"
        UTILITIES -> "Apps & Utilities"
        else -> id.replaceFirstChar { it.uppercase() }
    }
}

@Serializable
@Immutable
data class LauncherConfig(
    val configVersion: Int = 2,
    val layoutMode: LayoutMode = LayoutMode.CINEMATIC,
    val themeId: String = WallpaperThemes.MIDNIGHT_AURORA.id,
    val autoThemeByTimeOfDay: Boolean = true,
    val dayThemeId: String = WallpaperThemes.OCEANIC_DUSK.id,
    val eveningThemeId: String = WallpaperThemes.CINEMA_AMBER.id,
    val nightThemeId: String = WallpaperThemes.CARBON_OLED.id,
    val customWallpaperUrl: String = "",
    val rotateLocalWallpapers: Boolean = false,
    val wallpaperDimAlpha: Float = 0.38f,
    val adaptiveFocusGlow: Boolean = true,
    val cardStyle: CardStyle = CardStyle.BANNER_16_9,
    val cardSize: CardSize = CardSize.MEDIUM,
    val cardCornerRadiusDp: Int = 16,
    val labelDisplayMode: LabelDisplayMode = LabelDisplayMode.ALWAYS,
    val use24HourClock: Boolean = false,
    val showDate: Boolean = true,
    val showWeather: Boolean = true,
    val weatherCity: String = "",
    val weatherLatitude: Double? = null,
    val weatherLongitude: Double? = null,
    val weatherUseFahrenheit: Boolean = false,
    val greetingText: String = "Aura TV",
    val showSideloadedApps: Boolean = true,
    val showHeroSpotlight: Boolean = true,
    val showRecentRow: Boolean = true,
    val showWatchNextRow: Boolean = true,
    val showNowPlayingPill: Boolean = true,
    val focusSoundEffects: Boolean = false,
    val oledCalmMode: Boolean = false,
    val sleepTimerAction: SleepTimerAction = SleepTimerAction.AMBIENT_MODE,
    val remoteShortcuts: Map<String, String> = RemoteShortcutTokens.defaultBindings,
    val pinnedPackages: List<String> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val appCategoryOverrides: Map<String, String> = emptyMap(),
    val customAppNames: Map<String, String> = emptyMap(),
    val customAppBanners: Map<String, String> = emptyMap(),
    val customAppIcons: Map<String, String> = emptyMap(),
    val customAppAccentColors: Map<String, Int> = emptyMap(),
    val categoryOrder: List<String> = BuiltInCategories.defaultCategoryOrder,
    val customCategories: List<CustomCategory> = emptyList(),
    val hiddenCategories: Set<String> = emptySet(),
    val perCategoryAppOrder: Map<String, List<String>> = emptyMap(),
    val recentLaunches: List<String> = emptyList(),
    val launchCounts: Map<String, Int> = emptyMap(),
) {
    fun effectiveLabel(app: AppItem): String =
        customAppNames[app.packageName]?.takeIf { it.isNotBlank() } ?: app.label

    fun effectiveAccentArgb(app: AppItem): Int =
        customAppAccentColors[app.packageName] ?: app.accentColorArgb

    fun allCategories(): List<CustomCategory> {
        val builtIns = BuiltInCategories.defaultCategoryOrder.map {
            CustomCategory(it, BuiltInCategories.defaultTitle(it))
        }
        val safeCustom = customCategories
            .filter { cat ->
                cat.id.isNotBlank() &&
                    cat.id !in BuiltInCategories.reservedRowIds &&
                    cat.id !in BuiltInCategories.builtInIds
            }
            .distinctBy { it.id }
        val combined = builtIns + safeCustom
        val byId = combined.associateBy { it.id }
        val seen = HashSet<String>(combined.size)
        val ordered = mutableListOf<CustomCategory>()
        for (id in categoryOrder) {
            val cat = byId[id] ?: continue
            if (seen.add(cat.id)) {
                ordered.add(cat)
            }
        }
        for (cat in combined) {
            if (seen.add(cat.id)) {
                ordered.add(cat)
            }
        }
        return ordered
    }
}
