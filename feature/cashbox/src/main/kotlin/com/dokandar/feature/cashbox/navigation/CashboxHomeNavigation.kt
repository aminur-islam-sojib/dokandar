package com.dokandar.feature.cashbox.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.dokandar.feature.cashbox.entry.CashEntryFormRoute
import com.dokandar.feature.cashbox.ui.CashboxHomeRoute
import kotlinx.serialization.Serializable

@Serializable
data object CashboxHome

/**
 * S11. [kind] is a CashKind name and [date] an ISO date (the day S10 shows); both only for a new
 * entry. [entryId] opens an entry for editing.
 */
@Serializable
data class CashEntryForm(val entryId: String? = null, val kind: String? = null, val date: String? = null)

fun NavGraphBuilder.cashboxHome(navController: NavHostController) {
    composable<CashboxHome> {
        CashboxHomeRoute(onAddEntry = { date -> navController.navigate(CashEntryForm(date = date.toString())) })
    }
    composable<CashEntryForm> {
        CashEntryFormRoute(onClose = navController::popBackStack, onFinish = { navController.popBackStack() })
    }
}
