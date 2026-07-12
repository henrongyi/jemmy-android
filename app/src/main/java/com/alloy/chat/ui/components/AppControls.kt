package com.alloy.chat.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.alloy.chat.core.datastore.ThemePalette
import com.alloy.chat.ui.theme.LocalThemePalette

private val JemmySwitchBlue = Color(0xFF0A84FF)

@Composable
fun JemmySwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    val palette = LocalThemePalette.current
    val checkedColor = if (palette == ThemePalette.MATERIAL) {
        MaterialTheme.colorScheme.primary
    } else {
        JemmySwitchBlue
    }
    val uncheckedTrack = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = checkedColor,
            checkedBorderColor = checkedColor,
            uncheckedThumbColor = MaterialTheme.colorScheme.surface,
            uncheckedTrackColor = uncheckedTrack,
            uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
            disabledCheckedThumbColor = Color.White.copy(alpha = 0.62f),
            disabledCheckedTrackColor = checkedColor.copy(alpha = 0.42f),
            disabledUncheckedThumbColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f),
            disabledUncheckedTrackColor = uncheckedTrack.copy(alpha = 0.58f)
        )
    )
}
