package com.dokandar.feature.khata.party

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dokandar.core.designsystem.component.DkConfirmDialog
import com.dokandar.core.designsystem.component.DkTag
import com.dokandar.core.designsystem.component.DkTextButton
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.core.domain.model.BalanceSide
import com.dokandar.feature.khata.R

/** R-D3: the entry's values now, then what they were before each edit and until when. */
@Composable
fun EntryHistoryDialog(history: EntryHistoryUi, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Dk.colors.card,
        title = { Text(stringResource(R.string.history_title), color = Dk.colors.ink) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                history.versions.forEachIndexed { i, v ->
                    if (i > 0) HorizontalDivider(color = Dk.colors.line)
                    Version(v)
                }
            }
        },
        confirmButton = { DkTextButton(stringResource(R.string.history_close), onClick = onDismiss) },
    )
}

@Composable
private fun Version(v: EntryVersionUi) {
    Column(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (v.until == null) {
            DkTag(stringResource(R.string.history_now))
        } else {
            DkTag(stringResource(R.string.history_before, v.until), gold = true)
        }
        Text(
            stringResource(R.string.history_amounts, v.gave, v.got),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = Dk.colors.ink,
        )
        Text(
            stringResource(R.string.history_date, v.date),
            style = MaterialTheme.typography.bodySmall,
            color = Dk.colors.muted,
        )
        v.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Dk.colors.ink) }
        if (v.hadPhoto) {
            Text(
                stringResource(R.string.history_photo),
                style = MaterialTheme.typography.bodySmall,
                color = Dk.colors.muted,
            )
        }
    }
}

/** US-09: names the party and, when it is not settled, its balance, before it goes to the bin. */
@Composable
fun PartyDeleteDialog(state: PartyLedgerUiState.Ready, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val balance = if (state.side == BalanceSide.SETTLED) {
        null
    } else {
        val word = stringResource(
            if (state.side == BalanceSide.PABO) R.string.ledger_balance_pabo else R.string.ledger_balance_debo,
        )
        stringResource(R.string.party_delete_balance, word, state.balance)
    }
    val message = stringResource(R.string.party_delete_message)
    DkConfirmDialog(
        title = stringResource(R.string.party_delete_title, state.name),
        message = if (balance == null) message else "$balance\n\n$message",
        confirmText = stringResource(R.string.delete_confirm),
        cancelText = stringResource(R.string.delete_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

private val historyPreview = EntryHistoryUi(
    listOf(
        EntryVersionUi(null, "৳১,২০০", "–", "১৫ ডিসে", "মাল কেনা", hadPhoto = false),
        EntryVersionUi("১৫ ডিসে, বিকাল ৪:১০", "৳১,০০০", "–", "১৪ ডিসে", null, hadPhoto = true),
    ),
)

@Preview(name = "History light", showBackground = true)
@Composable
private fun HistoryLight() = DokandarTheme(darkTheme = false) { EntryHistoryDialog(historyPreview) {} }

@Preview(name = "History dark", showBackground = true)
@Composable
private fun HistoryDark() = DokandarTheme(darkTheme = true) { EntryHistoryDialog(historyPreview) {} }
