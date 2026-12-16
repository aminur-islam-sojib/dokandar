package com.dokandar.feature.khata.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.dokandar.core.designsystem.component.ComingSoon
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.feature.khata.R

@Composable
fun KhataHomeScreen(modifier: Modifier = Modifier) {
    ComingSoon(
        title = stringResource(R.string.khata_title),
        message = stringResource(R.string.khata_coming_soon),
        modifier = modifier,
    )
}

@Preview(name = "Light", showBackground = true)
@Composable
private fun KhataHomeScreenLight() = DokandarTheme(darkTheme = false) { KhataHomeScreen() }

@Preview(name = "Dark", showBackground = true)
@Composable
private fun KhataHomeScreenDark() = DokandarTheme(darkTheme = true) { KhataHomeScreen() }
