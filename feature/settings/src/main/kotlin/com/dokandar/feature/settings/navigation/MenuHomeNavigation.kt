package com.dokandar.feature.settings.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.dokandar.feature.settings.ui.MenuHomeScreen
import kotlinx.serialization.Serializable

@Serializable
data object MenuHome

/** [onDebugClick] is non-null only in debug builds. */
fun NavGraphBuilder.menuHome(onRecycleBinClick: () -> Unit = {}, onDebugClick: (() -> Unit)? = null) {
    composable<MenuHome> { MenuHomeScreen(onRecycleBinClick = onRecycleBinClick, onDebugClick = onDebugClick) }
}
