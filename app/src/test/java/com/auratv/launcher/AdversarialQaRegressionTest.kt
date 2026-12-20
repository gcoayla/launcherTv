package com.auratv.launcher

import android.content.Intent
import com.auratv.launcher.data.AppIndexCacheCodec
import com.auratv.launcher.data.AppRepository
import com.auratv.launcher.data.BackupStorageHelper
import com.auratv.launcher.data.CachedAppEntry
import com.auratv.launcher.data.LauncherConfigCodec
import com.auratv.launcher.data.LauncherRowsBuilder
import com.auratv.launcher.model.AppItem
import com.auratv.launcher.model.BuiltInCategories
import com.auratv.launcher.model.CardStyle
import com.auratv.launcher.model.CustomCategory
import com.auratv.launcher.model.LauncherConfig
import com.auratv.launcher.model.LayoutMode
import com.auratv.launcher.safety.SafeIntents
import com.auratv.launcher.ui.components.TvSelectKeyAction
import com.auratv.launcher.ui.components.TvSelectKeyTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class AdversarialQaRegressionTest {

    @Test
    fun `sanitizes duplicate categoryOrder and reserved customCategory ids preventing LazyColumn crashes`() {
        val maliciousJson = """
            {
              "configVersion": 2,
              "categoryOrder": [
                "streaming", "streaming", "favorites", "recent",
                "watch_next_shelf", "music", "nonexistent", "custom_kids", "custom_kids"
              ],
              "customCategories": [
                { "id": "favorites", "title": "Hijack Favorites" },
                { "id": "watch_next_shelf", "title": "Hijack Watch Next" },
                { "id": "streaming", "title": "Shadow Builtin" },
                { "id": "custom_kids", "title": "Kids" },
                { "id": "custom_kids", "title": "Kids Duplicate" },
                { "id": "   ", "title": "Blank ID" }
              ],
              "hiddenCategories": ["music", "nonexistent"],
              "appCategoryOverrides": {
                "com.example.a": "custom_kids",
                "com.example.b": "deleted_cat"
              }
            }
        """.trimIndent()

        val decoded = LauncherConfigCodec.decodeOrNull(maliciousJson)
        assertNotNull(decoded)
        val cfg = decoded!!

        // No duplicate IDs or reserved keys in customCategories or categoryOrder
        assertEquals(listOf(CustomCategory("custom_kids", "Kids")), cfg.customCategories)
        assertEquals(listOf("streaming", "music", "custom_kids"), cfg.categoryOrder)
        assertEquals(setOf("music"), cfg.hiddenCategories)
        assertEquals(mapOf("com.example.a" to "custom_kids"), cfg.appCategoryOverrides)

        // allCategories() must have strictly unique IDs and zero reserved row keys
        val allCats = cfg.allCategories()
        assertEquals(allCats.size, allCats.map { it.id }.distinct().size)
        assertTrue(allCats.none { it.id in BuiltInCategories.reservedRowIds })

        // Even an unsanitized LauncherConfig constructed directly must never emit duplicate row IDs
        val rawUnsanitized = LauncherConfig(
            categoryOrder = listOf("streaming", "streaming", "favorites", "utilities"),
            customCategories = listOf(
                CustomCategory("favorites", "Bad"),
                CustomCategory("custom_dup", "Dup 1"),
                CustomCategory("custom_dup", "Dup 2"),
            ),
            pinnedPackages = listOf("com.netflix.ninja"),
            recentLaunches = listOf("com.netflix.ninja"),
        )
        val apps = listOf(
            AppItem("com.netflix.ninja", "Netflix", "Main", true, false, false, BuiltInCategories.STREAMING, 0xFFE50914.toInt(), true),
            AppItem("com.android.settings", "Settings", "Main", true, false, true, BuiltInCategories.UTILITIES, 0xFF38BDF8.toInt(), false),
        )
        val rows = LauncherRowsBuilder.buildRows(apps, rawUnsanitized)
        assertEquals(rows.size, rows.map { it.id }.distinct().size)
    }

    @Test
    fun `decodes unknown enum constants and null fields gracefully via coerceInputValues`() {
        val futureBackupJson = """
            {
              "configVersion": 99,
              "layoutMode": "FUTURE_3D_CAROUSEL",
              "cardStyle": "HEXAGON_TILE",
              "greetingText": "My Living Room",
              "weatherCity": "Tokyo"
            }
        """.trimIndent()

        val decoded = LauncherConfigCodec.decodeOrNull(futureBackupJson)
        assertNotNull(decoded)
        assertEquals(LayoutMode.CINEMATIC, decoded!!.layoutMode)
        assertEquals(CardStyle.BANNER_16_9, decoded.cardStyle)
        assertEquals("My Living Room", decoded.greetingText)
        assertEquals("Tokyo", decoded.weatherCity)
    }

    @Test
    fun `sanitizes NaN dim alpha and rejects path traversal or unsafe URI schemes`() {
        val hostile = LauncherConfig(
            wallpaperDimAlpha = Float.NaN,
            customWallpaperUrl = "/sdcard/../../etc/passwd",
            customAppBanners = mapOf(
                "com.a" to "javascript:alert(1)",
                "com.b" to "preset:cinema_gold",
                "com.c" to "https://cdn.example.com/banner.webp",
            ),
            customAppIcons = mapOf(
                "com.a" to "file:///data/data/com.auratv.launcher/../other.png",
                "com.b" to "glyph:movie",
            ),
        )
        val clean = LauncherConfigCodec.sanitize(hostile)
        assertEquals(0.38f, clean.wallpaperDimAlpha, 0.001f)
        assertEquals("", clean.customWallpaperUrl)
        assertFalse("com.a" in clean.customAppBanners)
        assertEquals("preset:cinema_gold", clean.customAppBanners["com.b"])
        assertEquals("https://cdn.example.com/banner.webp", clean.customAppBanners["com.c"])
        assertFalse("com.a" in clean.customAppIcons)
        assertEquals("glyph:movie", clean.customAppIcons["com.b"])
    }

    @Test
    fun `watch next intent validator blocks cross-package redirection and dangerous actions`() {
        // Legitimate same-package deep link
        assertTrue(
            SafeIntents.isWatchNextTargetAllowed(
                expectedPackage = "com.netflix.ninja",
                intentPackage = "com.netflix.ninja",
                componentPackage = "com.netflix.ninja",
                action = Intent.ACTION_VIEW,
            )
        )
        // Implicit deep link without component/package (will be explicitly pinned to expectedPackage)
        assertTrue(
            SafeIntents.isWatchNextTargetAllowed(
                expectedPackage = "com.netflix.ninja",
                intentPackage = null,
                componentPackage = null,
                action = Intent.ACTION_VIEW,
            )
        )
        // Cross-package component hijacking
        assertFalse(
            SafeIntents.isWatchNextTargetAllowed(
                expectedPackage = "com.netflix.ninja",
                intentPackage = null,
                componentPackage = "com.android.settings",
                action = Intent.ACTION_VIEW,
            )
        )
        // Cross-package target package hijacking
        assertFalse(
            SafeIntents.isWatchNextTargetAllowed(
                expectedPackage = "com.netflix.ninja",
                intentPackage = "com.evil.app",
                componentPackage = null,
                action = Intent.ACTION_VIEW,
            )
        )
        // Dangerous actions
        assertFalse(
            SafeIntents.isWatchNextTargetAllowed(
                expectedPackage = "com.netflix.ninja",
                intentPackage = "com.netflix.ninja",
                componentPackage = null,
                action = Intent.ACTION_DELETE,
            )
        )
        assertFalse(
            SafeIntents.isWatchNextTargetAllowed(
                expectedPackage = "com.netflix.ninja",
                intentPackage = "com.netflix.ninja",
                componentPackage = null,
                action = "android.intent.action.UNINSTALL_PACKAGE",
            )
        )
        // Missing expected package
        assertFalse(
            SafeIntents.isWatchNextTargetAllowed(
                expectedPackage = "",
                intentPackage = null,
                componentPackage = null,
                action = Intent.ACTION_VIEW,
            )
        )
    }

    @Test
    fun `reordering visible favorites preserves hidden and filtered pinned packages`() {
        val fullPinned = listOf("com.a", "com.hidden", "com.b", "com.sideloaded", "com.c")
        val visiblePinned = listOf("com.a", "com.b", "com.c")

        val movedRight = LauncherRowsBuilder.reorderVisibleWithinFull(
            fullOrder = fullPinned,
            visibleOrder = visiblePinned,
            packageName = "com.a",
            delta = +1,
        )
        assertEquals(listOf("com.b", "com.hidden", "com.a", "com.sideloaded", "com.c"), movedRight)

        val movedLeft = LauncherRowsBuilder.reorderVisibleWithinFull(
            fullOrder = movedRight,
            visibleOrder = listOf("com.b", "com.a", "com.c"),
            packageName = "com.c",
            delta = -1,
        )
        assertEquals(listOf("com.b", "com.hidden", "com.c", "com.sideloaded", "com.a"), movedLeft)
    }

    @Test
    fun `generates unique non-colliding category ids for international and accented titles`() {
        val existing = BuiltInCategories.defaultCategoryOrder.toMutableSet()
        val id1 = LauncherRowsBuilder.uniqueCustomCategoryId("Más", existing)
        existing.add(id1)
        val id2 = LauncherRowsBuilder.uniqueCustomCategoryId("Mís", existing)
        existing.add(id2)
        val id3 = LauncherRowsBuilder.uniqueCustomCategoryId("アニメ", existing)
        existing.add(id3)
        val id4 = LauncherRowsBuilder.uniqueCustomCategoryId("映画", existing)
        existing.add(id4)
        val id5 = LauncherRowsBuilder.uniqueCustomCategoryId("Favorites", existing)

        val generated = listOf(id1, id2, id3, id4, id5)
        assertEquals(generated.size, generated.distinct().size)
        assertTrue(generated.all { it.isNotBlank() && it !in BuiltInCategories.reservedRowIds })
        assertNotEquals(id1, id2)
        assertNotEquals(id3, id4)
    }

    @Test
    fun `fallbackAccentForSeed handles Int MIN_VALUE hashCode without throwing`() {
        // "polygenelubricants".hashCode() == Integer.MIN_VALUE (-2147483648)
        assertEquals(Int.MIN_VALUE, "polygenelubricants".hashCode())
        val color = AppRepository.fallbackAccentForSeed("polygenelubricants")
        assertNotEquals(0, color)
    }

    @Test
    fun `backup storage helper enforces maximum file size bound`() {
        val tempDir = createTempDirectory(prefix = "aura_backup_test").toFile()
        try {
            val small = File(tempDir, "ok.json").apply { writeText("""{"configVersion":2}""") }
            assertEquals("""{"configVersion":2}""", BackupStorageHelper.readBoundedText(small, 1024L))

            val huge = File(tempDir, "huge.json").apply { writeText("x".repeat(2048)) }
            assertNull(BackupStorageHelper.readBoundedText(huge, 1024L))

            val empty = File(tempDir, "empty.json").apply { writeText("") }
            assertNull(BackupStorageHelper.readBoundedText(empty, 1024L))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `hold OK opening dialog swallows carried-over repeats and release KeyUp on newly focused button`() {
        val cardTracker = TvSelectKeyTracker(longPressTimeoutMs = 460L, longPressRepeatThreshold = 5)
        val dialogOpenButtonTracker = TvSelectKeyTracker(longPressTimeoutMs = 480L, longPressRepeatThreshold = 6)

        // 1. User presses and holds OK on an AppCard -> triggers LONG_CLICK while OK is still held
        assertEquals(
            TvSelectKeyAction.NONE,
            cardTracker.onKeyDown(nowMs = 1000L, repeatCount = 0, isLongPressFlag = false, supportsLongClick = true),
        )
        assertEquals(
            TvSelectKeyAction.LONG_CLICK,
            cardTracker.onKeyDown(nowMs = 1470L, repeatCount = 1, isLongPressFlag = true, supportsLongClick = true),
        )

        // 2. AppActionDialog opens and focuses "Open <App>" while user is still holding OK.
        //    Subsequent repeats and the release KeyUp land on "Open <App>" and MUST be swallowed.
        assertEquals(
            TvSelectKeyAction.NONE,
            dialogOpenButtonTracker.onKeyDown(nowMs = 1520L, repeatCount = 2, isLongPressFlag = false, supportsLongClick = false),
        )
        assertEquals(
            TvSelectKeyAction.NONE,
            dialogOpenButtonTracker.onKeyDown(nowMs = 1570L, repeatCount = 3, isLongPressFlag = false, supportsLongClick = false),
        )
        assertEquals(
            TvSelectKeyAction.NONE,
            dialogOpenButtonTracker.onKeyUp(nowMs = 1650L, isCanceled = false, supportsLongClick = false),
        )

        // 3. Even if the release KeyUp had landed on the AppCard before focus moved, it must not fire CLICK.
        assertEquals(
            TvSelectKeyAction.NONE,
            cardTracker.onKeyUp(nowMs = 1650L, isCanceled = false, supportsLongClick = true),
        )

        // 4. Subsequent fresh OK tap on the dialog button works cleanly on the very first press.
        assertEquals(
            TvSelectKeyAction.NONE,
            dialogOpenButtonTracker.onKeyDown(nowMs = 1900L, repeatCount = 0, isLongPressFlag = false, supportsLongClick = false),
        )
        assertEquals(
            TvSelectKeyAction.CLICK,
            dialogOpenButtonTracker.onKeyUp(nowMs = 1980L, isCanceled = false, supportsLongClick = false),
        )
    }

    @Test
    fun `select key tracker distinguishes short tap, non-repeating long hold, and canceled KeyUp`() {
        val tracker = TvSelectKeyTracker(longPressTimeoutMs = 460L, longPressRepeatThreshold = 5)

        // Short tap -> CLICK
        assertEquals(TvSelectKeyAction.NONE, tracker.onKeyDown(100L, 0, false, true))
        assertEquals(TvSelectKeyAction.CLICK, tracker.onKeyUp(220L, false, true))

        // Long hold without KeyDown repeats -> LONG_CLICK on KeyUp
        assertEquals(TvSelectKeyAction.NONE, tracker.onKeyDown(500L, 0, false, true))
        assertEquals(TvSelectKeyAction.LONG_CLICK, tracker.onKeyUp(1020L, false, true))

        // Canceled KeyUp -> NONE
        assertEquals(TvSelectKeyAction.NONE, tracker.onKeyDown(2000L, 0, false, true))
        assertEquals(TvSelectKeyAction.NONE, tracker.onKeyUp(2100L, true, true))
    }

    @Test
    fun `app index cache round trips entries safely and rejects corrupt or duplicate payloads`() {
        val entries = listOf(
            CachedAppEntry(
                packageName = "com.netflix.ninja",
                label = "Netflix",
                activityName = "com.netflix.ninja.MainActivity",
                isTvApp = true,
                isGame = false,
                isSystemApp = false,
                defaultCategoryId = BuiltInCategories.STREAMING,
                accentColorArgb = 0xFFE50914.toInt(),
                hasBanner = true,
                lastUpdateTime = 1734567890L,
            ),
            CachedAppEntry(
                packageName = "com.netflix.ninja",
                label = "Netflix Duplicate",
                activityName = "Main",
                isTvApp = true,
                isGame = false,
                isSystemApp = false,
                defaultCategoryId = BuiltInCategories.STREAMING,
                accentColorArgb = 0xFFE50914.toInt(),
                hasBanner = true,
                lastUpdateTime = 1734567890L,
            ),
            CachedAppEntry(
                packageName = "",
                label = "Invalid Blank Pkg",
                activityName = "",
                isTvApp = false,
                isGame = false,
                isSystemApp = false,
                defaultCategoryId = BuiltInCategories.UTILITIES,
                accentColorArgb = 0,
                hasBanner = false,
            ),
        )

        val encoded = AppIndexCacheCodec.encode(entries)
        val decoded = AppIndexCacheCodec.decodeOrEmpty(encoded)
        assertEquals(1, decoded.size)
        assertEquals("com.netflix.ninja", decoded[0].packageName)
        assertEquals(1734567890L, decoded[0].lastUpdateTime)
        assertEquals("Netflix", decoded[0].toAppItem().label)

        assertTrue(AppIndexCacheCodec.decodeOrEmpty("{corrupt").isEmpty())
        assertTrue(AppIndexCacheCodec.decodeOrEmpty("").isEmpty())
        assertTrue(AppIndexCacheCodec.decodeOrEmpty(null).isEmpty())

        val artName = AppRepository.artFileName("../evil/pkg", 42L, isBanner = true)
        assertFalse(artName.contains("/"))
        assertTrue(artName.endsWith("_42_b.webp"))
    }
}
