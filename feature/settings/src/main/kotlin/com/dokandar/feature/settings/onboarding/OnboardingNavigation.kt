package com.dokandar.feature.settings.onboarding

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** S01 */
@Serializable
data object Welcome

/** S02 */
@Serializable
data object ShopSetup

fun NavGraphBuilder.onboarding(onStartClick: () -> Unit, onBackClick: () -> Unit, onFinish: () -> Unit) {
    composable<Welcome> { WelcomeRoute(onStartClick = onStartClick) }
    composable<ShopSetup> { ShopSetupRoute(onBackClick = onBackClick, onFinish = onFinish) }
}
