package com.dokandar.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import com.dokandar.app.debug.DEBUG_TOOLS
import com.dokandar.app.debug.debugDestinations
import com.dokandar.app.debug.openDebugMenu
import com.dokandar.feature.cashbox.navigation.cashboxHome
import com.dokandar.feature.khata.navigation.KhataHome
import com.dokandar.feature.khata.navigation.khataHome
import com.dokandar.feature.khata.navigation.openNewParty
import com.dokandar.feature.khata.navigation.openParty
import com.dokandar.feature.khata.navigation.openPartyEntry
import com.dokandar.feature.khata.navigation.partyScreens
import com.dokandar.feature.settings.navigation.RecycleBin
import com.dokandar.feature.settings.navigation.menuHome
import com.dokandar.feature.settings.navigation.recycleBin
import com.dokandar.feature.settings.onboarding.ShopSetup
import com.dokandar.feature.settings.onboarding.Welcome
import com.dokandar.feature.settings.onboarding.onboarding
import com.dokandar.feature.stock.navigation.stockHome

@Composable
fun DokandarNavHost(navController: NavHostController, startWithOnboarding: Boolean, modifier: Modifier = Modifier) {
    NavHost(
        navController = navController,
        startDestination = if (startWithOnboarding) Welcome else KhataHome,
        modifier = modifier,
    ) {
        onboarding(
            onStartClick = { navController.navigate(ShopSetup) },
            onBackClick = navController::popBackStack,
            // S02 → S03, with onboarding gone from the back stack: back on খাতা leaves the app.
            onFinish = {
                navController.navigate(KhataHome) {
                    popUpTo(Welcome) { inclusive = true }
                    launchSingleTop = true
                }
            },
        )
        khataHome(onAddPartyClick = navController::openNewParty, onPartyClick = navController::openParty)
        partyScreens(navController)
        cashboxHome(navController, onOpenPartyEntry = navController::openPartyEntry)
        stockHome(navController)
        menuHome(
            onRecycleBinClick = { navController.navigate(RecycleBin) },
            onDebugClick = if (DEBUG_TOOLS) navController::openDebugMenu else null,
        )
        recycleBin(onBack = navController::popBackStack)
        debugDestinations(onBack = navController::popBackStack)
    }
}
