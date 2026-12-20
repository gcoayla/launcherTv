package com.auratv.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class AppArtwork(
    val banner: ImageBitmap?,
    val icon: ImageBitmap?,
    val accentColorArgb: Int,
)

@Serializable
internal data class CachedAppEntry(
    val packageName: String,
    val label: String,
    val activityName: String,
    val isTvApp: Boolean,
    val isGame: Boolean,
    val isSystemApp: Boolean,
    val defaultCategoryId: String,
    val accentColorArgb: Int,
    val hasBanner: Boolean,
    val lastUpdateTime: Long = 0L,
) {
    fun toAppItem(): AppItem = AppItem(
        packageName = packageName,
        label = label,
        activityName = activityName,
        isTvApp = isTvApp,
        isGame = isGame,
        isSystemApp = isSystemApp,
        defaultCategoryId = defaultCategoryId,
        accentColorArgb = accentColorArgb,
        hasBanner = hasBanner,
    )
}

internal object AppIndexCacheCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    fun encode(entries: List<CachedAppEntry>): String = json.encodeToString(entries)

    fun decodeOrEmpty(raw: String?): List<CachedAppEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<CachedAppEntry>>(raw)
                .filter { it.packageName.isNotBlank() && it.label.isNotBlank() }
                .distinctBy { it.packageName }
        }.getOrDefault(emptyList())
    }
}

class AppRepository(private val context: Context) {

    private data class CachedArtworkEntry(
        val lastUpdateTime: Long,
        val artwork: AppArtwork,
    )

    private val artworkCache = ConcurrentHashMap<String, CachedArtworkEntry>()
    private val accentCachePrefs by lazy {
        context.getSharedPreferences("aura_tv_accent_cache", Context.MODE_PRIVATE)
    }
    private val indexCacheFile: File by lazy {
        File(context.cacheDir, INDEX_CACHE_FILENAME)
    }
    private val artCacheDir: File by lazy {
        File(context.cacheDir, ART_CACHE_DIRNAME)
    }

    @Volatile
    private var lastPersistedEntries: List<CachedAppEntry> = emptyList()

    fun getArtwork(packageName: String): AppArtwork? = artworkCache[packageName]?.artwork

    fun clearArtworkCache() {
        artworkCache.clear()
    }

    /**
     * Reads the lightweight (~4-6 KB) cached app index from cacheDir synchronously so cold start
     * after lmkd can paint the exact previous Home layout on frame 1 with zero loading spinner.
     */
    internal fun readFastCachedEntries(): List<CachedAppEntry> {
        val raw = BackupStorageHelper.readBoundedText(indexCacheFile, MAX_INDEX_CACHE_BYTES)
        val entries = AppIndexCacheCodec.decodeOrEmpty(raw)
        if (entries.isNotEmpty()) {
            lastPersistedEntries = entries
        }
        return entries
    }

    /**
     * Progressive disk artwork hydration: decodes cached micro-WebP banners/icons (~1.5-3 ms each)
     * in priority order (Favorites & top visible shelf first), invoking [onBatchHydrated] once after
     * the priority viewport finishes and once after the remaining rows finish.
     */
    internal suspend fun hydrateArtworkFromDiskCache(
        entries: List<CachedAppEntry>,
        priorityPackages: Set<String>,
        onBatchHydrated: () -> Unit,
    ) = withContext(Dispatchers.IO) {
        if (entries.isEmpty() || !artCacheDir.isDirectory) return@withContext
        val (priority, rest) = entries.partition { it.packageName in priorityPackages }

        var loadedPriority = 0
        for (entry in priority) {
            if (artworkCache[entry.packageName]?.lastUpdateTime == entry.lastUpdateTime) continue
            if (tryLoadDiskArtworkIntoMemory(entry.packageName, entry.lastUpdateTime, entry.hasBanner, entry.accentColorArgb) != null) {
                loadedPriority++
            }
        }
        if (loadedPriority > 0) {
            onBatchHydrated()
        }

        var loadedRest = 0
        for (entry in rest) {
            if (artworkCache[entry.packageName]?.lastUpdateTime == entry.lastUpdateTime) continue
            if (tryLoadDiskArtworkIntoMemory(entry.packageName, entry.lastUpdateTime, entry.hasBanner, entry.accentColorArgb) != null) {
                loadedRest++
            }
        }
        if (loadedRest > 0) {
            onBatchHydrated()
        }
    }

    suspend fun loadInstalledApps(
        priorityPackages: Set<String> = emptySet(),
        onPriorityBatchLoaded: (() -> Unit)? = null,
    ): List<AppItem> = withContext(Dispatchers.IO) {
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

        // Process priority (Favorites / visible top shelf) packages first so banners appear ASAP
        val orderedDiscovered = if (priorityPackages.isNotEmpty()) {
            val (prio, other) = discovered.entries.partition { it.key in priorityPackages }
            prio + other
        } else {
            discovered.entries.toList()
        }

        val entries = mutableListOf<CachedAppEntry>()
        val pendingAccentWrites = HashMap<String, Int>()
        val activeArtFiles = HashSet<String>(orderedDiscovered.size * 2)
        var priorityProcessed = 0
        var notifiedPriority = false
        val priorityCount = if (priorityPackages.isNotEmpty()) {
            discovered.keys.count { it in priorityPackages }
        } else {
            0
        }

        for ((pkg, pair) in orderedDiscovered) {
            val (resolveInfo, isTvApp) = pair
            val entry = runCatching {
                buildAppEntry(pm, pkg, resolveInfo, isTvApp, pendingAccentWrites, activeArtFiles)
            }.getOrNull()
            if (entry != null) {
                entries.add(entry)
            }
            if (priorityCount > 0 && !notifiedPriority) {
                priorityProcessed++
                if (priorityProcessed >= priorityCount) {
                    notifiedPriority = true
                    onPriorityBatchLoaded?.invoke()
                }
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

        val sortedEntries = entries.sortedBy { it.label.lowercase() }
        persistIndexIfChanged(sortedEntries)
        pruneStaleDiskArtwork(activeArtFiles)

        sortedEntries.map { it.toAppItem() }
    }

    private fun buildAppEntry(
        pm: PackageManager,
        pkg: String,
        resolveInfo: ResolveInfo,
        isTvApp: Boolean,
        pendingAccentWrites: MutableMap<String, Int>,
        activeArtFiles: MutableSet<String>,
    ): CachedAppEntry {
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

        activeArtFiles.add(artFileName(pkg, lastUpdateTime, isBanner = true))
        activeArtFiles.add(artFileName(pkg, lastUpdateTime, isBanner = false))

        val cached = artworkCache[pkg]
        val artwork = if (cached != null && cached.lastUpdateTime == lastUpdateTime) {
            cached.artwork
        } else {
            // Try fast micro-WebP cache on disk before opening APK resources via PackageManager
            val cachedAccent = accentCachePrefs.getInt("${pkg}_$lastUpdateTime", 0)
            val fromDisk = if (cachedAccent != 0) {
                tryLoadDiskArtworkIntoMemory(pkg, lastUpdateTime, expectBanner = null, accentArgb = cachedAccent)
            } else {
                null
            }
            fromDisk ?: loadAndCacheArtwork(pm, pkg, resolveInfo, appInfo, lastUpdateTime, pendingAccentWrites)
        }

        return CachedAppEntry(
            packageName = pkg,
            label = label,
            activityName = activityInfo.name ?: "",
            isTvApp = isTvApp,
            isGame = isGame,
            isSystemApp = isSystem,
            defaultCategoryId = AppCategorizer.inferCategory(pkg, label, isGame),
            accentColorArgb = artwork.accentColorArgb,
            hasBanner = artwork.banner != null,
            lastUpdateTime = lastUpdateTime,
        )
    }

    private fun tryLoadDiskArtworkIntoMemory(
        pkg: String,
        lastUpdateTime: Long,
        expectBanner: Boolean?,
        accentArgb: Int,
    ): AppArtwork? {
        val bannerFile = File(artCacheDir, artFileName(pkg, lastUpdateTime, isBanner = true))
        val iconFile = File(artCacheDir, artFileName(pkg, lastUpdateTime, isBanner = false))

        val hasBannerFile = bannerFile.isFile && bannerFile.length() > 0L
        val hasIconFile = iconFile.isFile && iconFile.length() > 0L
        if (!hasBannerFile && !hasIconFile) return null
        if (expectBanner == true && !hasBannerFile) return null

        val bannerBmp = if (hasBannerFile) {
            decodeCachedBitmap(bannerFile, preferRgb565 = true)
        } else {
            null
        }
        val iconBmp = if (hasIconFile) {
            decodeCachedBitmap(iconFile, preferRgb565 = false)
        } else {
            null
        }
        if (bannerBmp == null && iconBmp == null) return null

        val artwork = AppArtwork(
            banner = bannerBmp?.asImageBitmap(),
            icon = iconBmp?.asImageBitmap(),
            accentColorArgb = accentArgb,
        )
        artworkCache[pkg] = CachedArtworkEntry(lastUpdateTime = lastUpdateTime, artwork = artwork)
        return artwork
    }

    private fun decodeCachedBitmap(file: File, preferRgb565: Boolean): Bitmap? {
        return runCatching {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = if (preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
    }

    private fun saveBitmapToDiskCache(bitmap: Bitmap, file: File, quality: Int) {
        runCatching {
            if (!artCacheDir.exists()) artCacheDir.mkdirs()
            val tmp = File(artCacheDir, "${file.name}.tmp")
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            FileOutputStream(tmp).use { out ->
                bitmap.compress(format, quality, out)
            }
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }

    private fun persistIndexIfChanged(entries: List<CachedAppEntry>) {
        if (entries == lastPersistedEntries && indexCacheFile.exists()) return
        runCatching {
            val encoded = AppIndexCacheCodec.encode(entries)
            val tmp = File(context.cacheDir, "$INDEX_CACHE_FILENAME.tmp")
            try {
                tmp.writeText(encoded, Charsets.UTF_8)
                if (!tmp.renameTo(indexCacheFile)) {
                    indexCacheFile.writeText(encoded, Charsets.UTF_8)
                    tmp.delete()
                }
                lastPersistedEntries = entries
            } finally {
                if (tmp.exists()) runCatching { tmp.delete() }
            }
        }
    }

    private fun pruneStaleDiskArtwork(activeFiles: Set<String>) {
        runCatching {
            if (!artCacheDir.isDirectory) return
            artCacheDir.listFiles()?.forEach { file ->
                if (file.isFile && file.name !in activeFiles) {
                    file.delete()
                }
            }
        }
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

        if (bannerBitmap != null) {
            saveBitmapToDiskCache(
                bitmap = bannerBitmap,
                file = File(artCacheDir, artFileName(pkg, lastUpdateTime, isBanner = true)),
                quality = 82,
            )
        }
        if (iconBitmap != null) {
            saveBitmapToDiskCache(
                bitmap = iconBitmap,
                file = File(artCacheDir, artFileName(pkg, lastUpdateTime, isBanner = false)),
                quality = 85,
            )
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
        private const val INDEX_CACHE_FILENAME = "app_index_v1.json"
        private const val ART_CACHE_DIRNAME = "art_cache_v1"
        private const val MAX_INDEX_CACHE_BYTES = 512L * 1024L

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

        internal fun artFileName(packageName: String, lastUpdateTime: Long, isBanner: Boolean): String {
            val safePkg = packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val suffix = if (isBanner) "b" else "i"
            return "${safePkg}_${lastUpdateTime}_$suffix.webp"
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
