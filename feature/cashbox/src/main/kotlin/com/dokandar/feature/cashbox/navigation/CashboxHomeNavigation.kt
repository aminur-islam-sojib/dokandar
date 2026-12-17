package com.dokandar.feature.cashbox.navigation

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.dokandar.feature.cashbox.entry.CashEntryFormRoute
import com.dokandar.feature.cashbox.entry.DeletedCash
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

/** S11 → S10 after a delete: the entry, and the মালিক দিল deleted with it, for আনডু. */
private const val DELETED_CASH = "deleted_cash"
private const val DELETED_CASH_OWNER_IN = "deleted_cash_owner_in"

/** [onOpenPartyEntry] opens a বাকি আদায় or পেমেন্ট দেয়া line in the party's S07, which :feature:khata owns. */
fun NavGraphBuilder.cashboxHome(
    navController: NavHostController,
    onOpenPartyEntry: (partyId: String, txnId: String) -> Unit = { _, _ -> },
) {
    composable<CashboxHome> { entry ->
        val handle = entry.savedStateHandle
        val deletedId by handle.getStateFlow<String?>(DELETED_CASH, null).collectAsStateWithLifecycle()
        CashboxHomeRoute(
            onAddEntry = { date -> navController.navigate(CashEntryForm(date = date.toString())) },
            onOpenCashEntry = { navController.navigate(CashEntryForm(entryId = it)) },
            onOpenPartyEntry = onOpenPartyEntry,
            deletedCash = deletedId?.let { DeletedCash(it, handle[DELETED_CASH_OWNER_IN]) },
            onConsumeDeletedCash = {
                handle[DELETED_CASH] = null
                handle[DELETED_CASH_OWNER_IN] = null
            },
        )
    }
    composable<CashEntryForm> {
        CashEntryFormRoute(
            onClose = navController::popBackStack,
            onFinish = { navController.popBackStack() },
            onDelete = { deleted ->
                navController.previousBackStackEntry?.savedStateHandle?.apply {
                    set(DELETED_CASH_OWNER_IN, deleted.ownerInId)
                    set(DELETED_CASH, deleted.entryId)
                }
                navController.popBackStack()
            },
        )
    }
}
