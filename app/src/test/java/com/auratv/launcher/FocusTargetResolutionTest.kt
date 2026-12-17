package com.auratv.launcher

import com.auratv.launcher.model.AppItem
import com.auratv.launcher.model.AppRowModel
import com.auratv.launcher.model.BuiltInCategories
import com.auratv.launcher.ui.LauncherViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FocusTargetResolutionTest {

    private fun app(pkg: String, label: String = pkg) = AppItem(
        packageName = pkg,
        label = label,
        activityName = "$pkg.Main",
        isTvApp = true,
        isGame = false,
        isSystemApp = false,
        defaultCategoryId = BuiltInCategories.STREAMING,
        accentColorArgb = 0xFF38BDF8.toInt(),
        hasBanner = true,
    )

    @Test
    fun `preserves exact saved app and row when still present`() {
        val yt = app("com.youtube", "YouTube")
        val spotify = app("com.spotify", "Spotify")
        val rows = listOf(
            AppRowModel(BuiltInCategories.RECENT, "Continue & Recent", apps = listOf(spotify, yt)),
            AppRowModel(BuiltInCategories.STREAMING, "Streaming & Video", apps = listOf(yt)),
        )

        val (resolvedApp, resolvedRow) = LauncherViewModel.resolveFocusedTarget(
            rows = rows,
            visibleApps = listOf(spotify, yt),
            savedApp = yt,
            savedRowId = BuiltInCategories.STREAMING,
        )

        assertEquals(yt, resolvedApp)
        assertEquals(BuiltInCategories.STREAMING, resolvedRow)
    }

    @Test
    fun `rebinds rowId when saved row disappears but app exists in another row`() {
        val yt = app("com.youtube", "YouTube")
        val netflix = app("com.netflix", "Netflix")
        val rows = listOf(
            AppRowModel(BuiltInCategories.STREAMING, "Streaming & Video", apps = listOf(netflix, yt)),
        )

        val (resolvedApp, resolvedRow) = LauncherViewModel.resolveFocusedTarget(
            rows = rows,
            visibleApps = listOf(netflix, yt),
            savedApp = yt,
            savedRowId = BuiltInCategories.RECENT,
        )

        assertEquals(yt, resolvedApp)
        assertEquals(BuiltInCategories.STREAMING, resolvedRow)
    }

    @Test
    fun `falls back to first app in first row when saved app is hidden or removed`() {
        val netflix = app("com.netflix", "Netflix")
        val removed = app("com.removed", "Removed")
        val rows = listOf(
            AppRowModel(BuiltInCategories.STREAMING, "Streaming & Video", apps = listOf(netflix)),
        )

        val (resolvedApp, resolvedRow) = LauncherViewModel.resolveFocusedTarget(
            rows = rows,
            visibleApps = listOf(netflix),
            savedApp = removed,
            savedRowId = BuiltInCategories.RECENT,
        )

        assertEquals(netflix, resolvedApp)
        assertEquals(BuiltInCategories.STREAMING, resolvedRow)
    }

    @Test
    fun `handles empty rows gracefully by falling back to visible apps or null`() {
        val fallback = app("com.only", "Only")
        val (resolvedApp, resolvedRow) = LauncherViewModel.resolveFocusedTarget(
            rows = emptyList(),
            visibleApps = listOf(fallback),
            savedApp = null,
            savedRowId = BuiltInCategories.RECENT,
        )
        assertEquals(fallback, resolvedApp)
        assertNull(resolvedRow)

        val (noneApp, noneRow) = LauncherViewModel.resolveFocusedTarget(
            rows = emptyList(),
            visibleApps = emptyList(),
            savedApp = fallback,
            savedRowId = BuiltInCategories.RECENT,
        )
        assertNull(noneApp)
        assertNull(noneRow)
    }
}
