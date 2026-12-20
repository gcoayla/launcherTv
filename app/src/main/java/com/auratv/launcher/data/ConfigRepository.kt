package com.auratv.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.auratv.launcher.model.BuiltInCategories
import com.auratv.launcher.model.CustomCategory
import com.auratv.launcher.model.LauncherConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.auraDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aura_tv_config",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

object LauncherConfigCodec {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
        isLenient = true
        coerceInputValues = true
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
        val cleanCustomCategories = config.customCategories
            .map { cat ->
                CustomCategory(
                    id = cat.id.trim().take(64),
                    title = cat.title.trim().take(36),
                )
            }
            .filter { cat ->
                cat.id.isNotBlank() &&
                    cat.title.isNotBlank() &&
                    cat.id !in BuiltInCategories.reservedRowIds &&
                    cat.id !in BuiltInCategories.builtInIds
            }
            .distinctBy { it.id }

        val validCategoryIds = (BuiltInCategories.defaultCategoryOrder + cleanCustomCategories.map { it.id }).toSet()
        val cleanCategoryOrder = config.categoryOrder
            .map { it.trim() }
            .filter { it in validCategoryIds }
            .distinct()
            .ifEmpty { BuiltInCategories.defaultCategoryOrder }

        return config.copy(
            themeId = config.themeId.takeIf { it in validThemeIds }
                ?: com.auratv.launcher.model.WallpaperThemes.MIDNIGHT_AURORA.id,
            dayThemeId = config.dayThemeId.takeIf { it in validThemeIds }
                ?: com.auratv.launcher.model.WallpaperThemes.OCEANIC_DUSK.id,
            eveningThemeId = config.eveningThemeId.takeIf { it in validThemeIds }
                ?: com.auratv.launcher.model.WallpaperThemes.CINEMA_AMBER.id,
            nightThemeId = config.nightThemeId.takeIf { it in validThemeIds }
                ?: com.auratv.launcher.model.WallpaperThemes.CARBON_OLED.id,
            customWallpaperUrl = sanitizeMediaReference(config.customWallpaperUrl),
            wallpaperDimAlpha = config.wallpaperDimAlpha.takeIf { it.isFinite() }?.coerceIn(0.05f, 0.88f) ?: 0.38f,
            cardCornerRadiusDp = config.cardCornerRadiusDp.coerceIn(4, 28),
            greetingText = config.greetingText.take(40).ifBlank { "Aura TV" },
            pinnedPackages = config.pinnedPackages.filter { it.isNotBlank() }.distinct(),
            hiddenPackages = config.hiddenPackages.filter { it.isNotBlank() }.toSet(),
            recentLaunches = config.recentLaunches.filter { it.isNotBlank() }.distinct().take(12),
            customCategories = cleanCustomCategories,
            categoryOrder = cleanCategoryOrder,
            hiddenCategories = config.hiddenCategories.filter { it in validCategoryIds }.toSet(),
            appCategoryOverrides = config.appCategoryOverrides
                .filterKeys { it.isNotBlank() }
                .filterValues { it in validCategoryIds },
            perCategoryAppOrder = config.perCategoryAppOrder
                .filterKeys { it in validCategoryIds }
                .mapValues { (_, list) -> list.filter { it.isNotBlank() }.distinct() },
            customAppNames = config.customAppNames
                .mapValues { it.value.trim().take(36) }
                .filterValues { it.isNotBlank() },
            customAppBanners = config.customAppBanners
                .mapValues { sanitizeMediaReference(it.value) }
                .filterValues { it.isNotBlank() },
            customAppIcons = config.customAppIcons
                .mapValues { sanitizeMediaReference(it.value) }
                .filterValues { it.isNotBlank() },
            remoteShortcuts = config.remoteShortcuts
                .mapValues { it.value.trim() }
                .filterValues { it.isNotBlank() },
        )
    }

    internal fun sanitizeMediaReference(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.contains("..") || trimmed.contains('\u0000')) return ""
        val lower = trimmed.lowercase()
        val allowed = lower.startsWith("preset:") ||
            lower.startsWith("glyph:") ||
            lower.startsWith("https://") ||
            lower.startsWith("http://") ||
            lower.startsWith("file://") ||
            lower.startsWith("content://") ||
            trimmed.startsWith("/")
        return if (allowed) trimmed else ""
    }
}

class ConfigRepository(private val context: Context) {
    private val configKey = stringPreferencesKey("launcher_config_json")
    private val snapshotPrefs by lazy {
        context.getSharedPreferences(SNAPSHOT_PREFS_NAME, Context.MODE_PRIVATE)
    }

    /**
     * Fast (~1-2 ms) synchronous snapshot read used strictly as the initial StateFlow value on
     * cold start so frame 1 renders with the user's real theme, layout, and Favorites instead of
     * flashing default values while DataStore finishes its async disk read.
     */
    fun readFastSnapshotOrDefault(): LauncherConfig {
        val raw = runCatching { snapshotPrefs.getString(SNAPSHOT_KEY, null) }.getOrNull()
        return raw?.let { LauncherConfigCodec.decodeOrNull(it) } ?: LauncherConfig()
    }

    private fun writeSnapshot(encodedJson: String) {
        runCatching {
            val current = snapshotPrefs.getString(SNAPSHOT_KEY, null)
            if (current != encodedJson) {
                snapshotPrefs.edit().putString(SNAPSHOT_KEY, encodedJson).apply()
            }
        }
    }

    val configFlow: Flow<LauncherConfig> = context.auraDataStore.data
        .catch {
            emit(emptyPreferences())
        }
        .map { prefs ->
            val raw = prefs[configKey] ?: return@map LauncherConfig()
            val decoded = LauncherConfigCodec.decodeOrNull(raw) ?: LauncherConfig()
            writeSnapshot(LauncherConfigCodec.encode(decoded))
            decoded
        }

    suspend fun update(transform: (LauncherConfig) -> LauncherConfig): Boolean {
        return runCatching {
            var encodedOut = ""
            context.auraDataStore.edit { prefs ->
                val current = prefs[configKey]?.let { LauncherConfigCodec.decodeOrNull(it) } ?: LauncherConfig()
                val updated = LauncherConfigCodec.sanitize(transform(current))
                encodedOut = LauncherConfigCodec.encode(updated)
                prefs[configKey] = encodedOut
            }
            if (encodedOut.isNotEmpty()) writeSnapshot(encodedOut)
            true
        }.getOrDefault(false)
    }

    suspend fun replace(config: LauncherConfig): Boolean {
        val sanitized = LauncherConfigCodec.sanitize(config)
        val encoded = LauncherConfigCodec.encode(sanitized)
        return runCatching {
            context.auraDataStore.edit { prefs ->
                prefs[configKey] = encoded
            }
            writeSnapshot(encoded)
            true
        }.getOrDefault(false)
    }

    suspend fun resetToDefaults(): Boolean {
        val encoded = LauncherConfigCodec.encode(LauncherConfig())
        return runCatching {
            context.auraDataStore.edit { prefs ->
                prefs[configKey] = encoded
            }
            writeSnapshot(encoded)
            true
        }.getOrDefault(false)
    }

    companion object {
        private const val SNAPSHOT_PREFS_NAME = "aura_tv_config_snapshot"
        private const val SNAPSHOT_KEY = "snapshot_json"
    }
}
