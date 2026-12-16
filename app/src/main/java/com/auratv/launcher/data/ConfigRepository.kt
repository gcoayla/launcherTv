package com.auratv.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.auratv.launcher.model.LauncherConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.auraDataStore: DataStore<Preferences> by preferencesDataStore(name = "aura_tv_config")

object LauncherConfigCodec {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
        isLenient = true
    }

    fun encode(config: LauncherConfig): String = json.encodeToString(config)

    fun decodeOrNull(raw: String): LauncherConfig? {
        if (raw.isBlank()) return null
        return runCatching {
            val parsed = json.decodeFromString<LauncherConfig>(raw)
            sanitize(parsed)
        }.getOrNull()
    }

    fun sanitize(config: LauncherConfig): LauncherConfig {
        val validThemeIds = com.auratv.launcher.model.WallpaperThemes.all.map { it.id }.toSet()
        return config.copy(
            themeId = config.themeId.takeIf { it in validThemeIds }
                ?: com.auratv.launcher.model.WallpaperThemes.MIDNIGHT_AURORA.id,
            dayThemeId = config.dayThemeId.takeIf { it in validThemeIds }
                ?: com.auratv.launcher.model.WallpaperThemes.OCEANIC_DUSK.id,
            eveningThemeId = config.eveningThemeId.takeIf { it in validThemeIds }
                ?: com.auratv.launcher.model.WallpaperThemes.CINEMA_AMBER.id,
            nightThemeId = config.nightThemeId.takeIf { it in validThemeIds }
                ?: com.auratv.launcher.model.WallpaperThemes.CARBON_OLED.id,
            wallpaperDimAlpha = config.wallpaperDimAlpha.coerceIn(0.05f, 0.88f),
            cardCornerRadiusDp = config.cardCornerRadiusDp.coerceIn(4, 28),
            greetingText = config.greetingText.take(40).ifBlank { "Aura TV" },
            pinnedPackages = config.pinnedPackages.distinct(),
            recentLaunches = config.recentLaunches.distinct().take(12),
            customAppNames = config.customAppNames
                .mapValues { it.value.trim().take(36) }
                .filterValues { it.isNotBlank() },
            customAppBanners = config.customAppBanners
                .mapValues { it.value.trim() }
                .filterValues { it.isNotBlank() },
            customAppIcons = config.customAppIcons
                .mapValues { it.value.trim() }
                .filterValues { it.isNotBlank() },
            remoteShortcuts = config.remoteShortcuts
                .mapValues { it.value.trim() }
                .filterValues { it.isNotBlank() },
        )
    }
}

class ConfigRepository(private val context: Context) {
    private val configKey = stringPreferencesKey("launcher_config_json")

    val configFlow: Flow<LauncherConfig> = context.auraDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                emit(emptyPreferences())
            }
        }
        .map { prefs ->
            val raw = prefs[configKey] ?: return@map LauncherConfig()
            LauncherConfigCodec.decodeOrNull(raw) ?: LauncherConfig()
        }

    suspend fun update(transform: (LauncherConfig) -> LauncherConfig) {
        context.auraDataStore.edit { prefs ->
            val current = prefs[configKey]?.let { LauncherConfigCodec.decodeOrNull(it) } ?: LauncherConfig()
            val updated = LauncherConfigCodec.sanitize(transform(current))
            prefs[configKey] = LauncherConfigCodec.encode(updated)
        }
    }

    suspend fun replace(config: LauncherConfig) {
        val sanitized = LauncherConfigCodec.sanitize(config)
        context.auraDataStore.edit { prefs ->
            prefs[configKey] = LauncherConfigCodec.encode(sanitized)
        }
    }

    suspend fun resetToDefaults() {
        context.auraDataStore.edit { prefs ->
            prefs[configKey] = LauncherConfigCodec.encode(LauncherConfig())
        }
    }
}
