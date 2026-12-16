package com.dokandar.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.dokandar.core.designsystem.component.ComingSoon
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.feature.settings.R

@Composable
fun MenuHomeScreen(modifier: Modifier = Modifier) {
    ComingSoon(
        title = stringResource(R.string.settings_title),
        message = stringResource(R.string.settings_coming_soon),
        modifier = modifier,
    )
}

@Preview(name = "Light", showBackground = true)
@Composable
private fun MenuHomeScreenLight() = DokandarTheme(darkTheme = false) { MenuHomeScreen() }

@Preview(name = "Dark", showBackground = true)
@Composable
private fun MenuHomeScreenDark() = DokandarTheme(darkTheme = true) { MenuHomeScreen() }
