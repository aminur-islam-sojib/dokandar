package com.dokandar.app.debug

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** Debug builds: the ডেমো ডাটা screen, reached from the মেন্যু tab. */
internal const val DEBUG_TOOLS = true

@Serializable
internal data object DebugMenu

internal fun NavController.openDebugMenu() = navigate(DebugMenu)

internal fun NavGraphBuilder.debugDestinations(onBack: () -> Unit) {
    composable<DebugMenu> { DebugMenuRoute(onBack = onBack) }
}
