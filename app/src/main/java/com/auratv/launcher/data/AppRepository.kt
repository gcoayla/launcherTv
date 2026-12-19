package com.auratv.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.palette.graphics.Palette
import com.auratv.launcher.model.AppItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class AppArtwork(
    val banner: ImageBitmap?,
    val icon: ImageBitmap?,
    val accentColorArgb: Int,
)

class AppRepository(private val context: Context) {

    private data class CachedArtworkEntry(
        val lastUpdateTime: Long,
        val artwork: AppArtwork,
    )

    private val artworkCache = ConcurrentHashMap<String, CachedArtworkEntry>()
    private val accentCachePrefs by lazy {
        context.getSharedPreferences("aura_tv_accent_cache", Context.MODE_PRIVATE)
    }

    fun getArtwork(packageName: String): AppArtwork? = artworkCache[packageName]?.artwork

    fun clearArtworkCache() {
        artworkCache.clear()
    }

    suspend fun loadInstalledApps(): List<AppItem> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val discovered = LinkedHashMap<String, Pair<ResolveInfo, Boolean>>()

        // 1. Native Android TV (Leanback) apps first
        val leanbackIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        queryActivitiesSafe(pm, leanbackIntent).forEach { info ->
            val pkg = info.activityInfo?.packageName ?: return@forEach
            if (pkg == context.packageName) return@forEach
            discovered.putIfAbsent(pkg, info to true)
        }

        // 2. Standard / sideloaded apps
        val standardIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        queryActivitiesSafe(pm, standardIntent).forEach { info ->
            val pkg = info.activityInfo?.packageName ?: return@forEach
            if (pkg == context.packageName) return@forEach
            discovered.putIfAbsent(pkg, info to false)
        }

        val items = mutableListOf<AppItem>()
        val pendingAccentWrites = HashMap<String, Int>()
        for ((pkg, pair) in discovered) {
            val (resolveInfo, isTvApp) = pair
            val item = runCatching {
                buildAppItem(pm, pkg, resolveInfo, isTvApp, pendingAccentWrites)
            }.getOrNull()
            if (item != null) {
                items.add(item)
            }
        }

        // Prune uninstalled packages from in-memory artwork cache so RAM stays bounded
        val activePackages = discovered.keys
        artworkCache.keys.removeIf { it !in activePackages }

        if (pendingAccentWrites.isNotEmpty()) {
            accentCachePrefs.edit().apply {
                pendingAccentWrites.forEach { (k, v) -> putInt(k, v) }
            }.apply()
        }

        items.sortedBy { it.label.lowercase() }
    }

    private fun buildAppItem(
        pm: PackageManager,
        pkg: String,
        resolveInfo: ResolveInfo,
        isTvApp: Boolean,
        pendingAccentWrites: MutableMap<String, Int>,
    ): AppItem {
        val activityInfo = resolveInfo.activityInfo
        val appInfo = activityInfo.applicationInfo
        val label = runCatching { resolveInfo.loadLabel(pm)?.toString() }
            .getOrNull()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: pkg

        val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        @Suppress("DEPRECATION")
        val isLegacyGame = (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
        val isCategoryGame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appInfo.category == ApplicationInfo.CATEGORY_GAME
        } else {
            false
        }
        val isGame = isLegacyGame || isCategoryGame

        val lastUpdateTime = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L)).lastUpdateTime
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, 0).lastUpdateTime
            }
        }.getOrDefault(0L)

        val cached = artworkCache[pkg]
        val artwork = if (cached != null && cached.lastUpdateTime == lastUpdateTime) {
            cached.artwork
        } else {
            loadAndCacheArtwork(pm, pkg, resolveInfo, appInfo, lastUpdateTime, pendingAccentWrites)
        }

        return AppItem(
            packageName = pkg,
            label = label,
            activityName = activityInfo.name ?: "",
            isTvApp = isTvApp,
            isGame = isGame,
            isSystemApp = isSystem,
            defaultCategoryId = AppCategorizer.inferCategory(pkg, label, isGame),
            accentColorArgb = artwork.accentColorArgb,
            hasBanner = artwork.banner != null,
        )
    }

    private fun loadAndCacheArtwork(
        pm: PackageManager,
        pkg: String,
        resolveInfo: ResolveInfo,
        appInfo: ApplicationInfo,
        lastUpdateTime: Long,
        pendingAccentWrites: MutableMap<String, Int>,
    ): AppArtwork {
        val bannerDrawable = runCatching {
            resolveInfo.activityInfo.loadBanner(pm)
                ?: appInfo.loadBanner(pm)
                ?: pm.getApplicationBanner(pkg)
        }.getOrNull()

        val iconDrawable = runCatching {
            resolveInfo.loadIcon(pm) ?: pm.getApplicationIcon(pkg)
        }.getOrNull()

        val bannerBitmap = bannerDrawable?.let {
            drawableToBitmap(it, maxW = 400, maxH = 225, preferRgb565 = true)
        }
        val iconBitmap = iconDrawable?.let {
            drawableToBitmap(it, maxW = 160, maxH = 160, preferRgb565 = false)
        }

        val cacheKey = "${pkg}_$lastUpdateTime"
        val cachedAccent = accentCachePrefs.getInt(cacheKey, 0)
        val accentArgb = if (cachedAccent != 0) {
            cachedAccent
        } else {
            val extracted = extractAccentColor(bannerBitmap ?: iconBitmap, pkg)
            pendingAccentWrites[cacheKey] = extracted
            extracted
        }

        val artwork = AppArtwork(
            banner = bannerBitmap?.asImageBitmap(),
            icon = iconBitmap?.asImageBitmap(),
            accentColorArgb = accentArgb,
        )
        artworkCache[pkg] = CachedArtworkEntry(lastUpdateTime = lastUpdateTime, artwork = artwork)
        return artwork
    }

    private fun extractAccentColor(bitmap: Bitmap?, fallbackSeed: String): Int {
        if (bitmap != null) {
            val palette = runCatching { Palette.from(bitmap).maximumColorCount(12).generate() }.getOrNull()
            val candidate = palette?.getVibrantColor(0)?.takeIf { it != 0 }
                ?: palette?.getLightVibrantColor(0)?.takeIf { it != 0 }
                ?: palette?.getDominantColor(0)?.takeIf { it != 0 }
                ?: palette?.getMutedColor(0)?.takeIf { it != 0 }
            if (candidate != null && candidate != 0) {
                return candidate
            }
        }
        return fallbackAccentForSeed(fallbackSeed)
    }

    companion object {
        private val paletteFallbacks = intArrayOf(
            0xFF38BDF8.toInt(),
            0xFF818CF8.toInt(),
            0xFFF472B6.toInt(),
            0xFF34D399.toInt(),
            0xFFFBBF24.toInt(),
            0xFFFB7185.toInt(),
        )

        internal fun fallbackAccentForSeed(fallbackSeed: String): Int {
            val positiveHash = fallbackSeed.hashCode() and 0x7FFFFFFF
            return paletteFallbacks[positiveHash % paletteFallbacks.size]
        }
    }

    private fun drawableToBitmap(
        drawable: Drawable,
        maxW: Int,
        maxH: Int,
        preferRgb565: Boolean,
    ): Bitmap? {
        return runCatching {
            @Suppress("DEPRECATION")
            val isOpaque = drawable.opacity == android.graphics.PixelFormat.OPAQUE
            val config = if (preferRgb565 && isOpaque) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888

            if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
                val src = drawable.bitmap
                if (src.width <= maxW && src.height <= maxH) {
                    return@runCatching src
                }
                val ratio = minOf(maxW.toFloat() / src.width, maxH.toFloat() / src.height)
                val targetW = (src.width * ratio).toInt().coerceAtLeast(1)
                val targetH = (src.height * ratio).toInt().coerceAtLeast(1)
                return@runCatching Bitmap.createScaledBitmap(src, targetW, targetH, true)
            }

            val intrinsicW = drawable.intrinsicWidth.takeIf { it > 0 } ?: maxW
            val intrinsicH = drawable.intrinsicHeight.takeIf { it > 0 } ?: maxH
            val ratio = minOf(1f, minOf(maxW.toFloat() / intrinsicW, maxH.toFloat() / intrinsicH))
            val width = (intrinsicW * ratio).toInt().coerceIn(1, maxW)
            val height = (intrinsicH * ratio).toInt().coerceIn(1, maxH)

            val bitmap = Bitmap.createBitmap(width, height, config)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap
        }.getOrNull()
    }

    private fun queryActivitiesSafe(pm: PackageManager, intent: Intent): List<ResolveInfo> {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
        }.getOrDefault(emptyList())
    }
}
