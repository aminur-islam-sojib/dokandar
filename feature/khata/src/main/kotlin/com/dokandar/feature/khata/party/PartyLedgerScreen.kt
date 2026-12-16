package com.dokandar.feature.khata.party

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokandar.core.designsystem.component.AmountTone
import com.dokandar.core.designsystem.component.DkAvatar
import com.dokandar.core.designsystem.component.DkTopBar
import com.dokandar.core.designsystem.component.HIDDEN_AMOUNT
import com.dokandar.core.designsystem.component.color
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.core.domain.model.BalanceSide
import com.dokandar.core.domain.model.PartyType
import com.dokandar.feature.khata.R

@Composable
fun PartyLedgerRoute(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PartyLedgerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val back by rememberUpdatedState(onBack)
    LaunchedEffect(state) { if (state is PartyLedgerUiState.Gone) back() }
    PartyLedgerScreen(state, onBack = onBack, onEdit = { onEdit(viewModel.partyId) }, modifier = modifier)
}

@Composable
fun PartyLedgerScreen(
    state: PartyLedgerUiState,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(Dk.colors.background),
    ) {
        val ready = state as? PartyLedgerUiState.Ready
        DkTopBar(
            title = ready?.name.orEmpty(),
            onBackClick = onBack,
            backLabel = stringResource(R.string.ledger_back),
            actions = {
                if (ready != null) {
                    IconButton(onClick = onEdit) {
                        Icon(
                            DkIcons.Edit,
                            contentDescription = stringResource(R.string.ledger_edit),
                            tint = Dk.colors.ink,
                        )
                    }
                }
            },
        )
        if (ready == null) return@Column
        LazyColumn(contentPadding = PaddingValues(bottom = Spacing.xl)) {
            item(key = "header") { BalanceHeader(ready) }
            if (ready.lines.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.ledger_no_entries),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Spacing.xl),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Dk.colors.muted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            items(ready.lines, key = { it.key }) { line -> LedgerLine(line, ready.amountsHidden) }
            if (ready.lines.isNotEmpty() && ready.lines.all { it.opening }) {
                item(key = "hint") {
                    Text(
                        stringResource(R.string.ledger_no_entries),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Spacing.xl),
                        style = MaterialTheme.typography.bodySmall,
                        color = Dk.colors.muted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun BalanceHeader(state: PartyLedgerUiState.Ready) {
    val tone = state.side.tone
    Row(
        Modifier
            .padding(Spacing.l)
            .fillMaxWidth()
            .background(Dk.colors.card, MaterialTheme.shapes.medium)
            .border(1.dp, Dk.colors.line, MaterialTheme.shapes.medium)
            .padding(Spacing.l)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        DkAvatar(state.name, size = 48.dp)
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(
                    if (state.type ==
                        PartyType.CUSTOMER
                    ) {
                        R.string.khata_type_customer
                    } else {
                        R.string.khata_type_supplier
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = Dk.colors.muted,
            )
            state.phone?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Dk.colors.ink) }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                if (state.amountsHidden) HIDDEN_AMOUNT else state.balance,
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                fontWeight = FontWeight.SemiBold,
                color = tone.color(),
            )
            Text(stringResource(state.side.word), style = MaterialTheme.typography.bodySmall, color = tone.color())
        }
    }
}

@Composable
private fun LedgerLine(line: LedgerLineUi, hidden: Boolean) {
    fun shown(s: String) = if (hidden) HIDDEN_AMOUNT else s
    Column(Modifier.padding(horizontal = Spacing.l)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(vertical = Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (line.opening) stringResource(R.string.ledger_opening) else line.date,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Dk.colors.ink,
                )
                Text(
                    if (line.opening) {
                        "${line.date} · ${stringResource(
                            R.string.ledger_opening_note,
                        )}"
                    } else {
                        line.note.orEmpty()
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Dk.colors.muted,
                    maxLines = 1,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                line.gave?.let {
                    Text(
                        "${stringResource(R.string.ledger_gave)} ${shown(it)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Dk.colors.gave,
                    )
                }
                line.got?.let {
                    Text(
                        "${stringResource(R.string.ledger_got)} ${shown(it)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Dk.colors.got,
                    )
                }
                Text(
                    stringResource(
                        R.string.ledger_after,
                        stringResource(line.sideAfter.word),
                        shown(line.balanceAfter),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = line.sideAfter.tone.color(),
                )
            }
        }
        HorizontalDivider(color = Dk.colors.line)
    }
}

private val BalanceSide.tone: AmountTone
    get() = when (this) {
        BalanceSide.PABO -> AmountTone.Gave
        BalanceSide.DEBO -> AmountTone.Got
        BalanceSide.SETTLED -> AmountTone.Neutral
    }

private val BalanceSide.word: Int
    get() = when (this) {
        BalanceSide.PABO -> R.string.khata_pabo
        BalanceSide.DEBO -> R.string.khata_debo
        BalanceSide.SETTLED -> R.string.khata_settled
    }

@Composable
private fun LedgerPreview(dark: Boolean) = DokandarTheme(darkTheme = dark) {
    PartyLedgerScreen(
        PartyLedgerUiState.Ready(
            name = "সাদিক",
            type = PartyType.CUSTOMER,
            phone = "01711000000",
            balance = "৳৫০০",
            side = BalanceSide.PABO,
            lines = listOf(LedgerLineUi("opening", "১৪ ডিসে", true, "৳৫০০", null, null, "৳৫০০", BalanceSide.PABO)),
            amountsHidden = false,
        ),
        onBack = {},
        onEdit = {},
    )
}

@Preview(name = "S06 light", showBackground = true, heightDp = 600)
@Composable
private fun LedgerLight() = LedgerPreview(dark = false)

@Preview(name = "S06 dark", showBackground = true, heightDp = 600)
@Composable
private fun LedgerDark() = LedgerPreview(dark = true)
