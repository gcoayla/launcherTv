package com.auratv.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auratv.launcher.model.LauncherConfig
import com.auratv.launcher.model.NowPlayingState
import com.auratv.launcher.model.WeatherSnapshot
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
    networkStatus: NetworkStatus,
    accentColor: Color,
    onOpenSearch: () -> Unit,
    onOpenAllApps: () -> Unit,
    onOpenQuickControls: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val timePattern = if (config.use24HourClock) "HH:mm" else "h:mm a"
    val timeText = remember(nowMs / 1000L, timePattern) {
        SimpleDateFormat(timePattern, Locale.getDefault()).format(Date(nowMs))
    }
    val dateText = remember(nowMs / 60_000L) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(nowMs))
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Left: Clean Aura emblem + title + quiet inline status dot & weather
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AuraBrandBadge(accentColor = accentColor)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = config.greetingText.ifBlank { "Aura TV" },
                    color = AuraColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp,
                )

                // Whisper-quiet connectivity dot
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (networkStatus.isConnected) AuraColors.Success else AuraColors.Warning),
                )

                // Optional inline weather (clean frameless text, no heavy box)
                if (config.showWeather && weather != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = if (weather.weatherCode <= 1) Icons.Rounded.WbSunny else Icons.Rounded.Cloud,
                            contentDescription = weather.conditionLabel,
                            tint = accentColor.copy(alpha = 0.9f),
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "${weather.formattedTemperature(config.weatherUseFahrenheit)} · ${weather.cityName}",
                            color = AuraColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        // Right: Minimal 3-icon toolbar (Search, All Apps, Controls/Customize hub) + Clock
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (config.showNowPlayingPill && (nowPlaying != null || isAudioActive)) {
                NowPlayingTopPill(
                    nowPlaying = nowPlaying,
                    accentColor = accentColor,
                    onClick = onOpenQuickControls,
                )
            }

            MinimalHeaderIcon(
                icon = Icons.Rounded.Search,
                contentDescription = "Search",
                onClick = onOpenSearch,
            )
            MinimalHeaderIcon(
                icon = Icons.Rounded.Apps,
                contentDescription = "All Apps",
                onClick = onOpenAllApps,
            )
            MinimalHeaderIcon(
                icon = Icons.Rounded.Tune,
                contentDescription = "Controls, Customize & Settings",
                onClick = onOpenQuickControls,
            )

            Spacer(modifier = Modifier.width(8.dp))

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

@Composable
private fun MinimalHeaderIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    TvActionSurface(
        onClick = onClick,
        shape = CircleShape,
        focusedScale = 1.14f,
        containerColor = Color.White.copy(alpha = 0.06f),
        focusedContainerColor = Color.White,
        borderColor = Color.Transparent,
        focusedBorderColor = Color.White,
        borderWidth = 0.dp,
        focusedBorderWidth = 2.dp,
        modifier = Modifier.size(36.dp),
    ) { isFocused ->
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isFocused) Color(0xFF070B14) else AuraColors.TextSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun NowPlayingTopPill(
    nowPlaying: NowPlayingState?,
    accentColor: Color,
    onClick: () -> Unit,
) {
    TvActionSurface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        focusedScale = 1.06f,
        containerColor = Color.White.copy(alpha = 0.08f),
        focusedContainerColor = Color.White,
        borderColor = Color.Transparent,
        focusedBorderColor = Color.White,
        borderWidth = 0.dp,
        modifier = Modifier.widthIn(max = 200.dp),
    ) { focused ->
        Row(
            modifier = Modifier.padding(start = 5.dp, end = 11.dp, top = 4.dp, bottom = 4.dp),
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
                        .clip(CircleShape),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (focused) Color(0xFF060A14) else accentColor.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = if (focused) Color.White else accentColor,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Text(
                text = nowPlaying?.title ?: "Now Playing",
                color = if (focused) Color(0xFF060A14) else AuraColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
