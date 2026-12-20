package com.auratv.launcher.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auratv.launcher.R
import com.auratv.launcher.data.LauncherRowsBuilder
import com.auratv.launcher.model.AppRowModel
import com.auratv.launcher.model.BuiltInCategories
import com.auratv.launcher.model.CardStyle
import com.auratv.launcher.model.LayoutMode
import com.auratv.launcher.model.WallpaperThemes
import com.auratv.launcher.ui.ActiveOverlay
import com.auratv.launcher.ui.LauncherUiState
import com.auratv.launcher.ui.LauncherViewModel
import com.auratv.launcher.ui.components.AllAppsOverlay
import com.auratv.launcher.ui.components.AmbientBackdrop
import com.auratv.launcher.ui.components.AppActionDialog
import com.auratv.launcher.ui.components.AppAppearanceDialog
import com.auratv.launcher.ui.components.AppCard
import com.auratv.launcher.ui.components.HeroSpotlight
import com.auratv.launcher.ui.components.InputsOverlay
import com.auratv.launcher.ui.components.LocalTvFocusSoundEnabled
import com.auratv.launcher.ui.components.LocalTvInteractionEnabled
import com.auratv.launcher.ui.components.QuickControlsPanel
import com.auratv.launcher.ui.components.SafeRecoveryBanner
import com.auratv.launcher.ui.components.SearchOverlay
import com.auratv.launcher.ui.components.TopStatusBar
import com.auratv.launcher.ui.components.TvPillButton
import com.auratv.launcher.ui.components.WatchNextRow
import com.auratv.launcher.ui.settings.CustomizeDrawer
import com.auratv.launcher.ui.theme.AuraColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun LauncherHomeScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
) {
    val activeTheme = remember(state.activeThemeId) { WallpaperThemes.byId(state.activeThemeId) }
    val accentColor = Color(activeTheme.accentArgb)
    val firstContentFocus = remember { FocusRequester() }
    val hasAnyModal = state.activeOverlay != ActiveOverlay.NONE ||
        state.actionDialogApp != null ||
        state.appearanceDialogApp != null
    val focusedAccent = state.focusedApp?.let { state.config.effectiveAccentArgb(it) }

    var focusRestoreToken by remember { mutableIntStateOf(0) }
    var didInitialFocus by remember { mutableStateOf(false) }
    var prevHasModal by remember { mutableStateOf(false) }
    var prevLayoutMode by remember { mutableStateOf(state.config.layoutMode) }
    var hasAnyHomeFocus by remember { mutableStateOf(false) }

    // Trigger programmatic focus ONLY on initial load, modal dismiss, recovery toggle, or layout mode switch.
    LaunchedEffect(state.isLoading, state.rows.isNotEmpty(), hasAnyModal, state.config.layoutMode, state.safeRecoveryMode) {
        val modalJustClosed = prevHasModal && !hasAnyModal
        val layoutChanged = prevLayoutMode != state.config.layoutMode
        prevHasModal = hasAnyModal
        prevLayoutMode = state.config.layoutMode

        if (!state.isLoading && !hasAnyModal && state.reorderState == null) {
            if (!didInitialFocus || modalJustClosed || layoutChanged || state.safeRecoveryMode) {
                didInitialFocus = true
                delay(40L)
                focusRestoreToken += 1
            }
        }
    }

    // Back-to-top trigger on Home screen
    LaunchedEffect(state.returnHomeFocusToken) {
        if (state.returnHomeFocusToken > 0 && !hasAnyModal && state.reorderState == null) {
            delay(40L)
            focusRestoreToken += 1
        }
    }

    // Self-healing focus watchdog: if Home is active (no modal/overlay) and nothing inside Home
    // holds focus (e.g. after returning from an external app like Spotify or when the Now Playing
    // bar hides while focused, or on an empty Home state), recover focus cleanly.
    LaunchedEffect(hasAnyHomeFocus, hasAnyModal, state.isLoading, state.reorderState, state.safeRecoveryMode) {
        if (!hasAnyHomeFocus && !hasAnyModal && !state.isLoading && state.reorderState == null) {
            delay(180L)
            if (!hasAnyHomeFocus && !hasAnyModal) {
                if (state.safeRecoveryMode) {
                    runCatching { firstContentFocus.requestFocus() }
                } else {
                    focusRestoreToken += 1
                }
            }
        }
    }

    CompositionLocalProvider(LocalTvFocusSoundEnabled provides state.config.focusSoundEffects) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 1. Dynamic Ambient Backdrop (Time-of-Day + local wallpaper slideshow)
            AmbientBackdrop(
                theme = activeTheme,
                customWallpaperUrl = if (state.safeRecoveryMode) "" else state.activeWallpaperPath,
                dimAlpha = state.config.wallpaperDimAlpha,
                adaptiveFocusGlow = !state.safeRecoveryMode && state.config.adaptiveFocusGlow,
                focusedAccentArgb = focusedAccent,
                oledCalmMode = state.config.oledCalmMode,
            )

            // 2. Main Living-Room Canvas: isolate focus cleanly during modals via focusGroup() + enter = Cancel
            // (Never set canFocus = true on an ancestor without a focusGroup boundary, or LazyColumn's own
            // internal ScrollableNode inherits canFocus = true and traps DPAD_DOWN from the header.)
            CompositionLocalProvider(LocalTvInteractionEnabled provides !hasAnyModal) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .onFocusChanged { hasAnyHomeFocus = it.hasFocus }
                        .focusProperties {
                            enter = { if (hasAnyModal) FocusRequester.Cancel else FocusRequester.Default }
                        }
                        .focusGroup()
                        .padding(horizontal = 44.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TopStatusBar(
                        config = state.config,
                        weather = state.weather,
                        nowPlaying = state.nowPlaying,
                        isAudioActive = state.isAudioActive,
                        sleepTimer = state.sleepTimer,
                        networkStatus = state.networkStatus,
                        accentColor = accentColor,
                        onOpenNowPlayingApp = { viewModel.openNowPlayingApp() },
                        onMediaPrevious = { viewModel.mediaPrevious() },
                        onMediaPlayPause = { viewModel.mediaPlayPause() },
                        onMediaNext = { viewModel.mediaNext() },
                        onOpenSearch = { viewModel.setOverlay(ActiveOverlay.SEARCH) },
                        onOpenAllApps = { viewModel.setOverlay(ActiveOverlay.ALL_APPS) },
                        onOpenQuickControls = { viewModel.setOverlay(ActiveOverlay.QUICK_CONTROLS) },
                        onMoveDownToContent = {
                            if (!hasAnyModal && state.reorderState == null) {
                                focusRestoreToken += 1
                            }
                        },
                    )

                    if (state.safeRecoveryMode) {
                        LaunchedEffect(focusRestoreToken, state.safeRecoveryMode) {
                            if (state.safeRecoveryMode && !hasAnyModal) {
                                runCatching { firstContentFocus.requestFocus() }
                            }
                        }
                        SafeRecoveryBanner(
                            lastError = state.safeRecoveryError,
                            onOpenSystemSettings = { viewModel.openSystemSettings() },
                            onResetPreferences = { viewModel.resetPreferencesToSafeDefaults() },
                            onDismiss = { viewModel.dismissSafeRecoveryBanner() },
                            primaryActionFocusRequester = firstContentFocus,
                        )
                        // Isolate custom shelves while in Safe Recovery Mode so a faulty configuration
                        // can never crash frame 1 before the user clicks Reset Layout or System Settings.
                        EmptyStateCard(
                            accentColor = accentColor,
                            onOpenCustomize = { viewModel.setOverlay(ActiveOverlay.CUSTOMIZE) },
                            onOpenAllApps = { viewModel.setOverlay(ActiveOverlay.ALL_APPS) },
                            titleOverride = "Safe Recovery Mode",
                            subtitleOverride = "Custom shelves are paused after a rapid startup crash. Use Reset Layout above, open All Apps, or Dismiss to resume.",
                        )
                    } else if (state.isLoading) {
                        LauncherSkeletonContent(
                            config = state.config,
                            accentColor = accentColor,
                        )
                    } else {
                        when (state.config.layoutMode) {
                            LayoutMode.CINEMATIC -> CinematicHomeContent(
                                state = state,
                                viewModel = viewModel,
                                accentColor = accentColor,
                                firstFocusRequester = firstContentFocus,
                                focusRestoreToken = focusRestoreToken,
                            )
                            LayoutMode.MINIMAL_DOCK -> MinimalDockHomeContent(
                                state = state,
                                viewModel = viewModel,
                                accentColor = accentColor,
                                firstFocusRequester = firstContentFocus,
                                focusRestoreToken = focusRestoreToken,
                            )
                            LayoutMode.COMPACT_GRID -> CompactGridHomeContent(
                                state = state,
                                viewModel = viewModel,
                                accentColor = accentColor,
                                firstFocusRequester = firstContentFocus,
                                focusRestoreToken = focusRestoreToken,
                            )
                        }
                    }
                }
            }

            // 3. Modals & Studio Drawers with smooth transitions and strict focus isolation
            val overlayInteractive = state.actionDialogApp == null && state.appearanceDialogApp == null

            AnimatedVisibility(
                visible = state.activeOverlay == ActiveOverlay.CUSTOMIZE,
                enter = slideInHorizontally(tween(200)) { it / 3 } + fadeIn(tween(180)),
                exit = slideOutHorizontally(tween(150)) { it / 3 } + fadeOut(tween(140)),
            ) {
                CompositionLocalProvider(
                    LocalTvInteractionEnabled provides (overlayInteractive && state.activeOverlay == ActiveOverlay.CUSTOMIZE)
                ) {
                    CustomizeDrawer(
                        state = state,
                        viewModel = viewModel,
                        accentColor = accentColor,
                        onClose = { viewModel.setOverlay(ActiveOverlay.NONE) },
                    )
                }
            }

            AnimatedVisibility(
                visible = state.activeOverlay == ActiveOverlay.QUICK_CONTROLS,
                enter = slideInHorizontally(tween(200)) { it / 3 } + fadeIn(tween(180)),
                exit = slideOutHorizontally(tween(150)) { it / 3 } + fadeOut(tween(140)),
            ) {
                CompositionLocalProvider(
                    LocalTvInteractionEnabled provides (overlayInteractive && state.activeOverlay == ActiveOverlay.QUICK_CONTROLS)
                ) {
                    QuickControlsPanel(
                        state = state,
                        viewModel = viewModel,
                        accentColor = accentColor,
                        onClose = { viewModel.setOverlay(ActiveOverlay.NONE) },
                    )
                }
            }

            AnimatedVisibility(
                visible = state.activeOverlay == ActiveOverlay.SEARCH,
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(120)),
            ) {
                CompositionLocalProvider(
                    LocalTvInteractionEnabled provides (overlayInteractive && state.activeOverlay == ActiveOverlay.SEARCH)
                ) {
                    val artRev = state.artworkRevision
                    SearchOverlay(
                        allApps = state.visibleApps,
                        config = state.config,
                        accentColor = accentColor,
                        getArtwork = { pkg -> if (artRev >= 0) viewModel.getArtwork(pkg) else null },
                        onLaunchApp = { viewModel.launchApp(it) },
                        onOpenActions = { viewModel.openAppActions(it, null) },
                        onClose = { viewModel.setOverlay(ActiveOverlay.NONE) },
                    )
                }
            }

            AnimatedVisibility(
                visible = state.activeOverlay == ActiveOverlay.ALL_APPS,
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(120)),
            ) {
                CompositionLocalProvider(
                    LocalTvInteractionEnabled provides (overlayInteractive && state.activeOverlay == ActiveOverlay.ALL_APPS)
                ) {
                    val artRev = state.artworkRevision
                    AllAppsOverlay(
                        allApps = state.allApps,
                        config = state.config,
                        accentColor = accentColor,
                        getArtwork = { pkg -> if (artRev >= 0) viewModel.getArtwork(pkg) else null },
                        onLaunchApp = { viewModel.launchApp(it) },
                        onOpenActions = { viewModel.openAppActions(it, null) },
                        onClose = { viewModel.setOverlay(ActiveOverlay.NONE) },
                    )
                }
            }

            AnimatedVisibility(
                visible = state.activeOverlay == ActiveOverlay.INPUTS,
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(120)),
            ) {
                CompositionLocalProvider(
                    LocalTvInteractionEnabled provides (overlayInteractive && state.activeOverlay == ActiveOverlay.INPUTS)
                ) {
                    InputsOverlay(
                        inputs = state.tvInputs,
                        accentColor = accentColor,
                        onSelectInput = { viewModel.openTvInput(it) },
                        onClose = { viewModel.closeCurrentOverlay() },
                    )
                }
            }

            val dialogApp = state.actionDialogApp
            if (dialogApp != null && state.appearanceDialogApp == null) {
                CompositionLocalProvider(LocalTvInteractionEnabled provides true) {
                    val rowId = state.actionDialogRowId
                    AppActionDialog(
                        app = dialogApp,
                        displayLabel = state.config.effectiveLabel(dialogApp),
                        artwork = remember(dialogApp.packageName, state.artworkRevision) {
                            viewModel.getArtwork(dialogApp.packageName)
                        },
                        rowId = rowId,
                        isPinned = dialogApp.packageName in state.config.pinnedPackages,
                        isHidden = dialogApp.packageName in state.config.hiddenPackages,
                        currentCategoryId = LauncherRowsBuilder.effectiveCategoryId(dialogApp, state.config),
                        categories = state.config.allCategories(),
                        accentColor = accentColor,
                        onLaunch = { viewModel.launchApp(dialogApp) },
                        onTogglePin = { viewModel.togglePin(dialogApp.packageName) },
                        onCustomizeAppearance = { viewModel.openAppAppearanceEditor(dialogApp) },
                        onStartReorder = if (state.config.layoutMode == LayoutMode.CINEMATIC && rowId != null) {
                            { viewModel.startReorderMode(rowId, dialogApp.packageName) }
                        } else {
                            null
                        },
                        onAssignCategory = { catId -> viewModel.assignAppCategory(dialogApp.packageName, catId) },
                        onToggleHidden = {
                            val hidden = dialogApp.packageName in state.config.hiddenPackages
                            viewModel.setAppHidden(dialogApp.packageName, !hidden)
                        },
                        onOpenAppInfo = { viewModel.openAppInfo(dialogApp.packageName) },
                        onUninstall = { viewModel.requestUninstall(dialogApp.packageName) },
                        onDismiss = { viewModel.dismissAppActions() },
                    )
                }
            }

            val appearanceApp = state.appearanceDialogApp
            if (appearanceApp != null) {
                CompositionLocalProvider(LocalTvInteractionEnabled provides true) {
                    AppAppearanceDialog(
                        app = appearanceApp,
                        artwork = remember(appearanceApp.packageName, state.artworkRevision) {
                            viewModel.getArtwork(appearanceApp.packageName)
                        },
                        config = state.config,
                        accentColor = accentColor,
                        onSetName = { viewModel.setCustomAppName(appearanceApp.packageName, it) },
                        onSetBanner = { viewModel.setCustomAppBanner(appearanceApp.packageName, it) },
                        onSetIcon = { viewModel.setCustomAppIcon(appearanceApp.packageName, it) },
                        onSetAccent = { viewModel.setCustomAppAccent(appearanceApp.packageName, it) },
                        onReset = { viewModel.resetCustomAppAppearance(appearanceApp.packageName) },
                        onDismiss = { viewModel.dismissAppAppearanceEditor() },
                    )
                }
            }

            // 4. Floating Feedback Toast
            AnimatedVisibility(
                visible = state.toastMessage != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp),
            ) {
                state.toastMessage?.let { msg ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xEE11192C))
                            .border(1.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = msg,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CinematicHomeContent(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    accentColor: Color,
    firstFocusRequester: FocusRequester,
    focusRestoreToken: Int,
) {
    val shelfListState = rememberLazyListState()
    val showWatchNext = state.config.showWatchNextRow && state.watchNextFeed.items.isNotEmpty()

    LaunchedEffect(state.returnHomeFocusToken) {
        if (state.returnHomeFocusToken > 0) {
            runCatching { shelfListState.animateScrollToItem(0) }
        }
    }

    // Ensure the target shelf row is composed in LazyColumn before AppCard attempts focus restore.
    LaunchedEffect(focusRestoreToken) {
        if (focusRestoreToken > 0 && state.reorderState == null && state.rows.isNotEmpty()) {
            val targetRowIdx = state.rows.indexOfFirst { it.id == state.focusedRowId }
                .takeIf { it >= 0 } ?: 0
            val listIndex = if (showWatchNext) targetRowIdx + 1 else targetRowIdx
            val rowVisible = shelfListState.layoutInfo.visibleItemsInfo.any { it.index == listIndex }
            if (!rowVisible) {
                runCatching { shelfListState.scrollToItem(listIndex) }
            }
        }
    }

    val focusedCategoryTitle = remember(state.focusedApp, state.focusedRowId, state.rows, state.config) {
        state.rows.firstOrNull { it.id == state.focusedRowId }?.title
            ?: state.focusedApp?.let { app ->
                val catId = LauncherRowsBuilder.effectiveCategoryId(app, state.config)
                state.config.allCategories().firstOrNull { it.id == catId }?.title
            }
            ?: "Apps"
    }

    if (state.config.showHeroSpotlight) {
        HeroSpotlight(
            focusedApp = state.focusedApp,
            focusedAppLabel = state.focusedApp?.let { state.config.effectiveLabel(it) },
            categoryTitle = focusedCategoryTitle,
            isPinned = state.focusedApp?.packageName in state.config.pinnedPackages,
            accentColor = accentColor,
        )
    }

    if (state.rows.isEmpty() && !showWatchNext) {
        EmptyStateCard(
            accentColor = accentColor,
            onOpenCustomize = { viewModel.setOverlay(ActiveOverlay.CUSTOMIZE) },
            onOpenAllApps = { viewModel.setOverlay(ActiveOverlay.ALL_APPS) },
            focusRequester = firstFocusRequester,
            focusRestoreToken = focusRestoreToken,
        )
    } else {
        LazyColumn(
            state = shelfListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 2.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (showWatchNext) {
                item(key = "watch_next_shelf") {
                    WatchNextRow(
                        items = state.watchNextFeed.items,
                        cornerRadiusDp = state.config.cardCornerRadiusDp,
                        accentColor = accentColor,
                        onLaunchItem = { viewModel.launchWatchNext(it) },
                        firstFocusRequester = if (state.rows.isEmpty()) firstFocusRequester else null,
                        focusRestoreToken = focusRestoreToken,
                        restoreFirstItemOnToken = state.rows.isEmpty(),
                    )
                }
            }

            itemsIndexed(state.rows, key = { _, row -> row.id }) { rowIndex, row ->
                AppShelfRow(
                    row = row,
                    rowIndex = rowIndex,
                    state = state,
                    viewModel = viewModel,
                    accentColor = accentColor,
                    firstFocusRequester = if (rowIndex == 0) firstFocusRequester else null,
                    focusRestoreToken = focusRestoreToken,
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun AppShelfRow(
    row: AppRowModel,
    rowIndex: Int,
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    accentColor: Color,
    firstFocusRequester: FocusRequester?,
    focusRestoreToken: Int,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(start = 6.dp),
        ) {
            Text(
                text = row.title,
                color = AuraColors.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp,
            )
            Text(
                text = "${row.apps.size}",
                color = accentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(accentColor.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }

        val rowListState = rememberLazyListState()
        LaunchedEffect(focusRestoreToken) {
            if (focusRestoreToken > 0 && state.reorderState == null && state.focusedRowId == row.id) {
                val targetIdx = row.apps.indexOfFirst { it.packageName == state.focusedApp?.packageName }
                if (targetIdx >= 0 && rowListState.layoutInfo.visibleItemsInfo.none { it.index == targetIdx }) {
                    runCatching { rowListState.scrollToItem(targetIdx) }
                }
            }
        }

        // Keep the actively reordered tile continuously composed & visible as it moves horizontally
        LaunchedEffect(state.reorderState, row.apps) {
            val activeReorder = state.reorderState
            if (activeReorder != null && activeReorder.rowId == row.id) {
                val targetIdx = row.apps.indexOfFirst { it.packageName == activeReorder.packageName }
                if (targetIdx >= 0) {
                    val visibleIndices = rowListState.layoutInfo.visibleItemsInfo.map { it.index }
                    if (visibleIndices.isEmpty() || targetIdx !in visibleIndices) {
                        runCatching { rowListState.scrollToItem((targetIdx - 1).coerceAtLeast(0)) }
                    }
                }
            }
        }

        LaunchedEffect(state.returnHomeFocusToken) {
            if (state.returnHomeFocusToken > 0 && rowIndex == 0) {
                runCatching { rowListState.animateScrollToItem(0) }
            }
        }

        LazyRow(
            state = rowListState,
            modifier = Modifier
                .focusProperties {
                    exit = { direction ->
                        if (direction == FocusDirection.Left || direction == FocusDirection.Right) {
                            FocusRequester.Cancel
                        } else {
                            FocusRequester.Default
                        }
                    }
                }
                .focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        ) {
            itemsIndexed(row.apps, key = { _, app -> "${row.id}_${app.packageName}" }) { idx, app ->
                val isReordering = state.reorderState?.rowId == row.id && state.reorderState.packageName == app.packageName
                val isRestoreTarget = state.reorderState == null &&
                    (
                        (state.focusedApp?.packageName == app.packageName && state.focusedRowId == row.id) ||
                            (state.focusedApp == null && rowIndex == 0 && idx == 0)
                        )
                AppCard(
                    app = app,
                    artwork = remember(app.packageName, state.artworkRevision) {
                        viewModel.getArtwork(app.packageName)
                    },
                    cardStyle = state.config.cardStyle,
                    cardSize = state.config.cardSize,
                    cornerRadiusDp = state.config.cardCornerRadiusDp,
                    labelDisplayMode = state.config.labelDisplayMode,
                    isPinned = app.packageName in state.config.pinnedPackages,
                    isReordering = isReordering,
                    customLabel = state.config.effectiveLabel(app),
                    customBannerOverride = state.config.customAppBanners[app.packageName],
                    customIconOverride = state.config.customAppIcons[app.packageName],
                    accentColorOverrideArgb = state.config.customAppAccentColors[app.packageName],
                    onFocused = { viewModel.onAppFocused(app, row.id) },
                    onClick = { viewModel.launchApp(app) },
                    onLongClick = { viewModel.openAppActions(app, row.id) },
                    onReorderMove = { delta -> viewModel.moveReorderingApp(delta) },
                    onReorderDone = { viewModel.finishReorderMode() },
                    focusRequester = if (rowIndex == 0 && idx == 0) firstFocusRequester else null,
                    focusRestoreToken = focusRestoreToken,
                    isRestoreTarget = isRestoreTarget,
                    themeAccentColor = accentColor,
                    showPinnedBadge = row.id != BuiltInCategories.FAVORITES,
                )
            }
        }
    }
}

@Composable
private fun MinimalDockHomeContent(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    accentColor: Color,
    firstFocusRequester: FocusRequester,
    focusRestoreToken: Int,
) {
    // Minute-aligned clock tick
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            nowMs = current
            val msToNextMinute = 60_000L - (current % 60_000L)
            delay(msToNextMinute.coerceIn(500L, 60_000L))
        }
    }

    val clockPattern = if (state.config.use24HourClock) "HH:mm" else "h:mm"
    val minuteBucket = nowMs / 60_000L
    val timeText = remember(minuteBucket, clockPattern) {
        SimpleDateFormat(clockPattern, Locale.getDefault()).format(Date(nowMs))
    }
    val amPmText = remember(minuteBucket) {
        SimpleDateFormat("a", Locale.getDefault()).format(Date(nowMs))
    }
    val fullDate = remember(minuteBucket) {
        SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date(nowMs))
    }

    val dockApps = remember(state.visibleApps, state.config.pinnedPackages) {
        val byPkg = state.visibleApps.associateBy { it.packageName }
        val pinned = state.config.pinnedPackages.mapNotNull { byPkg[it] }
        if (pinned.isNotEmpty()) pinned else state.visibleApps.take(8)
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = timeText,
                    color = Color.White,
                    fontSize = 86.sp,
                    fontWeight = FontWeight.ExtraLight,
                    letterSpacing = (-3).sp,
                )
                if (!state.config.use24HourClock) {
                    Text(
                        text = amPmText,
                        color = accentColor,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(start = 8.dp, bottom = 16.dp),
                    )
                }
            }
            if (state.config.showDate) {
                Text(
                    text = fullDate,
                    color = AuraColors.TextSecondary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Normal,
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            state.focusedApp?.let { app ->
                Text(
                    text = state.config.effectiveLabel(app),
                    color = accentColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xA60B1120))
                .border(1.dp, AuraColors.GlassBorderStrong, RoundedCornerShape(28.dp))
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val dockListState = rememberLazyListState()
            val dockRestorePkg = dockApps.firstOrNull { it.packageName == state.focusedApp?.packageName }?.packageName
                ?: dockApps.firstOrNull()?.packageName

            LaunchedEffect(state.returnHomeFocusToken) {
                if (state.returnHomeFocusToken > 0 && dockApps.isNotEmpty()) {
                    runCatching { dockListState.animateScrollToItem(0) }
                }
            }

            LaunchedEffect(focusRestoreToken) {
                if (focusRestoreToken > 0) {
                    if (dockApps.isEmpty()) {
                        runCatching { firstFocusRequester.requestFocus() }
                    } else {
                        val targetIdx = dockApps.indexOfFirst { it.packageName == dockRestorePkg }
                        if (targetIdx >= 0 && dockListState.layoutInfo.visibleItemsInfo.none { it.index == targetIdx }) {
                            runCatching { dockListState.scrollToItem(targetIdx) }
                        }
                    }
                }
            }

            LazyRow(
                state = dockListState,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                modifier = Modifier.weight(1f, fill = false),
            ) {
                itemsIndexed(dockApps, key = { _, app -> "dock_${app.packageName}" }) { idx, app ->
                    AppCard(
                        app = app,
                        artwork = remember(app.packageName, state.artworkRevision) {
                            viewModel.getArtwork(app.packageName)
                        },
                        cardStyle = state.config.cardStyle,
                        cardSize = com.auratv.launcher.model.CardSize.COMPACT,
                        cornerRadiusDp = state.config.cardCornerRadiusDp,
                        labelDisplayMode = state.config.labelDisplayMode,
                        isPinned = app.packageName in state.config.pinnedPackages,
                        isReordering = false,
                        customLabel = state.config.effectiveLabel(app),
                        customBannerOverride = state.config.customAppBanners[app.packageName],
                        customIconOverride = state.config.customAppIcons[app.packageName],
                        accentColorOverrideArgb = state.config.customAppAccentColors[app.packageName],
                        onFocused = { viewModel.onAppFocused(app, null) },
                        onClick = { viewModel.launchApp(app) },
                        onLongClick = { viewModel.openAppActions(app, null) },
                        onReorderMove = {},
                        onReorderDone = {},
                        focusRequester = if (idx == 0) firstFocusRequester else null,
                        focusRestoreToken = focusRestoreToken,
                        isRestoreTarget = app.packageName == dockRestorePkg,
                        themeAccentColor = accentColor,
                        showPinnedBadge = false,
                    )
                }
            }

            TvPillButton(
                label = stringResource(R.string.all_apps),
                icon = Icons.Rounded.Apps,
                onClick = { viewModel.setOverlay(ActiveOverlay.ALL_APPS) },
                accentColor = accentColor,
                modifier = if (dockApps.isEmpty()) Modifier.focusRequester(firstFocusRequester) else Modifier,
            )
        }
    }
}

@Composable
private fun CompactGridHomeContent(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    accentColor: Color,
    firstFocusRequester: FocusRequester,
    focusRestoreToken: Int,
) {
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    val gridState = rememberLazyGridState()
    val allChipFocus = remember { FocusRequester() }

    val categories = remember(state.config) {
        state.config.allCategories().filter { it.id !in state.config.hiddenCategories }
    }

    // Reset filter if the currently selected category was deleted or hidden in Customize
    LaunchedEffect(categories) {
        if (selectedCategoryId != null && categories.none { it.id == selectedCategoryId }) {
            selectedCategoryId = null
        }
    }

    val gridApps = remember(state.visibleApps, selectedCategoryId, state.config) {
        if (selectedCategoryId == null) {
            state.visibleApps
        } else {
            state.visibleApps.filter {
                LauncherRowsBuilder.effectiveCategoryId(it, state.config) == selectedCategoryId
            }
        }
    }

    val gridRestorePkg = gridApps.firstOrNull { it.packageName == state.focusedApp?.packageName }?.packageName
        ?: gridApps.firstOrNull()?.packageName

    LaunchedEffect(state.returnHomeFocusToken) {
        if (state.returnHomeFocusToken > 0 && gridApps.isNotEmpty()) {
            runCatching { gridState.animateScrollToItem(0) }
        }
    }

    LaunchedEffect(focusRestoreToken) {
        if (focusRestoreToken > 0) {
            if (gridApps.isEmpty()) {
                runCatching { allChipFocus.requestFocus() }
            } else {
                val targetIdx = gridApps.indexOfFirst { it.packageName == gridRestorePkg }
                if (targetIdx >= 0 && gridState.layoutInfo.visibleItemsInfo.none { it.index == targetIdx }) {
                    runCatching { gridState.scrollToItem(targetIdx) }
                }
            }
        }
    }

    val minCellSize = remember(state.config.cardStyle, state.config.cardSize) {
        val base = when (state.config.cardStyle) {
            CardStyle.BANNER_16_9 -> 212.dp
            CardStyle.SQUARE_TILE -> 140.dp
        }
        base * state.config.cardSize.scaleFactor
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                TvPillButton(
                    label = "All (${state.visibleApps.size})",
                    isActive = selectedCategoryId == null,
                    accentColor = accentColor,
                    compact = true,
                    onClick = { selectedCategoryId = null },
                    modifier = Modifier.focusRequester(allChipFocus),
                )
            }
            itemsIndexed(categories, key = { _, c -> c.id }) { _, cat ->
                TvPillButton(
                    label = cat.title,
                    isActive = selectedCategoryId == cat.id,
                    accentColor = accentColor,
                    compact = true,
                    onClick = { selectedCategoryId = cat.id },
                )
            }
        }

        if (gridApps.isEmpty()) {
            EmptyStateCard(
                accentColor = accentColor,
                onOpenCustomize = { viewModel.setOverlay(ActiveOverlay.CUSTOMIZE) },
                onOpenAllApps = { viewModel.setOverlay(ActiveOverlay.ALL_APPS) },
                titleOverride = if (selectedCategoryId != null) "No apps in this category" else null,
                subtitleOverride = if (selectedCategoryId != null) {
                    "Pick another category above or assign apps via Hold OK → Change Category."
                } else null,
            )
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = minCellSize),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                contentPadding = PaddingValues(6.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(gridApps, key = { _, app -> "grid_${app.packageName}" }) { idx, app ->
                    AppCard(
                        app = app,
                        artwork = remember(app.packageName, state.artworkRevision) {
                            viewModel.getArtwork(app.packageName)
                        },
                        cardStyle = state.config.cardStyle,
                        cardSize = state.config.cardSize,
                        cornerRadiusDp = state.config.cardCornerRadiusDp,
                        labelDisplayMode = state.config.labelDisplayMode,
                        isPinned = app.packageName in state.config.pinnedPackages,
                        isReordering = false,
                        customLabel = state.config.effectiveLabel(app),
                        customBannerOverride = state.config.customAppBanners[app.packageName],
                        customIconOverride = state.config.customAppIcons[app.packageName],
                        accentColorOverrideArgb = state.config.customAppAccentColors[app.packageName],
                        onFocused = { viewModel.onAppFocused(app, null) },
                        onClick = { viewModel.launchApp(app) },
                        onLongClick = { viewModel.openAppActions(app, null) },
                        onReorderMove = {},
                        onReorderDone = {},
                        focusRequester = if (idx == 0) firstFocusRequester else null,
                        focusRestoreToken = focusRestoreToken,
                        isRestoreTarget = app.packageName == gridRestorePkg,
                        themeAccentColor = accentColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun LauncherSkeletonContent(
    config: com.auratv.launcher.model.LauncherConfig,
    accentColor: Color,
) {
    val pulseAlpha = if (config.oledCalmMode) {
        0.09f
    } else {
        val transition = rememberInfiniteTransition(label = "skeletonPulse")
        val value by transition.animateFloat(
            initialValue = 0.06f,
            targetValue = 0.13f,
            animationSpec = infiniteRepeatable(
                animation = tween(900),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "skeletonAlpha",
        )
        value
    }

    val cardW = when (config.cardStyle) {
        CardStyle.BANNER_16_9 -> 208.dp
        CardStyle.SQUARE_TILE -> 132.dp
    } * config.cardSize.scaleFactor
    val cardH = when (config.cardStyle) {
        CardStyle.BANNER_16_9 -> 117.dp
        CardStyle.SQUARE_TILE -> 132.dp
    } * config.cardSize.scaleFactor
    val cardShape = RoundedCornerShape(config.cardCornerRadiusDp.dp)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (config.layoutMode == LayoutMode.CINEMATIC && config.showHeroSpotlight) {
            Column(
                modifier = Modifier.padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(108.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(accentColor.copy(alpha = pulseAlpha + 0.06f)),
                )
                Box(
                    modifier = Modifier
                        .width(240.dp)
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = pulseAlpha + 0.04f)),
                )
                Box(
                    modifier = Modifier
                        .width(300.dp)
                        .height(13.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White.copy(alpha = pulseAlpha)),
                )
            }
        }

        val shelfCount = if (config.layoutMode == LayoutMode.MINIMAL_DOCK) 1 else 2
        if (config.layoutMode == LayoutMode.MINIMAL_DOCK) {
            Spacer(modifier = Modifier.weight(1f))
        }

        repeat(shelfCount) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (config.layoutMode != LayoutMode.MINIMAL_DOCK) {
                    Box(
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .width(142.dp)
                            .height(18.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = pulseAlpha + 0.03f)),
                    )
                }
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    repeat(4) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(cardW)
                                    .height(cardH)
                                    .clip(cardShape)
                                    .background(Color.White.copy(alpha = pulseAlpha))
                                    .border(1.dp, Color.White.copy(alpha = 0.08f), cardShape),
                            )
                            Box(
                                modifier = Modifier
                                    .width(cardW * 0.52f)
                                    .height(11.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color.White.copy(alpha = pulseAlpha * 0.8f)),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStateCard(
    accentColor: Color,
    onOpenCustomize: () -> Unit,
    onOpenAllApps: () -> Unit,
    focusRequester: FocusRequester? = null,
    focusRestoreToken: Int = 0,
    titleOverride: String? = null,
    subtitleOverride: String? = null,
) {
    val internalFocus = focusRequester ?: remember { FocusRequester() }
    val interactionEnabled = LocalTvInteractionEnabled.current

    LaunchedEffect(focusRestoreToken) {
        if (focusRestoreToken > 0 && interactionEnabled) {
            runCatching { internalFocus.requestFocus() }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(AuraColors.GlassSurface)
                .border(1.dp, AuraColors.GlassBorderStrong, RoundedCornerShape(24.dp))
                .padding(32.dp),
        ) {
            Text(
                text = titleOverride ?: stringResource(R.string.empty_home_title),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitleOverride ?: stringResource(R.string.empty_home_subtitle),
                color = AuraColors.TextMuted,
                fontSize = 13.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvPillButton(
                    label = stringResource(R.string.all_apps),
                    icon = Icons.Rounded.Apps,
                    onClick = onOpenAllApps,
                    accentColor = accentColor,
                    modifier = Modifier.focusRequester(internalFocus),
                )
                TvPillButton(
                    label = stringResource(R.string.customize),
                    icon = Icons.Rounded.Tune,
                    onClick = onOpenCustomize,
                    accentColor = accentColor,
                )
            }
        }
    }
}
