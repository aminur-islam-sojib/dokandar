package com.dokandar.feature.khata.navigation

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.dokandar.feature.khata.ui.KhataHomeRoute
import kotlinx.serialization.Serializable

@Serializable
data object KhataHome

/** S03/S04. Null callbacks show a "next update" note. A party just deleted in S06 gets আনডু here. */
fun NavGraphBuilder.khataHome(onAddPartyClick: (() -> Unit)? = null, onPartyClick: ((String) -> Unit)? = null) {
    composable<KhataHome> { entry ->
        val handle = entry.savedStateHandle
        val id by handle.getStateFlow<String?>(DELETED_PARTY_ID, null).collectAsStateWithLifecycle()
        val name by handle.getStateFlow<String?>(DELETED_PARTY_NAME, null).collectAsStateWithLifecycle()
        KhataHomeRoute(
            onAddPartyClick = onAddPartyClick,
            onPartyClick = onPartyClick,
            deletedParty = id?.let { it to name.orEmpty() },
            onConsumeDeletedParty = {
                handle[DELETED_PARTY_ID] = null
                handle[DELETED_PARTY_NAME] = null
            },
        )
    }
}
