package com.dokandar.feature.khata.navigation

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.dokandar.feature.khata.entry.EntryFormRoute
import com.dokandar.feature.khata.party.PartyFormRoute
import com.dokandar.feature.khata.party.PartyLedgerRoute
import com.dokandar.feature.khata.receipt.EntrySavedRoute
import kotlinx.serialization.Serializable

/** S05. A null [partyId] adds a new party. */
@Serializable
data class AddEditParty(val partyId: String? = null)

/** S06 for one party. */
@Serializable
data class PartyDetail(val partyId: String)

/**
 * S07 for one party. [focusGot] opens it on the পেলাম card (S06's পেলাম button), else দিলাম.
 * A [txnId] edits that entry.
 */
@Serializable
data class AddEditEntry(val partyId: String, val focusGot: Boolean = false, val txnId: String? = null)

/** S08 for a just-saved entry. */
@Serializable
data class EntrySaved(val txnId: String)

/** Set on S06's back-stack entry by S07 after a delete, so S06 can offer আনডু. */
internal const val DELETED_TXN = "deleted_txn"

/** The মালিক দিল deleted with [DELETED_TXN], if any (M4.3), so আনডু brings both back. */
internal const val DELETED_OWNER_IN = "deleted_owner_in"

/** Set on the screen under S06 (normally খাতা) after the party was deleted, for its আনডু. */
const val DELETED_PARTY_ID = "deleted_party_id"
const val DELETED_PARTY_NAME = "deleted_party_name"

/**
 * S05, S06, S07 and S08. A new party opens its S06 in place of the form (US-02); an edit goes back to
 * where it came from. The duplicate-phone warning opens the other party's S06. S06's দিলাম and
 * পেলাম open S07; saving opens S08 in its place, so S08's close goes back to S06. S08's
 * "ফোন নম্বর যোগ করুন" opens the party form, which comes back to S08. Tapping an entry in S06
 * opens S07 to edit it; deleting it there goes back to S06 with আনডু. Deleting the party goes back
 * to the screen under S06 with আনডু.
 */
fun NavGraphBuilder.partyScreens(navController: NavHostController) {
    composable<AddEditParty> { entry ->
        val adding = entry.arguments?.getString("partyId") == null
        PartyFormRoute(
            onClose = navController::popBackStack,
            onFinish = { id ->
                if (adding) {
                    navController.navigate(PartyDetail(id)) {
                        popUpTo<AddEditParty> { inclusive = true }
                    }
                } else {
                    navController.popBackStack()
                }
            },
            onOpenParty = { navController.navigate(PartyDetail(it)) },
        )
    }
    composable<PartyDetail> { entry ->
        val handle = entry.savedStateHandle
        val deletedTxn by handle.getStateFlow<String?>(DELETED_TXN, null).collectAsStateWithLifecycle()
        PartyLedgerRoute(
            onBack = navController::popBackStack,
            onEdit = { navController.navigate(AddEditParty(it)) },
            onAddEntry = { id, got -> navController.navigate(AddEditEntry(id, focusGot = got)) },
            onOpenEntry = { id, txn -> navController.navigate(AddEditEntry(id, txnId = txn)) },
            onPartyDelete = { id, name ->
                navController.previousBackStackEntry?.savedStateHandle?.apply {
                    set(DELETED_PARTY_ID, id)
                    set(DELETED_PARTY_NAME, name)
                }
                navController.popBackStack()
            },
            deletedTxn = deletedTxn,
            deletedOwnerIn = handle[DELETED_OWNER_IN],
            onConsumeDeletedTxn = {
                handle[DELETED_TXN] = null
                handle[DELETED_OWNER_IN] = null
            },
        )
    }
    composable<AddEditEntry> {
        EntryFormRoute(
            onClose = navController::popBackStack,
            onDelete = { deleted ->
                navController.previousBackStackEntry?.savedStateHandle?.apply {
                    set(DELETED_OWNER_IN, deleted.ownerInId)
                    set(DELETED_TXN, deleted.txnId)
                }
                navController.popBackStack()
            },
            onFinish = { id ->
                navController.navigate(EntrySaved(id)) {
                    popUpTo<AddEditEntry> { inclusive = true }
                }
            },
        )
    }
    composable<EntrySaved> {
        EntrySavedRoute(
            onClose = navController::popBackStack,
            onAddPhone = { navController.navigate(AddEditParty(it)) },
        )
    }
}

fun NavHostController.openNewParty() = navigate(AddEditParty())

fun NavHostController.openParty(partyId: String) = navigate(PartyDetail(partyId))

/** S07 for one entry, from outside the party's ledger (the cashbox drill-down, M4.3). */
fun NavHostController.openPartyEntry(partyId: String, txnId: String) = navigate(AddEditEntry(partyId, txnId = txnId))
