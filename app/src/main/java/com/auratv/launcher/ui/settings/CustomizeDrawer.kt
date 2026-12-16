package com.auratv.launcher.ui.settings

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
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auratv.launcher.model.CardSize
import com.auratv.launcher.model.CardStyle
import com.auratv.launcher.model.GeocodingCity
import com.auratv.launcher.model.LabelDisplayMode
import com.auratv.launcher.model.LayoutMode
import com.auratv.launcher.model.WallpaperThemes
import com.auratv.launcher.model.WatchNextStatus
import com.auratv.launcher.ui.LauncherUiState
import com.auratv.launcher.ui.LauncherViewModel
import com.auratv.launcher.ui.components.TvActionSurface
import com.auratv.launcher.ui.components.TvPillButton
import com.auratv.launcher.ui.theme.AuraColors
import kotlin.math.roundToInt

private enum class CustomizeTab(val label: String) {
    STYLE("Style"),
    CARDS("Cards"),
    HEADER("Header"),
    ROWS("Rows"),
    SAFETY("Safety"),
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
    val firstTabFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { firstTabFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.25f)),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(468.dp)
                .fillMaxHeight()
                .background(Color(0xFC0A101E))
                .border(1.dp, AuraColors.GlassBorderStrong)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Drawer Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Customize Aura TV",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Changes preview live on the left",
                        color = AuraColors.TextMuted,
                        fontSize = 12.sp,
                    )
                }
                TvPillButton(
                    label = "Done",
                    icon = Icons.Rounded.Close,
                    onClick = onClose,
                    accentColor = accentColor,
                    compact = true,
                )
            }

            // Tab Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CustomizeTab.entries.forEachIndexed { idx, tab ->
                    TvPillButton(
                        label = tab.label,
                        isActive = activeTab == tab,
                        accentColor = accentColor,
                        compact = true,
                        onClick = { activeTab = tab },
                        modifier = if (idx == 0) Modifier.focusRequester(firstTabFocus) else Modifier,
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
                        item { SectionHeading("LAYOUT MODE", accentColor) }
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

                        item { SectionHeading("AMBIENT THEME", accentColor) }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                WallpaperThemes.all.forEach { theme ->
                                    val selected = state.config.themeId == theme.id && state.config.customWallpaperUrl.isBlank()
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

                        item { SectionHeading("ATMOSPHERE", accentColor) }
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
                            ToggleSettingRow(
                                title = "Show Weather Pill",
                                subtitle = if (state.config.weatherCity.isNotBlank()) "City: ${state.config.weatherCity}" else "Pick a city below to enable",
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
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                viewModel.quickPresetCities.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        pair.forEach { city ->
                                            CityChip(
                                                city = city,
                                                selected = state.config.weatherCity == city.name,
                                                accentColor = accentColor,
                                                onClick = { viewModel.selectWeatherCity(city) },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                }
                                if (state.config.weatherCity.isNotBlank()) {
                                    TvPillButton(
                                        label = "Clear Weather City",
                                        icon = Icons.Rounded.Close,
                                        onClick = { viewModel.clearWeatherCity() },
                                        compact = true,
                                    )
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
                                        ActionSettingRow(
                                            icon = Icons.Rounded.Visibility,
                                            title = "Restore ${app.label}",
                                            subtitle = app.packageName,
                                            accentColor = accentColor,
                                            onClick = { viewModel.setAppHidden(app.packageName, false) },
                                        )
                                    }
                                }
                            }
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
                                    label = "Non-Destructive Home Button Handler",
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
                                    text = "Aura TV never disables system apps on its own. Turning off the Home Handler or changing Default Home restores your TV's original screen immediately.",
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
                                    title = "Accessibility (Home Button Handler)",
                                    subtitle = "Non-destructive Home remap without disabling stock launcher",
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

                        item { SectionHeading("BACKUP & RECOVERY", accentColor) }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ActionSettingRow(
                                    icon = Icons.Rounded.Backup,
                                    title = "Save Configuration Backup",
                                    subtitle = "Write current layout & theme snapshot to local app storage",
                                    accentColor = accentColor,
                                    onClick = { viewModel.exportBackupToAppFiles() },
                                )
                                ActionSettingRow(
                                    icon = Icons.Rounded.Restore,
                                    title = "Restore Last Backup",
                                    subtitle = "Reload your saved layout & categories",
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
) {
    TvActionSurface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        focusedScale = 1.02f,
        containerColor = if (selected) accentColor.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f),
        focusedContainerColor = Color.White,
        borderColor = if (selected) accentColor.copy(alpha = 0.7f) else AuraColors.GlassBorder,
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
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    color = if (focused) Color(0xFF334155) else AuraColors.TextMuted,
                    fontSize = 11.sp,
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
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (checked) accentColor else Color.White.copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (checked) "ON" else "OFF",
                    color = if (checked) Color(0xFF060A14) else if (focused) Color.Black else AuraColors.TextSecondary,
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
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (focused) Color.Black else accentColor,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = if (focused) Color.Black else Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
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
        containerColor = if (selected) accentColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
        focusedContainerColor = Color.White,
        borderColor = if (selected) accentColor.copy(alpha = 0.7f) else AuraColors.GlassBorder,
        modifier = modifier,
    ) { focused ->
        Text(
            text = "${city.name}, ${city.country}",
            color = if (focused) Color.Black else Color.White,
            fontSize = 12.sp,
            fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun StatusBadgeLine(
    label: String,
    value: String,
    ok: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = if (ok) AuraColors.Success else AuraColors.Warning,
                modifier = Modifier.size(14.dp),
            )
            Text(label, color = AuraColors.TextSecondary, fontSize = 12.sp)
        }
        Text(
            text = value,
            color = if (ok) AuraColors.Success else AuraColors.Warning,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
