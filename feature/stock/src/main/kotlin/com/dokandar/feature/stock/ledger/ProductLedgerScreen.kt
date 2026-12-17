package com.dokandar.feature.stock.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokandar.core.designsystem.component.DkButton
import com.dokandar.core.designsystem.component.DkSnackbarHost
import com.dokandar.core.designsystem.component.showUndo
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.feature.stock.R
import com.dokandar.feature.stock.ui.unitLabel
import kotlinx.coroutines.launch

const val LEDGER_QTY_TAG = "ledger_qty"
const val LEDGER_VALUE_TAG = "ledger_value"
const val LEDGER_BUY_TAG = "ledger_buy"
const val LEDGER_SELL_TAG = "ledger_sell"

/** Tag of a line's stock-after cell. */
fun moveAfterTag(moveId: String) = "move_after_$moveId"

private val QTY_COLUMN = 52.dp
private val AFTER_COLUMN = 60.dp

/**
 * S15 route. [deletedMove] is a move S16 just deleted: S15 offers আনডু for it, then calls
 * [onConsumeDeletedMove]. [onMissing] runs when the product is no longer there.
 */
@Composable
fun ProductLedgerRoute(
    onBack: () -> Unit,
    onEdit: (productId: String) -> Unit,
    onAddMove: (productId: String, stockIn: Boolean) -> Unit,
    onOpenMove: (productId: String, moveId: String) -> Unit,
    modifier: Modifier = Modifier,
    deletedMove: String? = null,
    onConsumeDeletedMove: () -> Unit = {},
    onMissing: () -> Unit = onBack,
    viewModel: ProductLedgerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val deleted = stringResource(R.string.ledger_move_deleted)
    val undo = stringResource(R.string.ledger_undo)
    val consume by rememberUpdatedState(onConsumeDeletedMove)
    val missing by rememberUpdatedState(onMissing)
    LaunchedEffect(deletedMove) {
        val moveId = deletedMove ?: return@LaunchedEffect
        consume()
        // A scope that outlives this effect: clearing the key above would otherwise cancel the snackbar.
        scope.launch { if (snackbar.showUndo(deleted, undo)) viewModel.restoreMove(moveId) }
    }
    LaunchedEffect(state) { if (state is ProductLedgerUiState.Gone) missing() }
    Box(modifier.fillMaxSize()) {
        ProductLedgerScreen(
            state = state,
            onBack = onBack,
            onEdit = { (state as? ProductLedgerUiState.Ready)?.let { onEdit(it.productId) } },
            onAddMove = { stockIn -> (state as? ProductLedgerUiState.Ready)?.let { onAddMove(it.productId, stockIn) } },
            onOpenMove = { id -> (state as? ProductLedgerUiState.Ready)?.let { onOpenMove(it.productId, id) } },
        )
        DkSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp))
    }
}

/** S15: stock and value, average cost, moves newest first with the stock after each, কেনা and বেচা. */
@Composable
fun ProductLedgerScreen(
    state: ProductLedgerUiState,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onAddMove: (stockIn: Boolean) -> Unit,
    onOpenMove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(Dk.colors.background),
    ) {
        if (state !is ProductLedgerUiState.Ready) return@Column
        val unit = unitLabel(state.unit)
        Header(state.name, unit, onBack, onEdit)
        LazyColumn(Modifier.weight(1f)) {
            item(key = "summary") { Summary(state, unit) }
            if (state.lines.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.ledger_empty),
                        modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.xl),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Dk.colors.muted,
                    )
                }
            } else {
                item(key = "columns") { ColumnTitles() }
                itemsIndexed(state.lines, key = { _, line -> line.id }) { i, line ->
                    MoveLine(line, first = i == 0, last = i == state.lines.lastIndex, onClick = { onOpenMove(line.id) })
                }
            }
            item(key = "end") { Box(Modifier.height(Spacing.l)) }
        }
        HorizontalDivider(color = Dk.colors.line)
        Row(
            Modifier
                .fillMaxWidth()
                .background(Dk.colors.card)
                .navigationBarsPadding()
                .padding(start = Spacing.l, end = Spacing.l, top = Spacing.m, bottom = Spacing.l),
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            DkButton(
                text = stringResource(R.string.ledger_sell),
                onClick = { onAddMove(false) },
                icon = DkIcons.ArrowUp,
                containerColor = Dk.colors.gave,
                modifier = Modifier
                    .weight(1f)
                    .testTag(LEDGER_SELL_TAG),
            )
            DkButton(
                text = stringResource(R.string.ledger_buy),
                onClick = { onAddMove(true) },
                icon = DkIcons.ArrowDown,
                modifier = Modifier
                    .weight(1f)
                    .testTag(LEDGER_BUY_TAG),
            )
        }
    }
}

@Composable
private fun Header(name: String, unit: String, onBack: () -> Unit, onEdit: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Dk.colors.card)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    DkIcons.Back,
                    contentDescription = stringResource(R.string.product_ledger_back),
                    tint = Dk.colors.ink,
                )
            }
            Box(
                Modifier
                    .size(40.dp)
                    .background(Dk.colors.mintLight, MaterialTheme.shapes.small),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    DkIcons.Stock,
                    contentDescription = null,
                    tint = Dk.colors.primaryDark,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = Spacing.xs),
            ) {
                Text(
                    name,
                    modifier = Modifier.semantics { heading() },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Dk.colors.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(stringResource(R.string.ledger_unit, unit), fontSize = 12.sp, color = Dk.colors.muted)
            }
            IconButton(onClick = onEdit) {
                Icon(
                    DkIcons.Edit,
                    contentDescription = stringResource(R.string.product_ledger_edit),
                    tint = Dk.colors.ink,
                )
            }
        }
        HorizontalDivider(color = Dk.colors.line)
    }
}

@Composable
private fun Summary(state: ProductLedgerUiState.Ready, unit: String) {
    Column(
        Modifier
            .padding(start = Spacing.l, end = Spacing.l, top = Spacing.l)
            .fillMaxWidth()
            .background(Dk.colors.card, MaterialTheme.shapes.medium)
            .border(1.dp, Dk.colors.line, MaterialTheme.shapes.medium)
            .padding(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.ledger_in_stock),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Dk.colors.muted,
                )
                Text(
                    stringResource(R.string.stock_qty_unit, state.qty, unit),
                    modifier = Modifier.testTag(LEDGER_QTY_TAG),
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Dk.colors.ink,
                )
            }
            Box(
                Modifier
                    .padding(horizontal = 14.dp)
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(Dk.colors.line),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.ledger_value),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Dk.colors.muted,
                )
                Text(
                    state.value,
                    modifier = Modifier.testTag(LEDGER_VALUE_TAG),
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Dk.colors.primary,
                )
            }
        }
        val totals = stringResource(R.string.ledger_totals, state.bought, state.sold)
        Text(
            state.average?.let { stringResource(R.string.ledger_average, it, unit) + " · " + totals } ?: totals,
            modifier = Modifier
                .fillMaxWidth()
                .background(Dk.colors.mintPale, MaterialTheme.shapes.extraSmall)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            fontSize = 12.sp,
            color = Dk.colors.muted,
        )
    }
}

@Composable
private fun ColumnTitles() {
    Row(
        Modifier.padding(
            start = Spacing.l + Spacing.m,
            end = Spacing.l + Spacing.m,
            top = Spacing.m,
            bottom = Spacing.s,
        ),
    ) {
        Text(
            stringResource(R.string.ledger_col_date),
            modifier = Modifier.weight(1f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Dk.colors.muted,
        )
        val columns = listOf(
            R.string.ledger_col_in to QTY_COLUMN,
            R.string.ledger_col_out to QTY_COLUMN,
            R.string.ledger_col_after to AFTER_COLUMN,
        )
        columns.forEach { (label, width) ->
            Text(
                stringResource(label),
                modifier = Modifier.width(width),
                textAlign = TextAlign.End,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Dk.colors.muted,
            )
        }
    }
}

@Composable
private fun MoveLine(line: MoveLineUi, first: Boolean, last: Boolean, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    val corners = when {
        first && last -> shape
        first -> shape.copy(bottomStart = CornerSize(0), bottomEnd = CornerSize(0))
        last -> shape.copy(topStart = CornerSize(0), topEnd = CornerSize(0))
        else -> RoundedCornerShape(0)
    }
    val label = line.note ?: stringResource(if (line.stockIn) R.string.ledger_line_in else R.string.ledger_line_out)
    val text = line.cost?.let { stringResource(R.string.ledger_line_cost, label, it) } ?: label
    Column(Modifier.padding(horizontal = Spacing.l)) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Dk.colors.card, corners)
                .border(1.dp, Dk.colors.line, corners)
                .clickable(
                    onClickLabel = stringResource(R.string.ledger_open_move),
                    role = Role.Button,
                    onClick = onClick,
                )
                .heightIn(min = 56.dp)
                .padding(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(line.dateTime, fontSize = 12.sp, color = Dk.colors.muted, maxLines = 1)
                Text(
                    text,
                    fontSize = 14.sp,
                    color = Dk.colors.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            QtyCell(if (line.stockIn) line.qty else null, Dk.colors.primary)
            QtyCell(if (line.stockIn) null else line.qty, Dk.colors.gave)
            Text(
                line.after,
                modifier = Modifier
                    .width(AFTER_COLUMN)
                    .testTag(moveAfterTag(line.id)),
                textAlign = TextAlign.End,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = Dk.colors.ink,
            )
        }
    }
}

@Composable
private fun QtyCell(qty: String?, color: Color) {
    Text(
        qty ?: "–",
        modifier = Modifier.width(QTY_COLUMN),
        textAlign = TextAlign.End,
        fontSize = 15.sp,
        fontWeight = if (qty != null) FontWeight.SemiBold else FontWeight.Normal,
        color = if (qty != null) color else Dk.colors.muted,
    )
}

private val previewState = ProductLedgerUiState.Ready(
    productId = "p",
    name = "চাউল",
    unit = "বস্তা",
    qty = "১০",
    value = "৳৬০০",
    average = "৳৬০",
    bought = "২০",
    sold = "১০",
    lines = listOf(
        MoveLineUi("2", "১৫ ডিসে · দুপুর ১:২০", false, "ক্যাশে বেচা", null, "১০", "১০"),
        MoveLineUi("1", "১৪ ডিসে · সকাল ১০:০০", true, null, "৳১,২০০", "২০", "২০"),
    ),
)

@Preview(name = "Light", showBackground = true, heightDp = 800)
@Composable
private fun ProductLedgerLight() = DokandarTheme(darkTheme = false) {
    ProductLedgerScreen(previewState, {}, {}, {}, {})
}

@Preview(name = "Dark", showBackground = true, heightDp = 800)
@Composable
private fun ProductLedgerDark() = DokandarTheme(darkTheme = true) {
    ProductLedgerScreen(previewState, {}, {}, {}, {})
}
