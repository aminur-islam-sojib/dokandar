package com.dokandar.feature.cashbox.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.dokandar.core.designsystem.component.ComingSoon
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.feature.cashbox.R

@Composable
fun CashboxHomeScreen(modifier: Modifier = Modifier) {
    ComingSoon(
        title = stringResource(R.string.cashbox_title),
        message = stringResource(R.string.cashbox_coming_soon),
        modifier = modifier,
    )
}

@Preview(name = "Light", showBackground = true)
@Composable
private fun CashboxHomeScreenLight() = DokandarTheme(darkTheme = false) { CashboxHomeScreen() }

@Preview(name = "Dark", showBackground = true)
@Composable
private fun CashboxHomeScreenDark() = DokandarTheme(darkTheme = true) { CashboxHomeScreen() }
