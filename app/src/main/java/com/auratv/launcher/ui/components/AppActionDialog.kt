package com.auratv.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auratv.launcher.data.AppArtwork
import com.auratv.launcher.model.AppItem
import com.auratv.launcher.model.BuiltInCategories
import com.auratv.launcher.model.CustomCategory
import com.auratv.launcher.ui.theme.AuraColors

@Composable
fun AppActionDialog(
    app: AppItem,
    displayLabel: String,
    artwork: AppArtwork?,
    rowId: String?,
    isPinned: Boolean,
    isHidden: Boolean,
    currentCategoryId: String,
    categories: List<CustomCategory>,
    accentColor: Color,
    onLaunch: () -> Unit,
    onTogglePin: () -> Unit,
    onCustomizeAppearance: () -> Unit,
    onStartReorder: (() -> Unit)?,
    onAssignCategory: (String) -> Unit,
    onToggleHidden: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onUninstall: () -> Unit,
    onDismiss: () -> Unit,
) {
    var pickingCategory by remember { mutableStateOf(false) }
    var sawFreshSelectDown by remember { mutableStateOf(false) }
    val firstItemFocus = remember { FocusRequester() }

    BackHandler(enabled = pickingCategory) {
        pickingCategory = false
    }

    LaunchedEffect(pickingCategory) {
        runCatching { firstItemFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .onPreviewKeyEvent { event ->
                val native = event.nativeKeyEvent
                if (isTvSelectKeyCode(native.keyCode)) {
                    when (event.type) {
                        KeyEventType.KeyDown -> {
                            if (native.repeatCount == 0) {
                                sawFreshSelectDown = true
                                false
                            } else if (!sawFreshSelectDown) {
                                // Swallow carried-over long-press repeats from the triggering AppCard
                                true
                            } else {
                                false
                            }
                        }
                        KeyEventType.KeyUp -> {
                            if (!sawFreshSelectDown) {
                                // Swallow release of the OK hold that opened this dialog
                                true
                            } else {
                                sawFreshSelectDown = false
                                false
                            }
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
            .padding(vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(448.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xF50E1525))
                .border(1.5.dp, AuraColors.GlassBorderStrong, RoundedCornerShape(24.dp))
                .padding(horizontal = 22.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(app.accentColorArgb).copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (artwork?.icon != null) {
                        Image(
                            bitmap = artwork.icon,
                            contentDescription = app.label,
                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)),
                        )
                    } else {
                        Icon(Icons.Rounded.Apps, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayLabel,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = app.packageName,
                        color = AuraColors.TextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            if (pickingCategory) {
                Text(
                    text = "MOVE TO CATEGORY",
                    color = accentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.heightIn(max = 270.dp),
                ) {
                    items(categories.withIndex().toList(), key = { it.value.id }) { (idx, category) ->
                        val selected = category.id == currentCategoryId
                        DialogActionRow(
                            icon = Icons.Rounded.Category,
                            label = if (selected) "${category.title}  (Current)" else category.title,
                            accentColor = accentColor,
                            highlighted = selected,
                            onClick = {
                                onAssignCategory(category.id)
                                onDismiss()
                            },
                            modifier = if (idx == 0) Modifier.focusRequester(firstItemFocus) else Modifier,
                        )
                    }
                    item {
                        DialogActionRow(
                            icon = Icons.Rounded.Apps,
                            label = "Back to Actions",
                            accentColor = AuraColors.TextSecondary,
                            onClick = { pickingCategory = false },
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.heightIn(max = 390.dp),
                ) {
                    item(key = "open") {
                        DialogActionRow(
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            label = "Open $displayLabel",
                            accentColor = accentColor,
                            onClick = {
                                onDismiss()
                                onLaunch()
                            },
                            modifier = Modifier.focusRequester(firstItemFocus),
                        )
                    }
                    item(key = "pin") {
                        DialogActionRow(
                            icon = null,
                            sparkOutlined = !isPinned,
                            label = if (isPinned) "Remove from Favorites" else "Pin to Favorites",
                            accentColor = accentColor,
                            onClick = {
                                onTogglePin()
                                onDismiss()
                            },
                        )
                    }
                    item(key = "customize") {
                        DialogActionRow(
                            icon = Icons.Rounded.Palette,
                            label = "Customize Icon, Banner & Name",
                            accentColor = accentColor,
                            onClick = onCustomizeAppearance,
                        )
                    }
                    if (onStartReorder != null && rowId != null && rowId != BuiltInCategories.RECENT) {
                        item(key = "reorder") {
                            DialogActionRow(
                                icon = Icons.Rounded.SwapHoriz,
                                label = "Move Position in Row",
                                accentColor = accentColor,
                                onClick = onStartReorder,
                            )
                        }
                    }
                    item(key = "category") {
                        DialogActionRow(
                            icon = Icons.Rounded.Category,
                            label = "Change Category",
                            accentColor = accentColor,
                            onClick = { pickingCategory = true },
                        )
                    }
                    item(key = "hide") {
                        DialogActionRow(
                            icon = if (isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            label = if (isHidden) "Restore (Unhide App)" else "Hide from Home Screen",
                            accentColor = AuraColors.TextSecondary,
                            onClick = {
                                onToggleHidden()
                                onDismiss()
                            },
                        )
                    }
                    item(key = "info") {
                        DialogActionRow(
                            icon = Icons.Rounded.Info,
                            label = "App Info (Android Settings)",
                            accentColor = AuraColors.TextSecondary,
                            onClick = {
                                onDismiss()
                                onOpenAppInfo()
                            },
                        )
                    }
                    if (!app.isSystemApp) {
                        item(key = "uninstall") {
                            DialogActionRow(
                                icon = Icons.Rounded.DeleteOutline,
                                label = "Uninstall App",
                                accentColor = AuraColors.Danger,
                                onClick = {
                                    onDismiss()
                                    onUninstall()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogActionRow(
    icon: ImageVector?,
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    sparkOutlined: Boolean = false,
) {
    TvActionSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        focusedScale = 1.02f,
        containerColor = if (highlighted) accentColor.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f),
        focusedContainerColor = Color.White,
        borderColor = if (highlighted) accentColor.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.08f),
        focusedBorderColor = Color.White,
    ) { isFocused ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val iconTint = if (isFocused) Color(0xFF070B14) else accentColor
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                PearlSparkGlyph(
                    tint = iconTint,
                    outlined = sparkOutlined,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = label,
                color = if (isFocused) Color(0xFF070B14) else Color.White,
                fontSize = 15.sp,
                fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
