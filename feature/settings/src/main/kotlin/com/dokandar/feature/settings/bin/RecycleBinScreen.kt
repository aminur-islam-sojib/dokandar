package com.dokandar.feature.settings.bin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokandar.core.designsystem.component.DkConfirmDialog
import com.dokandar.core.designsystem.component.DkOutlineButton
import com.dokandar.core.designsystem.component.DkSnackbarHost
import com.dokandar.core.designsystem.component.DkTextButton
import com.dokandar.core.designsystem.component.DkTopBar
import com.dokandar.core.designsystem.component.showUndo
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.core.domain.model.CashKind
import com.dokandar.core.domain.model.DeletedItem
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.core.domain.model.PartyType
import com.dokandar.feature.settings.R
import kotlinx.coroutines.launch

/** S20 route. Restoring offers আনডু; emptying the bin asks first. */
@Composable
fun RecycleBinRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RecycleBinViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    var confirmEmpty by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is BinEvent.Restored -> scope.launch {
                    val undo = resources.getString(R.string.bin_undo)
                    if (snackbar.showUndo(restoredText(resources, event.item), undo)) viewModel.undoRestore(event.item)
                }

                BinEvent.StockShort -> scope.launch {
                    snackbar.showSnackbar(resources.getString(R.string.bin_stock_short))
                }

                BinEvent.Emptied -> scope.launch { snackbar.showSnackbar(resources.getString(R.string.bin_emptied)) }
            }
        }
    }
    Box(modifier.fillMaxSize()) {
        RecycleBinScreen(
            state = state,
            onBack = onBack,
            onRestore = viewModel::restore,
            onEmpty = { confirmEmpty = true },
        )
        if (confirmEmpty) {
            DkConfirmDialog(
                title = stringResource(R.string.bin_empty_title),
                message = stringResource(R.string.bin_empty_message),
                confirmText = stringResource(R.string.bin_empty_confirm),
                cancelText = stringResource(R.string.bin_cancel),
                onConfirm = {
                    confirmEmpty = false
                    viewModel.emptyBin()
                },
                onDismiss = { confirmEmpty = false },
            )
        }
        DkSnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = Spacing.l),
        )
    }
}

private fun restoredText(resources: android.content.res.Resources, item: DeletedItem): String = when (item) {
    is DeletedItem.PartyItem -> resources.getString(R.string.bin_restored_named, item.name)
    is DeletedItem.ProductItem -> resources.getString(R.string.bin_restored_named, item.name)
    is DeletedItem.MoveItem -> resources.getString(R.string.bin_restored_move)
    is DeletedItem.EntryItem, is DeletedItem.CashItem -> resources.getString(R.string.bin_restored_entry)
}

@Composable
fun RecycleBinScreen(
    state: RecycleBinUiState,
    onBack: () -> Unit,
    onRestore: (DeletedItem) -> Unit,
    onEmpty: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(Dk.colors.background),
    ) {
        Column(Modifier.background(Dk.colors.card)) {
            DkTopBar(
                title = stringResource(R.string.bin_title),
                onBackClick = onBack,
                backLabel = stringResource(R.string.action_back),
            )
            HorizontalDivider(color = Dk.colors.line)
        }
        val rows = (state as? RecycleBinUiState.Ready)?.rows ?: return@Column
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item(key = "info", contentType = "info") { InfoBanner() }
            if (rows.isEmpty()) {
                item(key = "empty", contentType = "empty") {
                    Text(
                        stringResource(R.string.bin_empty),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(Dk.colors.card)
                            .border(1.dp, Dk.colors.line, MaterialTheme.shapes.medium)
                            .padding(horizontal = Spacing.l, vertical = 28.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Dk.colors.muted,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                itemsIndexed(rows, key = { _, r -> r.item.id }, contentType = { _, _ -> "row" }) { i, row ->
                    BinRow(row, first = i == 0, last = i == rows.lastIndex, onRestore = onRestore)
                }
                item(key = "empty_all", contentType = "action") {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = Spacing.m),
                        contentAlignment = Alignment.Center,
                    ) {
                        DkTextButton(stringResource(R.string.bin_empty_all), onClick = onEmpty, color = Dk.colors.gave)
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoBanner() {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = Spacing.m)
            .clip(RoundedCornerShape(12.dp))
            .background(Dk.colors.mintPale)
            .padding(horizontal = 14.dp, vertical = Spacing.m),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(DkIcons.Info, contentDescription = null, tint = Dk.colors.primary, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.bin_info), style = MaterialTheme.typography.bodySmall, color = Dk.colors.ink)
    }
}

private val CardRadius = 16.dp

@Composable
private fun BinRow(row: BinRowUi, first: Boolean, last: Boolean, onRestore: (DeletedItem) -> Unit) {
    val shape = RoundedCornerShape(
        topStart = if (first) CardRadius else 0.dp,
        topEnd = if (first) CardRadius else 0.dp,
        bottomStart = if (last) CardRadius else 0.dp,
        bottomEnd = if (last) CardRadius else 0.dp,
    )
    val title = title(row)
    val restoreLabel = stringResource(R.string.bin_restore_label, title)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Dk.colors.card)
            .border(1.dp, Dk.colors.line, shape)
            .padding(horizontal = 14.dp, vertical = Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Dk.colors.mintPale),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                stringResource(kindLabel(row.item)),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                fontWeight = FontWeight.SemiBold,
                color = Dk.colors.muted,
            )
        }
        Column(
            Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                fontWeight = FontWeight.Medium,
                color = Dk.colors.ink,
            )
            Text(subtitle(row), style = MaterialTheme.typography.bodySmall, color = Dk.colors.muted)
            Text(
                if (row.daysLeft >
                    0
                ) {
                    stringResource(R.string.bin_days_left, row.daysText)
                } else {
                    stringResource(R.string.bin_today)
                },
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (row.soon) Dk.colors.gold else Dk.colors.mintPale)
                    .padding(horizontal = Spacing.s),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                fontWeight = FontWeight.SemiBold,
                color = if (row.soon) Dk.colors.onGold else Dk.colors.muted,
            )
        }
        DkOutlineButton(
            text = stringResource(R.string.bin_restore),
            onClick = { onRestore(row.item) },
            modifier = Modifier
                .heightIn(min = 44.dp)
                .semantics { contentDescription = restoreLabel },
        )
    }
}

private fun kindLabel(item: DeletedItem): Int = when (item) {
    is DeletedItem.PartyItem -> R.string.bin_kind_party
    is DeletedItem.EntryItem -> R.string.bin_kind_entry
    is DeletedItem.ProductItem -> R.string.bin_kind_product
    is DeletedItem.MoveItem -> R.string.bin_kind_move
    is DeletedItem.CashItem -> R.string.bin_kind_cash
}

@Composable
private fun title(row: BinRowUi): String = when (val item = row.item) {
    is DeletedItem.PartyItem -> stringResource(
        R.string.bin_party_title,
        item.name,
        stringResource(if (item.type == PartyType.SUPPLIER) R.string.bin_supplier else R.string.bin_customer),
    )

    is DeletedItem.EntryItem -> when {
        row.first != null && row.second != null -> stringResource(
            R.string.bin_entry_both,
            item.partyName,
            row.first,
            row.second,
        )

        row.second != null -> stringResource(R.string.bin_entry_got, item.partyName, row.second)

        else -> stringResource(R.string.bin_entry_gave, item.partyName, row.first.orEmpty())
    }

    is DeletedItem.ProductItem -> item.name

    is DeletedItem.MoveItem -> stringResource(
        if (item.direction == MoveDirection.IN) R.string.bin_move_in else R.string.bin_move_out,
        item.productName,
        row.first.orEmpty(),
        item.unitName,
    )

    is DeletedItem.CashItem -> stringResource(
        R.string.bin_cash_title,
        stringResource(cashKind(item.kind)),
        row.first.orEmpty(),
    )
}

@Composable
private fun subtitle(row: BinRowUi): String = when (val item = row.item) {
    is DeletedItem.PartyItem -> if (item.entryCount > 0) {
        stringResource(R.string.bin_party_entries_sub, row.count.orEmpty(), row.deletedOn)
    } else {
        stringResource(R.string.bin_party_sub, row.deletedOn)
    }

    is DeletedItem.EntryItem -> stringResource(R.string.bin_entry_sub, row.deletedOn)

    is DeletedItem.ProductItem -> stringResource(R.string.bin_product_sub, row.deletedOn)

    is DeletedItem.MoveItem -> stringResource(R.string.bin_move_sub, row.deletedOn)

    is DeletedItem.CashItem -> stringResource(R.string.bin_cash_sub, row.deletedOn)
}

private fun cashKind(kind: CashKind): Int = when (kind) {
    CashKind.CASH_SALE -> R.string.cash_kind_sale
    CashKind.CASH_PURCHASE -> R.string.cash_kind_purchase
    CashKind.EXPENSE -> R.string.cash_kind_expense
    CashKind.OWNER_IN -> R.string.cash_kind_owner_in
    CashKind.OWNER_OUT -> R.string.cash_kind_owner_out
    CashKind.OPENING_CASH -> R.string.cash_kind_opening
    CashKind.ADJUSTMENT -> R.string.cash_kind_adjustment
}

private val previewState = RecycleBinUiState.Ready(
    listOf(
        BinRowUi(
            item = DeletedItem.EntryItem("a", 0, "করিম", gave = 20_000, got = 0),
            deletedOn = "১২ ডিসে",
            daysLeft = 27,
            daysText = "২৭",
            soon = false,
            first = "৳২০০",
        ),
        BinRowUi(
            item = DeletedItem.PartyItem("b", 0, "জামাল", PartyType.CUSTOMER, entryCount = 4),
            deletedOn = "১৮ নভে",
            daysLeft = 3,
            daysText = "৩",
            soon = true,
            count = "৪",
        ),
    ),
)

@Preview(name = "S20 light", showBackground = true, heightDp = 800)
@Composable
private fun RecycleBinLight() = DokandarTheme(darkTheme = false) { RecycleBinScreen(previewState, {}, {}, {}) }

@Preview(name = "S20 dark", showBackground = true, heightDp = 800)
@Composable
private fun RecycleBinDark() = DokandarTheme(darkTheme = true) { RecycleBinScreen(previewState, {}, {}, {}) }

@Preview(name = "S20 empty", showBackground = true, heightDp = 500)
@Composable
private fun RecycleBinEmpty() = DokandarTheme(darkTheme = false) {
    RecycleBinScreen(RecycleBinUiState.Ready(emptyList()), {}, {}, {})
}
