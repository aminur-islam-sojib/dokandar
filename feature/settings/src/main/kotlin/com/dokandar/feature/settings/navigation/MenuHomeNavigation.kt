package com.dokandar.feature.settings.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.dokandar.feature.settings.ui.MenuHomeScreen
import kotlinx.serialization.Serializable

@Serializable
data object MenuHome

fun NavGraphBuilder.menuHome() {
    composable<MenuHome> { MenuHomeScreen() }
}
