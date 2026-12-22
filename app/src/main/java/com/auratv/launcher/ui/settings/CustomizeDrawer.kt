package com.auratv.launcher.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auratv.launcher.R
import com.auratv.launcher.model.CardSize
import com.auratv.launcher.model.CardStyle
import com.auratv.launcher.model.DayPeriod
import com.auratv.launcher.model.GeocodingCity
import com.auratv.launcher.model.LabelDisplayMode
import com.auratv.launcher.model.LayoutMode
import com.auratv.launcher.model.RemoteShortcutButton
import com.auratv.launcher.model.RemoteShortcutTokens
import com.auratv.launcher.model.WallpaperThemes
import com.auratv.launcher.model.WatchNextStatus
import com.auratv.launcher.ui.LauncherUiState
import com.auratv.launcher.ui.LauncherViewModel
import com.auratv.launcher.ui.components.LocalTvInteractionEnabled
import com.auratv.launcher.ui.components.TvActionSurface
import com.auratv.launcher.ui.components.TvCitySearchDialog
import com.auratv.launcher.ui.components.TvPillButton
import com.auratv.launcher.ui.components.TvTextInputDialog
import com.auratv.launcher.ui.theme.AuraColors
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class CustomizeTab {
    STYLE,
    CARDS,
    HEADER,
    ROWS,
    REMOTE,
    SAFETY,
}

private enum class ActiveSubDialog {
    NONE,
    CUSTOM_GREETING,
    CUSTOM_SHELF,
    CITY_SEARCH,
    SHORTCUT_PICKER,
}

private val GreetingPresets = listOf("Aura TV", "Living Room", "Cinema", "Home Theater", "Family TV")
private val CustomCategoryPresets = listOf("Kids", "Sports", "Anime", "Live TV", "Movies", "Retro")

@Composable
fun CustomizeDrawer(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    accentColor: Color,
    onClose: () -> Unit,
) {
    var activeTab by remember { mutableStateOf(CustomizeTab.STYLE) }
    var subDialog by remember { mutableStateOf(ActiveSubDialog.NONE) }
    var editingShortcutButton by remember { mutableStateOf<RemoteShortcutButton?>(null) }
    val tabListState = rememberLazyListState()
    val tabFocusRequesters = remember { CustomizeTab.entries.associateWith { FocusRequester() } }
    val rescanWallpapersFocus = remember { FocusRequester() }
    val searchCityFocus = remember { FocusRequester() }
    val createShelfFocus = remember { FocusRequester() }

    val parentEnabled = LocalTvInteractionEnabled.current
    val drawerInteractive = parentEnabled && subDialog == ActiveSubDialog.NONE

    BackHandler(enabled = subDialog != ActiveSubDialog.NONE) {
        subDialog = ActiveSubDialog.NONE
    }

    LaunchedEffect(subDialog, parentEnabled) {
        if (subDialog == ActiveSubDialog.NONE && parentEnabled) {
            runCatching { tabListState.scrollToItem(activeTab.ordinal) }
            delay(30L)
            runCatching { tabFocusRequesters[activeTab]?.requestFocus() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.25f)),
    ) {
        CompositionLocalProvider(LocalTvInteractionEnabled provides drawerInteractive) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(508.dp)
                    .fillMaxHeight()
                    .background(Color(0xFC0A101E))
                    .border(1.dp, AuraColors.GlassBorderStrong)
                    .padding(horizontal = 24.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Drawer Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.customize_launcher_title),
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(R.string.customize_subtitle),
                            color = AuraColors.TextMuted,
                            fontSize = 12.sp,
                        )
                    }
                    TvPillButton(
                        label = stringResource(R.string.done),
                        icon = Icons.Rounded.Close,
                        onClick = onClose,
                        accentColor = accentColor,
                        compact = true,
                    )
                }

                // Scrollable 6-Tab Strip (never truncates in EN or ES)
                LazyRow(
                    state = tabListState,
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(CustomizeTab.entries, key = { _, tab -> tab.name }) { _, tab ->
                        val label = when (tab) {
                            CustomizeTab.STYLE -> stringResource(R.string.tab_style)
                            CustomizeTab.CARDS -> stringResource(R.string.tab_cards)
                            CustomizeTab.HEADER -> stringResource(R.string.tab_header)
                            CustomizeTab.ROWS -> stringResource(R.string.tab_rows)
                            CustomizeTab.REMOTE -> stringResource(R.string.tab_remote)
                            CustomizeTab.SAFETY -> stringResource(R.string.tab_safety)
                        }
                        TvPillButton(
                            label = label,
                            isActive = activeTab == tab,
                            accentColor = accentColor,
                            compact = true,
                            onClick = { activeTab = tab },
                            modifier = Modifier.focusRequester(tabFocusRequesters.getValue(tab)),
                        )
                    }
                }

                // Scrollable section body
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (activeTab) {
                        CustomizeTab.STYLE -> {
                            item { SectionHeading(stringResource(R.string.section_layout_mode), accentColor) }
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    LayoutMode.entries.forEach { mode ->
                                        SelectionCard(
                                            title = mode.displayName,
                                            subtitle = mode.subtitle,
                                            selected = state.config.layoutMode == mode,
                                            accentColor = accentColor,
                                            onClick = { viewModel.setLayoutMode(mode) },
                                        )
                                    }
                                }
                            }

                            // Auto Time-of-Day Themes (Configurable, Default ON)
                            item { SectionHeading(stringResource(R.string.section_time_of_day), accentColor) }
                            item {
                                val activeThemeObj = WallpaperThemes.byId(state.activeThemeId)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ToggleSettingRow(
                                        title = stringResource(R.string.auto_theme_title),
                                        subtitle = if (state.config.autoThemeByTimeOfDay) {
                                            "Active now: ${state.activeDayPeriod.label} · ${activeThemeObj.name}"
                                        } else {
                                            stringResource(R.string.auto_theme_subtitle)
                                        },
                                        checked = state.config.autoThemeByTimeOfDay,
                                        accentColor = accentColor,
                                        onToggle = { viewModel.setAutoThemeByTimeOfDay(!state.config.autoThemeByTimeOfDay) },
                                    )

                                    if (state.config.autoThemeByTimeOfDay) {
                                        DayPeriod.entries.forEach { period ->
                                            val slotThemeId = when (period) {
                                                DayPeriod.DAY -> state.config.dayThemeId
                                                DayPeriod.EVENING -> state.config.eveningThemeId
                                                DayPeriod.NIGHT -> state.config.nightThemeId
                                            }
                                            val slotTheme = WallpaperThemes.byId(slotThemeId)
                                            val isCurrent = state.activeDayPeriod == period
                                            PeriodThemeCycleRow(
                                                period = period,
                                                themeName = slotTheme.name,
                                                themeAccent = Color(slotTheme.accentArgb),
                                                isCurrentPeriod = isCurrent,
                                                accentColor = accentColor,
                                                onCycleNext = {
                                                    val allIds = WallpaperThemes.all.map { it.id }
                                                    val nextIdx = (allIds.indexOf(slotThemeId).coerceAtLeast(0) + 1) % allIds.size
                                                    viewModel.setDayPeriodTheme(period, allIds[nextIdx])
                                                },
                                            )
                                        }
                                    }
                                }
                            }

                            item { SectionHeading(stringResource(R.string.section_ambient_theme), accentColor) }
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    WallpaperThemes.all.forEach { theme ->
                                        val selected = !state.config.autoThemeByTimeOfDay &&
                                            state.config.themeId == theme.id &&
                                            state.activeWallpaperPath.isBlank()
                                        ThemeSwatchRow(
                                            name = theme.name,
                                            description = theme.description,
                                            topColor = Color(theme.backgroundTopArgb),
                                            glowColor = Color(theme.primaryGlowArgb),
                                            secondaryGlow = Color(theme.secondaryGlowArgb),
                                            selected = selected,
                                            accentColor = accentColor,
                                            onClick = { viewModel.setTheme(theme.id) },
                                        )
                                    }
                                }
                            }

                            // Custom Local Wallpapers Picker + Slideshow
                            item { SectionHeading(stringResource(R.string.section_local_wallpapers), accentColor) }
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TvPillButton(
                                            label = stringResource(R.string.rescan_wallpapers),
                                            icon = Icons.Rounded.Refresh,
                                            accentColor = accentColor,
                                            compact = true,
                                            onClick = {
                                                viewModel.refreshLocalWallpapers()
                                                viewModel.showToast("Scanned local wallpapers folder")
                                            },
                                            modifier = Modifier.focusRequester(rescanWallpapersFocus),
                                        )
                                        if (state.activeWallpaperPath.isNotBlank() || state.config.rotateLocalWallpapers) {
                                            TvPillButton(
                                                label = stringResource(R.string.clear_wallpaper),
                                                icon = Icons.Rounded.Close,
                                                accentColor = accentColor,
                                                compact = true,
                                                onClick = {
                                                    viewModel.clearCustomWallpaper()
                                                    runCatching { rescanWallpapersFocus.requestFocus() }
                                                },
                                            )
                                        }
                                    }

                                    if (state.localWallpapers.size > 1) {
                                        ToggleSettingRow(
                                            title = stringResource(R.string.wallpaper_slideshow_title),
                                            subtitle = stringResource(R.string.wallpaper_slideshow_subtitle),
                                            checked = state.config.rotateLocalWallpapers,
                                            accentColor = accentColor,
                                            onToggle = { viewModel.setRotateLocalWallpapers(!state.config.rotateLocalWallpapers) },
                                        )
                                    }

                                    if (state.localWallpapers.isEmpty()) {
                                        Text(
                                            text = "Drop PNG/JPG/WebP images into:\n${state.wallpapersFolderHint}",
                                            color = AuraColors.TextMuted,
                                            fontSize = 11.sp,
                                            lineHeight = 16.sp,
                                        )
                                    } else {
                                        state.localWallpapers.forEach { wp ->
                                            val selected = !state.config.rotateLocalWallpapers &&
                                                state.config.customWallpaperUrl == wp.path
                                            SelectionCard(
                                                title = wp.name,
                                                subtitle = wp.path.substringAfterLast('/'),
                                                selected = selected,
                                                accentColor = accentColor,
                                                onClick = { viewModel.setCustomWallpaperUrl(wp.path) },
                                            )
                                        }
                                    }
                                }
                            }

                            item { SectionHeading(stringResource(R.string.section_atmosphere), accentColor) }
                            item {
                                ToggleSettingRow(
                                    title = "Adaptive Focus Glow",
                                    subtitle = "Softly tint the backdrop to match the selected app",
                                    checked = state.config.adaptiveFocusGlow,
                                    accentColor = accentColor,
                                    onToggle = { viewModel.setAdaptiveFocusGlow(!state.config.adaptiveFocusGlow) },
                                )
                            }
                            item {
                                ToggleSettingRow(
                                    title = "OLED Calm / Low-Power Mode",
                                    subtitle = "Pause ambient orb motion to minimize idle GPU usage",
                                    checked = state.config.oledCalmMode,
                                    accentColor = accentColor,
                                    onToggle = { viewModel.setOledCalmMode(!state.config.oledCalmMode) },
                                )
                            }
                            item {
                                StepperSettingRow(
                                    title = "Backdrop Dimming",
                                    valueLabel = "${(state.config.wallpaperDimAlpha * 100).roundToInt()}%",
                                    accentColor = accentColor,
                                    onDecrease = { viewModel.adjustDimAlpha(-0.08f) },
                                    onIncrease = { viewModel.adjustDimAlpha(+0.08f) },
                                )
                            }
                        }

                        CustomizeTab.CARDS -> {
                            item { SectionHeading("CARD SHAPE", accentColor) }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CardStyle.entries.forEach { style ->
                                        TvPillButton(
                                            label = style.displayName,
                                            isActive = state.config.cardStyle == style,
                                            accentColor = accentColor,
                                            compact = true,
                                            onClick = { viewModel.setCardStyle(style) },
                                        )
                                    }
                                }
                            }

                            item { SectionHeading("CARD SIZE", accentColor) }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CardSize.entries.forEach { size ->
                                        TvPillButton(
                                            label = size.displayName,
                                            isActive = state.config.cardSize == size,
                                            accentColor = accentColor,
                                            compact = true,
                                            onClick = { viewModel.setCardSize(size) },
                                        )
                                    }
                                }
                            }

                            item { SectionHeading("CORNER ROUNDNESS", accentColor) }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(8 to "Sharp", 16 to "Balanced", 24 to "Soft").forEach { (dp, lbl) ->
                                        TvPillButton(
                                            label = lbl,
                                            isActive = state.config.cardCornerRadiusDp == dp,
                                            accentColor = accentColor,
                                            compact = true,
                                            onClick = { viewModel.setCardCornerRadius(dp) },
                                        )
                                    }
                                }
                            }

                            item { SectionHeading("APP LABELS", accentColor) }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    LabelDisplayMode.entries.forEach { mode ->
                                        TvPillButton(
                                            label = mode.displayName,
                                            isActive = state.config.labelDisplayMode == mode,
                                            accentColor = accentColor,
                                            compact = true,
                                            onClick = { viewModel.setLabelDisplayMode(mode) },
                                        )
                                    }
                                }
                            }

                            item { SectionHeading("VISIBILITY", accentColor) }
                            item {
                                ToggleSettingRow(
                                    title = "Hero Spotlight Header",
                                    subtitle = "Show title & tags of focused app above rows",
                                    checked = state.config.showHeroSpotlight,
                                    accentColor = accentColor,
                                    onToggle = { viewModel.setShowHeroSpotlight(!state.config.showHeroSpotlight) },
                                )
                            }
                            item {
                                ToggleSettingRow(
                                    title = "Watch Next / Continue Watching",
                                    subtitle = "Show in-progress movies & episodes from compatible TV apps",
                                    checked = state.config.showWatchNextRow,
                                    accentColor = accentColor,
                                    onToggle = { viewModel.setShowWatchNextRow(!state.config.showWatchNextRow) },
                                )
                            }
                            item {
                                ToggleSettingRow(
                                    title = "Continue & Recent Row",
                                    subtitle = "Surface recently opened apps near the top",
                                    checked = state.config.showRecentRow,
                                    accentColor = accentColor,
                                    onToggle = { viewModel.setShowRecentRow(!state.config.showRecentRow) },
                                )
                            }
                            item {
                                ToggleSettingRow(
                                    title = "Show Sideloaded / Mobile Apps",
                                    subtitle = "Include apps without a native TV banner",
                                    checked = state.config.showSideloadedApps,
                                    accentColor = accentColor,
                                    onToggle = { viewModel.setShowSideloadedApps(!state.config.showSideloadedApps) },
                                )
                            }
                            item {
                                ToggleSettingRow(
                                    title = "UI Focus Click Sounds",
                                    subtitle = "Play subtle click sound when moving with D-pad",
                                    checked = state.config.focusSoundEffects,
                                    accentColor = accentColor,
                                    onToggle = { viewModel.setFocusSoundEffects(!state.config.focusSoundEffects) },
                                )
                            }
                        }

                        CustomizeTab.HEADER -> {
                            item { SectionHeading("CLOCK & DATE", accentColor) }
                            item {
                                ToggleSettingRow(
                                    title = "24-Hour Clock",
                                    subtitle = "Use 24h format (e.g. 21:30 instead of 9:30 PM)",
                                    checked = state.config.use24HourClock,
                                    accentColor = accentColor,
                                    onToggle = { viewModel.setUse24HourClock(!state.config.use24HourClock) },
                                )
                            }
                            item {
                                ToggleSettingRow(
                                    title = "Show Date",
                                    subtitle = "Display day and date below the clock",
                                    checked = state.config.showDate,
                                    accentColor = accentColor,
                                    onToggle = { viewModel.setShowDate(!state.config.showDate) },
                                )
                            }
                            item {
                                ToggleSettingRow(
                                    title = "Now Playing Media Pill",
                                    subtitle = "Show active music & album art in the top bar",
                                    checked = state.config.showNowPlayingPill,
                                    accentColor = accentColor,
                                    onToggle = { viewModel.setShowNowPlayingPill(!state.config.showNowPlayingPill) },
                                )
                            }

                            item { SectionHeading("HEADER TITLE", accentColor) }
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TvPillButton(
                                        label = "${stringResource(R.string.custom_title_button)} (${state.config.greetingText})",
                                        icon = Icons.Rounded.Edit,
                                        isActive = state.config.greetingText !in GreetingPresets,
                                        accentColor = accentColor,
                                        compact = true,
                                        onClick = { subDialog = ActiveSubDialog.CUSTOM_GREETING },
                                    )
                                    GreetingPresets.chunked(3).forEach { chunk ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            chunk.forEach { preset ->
                                                TvPillButton(
                                                    label = preset,
                                                    isActive = state.config.greetingText == preset,
                                                    accentColor = accentColor,
                                                    compact = true,
                                                    onClick = { viewModel.setGreetingText(preset) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            item { SectionHeading("WEATHER (OPEN-METEO, NO API KEY)", accentColor) }
                            item {
                                val isAutoLocation = state.config.weatherCity.isBlank() ||
                                    state.config.weatherLatitude == null ||
                                    state.config.weatherLongitude == null
                                ToggleSettingRow(
                                    title = "Show Weather Pill",
                                    subtitle = when {
                                        !isAutoLocation -> "Manual: ${state.config.weatherCity}"
                                        state.weather != null -> "Auto (IP): ${state.weather.cityName}"
                                        else -> "Auto (IP location) · or pick a city below"
                                    },
                                    checked = state.config.showWeather,
                                    accentColor = accentColor,
                                    onToggle = { viewModel.setShowWeather(!state.config.showWeather) },
                                )
                            }
                            item {
                                ToggleSettingRow(
                                    title = "Temperature in Fahrenheit (°F)",
                                    subtitle = "Switch between Celsius and Fahrenheit",
                                    checked = state.config.weatherUseFahrenheit,
                                    accentColor = accentColor,
                                    onToggle = { viewModel.setWeatherUseFahrenheit(!state.config.weatherUseFahrenheit) },
                                )
                            }
                            item {
                                val isAutoLocation = state.config.weatherCity.isBlank() ||
                                    state.config.weatherLatitude == null ||
                                    state.config.weatherLongitude == null
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TvPillButton(
                                            label = stringResource(R.string.auto_ip_location_button),
                                            icon = Icons.Rounded.MyLocation,
                                            isActive = isAutoLocation,
                                            accentColor = accentColor,
                                            compact = true,
                                            onClick = { viewModel.useAutoWeatherLocation() },
                                        )
                                        TvPillButton(
                                            label = stringResource(R.string.search_any_city_button),
                                            icon = Icons.Rounded.Search,
                                            isActive = !isAutoLocation,
                                            accentColor = accentColor,
                                            compact = true,
                                            onClick = {
                                                viewModel.clearCitySearchResults()
                                                subDialog = ActiveSubDialog.CITY_SEARCH
                                            },
                                            modifier = Modifier.focusRequester(searchCityFocus),
                                        )
                                    }

                                    viewModel.quickPresetCities.chunked(2).forEach { pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            pair.forEach { city ->
                                                CityChip(
                                                    city = city,
                                                    selected = !isAutoLocation && state.config.weatherCity == city.name,
                                                    accentColor = accentColor,
                                                    onClick = { viewModel.selectWeatherCity(city) },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        CustomizeTab.ROWS -> {
                            item { SectionHeading("SHELF ORDER & VISIBILITY", accentColor) }
                            item {
                                val categories = state.config.allCategories()
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    categories.forEach { cat ->
                                        key(cat.id) {
                                            val isHidden = cat.id in state.config.hiddenCategories
                                            val isCustom = state.config.customCategories.any { it.id == cat.id }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(Color.White.copy(alpha = 0.05f))
                                                    .border(1.dp, AuraColors.GlassBorder, RoundedCornerShape(14.dp))
                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(
                                                    text = cat.title,
                                                    color = if (isHidden) AuraColors.TextMuted else Color.White,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    modifier = Modifier.weight(1f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    MiniIconAction(Icons.Rounded.ArrowUpward, "Move up") {
                                                        viewModel.moveCategoryOrder(cat.id, -1)
                                                    }
                                                    MiniIconAction(Icons.Rounded.ArrowDownward, "Move down") {
                                                        viewModel.moveCategoryOrder(cat.id, +1)
                                                    }
                                                    MiniIconAction(
                                                        if (isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                        if (isHidden) "Show row" else "Hide row",
                                                    ) {
                                                        viewModel.toggleCategoryHidden(cat.id)
                                                    }
                                                    if (isCustom) {
                                                        MiniIconAction(Icons.Rounded.DeleteOutline, "Delete category") {
                                                            viewModel.deleteCustomCategory(cat.id)
                                                            runCatching { createShelfFocus.requestFocus() }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item { SectionHeading("ADD CUSTOM SHELF", accentColor) }
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TvPillButton(
                                        label = stringResource(R.string.custom_shelf_button),
                                        icon = Icons.Rounded.Edit,
                                        isActive = true,
                                        accentColor = accentColor,
                                        compact = true,
                                        onClick = { subDialog = ActiveSubDialog.CUSTOM_SHELF },
                                        modifier = Modifier.focusRequester(createShelfFocus),
                                    )
                                    CustomCategoryPresets.chunked(3).forEach { chunk ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            chunk.forEach { name ->
                                                TvPillButton(
                                                    label = name,
                                                    icon = Icons.Rounded.Add,
                                                    accentColor = accentColor,
                                                    compact = true,
                                                    onClick = { viewModel.addCustomCategory(name) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            val hiddenApps = state.allApps.filter { it.packageName in state.config.hiddenPackages }
                            if (hiddenApps.isNotEmpty()) {
                                item { SectionHeading("HIDDEN APPS (${hiddenApps.size})", accentColor) }
                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        hiddenApps.forEach { app ->
                                            key(app.packageName) {
                                                ActionSettingRow(
                                                    icon = Icons.Rounded.Visibility,
                                                    title = "Restore ${state.config.effectiveLabel(app)}",
                                                    subtitle = app.packageName,
                                                    accentColor = accentColor,
                                                    onClick = {
                                                        viewModel.setAppHidden(app.packageName, false)
                                                        if (hiddenApps.size <= 1) {
                                                            runCatching { createShelfFocus.requestFocus() }
                                                        }
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        CustomizeTab.REMOTE -> {
                            item { SectionHeading(stringResource(R.string.section_remote_shortcuts), accentColor) }
                            item {
                                Text(
                                    text = stringResource(R.string.remote_shortcuts_hint),
                                    color = AuraColors.TextMuted,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp,
                                )
                            }
                            item {
                                val appLookup: (String) -> String? = { pkg ->
                                    state.allApps.firstOrNull { it.packageName == pkg }
                                        ?.let { state.config.effectiveLabel(it) }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    RemoteShortcutButton.entries.forEach { button ->
                                        val token = state.config.remoteShortcuts[button.id]
                                        val boundLabel = RemoteShortcutTokens.displayLabelFor(token, appLookup)
                                        RemoteShortcutRow(
                                            button = button,
                                            boundLabel = boundLabel,
                                            accentColor = accentColor,
                                            onClick = {
                                                editingShortcutButton = button
                                                subDialog = ActiveSubDialog.SHORTCUT_PICKER
                                            },
                                        )
                                    }
                                }
                            }
                            item {
                                TvPillButton(
                                    label = stringResource(R.string.reset_shortcuts),
                                    icon = Icons.Rounded.RestartAlt,
                                    accentColor = accentColor,
                                    compact = true,
                                    onClick = { viewModel.resetRemoteShortcuts() },
                                )
                            }
                        }

                        CustomizeTab.SAFETY -> {
                            item { SectionHeading("LAUNCHER SAFETY STATUS", accentColor) }
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White.copy(alpha = 0.05f))
                                        .border(1.dp, AuraColors.GlassBorder, RoundedCornerShape(16.dp))
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    StatusBadgeLine(
                                        label = "Default Home Launcher",
                                        value = if (state.isDefaultHome) "Active" else "Preview Only",
                                        ok = state.isDefaultHome,
                                    )
                                    StatusBadgeLine(
                                        label = "Home & Sleep Accessibility Handler",
                                        value = if (state.isAccessibilityEnabled) "Enabled" else "Off",
                                        ok = state.isAccessibilityEnabled,
                                    )
                                    StatusBadgeLine(
                                        label = "Now Playing Metadata Access",
                                        value = if (state.isNotificationAccessEnabled) "Enabled" else "Basic Controls",
                                        ok = state.isNotificationAccessEnabled,
                                    )
                                    StatusBadgeLine(
                                        label = "Watch Next / Continue Watching",
                                        value = when (state.watchNextFeed.status) {
                                            WatchNextStatus.AVAILABLE -> "${state.watchNextFeed.items.size} Active"
                                            WatchNextStatus.EMPTY -> "Ready (Empty)"
                                            WatchNextStatus.PERMISSION_REQUIRED -> "Needs TV Grant"
                                            WatchNextStatus.UNAVAILABLE -> "Not Supported"
                                        },
                                        ok = state.watchNextFeed.status == WatchNextStatus.AVAILABLE ||
                                            state.watchNextFeed.status == WatchNextStatus.EMPTY,
                                    )
                                    Text(
                                        text = "Aura TV never disables system apps on its own. Turning off the Accessibility Handler or changing Default Home restores your TV's original screen immediately.",
                                        color = AuraColors.TextMuted,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp,
                                    )
                                }
                            }

                            item { SectionHeading("SYSTEM SHORTCUTS", accentColor) }
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ActionSettingRow(
                                        icon = Icons.Rounded.Settings,
                                        title = "Android TV System Settings",
                                        subtitle = "Always accessible directly from Aura TV",
                                        accentColor = accentColor,
                                        onClick = { viewModel.openSystemSettings() },
                                    )
                                    ActionSettingRow(
                                        icon = Icons.Rounded.Wifi,
                                        title = "Network & Wi-Fi Settings",
                                        subtitle = "Status: ${state.networkStatus.transportLabel}",
                                        accentColor = accentColor,
                                        onClick = { viewModel.openNetworkSettings() },
                                    )
                                    ActionSettingRow(
                                        icon = Icons.Rounded.Home,
                                        title = "Default Home App Chooser",
                                        subtitle = "Set Aura TV as default launcher if your TV exposes it",
                                        accentColor = accentColor,
                                        onClick = { viewModel.openHomeSettings() },
                                    )
                                    ActionSettingRow(
                                        icon = Icons.Rounded.AccessibilityNew,
                                        title = "Accessibility (Home & Sleep Power Off)",
                                        subtitle = "Enables non-destructive Home remap & Sleep Timer TV Power Off",
                                        accentColor = accentColor,
                                        onClick = { viewModel.openAccessibilitySettings() },
                                    )
                                    ActionSettingRow(
                                        icon = Icons.Rounded.MusicNote,
                                        title = "Notification Access (Now Playing Bar)",
                                        subtitle = "Optional: show live track title & album art for Spotify / YouTube Music",
                                        accentColor = accentColor,
                                        onClick = { viewModel.openNotificationListenerSettings() },
                                    )
                                }
                            }

                            item { SectionHeading("PORTABLE BACKUP & RECOVERY", accentColor) }
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ActionSettingRow(
                                        icon = Icons.Rounded.Backup,
                                        title = "Save Configuration Backup",
                                        subtitle = state.backupFilePath.ifBlank { "External app backups folder" },
                                        accentColor = accentColor,
                                        onClick = { viewModel.exportBackupToAppFiles() },
                                    )
                                    ActionSettingRow(
                                        icon = Icons.Rounded.Restore,
                                        title = "Restore Last Backup",
                                        subtitle = "Reload saved layout, shortcuts & themes",
                                        accentColor = accentColor,
                                        onClick = { viewModel.restoreBackupFromAppFiles() },
                                    )
                                    ActionSettingRow(
                                        icon = Icons.Rounded.RestartAlt,
                                        title = "Reset to Safe Defaults",
                                        subtitle = "Restores theme, rows, and unhides all apps",
                                        accentColor = AuraColors.Danger,
                                        onClick = { viewModel.resetPreferencesToSafeDefaults() },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sub-dialogs layered cleanly over CustomizeDrawer with full focus isolation
        when (subDialog) {
            ActiveSubDialog.CUSTOM_GREETING -> {
                CompositionLocalProvider(LocalTvInteractionEnabled provides true) {
                    TvTextInputDialog(
                        title = "Custom Header Title",
                        subtitle = "Shown in the top-left corner of your home screen",
                        initialValue = state.config.greetingText,
                        placeholder = "Living Room, Cinema, Home…",
                        confirmLabel = "Save Title",
                        accentColor = accentColor,
                        maxLength = 32,
                        onConfirm = { value ->
                            viewModel.setGreetingText(value)
                            subDialog = ActiveSubDialog.NONE
                        },
                        onDismiss = { subDialog = ActiveSubDialog.NONE },
                    )
                }
            }

            ActiveSubDialog.CUSTOM_SHELF -> {
                CompositionLocalProvider(LocalTvInteractionEnabled provides true) {
                    TvTextInputDialog(
                        title = "New Custom Shelf",
                        subtitle = "Assign any app to this shelf via Hold OK → Move to category",
                        initialValue = "",
                        placeholder = "e.g. Anime, Pelis, Docs…",
                        confirmLabel = "Create Shelf",
                        accentColor = accentColor,
                        maxLength = 26,
                        onConfirm = { value ->
                            if (value.isNotBlank()) viewModel.addCustomCategory(value)
                            subDialog = ActiveSubDialog.NONE
                        },
                        onDismiss = { subDialog = ActiveSubDialog.NONE },
                    )
                }
            }

            ActiveSubDialog.CITY_SEARCH -> {
                CompositionLocalProvider(LocalTvInteractionEnabled provides true) {
                    TvCitySearchDialog(
                        results = state.citySearchResults,
                        isSearching = state.isSearchingCities,
                        hasSearched = state.hasSearchedCities,
                        accentColor = accentColor,
                        onSearch = { viewModel.searchCities(it) },
                        onSelectCity = { city ->
                            viewModel.selectWeatherCity(city)
                            subDialog = ActiveSubDialog.NONE
                        },
                        onDismiss = { subDialog = ActiveSubDialog.NONE },
                    )
                }
            }

            ActiveSubDialog.SHORTCUT_PICKER -> {
                val btn = editingShortcutButton
                if (btn != null) {
                    CompositionLocalProvider(LocalTvInteractionEnabled provides true) {
                        RemoteShortcutPickerDialog(
                            button = btn,
                            currentToken = state.config.remoteShortcuts[btn.id] ?: RemoteShortcutTokens.NONE,
                            apps = state.visibleApps,
                            config = state.config,
                            accentColor = accentColor,
                            onPick = { token ->
                                viewModel.setRemoteShortcut(btn.id, token)
                                subDialog = ActiveSubDialog.NONE
                            },
                            onDismiss = { subDialog = ActiveSubDialog.NONE },
                        )
                    }
                }
            }

            ActiveSubDialog.NONE -> Unit
        }
    }
}

@Composable
private fun PeriodThemeCycleRow(
    period: DayPeriod,
    themeName: String,
    themeAccent: Color,
    isCurrentPeriod: Boolean,
    accentColor: Color,
    onCycleNext: () -> Unit,
) {
    TvActionSurface(
        onClick = onCycleNext,
        shape = RoundedCornerShape(14.dp),
        focusedScale = 1.02f,
        containerColor = if (isCurrentPeriod) accentColor.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f),
        focusedContainerColor = Color.White,
        borderColor = if (isCurrentPeriod) accentColor.copy(alpha = 0.65f) else AuraColors.GlassBorder,
        modifier = Modifier.fillMaxWidth(),
    ) { focused ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = if (focused) Color.Black else themeAccent,
                    modifier = Modifier.size(16.dp),
                )
                Column {
                    Text(
                        text = "${period.label} (${period.hourRangeLabel})",
                        color = if (focused) Color.Black else Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (isCurrentPeriod) "Active now • Press OK to cycle" else "Press OK to cycle theme",
                        color = if (focused) Color(0xFF334155) else AuraColors.TextMuted,
                        fontSize = 10.sp,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(themeAccent),
                )
                Text(
                    text = themeName,
                    color = if (focused) Color.Black else themeAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun RemoteShortcutRow(
    button: RemoteShortcutButton,
    boundLabel: String,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val dotColor = when (button) {
        RemoteShortcutButton.RED -> Color(0xFFEF4444)
        RemoteShortcutButton.GREEN -> Color(0xFF22C55E)
        RemoteShortcutButton.YELLOW -> Color(0xFFFACC15)
        RemoteShortcutButton.BLUE -> Color(0xFF3B82F6)
        else -> accentColor
    }
    TvActionSurface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        focusedScale = 1.02f,
        containerColor = Color.White.copy(alpha = 0.05f),
        focusedContainerColor = Color.White,
        modifier = Modifier.fillMaxWidth(),
    ) { focused ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Text(
                    text = button.displayName,
                    color = if (focused) Color.Black else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = boundLabel,
                color = if (focused) Color(0xFF1E293B) else accentColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RemoteShortcutPickerDialog(
    button: RemoteShortcutButton,
    currentToken: String,
    apps: List<com.auratv.launcher.model.AppItem>,
    config: com.auratv.launcher.model.LauncherConfig,
    accentColor: Color,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { firstFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEA050914)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(560.dp)
                .fillMaxHeight(0.84f)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFC0C1324))
                .border(1.dp, AuraColors.GlassBorderStrong, RoundedCornerShape(24.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.SettingsRemote, contentDescription = null, tint = accentColor)
                    Column {
                        Text(button.displayName, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                        Text("Pick a launcher action or installed app", color = AuraColors.TextMuted, fontSize = 11.sp)
                    }
                }
                TvPillButton(label = "Cancel", icon = Icons.Rounded.Close, compact = true, onClick = onDismiss)
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { SectionHeading("LAUNCHER ACTIONS", accentColor) }
                itemsIndexed(RemoteShortcutTokens.builtInActions) { idx, (token, label) ->
                    SelectionCard(
                        title = label,
                        subtitle = if (token == RemoteShortcutTokens.NONE) "Disable this shortcut" else "Instant remote action",
                        selected = currentToken == token,
                        accentColor = accentColor,
                        onClick = { onPick(token) },
                        modifier = if (idx == 0) Modifier.focusRequester(firstFocus) else Modifier,
                    )
                }

                if (apps.isNotEmpty()) {
                    item { SectionHeading("LAUNCH AN APP DIRECTLY", accentColor) }
                    items(apps, key = { it.packageName }) { app ->
                        val token = RemoteShortcutTokens.appActionToken(app.packageName)
                        SelectionCard(
                            title = config.effectiveLabel(app),
                            subtitle = app.packageName,
                            selected = currentToken == token,
                            accentColor = accentColor,
                            onClick = { onPick(token) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String, accentColor: Color) {
    Text(
        text = title,
        color = accentColor,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.1.sp,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun SelectionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvActionSurface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        focusedScale = 1.02f,
        containerColor = if (selected) accentColor.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f),
        focusedContainerColor = Color.White,
        borderColor = if (selected) accentColor.copy(alpha = 0.7f) else AuraColors.GlassBorder,
        modifier = modifier.fillMaxWidth(),
    ) { focused ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = if (focused) Color.Black else Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    color = if (focused) Color(0xFF334155) else AuraColors.TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = if (focused) Color.Black else accentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ThemeSwatchRow(
    name: String,
    description: String,
    topColor: Color,
    glowColor: Color,
    secondaryGlow: Color,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    TvActionSurface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        focusedScale = 1.02f,
        containerColor = if (selected) accentColor.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f),
        focusedContainerColor = Color.White,
        borderColor = if (selected) accentColor.copy(alpha = 0.75f) else AuraColors.GlassBorder,
        modifier = Modifier.fillMaxWidth(),
    ) { focused ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(topColor, glowColor, secondaryGlow)))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    color = if (focused) Color.Black else Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = description,
                    color = if (focused) Color(0xFF334155) else AuraColors.TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = if (focused) Color.Black else accentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    onToggle: () -> Unit,
) {
    TvActionSurface(
        onClick = onToggle,
        shape = RoundedCornerShape(14.dp),
        focusedScale = 1.02f,
        containerColor = Color.White.copy(alpha = 0.05f),
        focusedContainerColor = Color.White,
        modifier = Modifier.fillMaxWidth(),
    ) { focused ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = if (focused) Color.Black else Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = subtitle,
                    color = if (focused) Color(0xFF334155) else AuraColors.TextMuted,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        when {
                            checked && focused -> Color.Black
                            checked -> accentColor
                            focused -> Color(0xFFCBD5E1)
                            else -> Color.White.copy(alpha = 0.16f)
                        }
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (checked) "ON" else "OFF",
                    color = when {
                        checked && focused -> Color.White
                        checked -> Color(0xFF060A14)
                        focused -> Color(0xFF334155)
                        else -> AuraColors.TextSecondary
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun StepperSettingRow(
    title: String,
    valueLabel: String,
    accentColor: Color,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, AuraColors.GlassBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(valueLabel, color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniIconAction(Icons.Rounded.Remove, "Decrease", onDecrease)
            MiniIconAction(Icons.Rounded.Add, "Increase", onIncrease)
        }
    }
}

@Composable
private fun MiniIconAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    TvActionSurface(
        onClick = onClick,
        shape = CircleShape,
        focusedScale = 1.12f,
        containerColor = Color.White.copy(alpha = 0.10f),
        focusedContainerColor = Color.White,
        modifier = Modifier.size(32.dp),
    ) { focused ->
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (focused) Color.Black else Color.White,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun CityChip(
    city: GeocodingCity,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvActionSurface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        focusedScale = 1.03f,
        containerColor = if (selected) accentColor.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.05f),
        focusedContainerColor = Color.White,
        borderColor = if (selected) accentColor.copy(alpha = 0.75f) else AuraColors.GlassBorder,
        modifier = modifier,
    ) { focused ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = city.name,
                color = if (focused) Color.Black else Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = city.country,
                color = if (focused) Color(0xFF475569) else AuraColors.TextMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ActionSettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    onClick: () -> Unit,
) {
    TvActionSurface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        focusedScale = 1.02f,
        containerColor = Color.White.copy(alpha = 0.05f),
        focusedContainerColor = Color.White,
        modifier = Modifier.fillMaxWidth(),
    ) { focused ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (focused) Color.Black else accentColor,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (focused) Color.Black else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    color = if (focused) Color(0xFF334155) else AuraColors.TextMuted,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StatusBadgeLine(label: String, value: String, ok: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = AuraColors.TextSecondary, fontSize = 12.sp)
        Text(
            text = value,
            color = if (ok) AuraColors.Success else AuraColors.Warning,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
