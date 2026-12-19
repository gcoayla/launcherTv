package com.auratv.launcher.ui.components

import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auratv.launcher.R
import com.auratv.launcher.model.LauncherConfig
import com.auratv.launcher.model.NowPlayingState
import com.auratv.launcher.model.SleepTimerState
import com.auratv.launcher.model.WeatherSnapshot
import com.auratv.launcher.model.WeatherVisual
import com.auratv.launcher.safety.NetworkStatus
import com.auratv.launcher.ui.theme.AuraColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TopStatusBar(
    config: LauncherConfig,
    weather: WeatherSnapshot?,
    nowPlaying: NowPlayingState?,
    isAudioActive: Boolean,
    sleepTimer: SleepTimerState,
    networkStatus: NetworkStatus,
    accentColor: Color,
    onOpenNowPlayingApp: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenAllApps: () -> Unit,
    onOpenQuickControls: () -> Unit,
    onMoveDownToContent: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    var isHeaderFocused by remember { mutableStateOf(false) }

    // Minute-aligned clock tick: wakes up once per minute instead of 60x/min
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            nowMs = current
            val msToNextMinute = 60_000L - (current % 60_000L)
            delay(msToNextMinute.coerceIn(500L, 60_000L))
        }
    }

    val timePattern = if (config.use24HourClock) "HH:mm" else "h:mm a"
    val minuteBucket = nowMs / 60_000L
    val timeText = remember(minuteBucket, timePattern) {
        SimpleDateFormat(timePattern, Locale.getDefault()).format(Date(nowMs))
    }
    val dateText = remember(minuteBucket) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(nowMs))
    }

    val showMediaBar = config.showNowPlayingPill && (nowPlaying != null || isAudioActive)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isHeaderFocused = it.hasFocus }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown &&
                    event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                ) {
                    val moved = focusManager.moveFocus(FocusDirection.Down)
                    if (!moved || isHeaderFocused) {
                        onMoveDownToContent()
                    }
                    true
                } else {
                    false
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Left: Clean Aura emblem + room title + quiet connectivity dot & weather
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AuraBrandBadge(accentColor = accentColor)

            Text(
                text = config.greetingText.ifBlank { stringResource(R.string.app_name) },
                color = AuraColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .widthIn(max = 155.dp),
            )

            // Whisper-quiet connectivity dot
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (networkStatus.isConnected) AuraColors.Success else AuraColors.Warning),
            )

            // Optional inline weather (frameless text with WMO + Day/Night icon)
            if (config.showWeather && weather != null) {
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = weatherIconFor(weather.visual),
                        contentDescription = weather.conditionLabel,
                        tint = accentColor.copy(alpha = 0.92f),
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "${weather.formattedTemperature(config.weatherUseFahrenheit)} · ${weather.cityName}",
                        color = AuraColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 135.dp),
                    )
                }
            }
        }

        // 2. Center: Dedicated inline Now Playing mini-bar (Open App + Prev / Play-Pause / Next)
        AnimatedVisibility(
            visible = showMediaBar,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            NowPlayingHeaderBar(
                nowPlaying = nowPlaying,
                isAudioActive = isAudioActive,
                accentColor = accentColor,
                onOpenApp = onOpenNowPlayingApp,
                onPrevious = onMediaPrevious,
                onPlayPause = onMediaPlayPause,
                onNext = onMediaNext,
            )
        }

        // 3. Right: Optional Sleep Timer + Minimal 3-icon toolbar + Clock
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (sleepTimer.isActive) {
                SleepTimerTopPill(
                    sleepTimer = sleepTimer,
                    accentColor = accentColor,
                    onClick = onOpenQuickControls,
                )
            }

            MinimalHeaderIcon(
                icon = Icons.Rounded.Search,
                contentDescription = stringResource(R.string.search),
                onClick = onOpenSearch,
            )
            MinimalHeaderIcon(
                icon = Icons.Rounded.Apps,
                contentDescription = stringResource(R.string.all_apps),
                onClick = onOpenAllApps,
            )
            MinimalHeaderIcon(
                icon = Icons.Rounded.Tune,
                contentDescription = stringResource(R.string.header_controls_desc),
                onClick = onOpenQuickControls,
            )

            Spacer(modifier = Modifier.width(6.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = timeText,
                    color = AuraColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.4).sp,
                )
                if (config.showDate) {
                    Text(
                        text = dateText,
                        color = AuraColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

private fun weatherIconFor(visual: WeatherVisual): ImageVector = when (visual) {
    WeatherVisual.CLEAR_DAY -> Icons.Rounded.WbSunny
    WeatherVisual.CLEAR_NIGHT -> Icons.Rounded.NightsStay
    WeatherVisual.PARTLY_CLOUDY -> Icons.Rounded.WbCloudy
    WeatherVisual.CLOUDY -> Icons.Rounded.Cloud
    WeatherVisual.FOG -> Icons.Rounded.CloudQueue
    WeatherVisual.RAIN -> Icons.Rounded.WaterDrop
    WeatherVisual.SNOW -> Icons.Rounded.AcUnit
    WeatherVisual.STORM -> Icons.Rounded.Thunderstorm
}

/**
 * Dedicated inline header media bar:
 * - Track/Art button -> opens the playing app directly (e.g. Spotify / YouTube Music)
 * - Previous / Play-Pause / Next buttons -> instant 1-click playback control without opening any settings drawer
 */
@Composable
private fun NowPlayingHeaderBar(
    nowPlaying: NowPlayingState?,
    isAudioActive: Boolean,
    accentColor: Color,
    onOpenApp: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
) {
    val fallbackTitle = stringResource(R.string.now_playing_fallback)
    val isPlaying = nowPlaying?.isPlaying ?: isAudioActive
    val hasOpenableApp = !nowPlaying?.packageName.isNullOrBlank()

    val glassShape = RoundedCornerShape(999.dp)

    Row(
        modifier = Modifier
            .clip(glassShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.09f),
                        Color.White.copy(alpha = 0.035f),
                        accentColor.copy(alpha = 0.06f),
                    )
                )
            )
            .border(
                width = 0.75.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.18f),
                        Color.White.copy(alpha = 0.04f),
                    )
                ),
                shape = glassShape,
            )
            .padding(start = 4.dp, end = 6.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        // Track & Artwork pill -> launches the playing app directly
        TvActionSurface(
            onClick = onOpenApp,
            shape = glassShape,
            focusedScale = 1.03f,
            containerColor = Color.Transparent,
            focusedContainerColor = Color.White,
            borderColor = Color.Transparent,
            focusedBorderColor = Color.White,
            borderWidth = 0.dp,
            modifier = Modifier.widthIn(min = 84.dp, max = 148.dp),
        ) { focused ->
            Row(
                modifier = Modifier.padding(start = 2.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                if (nowPlaying?.artwork != null) {
                    Image(
                        bitmap = nowPlaying.artwork,
                        contentDescription = nowPlaying.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .border(0.5.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (focused) Color(0xFF060A14) else accentColor.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = if (focused) Color.White else accentColor,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = nowPlaying?.title ?: fallbackTitle,
                        color = if (focused) Color(0xFF060A14) else AuraColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = nowPlaying?.artist?.takeIf { it.isNotBlank() }
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            color = if (focused) Color(0xFF334155) else AuraColors.TextMuted.copy(alpha = 0.85f),
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (focused && hasOpenableApp) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = stringResource(R.string.media_open_app),
                        tint = Color(0xFF060A14),
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }

        // Whisper-soft glass hairline divider with breathing room for track pill focus scale
        Box(
            modifier = Modifier
                .padding(horizontal = 3.dp)
                .size(width = 0.75.dp, height = 16.dp)
                .background(Color.White.copy(alpha = 0.11f)),
        )

        // Instant Playback Controls: Previous, Play/Pause, Next
        HeaderMediaButton(
            icon = Icons.Rounded.SkipPrevious,
            contentDescription = stringResource(R.string.media_previous),
            onClick = onPrevious,
        )
        HeaderMediaButton(
            icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = stringResource(R.string.media_play_pause),
            accentTint = accentColor,
            onClick = onPlayPause,
        )
        HeaderMediaButton(
            icon = Icons.Rounded.SkipNext,
            contentDescription = stringResource(R.string.media_next),
            onClick = onNext,
        )
    }
}

@Composable
private fun HeaderMediaButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    accentTint: Color? = null,
) {
    TvActionSurface(
        onClick = onClick,
        shape = CircleShape,
        focusedScale = 1.08f,
        containerColor = accentTint?.copy(alpha = 0.16f) ?: Color.Transparent,
        focusedContainerColor = Color.White,
        borderColor = Color.Transparent,
        focusedBorderColor = Color.White,
        borderWidth = 0.dp,
        focusedBorderWidth = 1.5.dp,
        modifier = Modifier.size(if (accentTint != null) 28.dp else 26.dp),
    ) { focused ->
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = when {
                focused -> Color(0xFF060A14)
                accentTint != null -> Color.White.copy(alpha = 0.95f)
                else -> AuraColors.TextSecondary
            },
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
private fun SleepTimerTopPill(
    sleepTimer: SleepTimerState,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val badgeColor = if (sleepTimer.isFinalWarning) AuraColors.Warning else accentColor
    TvActionSurface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        focusedScale = 1.07f,
        containerColor = badgeColor.copy(alpha = 0.18f),
        focusedContainerColor = Color.White,
        borderColor = badgeColor.copy(alpha = 0.5f),
        focusedBorderColor = Color.White,
        borderWidth = 1.dp,
    ) { focused ->
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Bedtime,
                contentDescription = stringResource(R.string.sleep_pill_prefix),
                tint = if (focused) Color(0xFF060A14) else badgeColor,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = sleepTimer.formattedCompact(),
                color = if (focused) Color(0xFF060A14) else Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun MinimalHeaderIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    TvActionSurface(
        onClick = onClick,
        shape = CircleShape,
        focusedScale = 1.12f,
        containerColor = Color.White.copy(alpha = 0.06f),
        focusedContainerColor = Color.White,
        borderColor = Color.White.copy(alpha = 0.10f),
        focusedBorderColor = Color.White,
        borderWidth = 0.75.dp,
        focusedBorderWidth = 2.dp,
        modifier = Modifier.size(34.dp),
    ) { isFocused ->
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isFocused) Color(0xFF070B14) else AuraColors.TextSecondary,
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
private fun AuraBrandBadge(accentColor: Color) {
    Box(
        modifier = Modifier.size(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(26.dp)) {
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        accentColor,
                        Color(0xFF818CF8),
                        Color(0xFFF472B6),
                        accentColor,
                    )
                ),
                style = Stroke(width = 2.6.dp.toPx()),
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.22f),
                radius = size.minDimension * 0.26f,
            )
        }
    }
}
