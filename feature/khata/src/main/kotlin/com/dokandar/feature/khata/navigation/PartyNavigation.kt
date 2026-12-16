package com.dokandar.feature.khata.navigation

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

/**
 * S05, S06, S07 and S08. A new party opens its S06 in place of the form (US-02); an edit goes back to
 * where it came from. The duplicate-phone warning opens the other party's S06. S06's দিলাম and
 * পেলাম open S07; saving opens S08 in its place, so S08's close goes back to S06. S08's
 * "ফোন নম্বর যোগ করুন" opens the party form, which comes back to S08.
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
    composable<PartyDetail> {
        PartyLedgerRoute(
            onBack = navController::popBackStack,
            onEdit = { navController.navigate(AddEditParty(it)) },
            onAddEntry = { id, got -> navController.navigate(AddEditEntry(id, focusGot = got)) },
        )
    }
    composable<AddEditEntry> {
        EntryFormRoute(
            onClose = navController::popBackStack,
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
