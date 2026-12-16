package com.dokandar.feature.khata.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.dokandar.feature.khata.ui.KhataHomeScreen
import kotlinx.serialization.Serializable

@Serializable
data object KhataHome

fun NavGraphBuilder.khataHome() {
    composable<KhataHome> { KhataHomeScreen() }
}
