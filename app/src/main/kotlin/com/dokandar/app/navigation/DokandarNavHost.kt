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
import com.dokandar.feature.settings.navigation.menuHome
import com.dokandar.feature.stock.navigation.stockHome

@Composable
fun DokandarNavHost(navController: NavHostController, modifier: Modifier = Modifier) {
    NavHost(navController = navController, startDestination = KhataHome, modifier = modifier) {
        khataHome()
        cashboxHome()
        stockHome()
        menuHome(onDebugClick = if (DEBUG_TOOLS) navController::openDebugMenu else null)
        debugDestinations(onBack = navController::popBackStack)
    }
}
