package com.auratv.launcher

import com.auratv.launcher.data.LauncherRowsBuilder
import com.auratv.launcher.model.AppItem
import com.auratv.launcher.model.BuiltInCategories
import com.auratv.launcher.model.CustomCategory
import com.auratv.launcher.model.LauncherConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherRowsBuilderTest {

    private fun fakeApp(
        pkg: String,
        label: String,
        isTv: Boolean = true,
        cat: String = BuiltInCategories.STREAMING,
    ) = AppItem(
        packageName = pkg,
        label = label,
        activityName = "$pkg.Main",
        isTvApp = isTv,
        isGame = cat == BuiltInCategories.GAMES,
        isSystemApp = false,
        defaultCategoryId = cat,
        accentColorArgb = 0xFF38BDF8.toInt(),
        hasBanner = isTv,
    )

    private val sampleApps = listOf(
        fakeApp("com.auratv.launcher", "Aura TV", true, BuiltInCategories.UTILITIES),
        fakeApp("com.netflix.ninja", "Netflix", true, BuiltInCategories.STREAMING),
        fakeApp("com.google.android.youtube.tv", "YouTube", true, BuiltInCategories.STREAMING),
        fakeApp("com.spotify.tv.android", "Spotify", true, BuiltInCategories.MUSIC),
        fakeApp("com.valvesoftware.steamlink", "Steam Link", true, BuiltInCategories.GAMES),
        fakeApp("com.sideload.browser", "Mobile Browser", false, BuiltInCategories.UTILITIES),
    )

    @Test
    fun `excludes self package and hidden apps and respects sideloaded flag`() {
        val config = LauncherConfig(
            showSideloadedApps = false,
            hiddenPackages = setOf("com.spotify.tv.android"),
        )
        val visible = LauncherRowsBuilder.visibleApps(sampleApps, config)
        val pkgs = visible.map { it.packageName }

        assertFalse("com.auratv.launcher" in pkgs)
        assertFalse("com.spotify.tv.android" in pkgs)
        assertFalse("com.sideload.browser" in pkgs)
        assertTrue("com.netflix.ninja" in pkgs)
    }

    @Test
    fun `builds favorites recent and custom categories in exact configured order`() {
        val config = LauncherConfig(
            pinnedPackages = listOf("com.spotify.tv.android", "com.netflix.ninja"),
            recentLaunches = listOf("com.google.android.youtube.tv"),
            customCategories = listOf(CustomCategory("custom_kids", "Kids")),
            categoryOrder = listOf("custom_kids", BuiltInCategories.STREAMING, BuiltInCategories.MUSIC, BuiltInCategories.GAMES, BuiltInCategories.UTILITIES),
            appCategoryOverrides = mapOf("com.google.android.youtube.tv" to "custom_kids"),
        )

        val rows = LauncherRowsBuilder.buildRows(sampleApps, config)

        assertEquals(BuiltInCategories.FAVORITES, rows[0].id)
        assertEquals(listOf("com.spotify.tv.android", "com.netflix.ninja"), rows[0].apps.map { it.packageName })

        assertEquals(BuiltInCategories.RECENT, rows[1].id)
        assertEquals(listOf("com.google.android.youtube.tv"), rows[1].apps.map { it.packageName })

        assertEquals("custom_kids", rows[2].id)
        assertEquals(listOf("com.google.android.youtube.tv"), rows[2].apps.map { it.packageName })

        assertEquals(BuiltInCategories.STREAMING, rows[3].id)
        assertEquals(listOf("com.netflix.ninja"), rows[3].apps.map { it.packageName })
    }

    @Test
    fun `moves packages safely within bounds`() {
        val initial = listOf("a", "b", "c")
        assertEquals(listOf("a", "b", "c"), LauncherRowsBuilder.movePackageInOrder(initial, "a", -1))
        assertEquals(listOf("b", "a", "c"), LauncherRowsBuilder.movePackageInOrder(initial, "a", +1))
        assertEquals(listOf("a", "c", "b"), LauncherRowsBuilder.movePackageInOrder(initial, "c", -1))
        assertEquals(listOf("a", "b", "c"), LauncherRowsBuilder.movePackageInOrder(initial, "c", +1))
        assertEquals(listOf("a", "b", "c"), LauncherRowsBuilder.movePackageInOrder(initial, "missing", +1))
    }
}
