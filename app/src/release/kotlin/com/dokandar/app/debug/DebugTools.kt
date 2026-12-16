package com.dokandar.app.debug

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder

/** Release builds: no debug tools (tech spec §Seed data). The debug source set has the real ones. */
internal const val DEBUG_TOOLS = false

@Suppress("UnusedReceiverParameter")
internal fun NavController.openDebugMenu() = Unit

@Suppress("UnusedReceiverParameter", "UNUSED_PARAMETER")
internal fun NavGraphBuilder.debugDestinations(onBack: () -> Unit) = Unit
