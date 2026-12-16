package com.dokandar.feature.cashbox.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.dokandar.feature.cashbox.ui.CashboxHomeScreen
import kotlinx.serialization.Serializable

@Serializable
data object CashboxHome

fun NavGraphBuilder.cashboxHome() {
    composable<CashboxHome> { CashboxHomeScreen() }
}
