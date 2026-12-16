package com.dokandar.feature.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dokandar.core.designsystem.component.DkOutlineButton
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.feature.settings.R

/**
 * S17 until M6.5: the রিসাইকেল বিন row (S20, M3.4) and a note that the rest is coming.
 * [onDebugClick] is set only in debug builds, to reach the seed-data screen.
 */
@Composable
fun MenuHomeScreen(
    modifier: Modifier = Modifier,
    onRecycleBinClick: () -> Unit = {},
    onDebugClick: (() -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(Dk.colors.background)
            .statusBarsPadding()
            .padding(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        Text(
            stringResource(R.string.settings_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = Dk.colors.ink,
        )
        MenuRow(
            title = stringResource(R.string.menu_recycle_bin),
            hint = stringResource(R.string.menu_recycle_bin_hint),
            onClick = onRecycleBinClick,
        )
        Text(
            stringResource(R.string.settings_coming_soon),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyMedium,
            color = Dk.colors.muted,
            textAlign = TextAlign.Center,
        )
        if (onDebugClick != null) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.BottomCenter) {
                DkOutlineButton(text = stringResource(R.string.settings_debug_tools), onClick = onDebugClick)
            }
        }
    }
}

@Composable
private fun MenuRow(title: String, hint: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Dk.colors.line, MaterialTheme.shapes.medium),
        shape = MaterialTheme.shapes.medium,
        color = Dk.colors.card,
    ) {
        Row(
            Modifier
                .heightIn(min = 64.dp)
                .padding(horizontal = Spacing.l, vertical = Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Dk.colors.mintPale),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    DkIcons.Delete,
                    contentDescription = null,
                    tint = Dk.colors.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = Dk.colors.ink,
                )
                Text(hint, style = MaterialTheme.typography.bodySmall, color = Dk.colors.muted)
            }
            Icon(DkIcons.ChevronRight, contentDescription = null, tint = Dk.colors.muted)
        }
    }
}

@Preview(name = "Light", showBackground = true)
@Composable
private fun MenuHomeScreenLight() = DokandarTheme(darkTheme = false) { MenuHomeScreen(onDebugClick = {}) }

@Preview(name = "Dark", showBackground = true)
@Composable
private fun MenuHomeScreenDark() = DokandarTheme(darkTheme = true) { MenuHomeScreen() }
