package com.dokandar.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.Spacing

enum class BannerKind {
    /** Gold: tips, warnings, the backup nudge. */
    Attention,

    /** mintPale: neutral information. */
    Info,
}

@Composable
fun DkBanner(
    text: String,
    modifier: Modifier = Modifier,
    kind: BannerKind = BannerKind.Attention,
    icon: ImageVector = if (kind == BannerKind.Attention) DkIcons.Bulb else DkIcons.Lock,
    action: (@Composable () -> Unit)? = null,
) {
    val bg = if (kind == BannerKind.Attention) Dk.colors.gold else Dk.colors.mintPale
    val fg = if (kind == BannerKind.Attention) Dk.colors.onGold else Dk.colors.ink
    val iconTint = if (kind == BannerKind.Attention) Dk.colors.onGold else Dk.colors.primary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(bg, MaterialTheme.shapes.small)
            .padding(horizontal = 14.dp, vertical = Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp))
        Text(text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = fg)
        action?.invoke()
    }
}
