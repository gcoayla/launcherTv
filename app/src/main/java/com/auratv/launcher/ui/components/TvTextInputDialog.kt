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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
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
import com.auratv.launcher.model.GeocodingCity
import com.auratv.launcher.ui.theme.AuraColors

private val RemoteKeyboardRows = listOf(
    listOf("A", "B", "C", "D", "E", "F", "G", "H", "I", "J"),
    listOf("K", "L", "M", "N", "O", "P", "Q", "R", "S", "T"),
    listOf("U", "V", "W", "X", "Y", "Z", " ", "0", "1", "2"),
    listOf("3", "4", "5", "6", "7", "8", "9", "-", "&", "'"),
)

@Composable
fun TvTextInputDialog(
    title: String,
    subtitle: String,
    initialValue: String,
    placeholder: String,
    confirmLabel: String,
    accentColor: Color,
    maxLength: Int = 32,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(initialValue) { mutableStateOf(initialValue) }
    val firstKeyFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { firstKeyFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE8050914)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(580.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFC0C1324))
                .border(1.dp, AuraColors.GlassBorderStrong, RoundedCornerShape(24.dp))
                .padding(26.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, color = AuraColors.TextMuted, fontSize = 12.sp)
                }
                TvPillButton(
                    label = "Cancel",
                    icon = Icons.Rounded.Close,
                    compact = true,
                    onClick = onDismiss,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text(
                    text = draft.ifBlank { placeholder },
                    color = if (draft.isBlank()) AuraColors.TextMuted else Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                RemoteKeyboardRows.forEachIndexed { rIdx, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        row.forEachIndexed { cIdx, ch ->
                            val label = if (ch == " ") "␣" else ch
                            TvActionSurface(
                                onClick = {
                                    if (draft.length < maxLength) {
                                        val next = if (draft.isEmpty() || draft.endsWith(" ")) ch else ch.lowercase()
                                        draft += next
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                focusedScale = 1.1f,
                                containerColor = Color.White.copy(alpha = 0.08f),
                                focusedContainerColor = Color.White,
                                modifier = Modifier
                                    .then(if (rIdx == 0 && cIdx == 0) Modifier.focusRequester(firstKeyFocus) else Modifier)
                                    .size(width = 46.dp, height = 38.dp),
                            ) { focused ->
                                Text(
                                    text = label,
                                    color = if (focused) Color.Black else Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvPillButton(
                        label = "Backspace",
                        icon = Icons.AutoMirrored.Rounded.Backspace,
                        compact = true,
                        onClick = { if (draft.isNotEmpty()) draft = draft.dropLast(1) },
                    )
                    TvPillButton(
                        label = "Clear",
                        icon = Icons.Rounded.Clear,
                        compact = true,
                        onClick = { draft = "" },
                    )
                }
                TvPillButton(
                    label = confirmLabel,
                    icon = Icons.Rounded.Check,
                    isActive = true,
                    accentColor = accentColor,
                    compact = true,
                    onClick = { onConfirm(draft.trim()) },
                )
            }
        }
    }
}

@Composable
fun TvCitySearchDialog(
    results: List<GeocodingCity>,
    isSearching: Boolean,
    accentColor: Color,
    onSearch: (String) -> Unit,
    onSelectCity: (GeocodingCity) -> Unit,
    onDismiss: () -> Unit,
    hasSearched: Boolean = false,
) {
    var query by remember { mutableStateOf("") }
    val firstKeyFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { firstKeyFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEA050914)),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .width(860.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFC0C1324))
                .border(1.dp, AuraColors.GlassBorderStrong, RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            // Left: D-pad keyboard
            Column(
                modifier = Modifier.width(460.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Search Weather City", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                        Text("Powered by Open-Meteo (worldwide, no API key)", color = AuraColors.TextMuted, fontSize = 11.sp)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                ) {
                    Text(
                        text = query.ifBlank { "Type city name (e.g. Cusco, Tokyo, Paris)…" },
                        color = if (query.isBlank()) AuraColors.TextMuted else Color.White,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RemoteKeyboardRows.take(3).forEachIndexed { rIdx, row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEachIndexed { cIdx, ch ->
                                TvActionSurface(
                                    onClick = {
                                        if (query.length < 30) {
                                            query += if (query.isEmpty() || query.endsWith(" ")) ch else ch.lowercase()
                                        }
                                    },
                                    shape = RoundedCornerShape(9.dp),
                                    focusedScale = 1.1f,
                                    containerColor = Color.White.copy(alpha = 0.08f),
                                    focusedContainerColor = Color.White,
                                    modifier = Modifier
                                        .then(if (rIdx == 0 && cIdx == 0) Modifier.focusRequester(firstKeyFocus) else Modifier)
                                        .size(width = 40.dp, height = 35.dp),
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

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvPillButton(
                        label = "Search",
                        icon = Icons.Rounded.Search,
                        isActive = true,
                        accentColor = accentColor,
                        compact = true,
                        onClick = { onSearch(query) },
                    )
                    TvPillButton(
                        label = "Backspace",
                        icon = Icons.AutoMirrored.Rounded.Backspace,
                        compact = true,
                        onClick = { if (query.isNotEmpty()) query = query.dropLast(1) },
                    )
                    TvPillButton(
                        label = "Close",
                        icon = Icons.Rounded.Close,
                        compact = true,
                        onClick = onDismiss,
                    )
                }
            }

            // Right: Live results list
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 280.dp, max = 350.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "MATCHING CITIES",
                    color = accentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
                when {
                    isSearching -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = accentColor, modifier = Modifier.size(28.dp))
                        }
                    }
                    results.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.04f))
                                .padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (hasSearched) {
                                    "No matching cities found. Check spelling or TV internet connection."
                                } else {
                                    "Type at least 2 letters and press Search to find your city."
                                },
                                color = AuraColors.TextMuted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(results, key = { idx, it -> "${idx}_${it.name}_${it.latitude}_${it.longitude}" }) { _, city ->
                                TvActionSurface(
                                    onClick = { onSelectCity(city) },
                                    shape = RoundedCornerShape(12.dp),
                                    focusedScale = 1.03f,
                                    containerColor = Color.White.copy(alpha = 0.06f),
                                    focusedContainerColor = Color.White,
                                    modifier = Modifier.fillMaxWidth(),
                                ) { focused ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocationOn,
                                            contentDescription = null,
                                            tint = if (focused) Color.Black else accentColor,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = city.name,
                                                color = if (focused) Color.Black else Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = city.displayLabel,
                                                color = if (focused) Color(0xFF334155) else AuraColors.TextMuted,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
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
