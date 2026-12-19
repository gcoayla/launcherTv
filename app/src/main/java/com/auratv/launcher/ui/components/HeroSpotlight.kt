package com.auratv.launcher.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auratv.launcher.model.AppItem
import com.auratv.launcher.ui.theme.AuraColors

@Composable
fun HeroSpotlight(
    focusedApp: AppItem?,
    focusedAppLabel: String?,
    categoryTitle: String,
    isPinned: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        AnimatedContent(
            targetState = focusedApp,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "heroAppTransition",
        ) { app ->
            if (app != null) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SpotlightTag(
                            text = categoryTitle.uppercase(),
                            tint = accentColor,
                        )
                        if (isPinned) {
                            PinnedSpotlightTag()
                        }
                        if (!app.isTvApp) {
                            SpotlightTag(
                                text = "SIDELOADED",
                                tint = Color(0xFFC084FC),
                            )
                        }
                    }

                    Text(
                        text = focusedAppLabel?.takeIf { it.isNotBlank() } ?: app.label,
                        color = AuraColors.TextPrimary,
                        fontSize = 31.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.6).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Text(
                        text = "OK to launch   •   Hold OK or press Menu for options",
                        color = AuraColors.TextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Welcome to Aura TV",
                        color = AuraColors.TextPrimary,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Use the top bar to search apps, open System Settings, or personalize your screen.",
                        color = AuraColors.TextMuted,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun PinnedSpotlightTag() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .border(0.75.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        PearlSparkGlyph(
            tint = Color(0xF0F8FAFC),
            modifier = Modifier.size(9.dp),
        )
        Text(
            text = "PINNED",
            color = Color(0xF0F8FAFC),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.0.sp,
        )
    }
}

@Composable
private fun SpotlightTag(
    text: String,
    tint: Color,
) {
    Text(
        text = text,
        color = tint,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.0.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(tint.copy(alpha = 0.16f))
            .border(0.75.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 9.dp, vertical = 3.dp),
    )
}
