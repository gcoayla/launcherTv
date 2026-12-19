package com.auratv.launcher.ui.components

import android.view.KeyEvent
import android.view.SoundEffectConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.Shape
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
    var downTimestamp by remember { mutableLongStateOf(0L) }
    var longPressFired by remember { mutableStateOf(false) }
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
                    downTimestamp = 0L
                    longPressFired = false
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
                val isSelectKey = keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                    keyCode == KeyEvent.KEYCODE_ENTER ||
                    keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER ||
                    keyCode == KeyEvent.KEYCODE_BUTTON_A

                if (isSelectKey && onLongClick != null) {
                    when (event.type) {
                        KeyEventType.KeyDown -> {
                            if (native.repeatCount == 0) {
                                downTimestamp = System.currentTimeMillis()
                                longPressFired = false
                            } else if (downTimestamp > 0L && !longPressFired && (System.currentTimeMillis() - downTimestamp >= 480L || native.repeatCount >= 6)) {
                                longPressFired = true
                                onLongClick()
                                return@onPreviewKeyEvent true
                            }
                            return@onPreviewKeyEvent true
                        }
                        KeyEventType.KeyUp -> {
                            val hadDown = downTimestamp > 0L
                            val heldMs = if (hadDown) System.currentTimeMillis() - downTimestamp else 0L
                            val alreadyFired = longPressFired
                            downTimestamp = 0L
                            longPressFired = false
                            if (hadDown && !alreadyFired && !native.isCanceled) {
                                if (heldMs >= 480L) {
                                    onLongClick()
                                } else {
                                    onClick()
                                }
                            }
                            return@onPreviewKeyEvent true
                        }
                        else -> Unit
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
