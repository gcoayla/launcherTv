package com.auratv.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auratv.launcher.ui.theme.AuraColors

@Composable
fun SafeRecoveryBanner(
    lastError: String?,
    onOpenSystemSettings: () -> Unit,
    onResetPreferences: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    primaryActionFocusRequester: FocusRequester? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xDD2B1217))
            .border(1.5.dp, AuraColors.Danger.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = AuraColors.Warning,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Safe Recovery Mode Active",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = lastError?.let { "Recent startup issue detected ($it). Your TV settings remain safely accessible." }
                        ?: "Startup issue detected. Reset preferences or open Android TV System Settings safely.",
                    color = AuraColors.TextSecondary,
                    fontSize = 12.sp,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvPillButton(
                label = "System Settings",
                icon = Icons.Rounded.Settings,
                onClick = onOpenSystemSettings,
                accentColor = AuraColors.Warning,
                compact = true,
            )
            TvPillButton(
                label = "Reset Layout",
                icon = Icons.Rounded.RestartAlt,
                onClick = onResetPreferences,
                accentColor = AuraColors.Danger,
                compact = true,
                modifier = if (primaryActionFocusRequester != null) {
                    Modifier.focusRequester(primaryActionFocusRequester)
                } else {
                    Modifier
                },
            )
            TvPillButton(
                label = "Dismiss",
                onClick = onDismiss,
                compact = true,
            )
        }
    }
}
