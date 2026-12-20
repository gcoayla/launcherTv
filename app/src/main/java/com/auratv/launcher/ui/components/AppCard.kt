package com.auratv.launcher.ui.components

import android.os.SystemClock
import android.view.KeyEvent
import android.view.SoundEffectConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.auratv.launcher.data.AppArtwork
import com.auratv.launcher.model.AppCustomizationPresets
import com.auratv.launcher.model.AppItem
import com.auratv.launcher.model.CardSize
import com.auratv.launcher.model.CardStyle
import com.auratv.launcher.model.LabelDisplayMode
import com.auratv.launcher.ui.theme.AuraColors
import java.io.File

@Composable
fun AppCard(
    app: AppItem,
    artwork: AppArtwork?,
    cardStyle: CardStyle,
    cardSize: CardSize,
    cornerRadiusDp: Int,
    labelDisplayMode: LabelDisplayMode,
    isPinned: Boolean,
    isReordering: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onReorderMove: (Int) -> Unit,
    onReorderDone: () -> Unit,
    modifier: Modifier = Modifier,
    customLabel: String? = null,
    customBannerOverride: String? = null,
    customIconOverride: String? = null,
    accentColorOverrideArgb: Int? = null,
    focusRequester: FocusRequester? = null,
    focusRestoreToken: Int = 0,
    isRestoreTarget: Boolean = false,
    handleMenuKeyAsLongClick: Boolean = false,
    themeAccentColor: Color = Color(0xFF38BDF8),
    showPinnedBadge: Boolean = true,
) {
    var isFocused by remember { mutableStateOf(false) }
    val selectKeyTracker = remember { TvSelectKeyTracker(longPressTimeoutMs = 460L, longPressRepeatThreshold = 5) }
    var reorderExitArmed by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val interactionEnabled = LocalTvInteractionEnabled.current
    val focusSoundEnabled = LocalTvFocusSoundEnabled.current
    val hostView = LocalView.current
    val internalRequester = focusRequester ?: remember { FocusRequester() }

    // Programmatic focus fires ONLY when focusRestoreToken increments (initial startup or modal dismiss),
    // never during normal D-pad navigation, preventing focus ping-pong between duplicate tiles across shelves.
    LaunchedEffect(focusRestoreToken) {
        if (focusRestoreToken > 0 && isRestoreTarget && interactionEnabled) {
            runCatching { internalRequester.requestFocus() }
        }
    }

    // Focus the specific tile entering interactive Reorder Mode.
    LaunchedEffect(isReordering, interactionEnabled) {
        reorderExitArmed = false
        if (isReordering && interactionEnabled) {
            runCatching { internalRequester.requestFocus() }
        }
    }

    val displayLabel = customLabel?.takeIf { it.isNotBlank() } ?: app.label
    val accent = Color(accentColorOverrideArgb ?: app.accentColorArgb)

    val baseWidth = when (cardStyle) {
        CardStyle.BANNER_16_9 -> 208.dp
        CardStyle.SQUARE_TILE -> 132.dp
    } * cardSize.scaleFactor

    val baseHeight = when (cardStyle) {
        CardStyle.BANNER_16_9 -> 117.dp
        CardStyle.SQUARE_TILE -> 132.dp
    } * cardSize.scaleFactor

    val cardShape = RoundedCornerShape(cornerRadiusDp.dp)

    val scale by animateFloatAsState(
        targetValue = when {
            isReordering -> 1.09f
            isFocused -> 1.075f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "appCardScale",
    )

    val borderColor by animateColorAsState(
        targetValue = when {
            isReordering -> AuraColors.Warning
            isFocused -> Color.White
            else -> Color.White.copy(alpha = 0.14f)
        },
        animationSpec = tween(90),
        label = "appCardBorder",
    )

    val showExternalLabel = when (labelDisplayMode) {
        LabelDisplayMode.ALWAYS -> true
        LabelDisplayMode.FOCUSED_ONLY -> isFocused || isReordering
        LabelDisplayMode.HIDDEN -> false
    }

    val bannerPreset = AppCustomizationPresets.bannerPresetByToken(customBannerOverride)
    val bannerImageModel = resolveImageModel(customBannerOverride)
    val iconGlyphId = AppCustomizationPresets.iconGlyphId(customIconOverride)
    val iconImageModel = resolveImageModel(customIconOverride)

    Column(
        modifier = modifier
            .width(baseWidth)
            .scale(scale),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .width(baseWidth)
                .height(baseHeight)
                .shadow(
                    elevation = if (isFocused || isReordering) 18.dp else 0.dp,
                    shape = cardShape,
                    ambientColor = if (isReordering) AuraColors.Warning else accent,
                    spotColor = if (isReordering) AuraColors.Warning else accent,
                )
                .focusRequester(internalRequester)
                .clip(cardShape)
                .border(
                    width = if (isFocused || isReordering) 3.dp else 1.dp,
                    color = borderColor,
                    shape = cardShape,
                )
                .onFocusChanged { state ->
                    val focusedNow = state.isFocused || state.hasFocus
                    val newlyFocused = focusedNow && !isFocused
                    isFocused = focusedNow
                    if (!focusedNow) {
                        selectKeyTracker.reset()
                        reorderExitArmed = false
                    }
                    if (newlyFocused && interactionEnabled) {
                        if (focusSoundEnabled) {
                            hostView.playSoundEffect(SoundEffectConstants.CLICK)
                        }
                        onFocused()
                    }
                }
                .onPreviewKeyEvent { event ->
                    if (!interactionEnabled) return@onPreviewKeyEvent false
                    val native = event.nativeKeyEvent
                    val keyCode = native.keyCode

                    if (isReordering) {
                        when (keyCode) {
                            KeyEvent.KEYCODE_DPAD_LEFT -> {
                                if (event.type == KeyEventType.KeyDown) onReorderMove(-1)
                                return@onPreviewKeyEvent true
                            }
                            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                if (event.type == KeyEventType.KeyDown) onReorderMove(1)
                                return@onPreviewKeyEvent true
                            }
                            KeyEvent.KEYCODE_DPAD_CENTER,
                            KeyEvent.KEYCODE_ENTER,
                            KeyEvent.KEYCODE_NUMPAD_ENTER,
                            KeyEvent.KEYCODE_BUTTON_A,
                            KeyEvent.KEYCODE_BACK,
                            KeyEvent.KEYCODE_ESCAPE -> {
                                if (event.type == KeyEventType.KeyDown && native.repeatCount == 0) {
                                    reorderExitArmed = true
                                } else if (event.type == KeyEventType.KeyUp && reorderExitArmed && !native.isCanceled) {
                                    reorderExitArmed = false
                                    onReorderDone()
                                }
                                return@onPreviewKeyEvent true
                            }
                        }
                        return@onPreviewKeyEvent true
                    }

                    if (handleMenuKeyAsLongClick && keyCode == KeyEvent.KEYCODE_MENU) {
                        if (event.type == KeyEventType.KeyUp && !native.isCanceled) {
                            onLongClick()
                        }
                        return@onPreviewKeyEvent true
                    }

                    if (isTvSelectKeyCode(keyCode)) {
                        when (event.type) {
                            KeyEventType.KeyDown -> {
                                val action = selectKeyTracker.onKeyDown(
                                    nowMs = SystemClock.uptimeMillis(),
                                    repeatCount = native.repeatCount,
                                    isLongPressFlag = native.isLongPress,
                                    supportsLongClick = true,
                                )
                                if (action == TvSelectKeyAction.LONG_CLICK) {
                                    onLongClick()
                                }
                                return@onPreviewKeyEvent true
                            }
                            KeyEventType.KeyUp -> {
                                when (
                                    selectKeyTracker.onKeyUp(
                                        nowMs = SystemClock.uptimeMillis(),
                                        isCanceled = native.isCanceled,
                                        supportsLongClick = true,
                                    )
                                ) {
                                    TvSelectKeyAction.LONG_CLICK -> onLongClick()
                                    TvSelectKeyAction.CLICK -> onClick()
                                    TvSelectKeyAction.NONE -> Unit
                                }
                                return@onPreviewKeyEvent true
                            }
                            else -> return@onPreviewKeyEvent true
                        }
                    }
                    false
                }
                .focusProperties {
                    if (!interactionEnabled) canFocus = false
                }
                .clickable(
                    enabled = interactionEnabled,
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = { if (isReordering) onReorderDone() else onClick() },
                ),
        ) {
            val hasArtReady = artwork != null
            val artAlpha by animateFloatAsState(
                targetValue = if (hasArtReady) 1f else 0f,
                animationSpec = tween(140),
                label = "appArtFadeIn",
            )

            // Subtle adaptive base always present behind banner so progressive hydration fades in cleanly
            val baseBackdropBrush = if (bannerPreset != null) {
                Brush.linearGradient(
                    colors = listOf(
                        Color(bannerPreset.startArgb),
                        Color(bannerPreset.midArgb),
                        Color(bannerPreset.endArgb),
                    )
                )
            } else {
                Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.44f),
                        Color(0xFF10172A),
                        Color(0xFF0A0F1D),
                    )
                )
            }

            when {
                // 1. Custom Banner Image (URL or local file — works in both 16:9 and Square Tile modes)
                bannerImageModel != null -> {
                    AsyncImage(
                        model = bannerImageModel,
                        contentDescription = displayLabel,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // 2. Native TV Banner (unless user chose a custom Studio Banner Preset or Custom Icon Glyph!)
                cardStyle == CardStyle.BANNER_16_9 &&
                    bannerPreset == null &&
                    iconGlyphId == null &&
                    iconImageModel == null &&
                    artwork?.banner != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(baseBackdropBrush),
                    ) {
                        Image(
                            bitmap = artwork.banner,
                            contentDescription = displayLabel,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = artAlpha },
                        )
                    }
                }

                // 3. Studio Banner Backdrop (Preset or adaptive accent) + Custom/Original Icon
                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(baseBackdropBrush),
                        contentAlignment = Alignment.Center,
                    ) {
                        val iconSize = (if (cardStyle == CardStyle.BANNER_16_9) 56.dp else 64.dp) * cardSize.scaleFactor
                        when {
                            iconImageModel != null -> {
                                AsyncImage(
                                    model = iconImageModel,
                                    contentDescription = displayLabel,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(iconSize)
                                        .clip(RoundedCornerShape(14.dp)),
                                )
                            }
                            iconGlyphId != null -> {
                                Box(
                                    modifier = Modifier
                                        .size(iconSize)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White.copy(alpha = 0.16f))
                                        .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(16.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = glyphVectorForId(iconGlyphId),
                                        contentDescription = displayLabel,
                                        tint = Color.White,
                                        modifier = Modifier.size(iconSize * 0.56f),
                                    )
                                }
                            }
                            artwork?.icon != null -> {
                                Image(
                                    bitmap = artwork.icon,
                                    contentDescription = displayLabel,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(iconSize)
                                        .clip(RoundedCornerShape(14.dp))
                                        .graphicsLayer { alpha = artAlpha },
                                )
                            }
                            artwork == null -> {
                                // Artwork is hydrating (~25-50ms from micro-WebP disk cache):
                                // keep a calm frosted gloss sheen instead of flashing a generic icon.
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    Color.White.copy(alpha = 0.08f),
                                                    Color.Transparent,
                                                    Color.White.copy(alpha = 0.04f),
                                                )
                                            )
                                        ),
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Rounded.Apps,
                                    contentDescription = displayLabel,
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(44.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Specular focus sheen + subtle accent halo tint
            if (isFocused) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.18f),
                                    Color.Transparent,
                                    accent.copy(alpha = 0.24f),
                                )
                            )
                        )
                )
            }

            // Pinned favorite badge — frosted pearl spark (neutral at rest, theme-tinted on focus)
            if (isPinned && showPinnedBadge) {
                val sparkAccent by animateColorAsState(
                    targetValue = if (isFocused) lerp(Color.White, themeAccentColor, 0.62f) else Color(0xE8F8FAFC),
                    animationSpec = tween(110),
                    label = "pinnedSparkTint",
                )
                val badgeBorder by animateColorAsState(
                    targetValue = if (isFocused) lerp(Color.White, themeAccentColor, 0.58f) else Color.White.copy(alpha = 0.24f),
                    animationSpec = tween(110),
                    label = "pinnedBadgeBorder",
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .size(21.dp)
                        .clip(CircleShape)
                        .background(
                            if (isFocused) {
                                Brush.linearGradient(
                                    colors = listOf(Color(0xA8060A14), Color(0x880B1324))
                                )
                            } else {
                                Brush.linearGradient(
                                    colors = listOf(Color(0x8E0F172A), Color(0x570F172A))
                                )
                            }
                        )
                        .border(if (isFocused) 1.dp else 0.75.dp, badgeBorder, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    PearlSparkGlyph(
                        tint = sparkAccent,
                        modifier = Modifier.size(11.dp),
                    )
                }
            }

            // Interactive Reorder overlay
            if (isReordering) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(AuraColors.Warning)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Text("MOVE", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        if (labelDisplayMode != LabelDisplayMode.HIDDEN) {
            Spacer(modifier = Modifier.height(7.dp))
            Text(
                text = if (showExternalLabel) displayLabel else "",
                color = if (isFocused || isReordering) Color.White else AuraColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = if (isFocused || isReordering) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
            )
        }
    }
}

private fun resolveImageModel(token: String?): Any? {
    if (!AppCustomizationPresets.isImageReference(token)) return null
    val raw = token!!
    return if (raw.startsWith("/")) File(raw) else raw
}
