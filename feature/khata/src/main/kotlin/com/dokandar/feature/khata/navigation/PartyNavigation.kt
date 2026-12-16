package com.dokandar.feature.khata.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.dokandar.feature.khata.party.PartyFormRoute
import com.dokandar.feature.khata.party.PartyLedgerRoute
import kotlinx.serialization.Serializable

/** S05. A null [partyId] adds a new party. */
@Serializable
data class AddEditParty(val partyId: String? = null)

/** S06 for one party. */
@Serializable
data class PartyDetail(val partyId: String)

/**
 * S05 and S06. A new party opens its S06 in place of the form (US-02); an edit goes back to
 * where it came from. The duplicate-phone warning opens the other party's S06.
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
        )
    }
}

fun NavHostController.openNewParty() = navigate(AddEditParty())

fun NavHostController.openParty(partyId: String) = navigate(PartyDetail(partyId))
