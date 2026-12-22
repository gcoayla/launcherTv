package com.auratv.launcher.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.auratv.launcher.model.WallpaperTheme
import java.io.File

@Composable
fun AmbientBackdrop(
    theme: WallpaperTheme,
    customWallpaperUrl: String,
    dimAlpha: Float,
    adaptiveFocusGlow: Boolean,
    focusedAccentArgb: Int?,
    modifier: Modifier = Modifier,
    oledCalmMode: Boolean = false,
) {
    val targetGlow = if (adaptiveFocusGlow && focusedAccentArgb != null) {
        Color(focusedAccentArgb)
    } else {
        Color(theme.primaryGlowArgb)
    }

    val animatedTop by animateColorAsState(
        targetValue = Color(theme.backgroundTopArgb),
        animationSpec = tween(durationMillis = 800),
        label = "bgTop",
    )
    val animatedMid by animateColorAsState(
        targetValue = Color(theme.backgroundMidArgb),
        animationSpec = tween(durationMillis = 800),
        label = "bgMid",
    )
    val animatedBottom by animateColorAsState(
        targetValue = Color(theme.backgroundBottomArgb),
        animationSpec = tween(durationMillis = 800),
        label = "bgBottom",
    )

    val animatedPrimaryGlow by animateColorAsState(
        targetValue = targetGlow,
        animationSpec = tween(durationMillis = 650),
        label = "adaptivePrimaryGlow",
    )

    val animatedSecondaryGlow by animateColorAsState(
        targetValue = Color(theme.secondaryGlowArgb),
        animationSpec = tween(durationMillis = 650),
        label = "adaptiveSecondaryGlow",
    )

    val drift: Float = if (oledCalmMode) {
        0.5f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "ambientMotion")
        val anim by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 14_000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "orbDrift",
        )
        anim
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Base multi-stop theme atmospheric gradient (smoothly crossfades across Time-of-Day transitions)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(animatedTop, animatedMid, animatedBottom),
                    )
                )
        )

        // 2. Optional custom wallpaper image (local file or URL) with smooth crossfade
        Crossfade(
            targetState = customWallpaperUrl.trim(),
            animationSpec = tween(durationMillis = 750),
            label = "wallpaperCrossfade",
        ) { path ->
            if (path.isNotBlank()) {
                val model: Any = if (path.startsWith("/")) File(path) else path
                AsyncImage(
                    model = model,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // 3. Subtle slowly-breathing ambient aurora light washes
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val primaryCenter = Offset(
                x = w * (0.76f - 0.08f * drift),
                y = h * (0.18f + 0.06f * drift),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        animatedPrimaryGlow.copy(alpha = 0.28f),
                        animatedPrimaryGlow.copy(alpha = 0.09f),
                        Color.Transparent,
                    ),
                    center = primaryCenter,
                    radius = w * 0.56f,
                ),
                radius = w * 0.56f,
                center = primaryCenter,
            )

            val secondaryCenter = Offset(
                x = w * (0.16f + 0.07f * drift),
                y = h * (0.82f - 0.07f * drift),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        animatedSecondaryGlow.copy(alpha = 0.20f),
                        animatedSecondaryGlow.copy(alpha = 0.05f),
                        Color.Transparent,
                    ),
                    center = secondaryCenter,
                    radius = w * 0.50f,
                ),
                radius = w * 0.50f,
                center = secondaryCenter,
            )
        }

        // 4. Configurable readability scrim + cinema bottom vignette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = (dimAlpha * 0.65f).coerceIn(0.05f, 0.78f)),
                            Color.Black.copy(alpha = (dimAlpha * 0.42f).coerceIn(0.04f, 0.70f)),
                            Color.Black.copy(alpha = (dimAlpha + 0.28f).coerceIn(0.25f, 0.92f)),
                        )
                    )
                )
        )
    }
}
