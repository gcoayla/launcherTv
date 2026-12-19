package com.auratv.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsInputHdmi
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auratv.launcher.R
import com.auratv.launcher.model.SleepTimerAction
import com.auratv.launcher.ui.ActiveOverlay
import com.auratv.launcher.ui.LauncherUiState
import com.auratv.launcher.ui.LauncherViewModel
import com.auratv.launcher.ui.theme.AuraColors
import kotlinx.coroutines.delay
import java.util.Locale

private val SleepDurationsMinutes = listOf(15, 30, 45, 60, 90)

@Composable
fun QuickControlsPanel(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    accentColor: Color,
    onClose: () -> Unit,
) {
    val firstFocus = remember { FocusRequester() }
    val sleepSectionFocus = remember { FocusRequester() }
    val interactionEnabled = LocalTvInteractionEnabled.current

    LaunchedEffect(interactionEnabled) {
        if (interactionEnabled) {
            delay(30L)
            runCatching { firstFocus.requestFocus() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f)),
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
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.quick_controls_title),
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${state.networkStatus.transportLabel} · ${state.deviceVitals.localIpAddress}",
                        color = AuraColors.TextMuted,
                        fontSize = 12.sp,
                    )
                }
                TvPillButton(
                    label = stringResource(R.string.done),
                    icon = Icons.Rounded.Close,
                    accentColor = accentColor,
                    compact = true,
                    onClick = onClose,
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 0. Primary Launcher & TV Hub Actions (Customize + System Settings)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        QuickActionTile(
                            icon = Icons.Rounded.Tune,
                            title = stringResource(R.string.customize_launcher_title),
                            subtitle = stringResource(R.string.customize_launcher_subtitle),
                            accentColor = accentColor,
                            onClick = { viewModel.setOverlay(ActiveOverlay.CUSTOMIZE, rememberParent = true) },
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(firstFocus),
                        )
                        QuickActionTile(
                            icon = Icons.Rounded.Settings,
                            title = stringResource(R.string.system_settings_title),
                            subtitle = stringResource(R.string.system_settings_subtitle),
                            accentColor = accentColor,
                            onClick = {
                                onClose()
                                viewModel.openSystemSettings()
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // 1. Sleep Timer Card (Easy 1-tap duration + Enter Ambient vs Power Off TV)
                item {
                    val timer = state.sleepTimer
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (timer.isActive) accentColor.copy(alpha = 0.12f)
                                else Color.White.copy(alpha = 0.06f)
                            )
                            .border(
                                1.dp,
                                if (timer.isActive) accentColor.copy(alpha = 0.55f) else AuraColors.GlassBorder,
                                RoundedCornerShape(18.dp),
                            )
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = null,
                                tint = if (timer.isFinalWarning) AuraColors.Warning else accentColor,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.section_sleep_timer),
                                    color = accentColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                )
                                Text(
                                    text = if (timer.isActive) {
                                        "${timer.formattedDetailed()} · ${timer.action.displayName}"
                                    } else {
                                        stringResource(R.string.off)
                                    },
                                    color = if (timer.isActive) Color.White else AuraColors.TextMuted,
                                    fontSize = 12.sp,
                                    fontWeight = if (timer.isActive) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }

                        // Duration presets row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SleepDurationsMinutes.forEachIndexed { idx, mins ->
                                TvPillButton(
                                    label = "${mins}m",
                                    isActive = timer.isActive && timer.totalMinutes == mins,
                                    accentColor = accentColor,
                                    compact = true,
                                    onClick = { viewModel.startSleepTimer(mins) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .then(if (idx == 0) Modifier.focusRequester(sleepSectionFocus) else Modifier),
                                )
                            }
                        }

                        if (timer.isActive) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                TvPillButton(
                                    label = "+15m",
                                    icon = Icons.Rounded.Add,
                                    accentColor = accentColor,
                                    compact = true,
                                    onClick = { viewModel.extendSleepTimer(15) },
                                    modifier = Modifier.weight(1f),
                                )
                                TvPillButton(
                                    label = stringResource(R.string.cancel),
                                    icon = Icons.Rounded.Close,
                                    accentColor = AuraColors.Warning,
                                    compact = true,
                                    onClick = {
                                        viewModel.cancelSleepTimer()
                                        runCatching { sleepSectionFocus.requestFocus() }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        // End action chooser: Enter Ambient vs Power Off TV
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.sleep_timer_when_ends),
                                color = AuraColors.TextMuted,
                                fontSize = 11.sp,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                TvPillButton(
                                    label = stringResource(R.string.sleep_action_ambient),
                                    icon = Icons.Rounded.AutoAwesome,
                                    isActive = state.config.sleepTimerAction == SleepTimerAction.AMBIENT_MODE,
                                    accentColor = accentColor,
                                    compact = true,
                                    onClick = { viewModel.setSleepTimerAction(SleepTimerAction.AMBIENT_MODE) },
                                    modifier = Modifier.weight(1f),
                                )
                                TvPillButton(
                                    label = stringResource(R.string.sleep_action_power_off),
                                    icon = Icons.Rounded.PowerSettingsNew,
                                    isActive = state.config.sleepTimerAction == SleepTimerAction.POWER_OFF,
                                    accentColor = accentColor,
                                    compact = true,
                                    onClick = { viewModel.setSleepTimerAction(SleepTimerAction.POWER_OFF) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (state.config.sleepTimerAction == SleepTimerAction.POWER_OFF && !state.isAccessibilityEnabled) {
                                Text(
                                    text = stringResource(R.string.sleep_power_off_hint),
                                    color = AuraColors.Warning.copy(alpha = 0.9f),
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp,
                                )
                            }
                        }
                    }
                }

                // 2. Now Playing & Universal TV Media Controls
                item {
                    val np = state.nowPlaying
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, AuraColors.GlassBorder, RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accentColor.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (np?.artwork != null) {
                                    Image(
                                        bitmap = np.artwork,
                                        contentDescription = np.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = np?.title ?: if (state.isAudioActive) "Media Playing" else "TV Media Controls",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = when {
                                        np != null && np.artist.isNotBlank() -> np.artist
                                        state.isNotificationAccessEnabled -> "Ready for Spotify, YouTube Music & media apps"
                                        else -> "Universal remote controls (enable Notification Access for track info)"
                                    },
                                    color = AuraColors.TextMuted,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        // Playback & Volume Controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ControlCircleButton(
                                    icon = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Previous",
                                    onClick = { viewModel.mediaPrevious() },
                                )
                                ControlCircleButton(
                                    icon = if (np?.isPlaying == true || state.isAudioActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play or Pause",
                                    accentBg = accentColor,
                                    onClick = { viewModel.mediaPlayPause() },
                                )
                                ControlCircleButton(
                                    icon = Icons.Rounded.SkipNext,
                                    contentDescription = "Next",
                                    onClick = { viewModel.mediaNext() },
                                )
                                if (np != null && np.packageName.isNotBlank()) {
                                    ControlCircleButton(
                                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = "Open Playing App",
                                        onClick = {
                                            onClose()
                                            viewModel.openNowPlayingApp()
                                        },
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                ControlCircleButton(
                                    icon = Icons.AutoMirrored.Rounded.VolumeDown,
                                    contentDescription = "Volume Down",
                                    onClick = { viewModel.adjustVolume(-1) },
                                )
                                ControlCircleButton(
                                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Volume Up",
                                    onClick = { viewModel.adjustVolume(+1) },
                                )
                                ControlCircleButton(
                                    icon = Icons.AutoMirrored.Rounded.VolumeOff,
                                    contentDescription = "Toggle Mute",
                                    accentBg = if (state.deviceVitals.isMuted) AuraColors.Warning else null,
                                    onClick = { viewModel.toggleMute() },
                                )
                                Text(
                                    text = if (state.deviceVitals.isMuted) "Mute" else "${state.deviceVitals.volumePercent}%",
                                    color = accentColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(34.dp),
                                )
                            }
                        }
                    }
                }

                // 3. Quick Living-Room Action Tiles (2x3 Grid)
                item {
                    Text(
                        text = stringResource(R.string.section_quick_actions),
                        color = accentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            QuickActionTile(
                                icon = Icons.Rounded.AutoAwesome,
                                title = stringResource(R.string.ambient_mode_title),
                                subtitle = stringResource(R.string.ambient_mode_subtitle),
                                accentColor = accentColor,
                                onClick = {
                                    onClose()
                                    viewModel.startAmbientScreensaver()
                                },
                                modifier = Modifier.weight(1f),
                            )
                            QuickActionTile(
                                icon = Icons.Rounded.BluetoothAudio,
                                title = stringResource(R.string.bluetooth_audio_title),
                                subtitle = stringResource(R.string.bluetooth_audio_subtitle),
                                accentColor = accentColor,
                                onClick = {
                                    onClose()
                                    viewModel.openBluetoothSettings()
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            QuickActionTile(
                                icon = Icons.Rounded.Wifi,
                                title = stringResource(R.string.network_title),
                                subtitle = state.deviceVitals.localIpAddress,
                                accentColor = accentColor,
                                onClick = {
                                    onClose()
                                    viewModel.openNetworkSettings()
                                },
                                modifier = Modifier.weight(1f),
                            )
                            QuickActionTile(
                                icon = Icons.Rounded.Tv,
                                title = stringResource(R.string.display_sound_title),
                                subtitle = stringResource(R.string.display_sound_subtitle),
                                accentColor = accentColor,
                                onClick = {
                                    onClose()
                                    viewModel.openDisplaySettings()
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            QuickActionTile(
                                icon = Icons.Rounded.SettingsInputHdmi,
                                title = if (state.tvInputs.isNotEmpty()) "${stringResource(R.string.tv_inputs_title)} (${state.tvInputs.size})" else stringResource(R.string.tv_inputs_title),
                                subtitle = stringResource(R.string.tv_inputs_subtitle),
                                accentColor = accentColor,
                                onClick = { viewModel.setOverlay(ActiveOverlay.INPUTS, rememberParent = true) },
                                modifier = Modifier.weight(1f),
                            )
                            QuickActionTile(
                                icon = Icons.Rounded.AutoAwesome,
                                title = stringResource(R.string.screensaver_setup_title),
                                subtitle = stringResource(R.string.screensaver_setup_subtitle),
                                accentColor = accentColor,
                                onClick = {
                                    onClose()
                                    viewModel.openScreensaverSettings()
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // 4. Comfort & OLED Toggles
                item {
                    Text(
                        text = stringResource(R.string.section_tv_comfort),
                        color = accentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TvPillButton(
                            label = if (state.config.oledCalmMode) "OLED Calm: ON" else "OLED Calm: OFF",
                            icon = Icons.Rounded.NightsStay,
                            isActive = state.config.oledCalmMode,
                            accentColor = accentColor,
                            compact = true,
                            onClick = { viewModel.setOledCalmMode(!state.config.oledCalmMode) },
                            modifier = Modifier.weight(1f),
                        )
                        TvPillButton(
                            label = if (state.config.focusSoundEffects) "Focus Click: ON" else "Focus Click: OFF",
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            isActive = state.config.focusSoundEffects,
                            accentColor = accentColor,
                            compact = true,
                            onClick = { viewModel.setFocusSoundEffects(!state.config.focusSoundEffects) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // 5. Device Vitals Card
                item {
                    val v = state.deviceVitals
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, AuraColors.GlassBorder, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        VitalMeterRow(
                            icon = Icons.Rounded.Memory,
                            label = stringResource(R.string.memory_ram),
                            valueText = "${v.usedRamMb} / ${v.totalRamMb} MB",
                            fraction = v.ramUsageFraction,
                            accentColor = accentColor,
                        )
                        VitalMeterRow(
                            icon = Icons.Rounded.Storage,
                            label = stringResource(R.string.storage_free),
                            valueText = String.format(Locale.US, "%.1f GB free / %.1f GB", v.freeStorageGb, v.totalStorageGb),
                            fraction = v.storageUsedFraction,
                            accentColor = accentColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvActionSurface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        focusedScale = 1.03f,
        containerColor = Color.White.copy(alpha = 0.06f),
        focusedContainerColor = Color.White,
        modifier = modifier,
    ) { focused ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (focused) Color(0xFF060A14) else accentColor,
                modifier = Modifier.size(22.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    color = if (focused) Color(0xFF060A14) else Color.White,
                    fontSize = 13.sp,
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
        }
    }
}

@Composable
private fun ControlCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentBg: Color? = null,
) {
    TvActionSurface(
        onClick = onClick,
        shape = CircleShape,
        focusedScale = 1.12f,
        containerColor = accentBg?.copy(alpha = 0.25f) ?: Color.White.copy(alpha = 0.10f),
        focusedContainerColor = Color.White,
        borderColor = accentBg?.copy(alpha = 0.6f) ?: AuraColors.GlassBorder,
        modifier = modifier.size(36.dp),
    ) { focused ->
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (focused) Color(0xFF060A14) else Color.White,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun VitalMeterRow(
    icon: ImageVector,
    label: String,
    valueText: String,
    fraction: Float,
    accentColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(icon, contentDescription = null, tint = AuraColors.TextMuted, modifier = Modifier.size(14.dp))
                Text(label, color = AuraColors.TextSecondary, fontSize = 12.sp)
            }
            Text(valueText, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.12f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0.04f, 1f))
                    .height(5.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(accentColor),
            )
        }
    }
}
