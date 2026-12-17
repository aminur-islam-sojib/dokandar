package com.dokandar.feature.cashbox.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokandar.core.designsystem.component.DkButton
import com.dokandar.core.designsystem.component.DkFab
import com.dokandar.core.designsystem.component.DkKeypad
import com.dokandar.core.designsystem.component.DkPastDatePickerDialog
import com.dokandar.core.designsystem.component.DkSnackbarHost
import com.dokandar.core.designsystem.component.DkTextButton
import com.dokandar.core.designsystem.component.HIDDEN_AMOUNT
import com.dokandar.core.designsystem.component.showUndo
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.model.CashRow
import com.dokandar.core.domain.rules.CalcOp
import com.dokandar.core.domain.rules.CalcResult
import com.dokandar.core.domain.rules.Calculator
import com.dokandar.core.domain.rules.InputError
import com.dokandar.feature.cashbox.R
import com.dokandar.feature.cashbox.entry.DeletedCash
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** Test tags for UI tests. */
const val CASHBOX_PREVIOUS_TAG = "cashbox_previous_day"
const val CASHBOX_NEXT_TAG = "cashbox_next_day"
const val CASHBOX_DATE_TAG = "cashbox_date"
const val CASHBOX_IN_HAND_TAG = "cashbox_in_hand"
const val CASHBOX_SALE_TAG = "cashbox_sale"
const val CASHBOX_TOTAL_IN_TAG = "cashbox_total_in"
const val CASHBOX_TOTAL_OUT_TAG = "cashbox_total_out"
const val CASHBOX_OPENING_TAG = "cashbox_opening"
const val CASHBOX_OPENING_AMOUNT_TAG = "cashbox_opening_amount"
const val CASHBOX_SHEET_TAG = "cashbox_sheet"

/** Tag of one breakdown row's amount. */
fun cashRowTag(row: CashRow) = "cashbox_row_${row.name.lowercase()}"

/**
 * S10 route. [onAddEntry] opens S11 for the date on screen; a drill-down line opens S11
 * ([onOpenCashEntry]) or, for a party entry, S07 ([onOpenPartyEntry]). [deletedCash] is an entry
 * S11 just deleted: S10 offers আনডু for it, then calls [onConsumeDeletedCash].
 */
@Composable
fun CashboxHomeRoute(
    onAddEntry: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    onOpenCashEntry: (String) -> Unit = {},
    onOpenPartyEntry: (partyId: String, txnId: String) -> Unit = { _, _ -> },
    deletedCash: DeletedCash? = null,
    onConsumeDeletedCash: () -> Unit = {},
    viewModel: CashboxHomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val opening by viewModel.opening.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val entryDeleted = stringResource(R.string.cashbox_entry_deleted)
    val undo = stringResource(R.string.cashbox_undo)
    val consume by rememberUpdatedState(onConsumeDeletedCash)
    LaunchedEffect(deletedCash) {
        val deleted = deletedCash ?: return@LaunchedEffect
        consume()
        // A scope that outlives this effect: clearing the key above would otherwise cancel the snackbar.
        scope.launch {
            if (snackbar.showUndo(entryDeleted, undo)) viewModel.restoreEntry(deleted.entryId, deleted.ownerInId)
        }
    }
    Box(modifier.fillMaxSize()) {
        CashboxHomeScreen(
            state = state,
            onEyeClick = viewModel::toggleAmounts,
            onPreviousDay = viewModel::previousDay,
            onNextDay = viewModel::nextDay,
            onPickDate = viewModel::setDate,
            onEntryClick = { (state as? CashboxUiState.Ready)?.let { onAddEntry(it.date) } },
            onRowClick = viewModel::openRow,
            onCloseSheet = viewModel::closeRow,
            onItemClick = { item ->
                viewModel.closeRow()
                when {
                    item.cashEntryId != null -> onOpenCashEntry(item.cashEntryId)
                    item.partyId != null && item.txnId != null -> onOpenPartyEntry(item.partyId, item.txnId)
                }
            },
        )
        DkSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 88.dp))
        val prompt = opening
        val ready = state as? CashboxUiState.Ready
        if (prompt != null && ready != null) {
            OpeningPrompt(
                prompt = prompt,
                bangla = ready.bangla,
                onKey = viewModel::pressOpening,
                onSave = viewModel::saveOpening,
                onLater = viewModel::skipOpening,
            )
        }
    }
}

@Composable
fun CashboxHomeScreen(
    state: CashboxUiState,
    onEyeClick: () -> Unit,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onPickDate: (LocalDate) -> Unit,
    onEntryClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRowClick: (CashRow) -> Unit = {},
    onCloseSheet: () -> Unit = {},
    onItemClick: (CashItemUi) -> Unit = {},
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    Box(
        modifier
            .fillMaxSize()
            .background(Dk.colors.background),
    ) {
        if (state is CashboxUiState.Ready) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 96.dp),
            ) {
                Header(state, onEyeClick, onPreviousDay, onNextDay, onDateClick = { picking = true })
                Column(
                    Modifier.padding(horizontal = Spacing.l, vertical = Spacing.l),
                    verticalArrangement = Arrangement.spacedBy(Spacing.m),
                ) {
                    RowsCard(
                        title = stringResource(R.string.cashbox_in_title),
                        total = state.totalIn,
                        totalTag = CASHBOX_TOTAL_IN_TAG,
                        rows = state.inRows,
                        cashIn = true,
                        state = state,
                        onRowClick = onRowClick,
                    )
                    RowsCard(
                        title = stringResource(R.string.cashbox_out_title),
                        total = state.totalOut,
                        totalTag = CASHBOX_TOTAL_OUT_TAG,
                        rows = state.outRows,
                        cashIn = false,
                        state = state,
                        onRowClick = onRowClick,
                    )
                }
            }
            DkFab(
                text = stringResource(R.string.cashbox_entry),
                onClick = onEntryClick,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(Spacing.l),
            )
            state.sheet?.let { sheet ->
                RowSheet(sheet, hidden = state.amountsHidden, onClose = onCloseSheet, onItemClick = onItemClick)
            }
            if (picking) {
                DkPastDatePickerDialog(
                    today = state.today,
                    selected = state.date,
                    onPick = {
                        picking = false
                        onPickDate(it)
                    },
                    onDismiss = { picking = false },
                )
            }
        }
    }
}

@Composable
private fun Header(
    state: CashboxUiState.Ready,
    onEyeClick: () -> Unit,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onDateClick: () -> Unit,
) {
    fun shown(s: String) = if (state.amountsHidden) HIDDEN_AMOUNT else s
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Dk.colors.heroFrom, Dk.colors.heroTo)))
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Row(Modifier.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.cashbox_title),
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                color = Dk.colors.ink,
            )
            IconButton(onClick = onEyeClick) {
                Icon(
                    imageVector = if (state.amountsHidden) DkIcons.EyeOff else DkIcons.Eye,
                    contentDescription = stringResource(
                        if (state.amountsHidden) R.string.cashbox_show_amounts else R.string.cashbox_hide_amounts,
                    ),
                    tint = Dk.colors.ink,
                )
            }
        }
        DateSwitcher(state, onPreviousDay, onNextDay, onDateClick)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Dk.colors.greenCard, MaterialTheme.shapes.medium)
                .padding(Spacing.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.cashbox_in_hand), fontSize = 13.sp, color = Dk.colors.onGreenCard)
                Text(
                    shown((if (state.cashNegative) "−" else "") + state.cashInHand),
                    modifier = Modifier.testTag(CASHBOX_IN_HAND_TAG),
                    fontSize = 32.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.Bold,
                    color = Dk.colors.onGreenCard,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    stringResource(
                        if (state.dayName == DayName.TODAY) R.string.cashbox_sale else R.string.cashbox_day_sale,
                    ),
                    fontSize = 12.sp,
                    color = Dk.colors.onGreenCard,
                )
                Text(
                    shown(state.sale),
                    modifier = Modifier.testTag(CASHBOX_SALE_TAG),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Dk.colors.onGreenCard,
                )
            }
        }
    }
}

@Composable
private fun DateSwitcher(
    state: CashboxUiState.Ready,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onDateClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Dk.colors.card, MaterialTheme.shapes.small)
            .border(1.dp, Dk.colors.line, MaterialTheme.shapes.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPreviousDay, modifier = Modifier.testTag(CASHBOX_PREVIOUS_TAG)) {
            Icon(
                DkIcons.ChevronLeft,
                contentDescription = stringResource(R.string.cashbox_previous_day),
                tint = Dk.colors.primary,
            )
        }
        val name = when (state.dayName) {
            DayName.TODAY -> stringResource(R.string.cashbox_today)
            DayName.YESTERDAY -> stringResource(R.string.cashbox_yesterday)
            DayName.OTHER -> null
        }
        val pick = stringResource(R.string.cashbox_pick_date)
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(onClickLabel = pick, role = Role.Button, onClick = onDateClick)
                .padding(vertical = Spacing.xs)
                .testTag(CASHBOX_DATE_TAG),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (name != null) {
                Text(name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Dk.colors.ink)
                Text(state.dateText, fontSize = 12.sp, color = Dk.colors.muted)
            } else {
                Text(state.dateText, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Dk.colors.ink)
            }
        }
        IconButton(
            onClick = onNextDay,
            enabled = state.canGoForward,
            modifier = Modifier.testTag(CASHBOX_NEXT_TAG),
        ) {
            Icon(
                DkIcons.ChevronRight,
                contentDescription = stringResource(R.string.cashbox_next_day),
                tint = if (state.canGoForward) Dk.colors.primary else Dk.colors.off,
            )
        }
    }
}

@Composable
private fun RowsCard(
    title: String,
    total: String,
    totalTag: String,
    rows: List<CashRowUi>,
    cashIn: Boolean,
    state: CashboxUiState.Ready,
    onRowClick: (CashRow) -> Unit,
) {
    val tone = if (cashIn) Dk.colors.primary else Dk.colors.gave
    val openLabel = stringResource(R.string.cashbox_sheet_open)
    fun shown(s: String) = if (state.amountsHidden) HIDDEN_AMOUNT else s
    Column(
        Modifier
            .fillMaxWidth()
            .background(Dk.colors.card, MaterialTheme.shapes.medium)
            .border(1.dp, Dk.colors.line, MaterialTheme.shapes.medium),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Dk.colors.mintPale,
                    MaterialTheme.shapes.medium.copy(
                        bottomStart = CornerSize(0.dp),
                        bottomEnd = CornerSize(0.dp),
                    ),
                )
                .padding(horizontal = Spacing.l, vertical = Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = Dk.colors.ink,
            )
            Text(
                shown(total),
                modifier = Modifier.testTag(totalTag),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = tone,
            )
        }
        rows.forEachIndexed { i, row ->
            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = Spacing.l), color = Dk.colors.line)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(onClickLabel = openLabel, role = Role.Button) { onRowClick(row.row) }
                    .padding(horizontal = Spacing.l, vertical = Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(row.row.label), fontSize = 15.sp, color = Dk.colors.ink)
                    if (row.parties.isNotEmpty()) {
                        val names = row.parties.joinToString(", ") +
                            (row.moreParties?.let { " " + stringResource(R.string.cashbox_more_parties, it) } ?: "")
                        Text(
                            names,
                            modifier = Modifier.padding(start = Spacing.s),
                            fontSize = 13.sp,
                            color = Dk.colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    shown(row.amount),
                    modifier = Modifier
                        .padding(start = Spacing.s)
                        .testTag(cashRowTag(row.row)),
                    fontSize = 15.sp,
                    fontWeight = if (row.zero) FontWeight.Normal else FontWeight.SemiBold,
                    color = if (row.zero) Dk.colors.muted else tone,
                )
            }
        }
    }
}

private val CashRow.label: Int
    get() = when (this) {
        CashRow.OPENING -> R.string.cashbox_row_opening
        CashRow.CASH_SALE -> R.string.cashbox_row_cash_sale
        CashRow.DUE_COLLECTED -> R.string.cashbox_row_due_collected
        CashRow.OWNER_IN -> R.string.cashbox_row_owner_in
        CashRow.ADJUST_IN -> R.string.cashbox_row_adjust_in
        CashRow.CASH_PURCHASE -> R.string.cashbox_row_cash_purchase
        CashRow.EXPENSE -> R.string.cashbox_row_expense
        CashRow.SUPPLIER_PAYMENT -> R.string.cashbox_row_supplier_payment
        CashRow.OWNER_OUT -> R.string.cashbox_row_owner_out
        CashRow.ADJUST_OUT -> R.string.cashbox_row_adjust_out
    }

/** US-13: the day's entries of one row. Cash entries open S11; party entries open S07. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RowSheet(sheet: CashSheetUi, hidden: Boolean, onClose: () -> Unit, onItemClick: (CashItemUi) -> Unit) {
    val tone = if (sheet.row.cashIn) Dk.colors.primary else Dk.colors.gave
    fun shown(s: String) = if (hidden) HIDDEN_AMOUNT else s
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Dk.colors.card,
        modifier = Modifier.testTag(CASHBOX_SHEET_TAG),
    ) {
        Column(Modifier.padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.xl)) {
            Row(Modifier.padding(bottom = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(sheet.row.label),
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    color = Dk.colors.ink,
                )
                Text(shown(sheet.total), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = tone)
            }
            if (sheet.items.isEmpty()) {
                Text(
                    stringResource(R.string.cashbox_sheet_empty),
                    modifier = Modifier.padding(vertical = Spacing.l),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Dk.colors.muted,
                )
            }
            val partyNote = stringResource(R.string.cashbox_sheet_party_note)
            val editLabel = stringResource(R.string.cashbox_sheet_edit)
            sheet.items.forEachIndexed { i, item ->
                if (i > 0) HorizontalDivider(color = Dk.colors.line)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(onClickLabel = editLabel, role = Role.Button) { onItemClick(item) }
                        .padding(vertical = Spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.party ?: item.note ?: item.time,
                            fontSize = 15.sp,
                            fontWeight = if (item.party != null) FontWeight.SemiBold else FontWeight.Normal,
                            color = Dk.colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val sub = listOfNotNull(
                            item.time.takeIf { item.party != null || item.note != null },
                            item.note.takeIf { item.party != null },
                            partyNote.takeIf { item.party != null },
                        ).joinToString(" · ")
                        if (sub.isNotEmpty()) {
                            Text(
                                sub,
                                fontSize = 12.sp,
                                color = Dk.colors.muted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Text(
                        shown(item.amount),
                        modifier = Modifier.padding(horizontal = Spacing.s),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = tone,
                    )
                    Icon(DkIcons.ChevronRight, contentDescription = null, tint = Dk.colors.muted)
                }
            }
        }
    }
}

/** US-12: asked once, on the first visit. A scrim over S10 with a bottom card and the keypad. */
@Composable
private fun OpeningPrompt(
    prompt: OpeningPromptUi,
    bangla: Boolean,
    onKey: (String) -> Unit,
    onSave: () -> Unit,
    onLater: () -> Unit,
) {
    BackHandler(onBack = onLater)
    Box(
        Modifier
            .fillMaxSize()
            .background(Dk.colors.ink.copy(alpha = 0.45f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .testTag(CASHBOX_OPENING_TAG),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(
                    Dk.colors.card,
                    MaterialTheme.shapes.large.copy(
                        bottomStart = CornerSize(0.dp),
                        bottomEnd = CornerSize(0.dp),
                    ),
                )
                .padding(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Text(
                stringResource(R.string.cashbox_opening_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                color = Dk.colors.ink,
            )
            Text(
                stringResource(R.string.cashbox_opening_hint),
                style = MaterialTheme.typography.bodySmall,
                color = Dk.colors.muted,
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, Dk.colors.primary, MaterialTheme.shapes.small)
                    .padding(horizontal = Spacing.l, vertical = Spacing.s),
                horizontalAlignment = Alignment.End,
            ) {
                val result = prompt.result
                if (Calculator.hasOperator(prompt.expr)) {
                    Text(showExpr(prompt.expr, bangla), fontSize = 13.sp, color = Dk.colors.muted)
                }
                Text(
                    when (result) {
                        is CalcResult.Ok -> BnFormat.money(result.paisa, bangla)
                        CalcResult.Empty -> BnFormat.money(0, bangla)
                        is CalcResult.Error -> "–"
                    },
                    modifier = Modifier.testTag(CASHBOX_OPENING_AMOUNT_TAG),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (result is CalcResult.Empty) Dk.colors.muted else Dk.colors.primary,
                )
                prompt.error?.let {
                    Text(stringResource(it.message), fontSize = 12.sp, color = Dk.colors.gave)
                }
            }
            DkKeypad(bangla = bangla, onKey = onKey)
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DkTextButton(text = stringResource(R.string.cashbox_opening_later), onClick = onLater)
                DkButton(
                    text = stringResource(R.string.cashbox_opening_save),
                    onClick = onSave,
                    enabled = prompt.paisa != null && !prompt.saving,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun showExpr(expr: String, bangla: Boolean): String =
    BnFormat.digits(expr.map { if (it in CalcOp.ALL) " $it " else "$it" }.joinToString(""), bangla)

private val InputError.message: Int
    get() = when (this) {
        InputError.AMOUNT_TOO_LARGE -> R.string.cashbox_error_too_large
        else -> R.string.cashbox_error_invalid
    }

private fun previewState(hidden: Boolean = false) = CashboxUiState.Ready(
    date = LocalDate(2026, 12, 15),
    today = LocalDate(2026, 12, 16),
    dayName = DayName.YESTERDAY,
    dateText = BnFormat.dayMonthWeekday(LocalDate(2026, 12, 15)),
    cashInHand = BnFormat.money(80_000),
    cashNegative = false,
    sale = BnFormat.money(80_000),
    totalIn = BnFormat.money(180_000),
    totalOut = BnFormat.money(100_000),
    inRows = listOf(
        CashRowUi(CashRow.CASH_SALE, BnFormat.money(80_000), zero = false),
        CashRowUi(CashRow.DUE_COLLECTED, BnFormat.money(0), zero = true),
        CashRowUi(CashRow.OWNER_IN, BnFormat.money(100_000), zero = false),
    ),
    outRows = listOf(
        CashRowUi(CashRow.CASH_PURCHASE, BnFormat.money(0), zero = true),
        CashRowUi(CashRow.EXPENSE, BnFormat.money(0), zero = true),
        CashRowUi(CashRow.SUPPLIER_PAYMENT, BnFormat.money(100_000), zero = false, parties = listOf("প্রাণ")),
        CashRowUi(CashRow.OWNER_OUT, BnFormat.money(0), zero = true),
    ),
    bangla = true,
    amountsHidden = hidden,
)

@Composable
private fun Preview(dark: Boolean, opening: Boolean = false) = DokandarTheme(darkTheme = dark) {
    Box(Modifier.fillMaxSize()) {
        CashboxHomeScreen(previewState(), {}, {}, {}, {}, {})
        if (opening) OpeningPrompt(OpeningPromptUi("1500"), true, {}, {}, {})
    }
}

@Preview(name = "Light", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun CashboxHomeLight() = Preview(dark = false)

@Preview(name = "Dark", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun CashboxHomeDark() = Preview(dark = true)

@Preview(name = "Opening light", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun CashboxOpeningLight() = Preview(dark = false, opening = true)

@Preview(name = "Opening dark", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun CashboxOpeningDark() = Preview(dark = true, opening = true)
