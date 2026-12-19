package com.auratv.launcher.ui.components

import android.os.SystemClock
import android.view.KeyEvent
import android.view.SoundEffectConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auratv.launcher.ui.theme.AuraColors

val LocalTvInteractionEnabled = compositionLocalOf { true }
val LocalTvFocusSoundEnabled = compositionLocalOf { false }

internal enum class TvSelectKeyAction {
    NONE,
    CLICK,
    LONG_CLICK,
}

internal fun isTvSelectKeyCode(keyCode: Int): Boolean =
    keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
        keyCode == KeyEvent.KEYCODE_ENTER ||
        keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER ||
        keyCode == KeyEvent.KEYCODE_BUTTON_A

/**
 * Tracks fresh select-key presses per focusable surface so held-OK repeats and release KeyUp
 * events carried over from another view (e.g., holding OK on an AppCard to open AppActionDialog)
 * can never trigger an accidental click on the newly focused dialog button.
 */
internal class TvSelectKeyTracker(
    private val longPressTimeoutMs: Long = 460L,
    private val longPressRepeatThreshold: Int = 5,
) {
    private var downTimestampMs: Long = 0L
    private var longPressFired: Boolean = false

    fun reset() {
        downTimestampMs = 0L
        longPressFired = false
    }

    fun onKeyDown(
        nowMs: Long,
        repeatCount: Int,
        isLongPressFlag: Boolean,
        supportsLongClick: Boolean,
    ): TvSelectKeyAction {
        if (repeatCount == 0) {
            downTimestampMs = nowMs
            longPressFired = false
            return TvSelectKeyAction.NONE
        }
        if (downTimestampMs <= 0L) {
            // Carried-over key repeat from before this surface received a fresh KeyDown: swallow it.
            return TvSelectKeyAction.NONE
        }
        if (supportsLongClick && !longPressFired &&
            (isLongPressFlag || (nowMs - downTimestampMs) >= longPressTimeoutMs || repeatCount >= longPressRepeatThreshold)
        ) {
            longPressFired = true
            return TvSelectKeyAction.LONG_CLICK
        }
        return TvSelectKeyAction.NONE
    }

    fun onKeyUp(
        nowMs: Long,
        isCanceled: Boolean,
        supportsLongClick: Boolean,
    ): TvSelectKeyAction {
        val hadDown = downTimestampMs > 0L
        val heldMs = if (hadDown) (nowMs - downTimestampMs).coerceAtLeast(0L) else 0L
        val alreadyFired = longPressFired
        reset()

        if (!hadDown || alreadyFired || isCanceled) {
            return TvSelectKeyAction.NONE
        }
        return if (supportsLongClick && heldMs >= longPressTimeoutMs) {
            TvSelectKeyAction.LONG_CLICK
        } else {
            TvSelectKeyAction.CLICK
        }
    }
}

/**
 * TV-native focusable container with:
 * - Smooth spring scale on D-pad focus
 * - High-contrast luminous focus border
 * - Reliable D-pad OK short-press + long-press + MENU key support
 */
@Composable
fun TvActionSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onFocused: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(14.dp),
    focusedScale: Float = 1.05f,
    containerColor: Color = AuraColors.GlassPill,
    focusedContainerColor: Color = AuraColors.GlassPillFocused,
    borderColor: Color = AuraColors.GlassBorder,
    focusedBorderColor: Color = AuraColors.FocusRing,
    borderWidth: Dp = 1.dp,
    focusedBorderWidth: Dp = 2.dp,
    content: @Composable BoxScope.(isFocused: Boolean) -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val selectKeyTracker = remember { TvSelectKeyTracker(longPressTimeoutMs = 480L, longPressRepeatThreshold = 6) }
    val interactionSource = remember { MutableInteractionSource() }
    val interactionEnabled = LocalTvInteractionEnabled.current
    val focusSoundEnabled = LocalTvFocusSoundEnabled.current
    val hostView = LocalView.current

    val scale by animateFloatAsState(
        targetValue = if (isFocused) focusedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "tvSurfaceScale",
    )

    val bg by animateColorAsState(
        targetValue = if (isFocused) focusedContainerColor else containerColor,
        animationSpec = tween(80),
        label = "tvSurfaceBg",
    )

    val stroke by animateColorAsState(
        targetValue = if (isFocused) focusedBorderColor else borderColor,
        animationSpec = tween(80),
        label = "tvSurfaceBorder",
    )

    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(bg)
            .border(
                width = if (isFocused) focusedBorderWidth else borderWidth,
                color = stroke,
                shape = shape,
            )
            .onFocusChanged { state ->
                val focusedNow = state.isFocused || state.hasFocus
                val newlyFocused = focusedNow && !isFocused
                isFocused = focusedNow
                if (!focusedNow) {
                    selectKeyTracker.reset()
                }
                if (newlyFocused && interactionEnabled) {
                    if (focusSoundEnabled) {
                        hostView.playSoundEffect(SoundEffectConstants.CLICK)
                    }
                    onFocused?.invoke()
                }
            }
            .onPreviewKeyEvent { event ->
                if (!interactionEnabled) return@onPreviewKeyEvent false
                val native = event.nativeKeyEvent
                val keyCode = native.keyCode
                if (onLongClick != null && keyCode == KeyEvent.KEYCODE_MENU) {
                    if (event.type == KeyEventType.KeyUp && !native.isCanceled) {
                        onLongClick()
                    }
                    return@onPreviewKeyEvent true
                }
                if (isTvSelectKeyCode(keyCode)) {
                    val supportsLong = onLongClick != null
                    when (event.type) {
                        KeyEventType.KeyDown -> {
                            val action = selectKeyTracker.onKeyDown(
                                nowMs = SystemClock.uptimeMillis(),
                                repeatCount = native.repeatCount,
                                isLongPressFlag = native.isLongPress,
                                supportsLongClick = supportsLong,
                            )
                            if (action == TvSelectKeyAction.LONG_CLICK) {
                                onLongClick?.invoke()
                            }
                            return@onPreviewKeyEvent true
                        }
                        KeyEventType.KeyUp -> {
                            when (
                                selectKeyTracker.onKeyUp(
                                    nowMs = SystemClock.uptimeMillis(),
                                    isCanceled = native.isCanceled,
                                    supportsLongClick = supportsLong,
                                )
                            ) {
                                TvSelectKeyAction.LONG_CLICK -> onLongClick?.invoke()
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
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content(isFocused)
    }
}

@Composable
fun TvPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isActive: Boolean = false,
    accentColor: Color = Color(0xFF38BDF8),
    compact: Boolean = false,
) {
    TvActionSurface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        focusedScale = 1.06f,
        containerColor = if (isActive) accentColor.copy(alpha = 0.24f) else AuraColors.GlassPill,
        focusedContainerColor = AuraColors.GlassPillFocused,
        borderColor = if (isActive) accentColor.copy(alpha = 0.7f) else AuraColors.GlassBorder,
        focusedBorderColor = Color.White,
    ) { isFocused ->
        val fg = if (isFocused) Color(0xFF070B14) else if (isActive) Color.White else AuraColors.TextPrimary
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 12.dp else 16.dp,
                vertical = if (compact) 8.dp else 10.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = fg,
                    modifier = Modifier.size(if (compact) 16.dp else 18.dp),
                )
            }
            Text(
                text = label,
                color = fg,
                fontSize = if (compact) 12.sp else 13.sp,
                fontWeight = if (isFocused || isActive) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Crisp 4-point pearl spark glyph used consistently for Pinned/Favorite indicators
 * across app tiles, Hero Spotlight, and App Actions.
 */
@Composable
fun PearlSparkGlyph(
    tint: Color,
    modifier: Modifier = Modifier,
    outlined: Boolean = false,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val inner = 0.135f
        val path = Path().apply {
            moveTo(cx, h * 0.06f)
            lineTo(cx + w * inner, cy - h * inner)
            lineTo(w * 0.94f, cy)
            lineTo(cx + w * inner, cy + h * inner)
            lineTo(cx, h * 0.94f)
            lineTo(cx - w * inner, cy + h * inner)
            lineTo(w * 0.06f, cy)
            lineTo(cx - w * inner, cy - h * inner)
            close()
        }
        if (outlined) {
            drawPath(path = path, color = tint, style = Stroke(width = (w * 0.095f).coerceAtLeast(1.2f)))
        } else {
            drawPath(path = path, color = tint)
        }
    }
}
