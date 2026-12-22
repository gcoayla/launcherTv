package com.auratv.launcher.ui.components

import android.os.Environment
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auratv.launcher.data.AppArtwork
import com.auratv.launcher.model.AppCustomizationPresets
import com.auratv.launcher.model.AppItem
import com.auratv.launcher.model.CardSize
import com.auratv.launcher.model.CardStyle
import com.auratv.launcher.model.LabelDisplayMode
import com.auratv.launcher.model.LauncherConfig
import com.auratv.launcher.ui.theme.AuraColors
import java.io.File

private enum class AppearanceTab(val label: String) {
    BANNER("Banner"),
    ICON("Icon"),
    NAME_GLOW("Name & Glow"),
}

private val RenameKeyboardRows = listOf(
    listOf("A", "B", "C", "D", "E", "F", "G", "H", "I", "J"),
    listOf("K", "L", "M", "N", "O", "P", "Q", "R", "S", "T"),
    listOf("U", "V", "W", "X", "Y", "Z", " ", "0", "1", "2"),
    listOf("3", "4", "5", "6", "7", "8", "9", "-", "&", "'"),
)

fun glyphVectorForId(glyphId: String): ImageVector = when (glyphId) {
    "tv" -> Icons.Rounded.LiveTv
    "movie" -> Icons.Rounded.Movie
    "play" -> Icons.Rounded.PlayArrow
    "music" -> Icons.Rounded.MusicNote
    "gamepad" -> Icons.Rounded.SportsEsports
    "sports" -> Icons.Rounded.SportsSoccer
    "globe" -> Icons.Rounded.Language
    "folder" -> Icons.Rounded.Folder
    "star" -> Icons.Rounded.Star
    else -> Icons.Rounded.Bolt
}

@Composable
fun AppAppearanceDialog(
    app: AppItem,
    artwork: AppArtwork?,
    config: LauncherConfig,
    accentColor: Color,
    onSetName: (String?) -> Unit,
    onSetBanner: (String?) -> Unit,
    onSetIcon: (String?) -> Unit,
    onSetAccent: (Int?) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    var activeTab by remember { mutableStateOf(AppearanceTab.BANNER) }
    var draftName by remember(app.packageName) {
        mutableStateOf(config.effectiveLabel(app))
    }
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { firstFocus.requestFocus() }
    }

    val context = LocalContext.current
    val currentBanner = config.customAppBanners[app.packageName]
    val currentIcon = config.customAppIcons[app.packageName]
    val currentAccent = config.customAppAccentColors[app.packageName]

    val bannerFile = remember(app.packageName) {
        val scopedDir = context.getExternalFilesDir("banners")?.apply { mkdirs() }
        val candidates = buildList {
            if (scopedDir != null) {
                add(File(scopedDir, "${app.packageName}.png"))
                add(File(scopedDir, "${app.packageName}.jpg"))
                add(File(scopedDir, "${app.packageName}.webp"))
            }
        }
        candidates.firstOrNull { runCatching { it.exists() && it.canRead() }.getOrDefault(false) }
    }
    val iconFile = remember(app.packageName) {
        val scopedDir = context.getExternalFilesDir("icons")?.apply { mkdirs() }
        val candidates = buildList {
            if (scopedDir != null) {
                add(File(scopedDir, "${app.packageName}.png"))
                add(File(scopedDir, "${app.packageName}.jpg"))
                add(File(scopedDir, "${app.packageName}.webp"))
            }
        }
        candidates.firstOrNull { runCatching { it.exists() && it.canRead() }.getOrDefault(false) }
    }
    val scopedHintPath = remember(app.packageName) {
        val dir = context.getExternalFilesDir("banners")?.absolutePath
            ?: "${Environment.getExternalStorageDirectory().path}/Android/data/${context.packageName}/files/banners"
        "$dir/${app.packageName}.png"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF5060A14))
            .padding(horizontal = 44.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFC0C1324))
                .border(1.5.dp, AuraColors.GlassBorderStrong, RoundedCornerShape(24.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Customize Tile: ${draftName.trim().ifBlank { app.label }}",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = app.packageName,
                        color = AuraColors.TextMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvPillButton(
                        label = "Reset Original",
                        icon = Icons.Rounded.RestartAlt,
                        accentColor = AuraColors.Danger,
                        compact = true,
                        onClick = {
                            draftName = app.label
                            onReset()
                        },
                    )
                    TvPillButton(
                        label = "Done",
                        icon = Icons.Rounded.Close,
                        accentColor = accentColor,
                        compact = true,
                        onClick = onDismiss,
                    )
                }
            }

            // Left: Live Tile Preview | Right: Editor Controls
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                // Live Preview Card Column
                Column(
                    modifier = Modifier
                        .width(270.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(1.dp, AuraColors.GlassBorder, RoundedCornerShape(20.dp))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = "LIVE PREVIEW",
                        color = accentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                    )

                    CompositionLocalProvider(LocalTvInteractionEnabled provides false) {
                        AppCard(
                            app = app,
                            artwork = artwork,
                            cardStyle = CardStyle.BANNER_16_9,
                            cardSize = CardSize.MEDIUM,
                            cornerRadiusDp = config.cardCornerRadiusDp,
                            labelDisplayMode = LabelDisplayMode.ALWAYS,
                            isPinned = app.packageName in config.pinnedPackages,
                            isReordering = false,
                            customLabel = draftName.trim().ifBlank { app.label },
                            customBannerOverride = currentBanner,
                            customIconOverride = currentIcon,
                            accentColorOverrideArgb = currentAccent,
                            onFocused = {},
                            onClick = {},
                            onLongClick = {},
                            onReorderMove = {},
                            onReorderDone = {},
                            themeAccentColor = accentColor,
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Custom local artwork tip:",
                            color = AuraColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Drop PNG/JPG/WebP via ADB into app external files (no storage permission needed):\n$scopedHintPath",
                            color = AuraColors.TextMuted,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                        )
                    }
                }

                // Right Tabs + Scrollable Options
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppearanceTab.entries.forEachIndexed { idx, tab ->
                            TvPillButton(
                                label = tab.label,
                                isActive = activeTab == tab,
                                accentColor = accentColor,
                                compact = true,
                                onClick = { activeTab = tab },
                                modifier = if (idx == 0) Modifier.focusRequester(firstFocus) else Modifier,
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        when (activeTab) {
                            AppearanceTab.BANNER -> {
                                item {
                                    AppearanceOptionRow(
                                        title = "Original App Banner",
                                        subtitle = if (app.hasBanner) "Use native Android TV banner" else "Use smart adaptive card from app icon",
                                        selected = currentBanner == null,
                                        accentColor = accentColor,
                                        onClick = { onSetBanner(null) },
                                    )
                                }
                                if (bannerFile != null) {
                                    item {
                                        AppearanceOptionRow(
                                            title = "Use Local Custom Banner File",
                                            subtitle = bannerFile.name,
                                            selected = currentBanner == bannerFile.absolutePath,
                                            accentColor = accentColor,
                                            onClick = { onSetBanner(bannerFile.absolutePath) },
                                        )
                                    }
                                }
                                item {
                                    Text(
                                        text = "STUDIO BANNER BACKDROPS",
                                        color = accentColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                        modifier = Modifier.padding(top = 4.dp),
                                    )
                                }
                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AppCustomizationPresets.bannerPresets.chunked(2).forEach { pair ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                pair.forEach { preset ->
                                                    val token = "${AppCustomizationPresets.BANNER_PREFIX}${preset.id}"
                                                    val selected = currentBanner == token
                                                    TvActionSurface(
                                                        onClick = { onSetBanner(token) },
                                                        shape = RoundedCornerShape(14.dp),
                                                        focusedScale = 1.03f,
                                                        containerColor = if (selected) accentColor.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.05f),
                                                        focusedContainerColor = Color.White,
                                                        borderColor = if (selected) accentColor else AuraColors.GlassBorder,
                                                        modifier = Modifier.weight(1f),
                                                    ) { focused ->
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(width = 44.dp, height = 26.dp)
                                                                    .clip(RoundedCornerShape(6.dp))
                                                                    .background(
                                                                        Brush.linearGradient(
                                                                            listOf(
                                                                                Color(preset.startArgb),
                                                                                Color(preset.midArgb),
                                                                                Color(preset.endArgb),
                                                                            )
                                                                        )
                                                                    ),
                                                            )
                                                            Text(
                                                                text = preset.name,
                                                                color = if (focused) Color.Black else Color.White,
                                                                fontSize = 13.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                modifier = Modifier.weight(1f),
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                            if (selected) {
                                                                Icon(
                                                                    Icons.Rounded.Check,
                                                                    contentDescription = null,
                                                                    tint = if (focused) Color.Black else accentColor,
                                                                    modifier = Modifier.size(16.dp),
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            AppearanceTab.ICON -> {
                                item {
                                    AppearanceOptionRow(
                                        title = "Original App Icon",
                                        subtitle = "Use the installed package icon",
                                        selected = currentIcon == null,
                                        accentColor = accentColor,
                                        onClick = { onSetIcon(null) },
                                    )
                                }
                                if (iconFile != null) {
                                    item {
                                        AppearanceOptionRow(
                                            title = "Use Local Custom Icon File",
                                            subtitle = iconFile.name,
                                            selected = currentIcon == iconFile.absolutePath,
                                            accentColor = accentColor,
                                            onClick = { onSetIcon(iconFile.absolutePath) },
                                        )
                                    }
                                }
                                item {
                                    Text(
                                        text = "CRISP STUDIO EMBLEMS (SHOWN OVER CUSTOM BANNER OR SQUARE TILE)",
                                        color = accentColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                        modifier = Modifier.padding(top = 4.dp),
                                    )
                                }
                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AppCustomizationPresets.iconGlyphs.chunked(3).forEach { row ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                row.forEach { glyph ->
                                                    val token = "${AppCustomizationPresets.ICON_PREFIX}${glyph.id}"
                                                    val selected = currentIcon == token
                                                    TvPillButton(
                                                        label = glyph.label,
                                                        icon = glyphVectorForId(glyph.id),
                                                        isActive = selected,
                                                        accentColor = accentColor,
                                                        compact = true,
                                                        onClick = { onSetIcon(token) },
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            AppearanceTab.NAME_GLOW -> {
                                item {
                                    Text(
                                        text = "DISPLAY NAME",
                                        color = accentColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                    )
                                }
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color.White.copy(alpha = 0.08f))
                                                .border(1.dp, AuraColors.GlassBorderStrong, RoundedCornerShape(12.dp))
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                        ) {
                                            Text(
                                                text = if (draftName.isEmpty()) "${app.label} (default)" else draftName,
                                                color = if (draftName.isEmpty()) AuraColors.TextMuted else Color.White,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        TvPillButton(
                                            label = "Del",
                                            icon = Icons.AutoMirrored.Rounded.Backspace,
                                            compact = true,
                                            onClick = {
                                                if (draftName.isNotEmpty()) {
                                                    draftName = draftName.dropLast(1)
                                                    onSetName(draftName.trim().ifEmpty { null })
                                                }
                                            },
                                        )
                                        TvPillButton(
                                            label = "Clear",
                                            compact = true,
                                            onClick = {
                                                draftName = ""
                                                onSetName(null)
                                            },
                                        )
                                    }
                                }
                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            AppCustomizationPresets.quickRenamePresets.take(4).forEach { preset ->
                                                TvPillButton(
                                                    label = preset,
                                                    isActive = draftName == preset,
                                                    accentColor = accentColor,
                                                    compact = true,
                                                    onClick = {
                                                        draftName = preset
                                                        onSetName(preset)
                                                    },
                                                )
                                            }
                                        }
                                        RenameKeyboardRows.forEach { keyRow ->
                                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                keyRow.forEach { ch ->
                                                    TvActionSurface(
                                                        onClick = {
                                                            if (draftName.length < 32) {
                                                                val next = if (draftName.isEmpty() || draftName.endsWith(" ")) ch else ch.lowercase()
                                                                draftName += next
                                                                val trimmed = draftName.trim()
                                                                if (trimmed.isNotEmpty()) {
                                                                    onSetName(trimmed)
                                                                }
                                                            }
                                                        },
                                                        shape = RoundedCornerShape(8.dp),
                                                        focusedScale = 1.1f,
                                                        containerColor = Color.White.copy(alpha = 0.08f),
                                                        focusedContainerColor = Color.White,
                                                        modifier = Modifier.size(width = 36.dp, height = 32.dp),
                                                    ) { focused ->
                                                        Text(
                                                            text = if (ch == " ") "␣" else ch,
                                                            color = if (focused) Color.Black else Color.White,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                item {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "CUSTOM ADAPTIVE GLOW COLOR",
                                        color = accentColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                    )
                                }
                                item {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TvPillButton(
                                            label = "Auto",
                                            isActive = currentAccent == null,
                                            accentColor = accentColor,
                                            compact = true,
                                            onClick = { onSetAccent(null) },
                                        )
                                        AppCustomizationPresets.accentColorSwatches.forEach { (_, argb) ->
                                            val selected = currentAccent == argb
                                            TvActionSurface(
                                                onClick = { onSetAccent(argb) },
                                                shape = CircleShape,
                                                focusedScale = 1.18f,
                                                containerColor = Color(argb),
                                                focusedContainerColor = Color(argb),
                                                borderColor = if (selected) Color.White else Color.White.copy(alpha = 0.35f),
                                                focusedBorderColor = Color.White,
                                                borderWidth = if (selected) 2.5.dp else 1.dp,
                                                focusedBorderWidth = 3.dp,
                                                modifier = Modifier.size(30.dp),
                                            ) {
                                                if (selected) {
                                                    Icon(
                                                        Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = Color(0xFF060A14),
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceOptionRow(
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
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = if (focused) Color.Black else accentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
