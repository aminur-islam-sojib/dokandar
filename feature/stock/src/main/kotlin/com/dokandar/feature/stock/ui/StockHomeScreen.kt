package com.dokandar.feature.stock.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.dokandar.core.designsystem.component.ComingSoon
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.feature.stock.R

@Composable
fun StockHomeScreen(modifier: Modifier = Modifier) {
    ComingSoon(
        title = stringResource(R.string.stock_title),
        message = stringResource(R.string.stock_coming_soon),
        modifier = modifier,
    )
}

@Preview(name = "Light", showBackground = true)
@Composable
private fun StockHomeScreenLight() = DokandarTheme(darkTheme = false) { StockHomeScreen() }

@Preview(name = "Dark", showBackground = true)
@Composable
private fun StockHomeScreenDark() = DokandarTheme(darkTheme = true) { StockHomeScreen() }
