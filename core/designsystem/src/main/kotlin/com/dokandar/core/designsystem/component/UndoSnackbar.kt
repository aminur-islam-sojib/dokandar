package com.dokandar.core.designsystem.component

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** US-08: how long আনডু stays on screen. Material's own durations are 4 s and 10 s. */
const val UNDO_MILLIS = 5_000L

/** Shows [message] with an [undoLabel] action for [UNDO_MILLIS]. Returns true if the owner tapped it. */
suspend fun SnackbarHostState.showUndo(message: String, undoLabel: String): Boolean = coroutineScope {
    val timer = launch {
        delay(UNDO_MILLIS)
        currentSnackbarData?.takeIf { it.visuals.message == message }?.dismiss()
    }
    val result = showSnackbar(message, actionLabel = undoLabel, duration = SnackbarDuration.Indefinite)
    timer.cancel()
    result == SnackbarResult.ActionPerformed
}
