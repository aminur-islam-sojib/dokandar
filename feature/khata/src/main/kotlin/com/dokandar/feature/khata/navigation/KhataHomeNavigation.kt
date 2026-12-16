package com.dokandar.feature.khata.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.dokandar.feature.khata.ui.KhataHomeRoute
import kotlinx.serialization.Serializable

@Serializable
data object KhataHome

/** S03/S04. Null callbacks show a "next update" note until S05 (M2.3) and S06 (M2.4) exist. */
fun NavGraphBuilder.khataHome(onAddPartyClick: (() -> Unit)? = null, onPartyClick: ((String) -> Unit)? = null) {
    composable<KhataHome> { KhataHomeRoute(onAddPartyClick = onAddPartyClick, onPartyClick = onPartyClick) }
}
