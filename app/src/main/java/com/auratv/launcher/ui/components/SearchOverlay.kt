package com.auratv.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.auratv.launcher.data.AppArtwork
import com.auratv.launcher.model.AppItem
import com.auratv.launcher.model.CardSize
import com.auratv.launcher.model.CardStyle
import com.auratv.launcher.model.LabelDisplayMode
import com.auratv.launcher.model.LauncherConfig
import com.auratv.launcher.ui.theme.AuraColors

private val TvKeyRows = listOf(
    listOf("A", "B", "C", "D", "E", "F", "G", "H", "I", "J"),
    listOf("K", "L", "M", "N", "O", "P", "Q", "R", "S", "T"),
    listOf("U", "V", "W", "X", "Y", "Z", "0", "1", "2", "3"),
    listOf("4", "5", "6", "7", "8", "9", "SPACE"),
)

@Composable
fun SearchOverlay(
    allApps: List<AppItem>,
    config: LauncherConfig,
    accentColor: Color,
    getArtwork: (String) -> AppArtwork?,
    onLaunchApp: (AppItem) -> Unit,
    onOpenActions: (AppItem) -> Unit,
    onClose: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val firstKeyFocus = remember { FocusRequester() }
    val interactionEnabled = LocalTvInteractionEnabled.current

    // Restore focus both on initial open AND whenever a stacked AppAction/AppAppearance dialog closes
    LaunchedEffect(interactionEnabled) {
        if (interactionEnabled) {
            delay(30L)
            runCatching { firstKeyFocus.requestFocus() }
        }
    }

    val filtered = remember(allApps, query, config.customAppNames) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allApps
        else allApps.filter {
            config.effectiveLabel(it).lowercase().contains(q) ||
                it.label.lowercase().contains(q) ||
                it.packageName.lowercase().contains(q)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFA060A14))
            .padding(horizontal = 44.dp, vertical = 30.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, AuraColors.GlassBorderStrong, RoundedCornerShape(16.dp))
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = accentColor)
                    Text(
                        text = query.ifEmpty { "Type with the D-pad keyboard to filter installed apps..." },
                        color = if (query.isEmpty()) AuraColors.TextMuted else Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(start = 16.dp),
                ) {
                    TvPillButton(
                        label = "Backspace",
                        icon = Icons.AutoMirrored.Rounded.Backspace,
                        onClick = { if (query.isNotEmpty()) query = query.dropLast(1) },
                        compact = true,
                    )
                    TvPillButton(
                        label = "Clear",
                        icon = Icons.Rounded.Clear,
                        onClick = { query = "" },
                        compact = true,
                    )
                    TvPillButton(
                        label = "Close",
                        icon = Icons.Rounded.Close,
                        onClick = onClose,
                        compact = true,
                    )
                }
            }

            // Left: D-pad remote keyboard | Right: Live results
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                Column(
                    modifier = Modifier.width(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "REMOTE KEYBOARD",
                        color = AuraColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                    TvKeyRows.forEachIndexed { rowIdx, row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEachIndexed { colIdx, key ->
                                val isSpace = key == "SPACE"
                                TvActionSurface(
                                    onClick = {
                                        if (query.length < 48) {
                                            query += if (isSpace) " " else key
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    focusedScale = 1.1f,
                                    containerColor = Color.White.copy(alpha = 0.08f),
                                    focusedContainerColor = Color.White,
                                    modifier = Modifier
                                        .then(if (rowIdx == 0 && colIdx == 0) Modifier.focusRequester(firstKeyFocus) else Modifier)
                                        .size(width = if (isSpace) 96.dp else 28.dp, height = 36.dp),
                                ) { focused ->
                                    Text(
                                        text = if (isSpace) "SPACE" else key,
                                        color = if (focused) Color.Black else Color.White,
                                        fontSize = if (isSpace) 11.sp else 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "${filtered.size} app${if (filtered.size == 1) "" else "s"} matching",
                        color = accentColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }

                // Matching apps grid
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 160.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    contentPadding = PaddingValues(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        AppCard(
                            app = app,
                            artwork = getArtwork(app.packageName),
                            cardStyle = CardStyle.BANNER_16_9,
                            cardSize = CardSize.COMPACT,
                            cornerRadiusDp = config.cardCornerRadiusDp,
                            labelDisplayMode = LabelDisplayMode.ALWAYS,
                            isPinned = app.packageName in config.pinnedPackages,
                            isReordering = false,
                            customLabel = config.effectiveLabel(app),
                            customBannerOverride = config.customAppBanners[app.packageName],
                            customIconOverride = config.customAppIcons[app.packageName],
                            accentColorOverrideArgb = config.customAppAccentColors[app.packageName],
                            onFocused = {},
                            onClick = {
                                onClose()
                                onLaunchApp(app)
                            },
                            onLongClick = { onOpenActions(app) },
                            onReorderMove = {},
                            onReorderDone = {},
                            handleMenuKeyAsLongClick = true,
                            themeAccentColor = accentColor,
                        )
                    }
                }
            }
        }
    }
}
