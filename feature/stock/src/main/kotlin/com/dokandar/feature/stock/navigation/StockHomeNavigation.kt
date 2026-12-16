package com.dokandar.feature.stock.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.dokandar.feature.stock.ui.StockHomeScreen
import kotlinx.serialization.Serializable

@Serializable
data object StockHome

fun NavGraphBuilder.stockHome() {
    composable<StockHome> { StockHomeScreen() }
}
