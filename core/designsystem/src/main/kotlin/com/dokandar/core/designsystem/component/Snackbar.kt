package com.dokandar.core.designsystem.component

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dokandar.core.designsystem.theme.Dk

/** Snackbars as in the design (S20): ink background, page-coloured text, a mintLight action such as আনডু. */
@Composable
fun DkSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier) { data ->
        Snackbar(
            snackbarData = data,
            shape = RoundedCornerShape(12.dp),
            containerColor = Dk.colors.ink,
            contentColor = Dk.colors.background,
            actionColor = Dk.colors.mintLight,
            actionContentColor = Dk.colors.mintLight,
        )
    }
}
