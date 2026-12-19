package com.auratv.launcher.data

import com.auratv.launcher.model.AppItem
import com.auratv.launcher.model.AppRowModel
import com.auratv.launcher.model.BuiltInCategories
import com.auratv.launcher.model.LauncherConfig

object AppCategorizer {

    private val streamingKeywords = listOf(
        "netflix", "youtube", "smarttube", "tizentube", "disney", "amazon.avod",
        "primevideo", "hbo", "wbd.stream", "stremio", "jellyfin", "plex", "kodi",
        "crunchyroll", "twitch", "vlc", "mxtech", "pluto", "tubi", "appletv",
        "paramount", "peacock", "starplus", "vix", "tivimate", "iptv", "cloudstream",
        "nova.video", "mpv", "vimeo", "curiositystream", "mubi", "nebula", "magis",
        "espn", "dazn", "fubo", "sling", "hulu", "directv", "movistar", "clarovideo",
        "mercadolibre.play", "video", "cinema", "movies", "player"
    )

    private val musicKeywords = listOf(
        "spotify", "music", "tidal", "deezer", "soundcloud", "pandora",
        "tunein", "radio", "podcast", "iheart", "symfonium", "ampcast",
        "finamp", "audiobook", "plexamp", "qobuz", "napster"
    )

    private val gameKeywords = listOf(
        "steamlink", "moonlight", "retroarch", "ppsspp", "dolphin", "duckstation",
        "geforcenow", "xbox", "gamepass", "psplay", "chiaki", "play.games",
        "minecraft", "roblox", "parsec", "sunshine", "lemuroid", "aethersx2",
        "nethersx2", "mupen64", "cloudgaming", "emulator"
    )

    fun inferCategory(packageName: String, label: String, isGame: Boolean): String {
        if (isGame) return BuiltInCategories.GAMES
        val pkg = packageName.lowercase()
        val lbl = label.lowercase()

        // Explicit music check before general video (e.g. "YouTube Music" -> Music)
        if (lbl.contains("music") || musicKeywords.any { pkg.contains(it) }) {
            return BuiltInCategories.MUSIC
        }

        if (gameKeywords.any { pkg.contains(it) || lbl.contains(it) }) {
            return BuiltInCategories.GAMES
        }

        if (streamingKeywords.any { pkg.contains(it) } ||
            lbl.contains("tv") && !pkg.contains("settings") && !pkg.contains("launcher") && !pkg.contains("input")
        ) {
            return BuiltInCategories.STREAMING
        }

        return BuiltInCategories.UTILITIES
    }
}

object LauncherRowsBuilder {

    fun visibleApps(
        allApps: List<AppItem>,
        config: LauncherConfig,
        selfPackageName: String = "com.auratv.launcher",
    ): List<AppItem> {
        return allApps.filter { app ->
            app.packageName != selfPackageName &&
                app.packageName !in config.hiddenPackages &&
                (config.showSideloadedApps || app.isTvApp)
        }
    }

    fun effectiveCategoryId(app: AppItem, config: LauncherConfig): String {
        val override = config.appCategoryOverrides[app.packageName]
        val validIds = config.allCategories().map { it.id }.toSet()
        return if (override != null && override in validIds) override else app.defaultCategoryId
    }

    fun buildRows(
        allApps: List<AppItem>,
        config: LauncherConfig,
        selfPackageName: String = "com.auratv.launcher",
    ): List<AppRowModel> {
        val visible = visibleApps(allApps, config, selfPackageName)
        val byPackage = visible.associateBy { it.packageName }
        val rows = mutableListOf<AppRowModel>()

        // 1. Favorites (pinned apps in exact user order)
        val pinnedApps = config.pinnedPackages.mapNotNull { byPackage[it] }
        if (pinnedApps.isNotEmpty()) {
            rows.add(
                AppRowModel(
                    id = BuiltInCategories.FAVORITES,
                    title = BuiltInCategories.defaultTitle(BuiltInCategories.FAVORITES),
                    isSpecialRow = true,
                    apps = pinnedApps,
                )
            )
        }

        // 2. Continue & Recent (optional, excludes exact duplicate if identical to favorites)
        if (config.showRecentRow) {
            val recentApps = config.recentLaunches
                .mapNotNull { byPackage[it] }
                .take(8)
            if (recentApps.isNotEmpty()) {
                rows.add(
                    AppRowModel(
                        id = BuiltInCategories.RECENT,
                        title = BuiltInCategories.defaultTitle(BuiltInCategories.RECENT),
                        isSpecialRow = true,
                        apps = recentApps,
                    )
                )
            }
        }

        // 3. Category shelves in user-defined order
        val grouped = visible.groupBy { effectiveCategoryId(it, config) }
        for (category in config.allCategories()) {
            if (category.id in config.hiddenCategories) continue
            val rawApps = grouped[category.id].orEmpty()
            if (rawApps.isEmpty()) continue
            val orderedApps = applyCustomOrder(rawApps, config.perCategoryAppOrder[category.id].orEmpty())
            rows.add(
                AppRowModel(
                    id = category.id,
                    title = category.title,
                    isSpecialRow = false,
                    apps = orderedApps,
                )
            )
        }

        return rows
    }

    fun applyCustomOrder(apps: List<AppItem>, customOrder: List<String>): List<AppItem> {
        if (customOrder.isEmpty()) {
            return apps.sortedBy { it.label.lowercase() }
        }
        val rank = customOrder.withIndex().associate { it.value to it.index }
        return apps.sortedWith(
            compareBy<AppItem> { rank[it.packageName] ?: Int.MAX_VALUE }
                .thenBy { it.label.lowercase() }
        )
    }

    fun movePackageInOrder(currentVisibleOrder: List<String>, packageName: String, delta: Int): List<String> {
        val index = currentVisibleOrder.indexOf(packageName)
        if (index == -1 || delta == 0) return currentVisibleOrder
        val targetIndex = (index + delta).coerceIn(0, currentVisibleOrder.lastIndex)
        if (targetIndex == index) return currentVisibleOrder
        val mutable = currentVisibleOrder.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(targetIndex, item)
        return mutable
    }

    /**
     * Reorders [packageName] among the currently visible entries while preserving any hidden,
     * filtered, or temporarily uninstalled packages in [fullOrder] at their original positions.
     */
    fun reorderVisibleWithinFull(
        fullOrder: List<String>,
        visibleOrder: List<String>,
        packageName: String,
        delta: Int,
    ): List<String> {
        val updatedVisible = movePackageInOrder(visibleOrder, packageName, delta)
        if (updatedVisible == visibleOrder) return fullOrder

        val visibleSet = visibleOrder.toSet()
        val queue = ArrayDeque(updatedVisible)
        val merged = mutableListOf<String>()
        for (pkg in fullOrder) {
            if (pkg in visibleSet) {
                if (queue.isNotEmpty()) merged.add(queue.removeFirst())
            } else {
                merged.add(pkg)
            }
        }
        while (queue.isNotEmpty()) {
            merged.add(queue.removeFirst())
        }
        return merged.distinct()
    }

    /**
     * Generates a collision-free custom category ID for arbitrary Unicode/ASCII titles
     * without ever colliding with built-in or reserved row keys.
     */
    fun uniqueCustomCategoryId(title: String, existingIds: Set<String>): String {
        val slug = title.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(32)
        val hashSuffix = (title.trim().lowercase().hashCode() and 0x7FFFFFFF).toString(16).take(6)
        val base = if (slug.isNotEmpty()) "custom_$slug" else "custom_$hashSuffix"
        val forbidden = existingIds + BuiltInCategories.reservedRowIds + BuiltInCategories.builtInIds
        if (base !in forbidden) return base
        val hashed = "${base}_$hashSuffix"
        if (hashed !in forbidden) return hashed
        var counter = 2
        while ("${hashed}_$counter" in forbidden) {
            counter++
        }
        return "${hashed}_$counter"
    }
}
