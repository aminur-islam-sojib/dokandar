package com.dokandar.feature.settings.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.dokandar.feature.settings.bin.RecycleBinRoute
import kotlinx.serialization.Serializable

/** S20. */
@Serializable
data object RecycleBin

fun NavGraphBuilder.recycleBin(onBack: () -> Unit) {
    composable<RecycleBin> { RecycleBinRoute(onBack = onBack) }
}
