package com.dokandar.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.Spacing

/**
 * The gradient header used only on খাতা and ক্যাশবক্স: shop badge, shop name,
 * a date line, the hide-amounts eye, and whatever goes below (the totals card).
 * It draws behind the status bar.
 */
@Composable
fun DkHeroHeader(
    shopName: String,
    subtitle: String,
    amountsHidden: Boolean,
    onToggleHidden: () -> Unit,
    hideLabel: String,
    showLabel: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Dk.colors.heroFrom, Dk.colors.heroTo)))
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(Dk.colors.card, MaterialTheme.shapes.small)
                    .border(1.dp, Dk.colors.line, MaterialTheme.shapes.small),
                contentAlignment = Alignment.Center,
            ) {
                Icon(DkIcons.Shop, contentDescription = null, tint = Dk.colors.primary, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    shopName,
                    style = MaterialTheme.typography.titleLarge,
                    color = Dk.colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Dk.colors.muted)
            }
            IconButton(onClick = onToggleHidden) {
                Icon(
                    imageVector = if (amountsHidden) DkIcons.EyeOff else DkIcons.Eye,
                    contentDescription = if (amountsHidden) showLabel else hideLabel,
                    tint = Dk.colors.ink,
                )
            }
        }
        content()
    }
}
