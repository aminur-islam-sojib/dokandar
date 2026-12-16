package com.dokandar.feature.settings.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.dokandar.core.designsystem.component.ComingSoon
import com.dokandar.core.designsystem.component.DkOutlineButton
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.feature.settings.R

/** S17 placeholder. [onDebugClick] is set only in debug builds, to reach the seed-data screen. */
@Composable
fun MenuHomeScreen(modifier: Modifier = Modifier, onDebugClick: (() -> Unit)? = null) {
    Box(modifier.fillMaxSize()) {
        ComingSoon(
            title = stringResource(R.string.settings_title),
            message = stringResource(R.string.settings_coming_soon),
        )
        if (onDebugClick != null) {
            DkOutlineButton(
                text = stringResource(R.string.settings_debug_tools),
                onClick = onDebugClick,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(Spacing.xl),
            )
        }
    }
}

@Preview(name = "Light", showBackground = true)
@Composable
private fun MenuHomeScreenLight() = DokandarTheme(darkTheme = false) { MenuHomeScreen(onDebugClick = {}) }

@Preview(name = "Dark", showBackground = true)
@Composable
private fun MenuHomeScreenDark() = DokandarTheme(darkTheme = true) { MenuHomeScreen() }
