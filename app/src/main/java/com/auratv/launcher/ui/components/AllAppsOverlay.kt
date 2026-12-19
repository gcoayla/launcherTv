package com.auratv.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auratv.launcher.data.AppArtwork
import com.auratv.launcher.model.AppItem
import com.auratv.launcher.model.CardSize
import com.auratv.launcher.model.CardStyle
import com.auratv.launcher.model.LabelDisplayMode
import com.auratv.launcher.model.LauncherConfig
import com.auratv.launcher.ui.theme.AuraColors
import kotlinx.coroutines.delay

private enum class AppDrawerFilter(val label: String) {
    ALL("All"),
    TV_ONLY("TV Native"),
    SIDELOADED("Sideloaded"),
    HIDDEN("Hidden"),
}

private enum class AppDrawerSort(val label: String) {
    ALPHABETICAL("A–Z"),
    MOST_USED("Most Used"),
    RECENT("Recently Used"),
}

@Composable
fun AllAppsOverlay(
    allApps: List<AppItem>,
    config: LauncherConfig,
    accentColor: Color,
    getArtwork: (String) -> AppArtwork?,
    onLaunchApp: (AppItem) -> Unit,
    onOpenActions: (AppItem) -> Unit,
    onClose: () -> Unit,
) {
    var filter by remember { mutableStateOf(AppDrawerFilter.ALL) }
    var sort by remember { mutableStateOf(AppDrawerSort.ALPHABETICAL) }
    val firstTabFocus = remember { FocusRequester() }
    val interactionEnabled = LocalTvInteractionEnabled.current

    // Restore focus both on initial open AND whenever a stacked AppAction/AppAppearance dialog closes
    LaunchedEffect(interactionEnabled) {
        if (interactionEnabled) {
            delay(30L)
            runCatching { firstTabFocus.requestFocus() }
        }
    }

    val displayedApps = remember(
        allApps,
        config.hiddenPackages,
        config.customAppNames,
        config.launchCounts,
        config.recentLaunches,
        filter,
        sort,
    ) {
        val filtered = when (filter) {
            AppDrawerFilter.ALL -> allApps.filter { it.packageName !in config.hiddenPackages }
            AppDrawerFilter.TV_ONLY -> allApps.filter { it.isTvApp && it.packageName !in config.hiddenPackages }
            AppDrawerFilter.SIDELOADED -> allApps.filter { !it.isTvApp && it.packageName !in config.hiddenPackages }
            AppDrawerFilter.HIDDEN -> allApps.filter { it.packageName in config.hiddenPackages }
        }
        when (sort) {
            AppDrawerSort.ALPHABETICAL -> filtered.sortedBy { config.effectiveLabel(it).lowercase() }
            AppDrawerSort.MOST_USED -> filtered.sortedWith(
                compareByDescending<AppItem> { config.launchCounts[it.packageName] ?: 0 }
                    .thenBy { config.effectiveLabel(it).lowercase() }
            )
            AppDrawerSort.RECENT -> {
                val recentIndex = config.recentLaunches.withIndex().associate { it.value to it.index }
                filtered.sortedWith(
                    compareBy<AppItem> { recentIndex[it.packageName] ?: Int.MAX_VALUE }
                        .thenBy { config.effectiveLabel(it).lowercase() }
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFA060A14))
            .padding(horizontal = 44.dp, vertical = 30.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "All Applications",
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${displayedApps.size} apps • Hold OK or press Menu on any tile for options",
                        color = AuraColors.TextMuted,
                        fontSize = 13.sp,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvPillButton(
                        label = "Sort: ${sort.label}",
                        icon = Icons.AutoMirrored.Rounded.Sort,
                        onClick = {
                            val values = AppDrawerSort.entries
                            sort = values[(sort.ordinal + 1) % values.size]
                        },
                        accentColor = accentColor,
                        compact = true,
                    )
                    TvPillButton(
                        label = "Close",
                        icon = Icons.Rounded.Close,
                        onClick = onClose,
                        compact = true,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppDrawerFilter.entries.forEachIndexed { idx, entry ->
                    TvPillButton(
                        label = entry.label,
                        isActive = filter == entry,
                        accentColor = accentColor,
                        onClick = { filter = entry },
                        compact = true,
                        modifier = if (idx == 0) Modifier.focusRequester(firstTabFocus) else Modifier,
                    )
                }
            }

            if (displayedApps.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (filter == AppDrawerFilter.HIDDEN) "No hidden apps." else "No apps in this view.",
                        color = AuraColors.TextMuted,
                        fontSize = 16.sp,
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 185.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    contentPadding = PaddingValues(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(displayedApps, key = { it.packageName }) { app ->
                        AppCard(
                            app = app,
                            artwork = getArtwork(app.packageName),
                            cardStyle = config.cardStyle,
                            cardSize = CardSize.COMPACT,
                            cornerRadiusDp = config.cardCornerRadiusDp,
                            labelDisplayMode = LabelDisplayMode.ALWAYS,
                            isPinned = app.packageName in config.pinnedPackages,
                            isReordering = false,
                            customLabel = config.effectiveLabel(app),
                            customBannerOverride = config.customAppBanners[app.packageName],
                            customIconOverride = config.customAppIcons[app.packageName],
                            accentColorOverrideArgb = config.customAppAccentColors[app.packageName],
                            onFocused = {},
                            onClick = {
                                onClose()
                                onLaunchApp(app)
                            },
                            onLongClick = { onOpenActions(app) },
                            onReorderMove = {},
                            onReorderDone = {},
                            handleMenuKeyAsLongClick = true,
                            themeAccentColor = accentColor,
                        )
                    }
                }
            }
        }
    }
}
