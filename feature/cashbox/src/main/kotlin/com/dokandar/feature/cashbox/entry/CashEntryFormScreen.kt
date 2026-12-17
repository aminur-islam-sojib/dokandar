package com.dokandar.feature.cashbox.entry

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokandar.core.designsystem.component.DkButton
import com.dokandar.core.designsystem.component.DkConfirmDialog
import com.dokandar.core.designsystem.component.DkDeleteLinkedDialog
import com.dokandar.core.designsystem.component.DkKeypad
import com.dokandar.core.designsystem.component.DkLowCashDialog
import com.dokandar.core.designsystem.component.DkPastDatePickerDialog
import com.dokandar.core.designsystem.component.DkTextField
import com.dokandar.core.designsystem.component.DkTopBar
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.model.CashKind
import com.dokandar.core.domain.rules.CalcOp
import com.dokandar.core.domain.rules.CalcResult
import com.dokandar.core.domain.rules.Calculator
import com.dokandar.core.domain.rules.InputError
import com.dokandar.core.domain.rules.Limits
import com.dokandar.core.domain.rules.cashEffect
import com.dokandar.feature.cashbox.R
import kotlinx.datetime.LocalDate

/** Test tags for UI tests. */
const val CASH_ENTRY_AMOUNT_TAG = "cash_entry_amount"
const val CASH_ENTRY_AFTER_TAG = "cash_entry_after"

/** What S11 can be told to do, apart from note edits. */
data class CashEntryFormActions(
    val onClose: () -> Unit = {},
    val onKind: (CashKind) -> Unit = {},
    val onKey: (String) -> Unit = {},
    val onDateChange: (LocalDate) -> Unit = {},
    val onSave: () -> Unit = {},
    /** Only while editing: asks first; true also deletes the linked মালিক দিল. */
    val onDelete: (alsoOwnerIn: Boolean) -> Unit = {},
)

/** S11 route. [onFinish] gets the entry's ID after saving. */
@Composable
fun CashEntryFormRoute(
    onClose: () -> Unit,
    onFinish: (String) -> Unit,
    modifier: Modifier = Modifier,
    onDelete: (DeletedCash) -> Unit = {},
    viewModel: CashEntryFormViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val finish by rememberUpdatedState(onFinish)
    val deleted by rememberUpdatedState(onDelete)
    LaunchedEffect(viewModel) { viewModel.saved.collect { finish(it) } }
    LaunchedEffect(viewModel) { viewModel.deleted.collect { deleted(it) } }
    CashEntryFormScreen(
        state = state,
        note = viewModel.note,
        actions = CashEntryFormActions(
            onClose = onClose,
            onKind = viewModel::selectKind,
            onKey = viewModel::press,
            onDateChange = { viewModel.setDate(it) },
            onSave = viewModel::save,
            onDelete = { viewModel.delete(it) },
        ),
        modifier = modifier,
    )
    state.lowCash?.let { low ->
        DkLowCashDialog(
            cashInHand = signedMoney(low.cashInHand, state.bangla),
            amount = BnFormat.money(low.outAmount, state.bangla),
            shortfall = BnFormat.money(low.shortfall, state.bangla),
            onOwnerIn = viewModel::coverWithOwnerIn,
            onSaveAnyway = viewModel::saveDespiteLowCash,
            onDismiss = viewModel::dismissLowCash,
        )
    }
}

@Composable
fun CashEntryFormScreen(
    state: CashEntryFormUiState,
    note: TextFieldState,
    actions: CashEntryFormActions,
    modifier: Modifier = Modifier,
) {
    val focus = LocalFocusManager.current
    var noteFocused by remember { mutableStateOf(false) }
    val tone = if (state.cashIn) Dk.colors.primary else Dk.colors.gave
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    if (confirmDelete && state.linkedOwnerIn != null) {
        DkDeleteLinkedDialog(
            title = stringResource(R.string.cash_entry_delete_title),
            ownerIn = BnFormat.money(state.linkedOwnerIn, state.bangla),
            onDeleteBoth = {
                confirmDelete = false
                actions.onDelete(true)
            },
            onKeepOwnerIn = {
                confirmDelete = false
                actions.onDelete(false)
            },
            onDismiss = { confirmDelete = false },
        )
    } else if (confirmDelete) {
        DkConfirmDialog(
            title = stringResource(R.string.cash_entry_delete_title),
            message = stringResource(R.string.cash_entry_delete_message),
            confirmText = stringResource(R.string.cash_entry_delete_confirm),
            cancelText = stringResource(R.string.cash_entry_delete_cancel),
            onConfirm = {
                confirmDelete = false
                actions.onDelete(false)
            },
            onDismiss = { confirmDelete = false },
        )
    }
    Column(
        modifier
            .fillMaxSize()
            .background(Dk.colors.background)
            .imePadding(),
    ) {
        DkTopBar(
            title = stringResource(
                when {
                    state.kind == CashKind.OPENING_CASH -> R.string.cash_entry_title_opening
                    state.kind == CashKind.ADJUSTMENT -> R.string.cash_entry_title_adjust
                    state.editing -> R.string.cash_entry_title_edit
                    else -> R.string.cash_entry_title
                },
            ),
            onBackClick = actions.onClose,
            backLabel = stringResource(R.string.cash_entry_back),
            actions = {
                if (state.editing) {
                    IconButton(onClick = { confirmDelete = true }, enabled = state.ready && !state.saving) {
                        Icon(
                            DkIcons.Delete,
                            contentDescription = stringResource(R.string.cash_entry_delete),
                            tint = Dk.colors.gave,
                        )
                    }
                }
            },
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.l, end = Spacing.l, top = Spacing.m, bottom = Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            if (!state.kindFixed) {
                KindChips(state, onKind = {
                    focus.clearFocus()
                    actions.onKind(it)
                })
            }
            AmountCard(state, tone, selected = !noteFocused, onClick = { focus.clearFocus() })
            state.error?.let {
                Text(stringResource(it.message), style = MaterialTheme.typography.bodySmall, color = Dk.colors.gave)
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Dk.colors.mintPale, MaterialTheme.shapes.small)
                    .padding(horizontal = 14.dp, vertical = Spacing.m),
            ) {
                Text(
                    stringResource(R.string.cash_entry_after),
                    modifier = Modifier.weight(1f),
                    fontSize = 14.sp,
                    color = Dk.colors.ink,
                )
                Text(
                    signedMoney(state.cashAfter, state.bangla),
                    modifier = Modifier.testTag(CASH_ENTRY_AFTER_TAG),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (state.cashAfter < 0) Dk.colors.gave else Dk.colors.ink,
                )
            }
            DkTextField(
                state = note,
                label = stringResource(R.string.cash_entry_note),
                placeholder = stringResource(R.string.cash_entry_note_hint),
                modifier = Modifier.onFocusChanged { noteFocused = it.hasFocus },
                maxLength = Limits.MAX_NOTE_LENGTH,
                onKeyboardAction = { focus.clearFocus() },
            )
            DateChip(state, actions.onDateChange)
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(Dk.colors.card)
                .navigationBarsPadding(),
        ) {
            HorizontalDivider(color = Dk.colors.line)
            Column(
                Modifier.padding(start = Spacing.m, end = Spacing.m, top = 10.dp, bottom = Spacing.l),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // The system keyboard replaces the keypad while the note is being typed.
                if (!noteFocused) DkKeypad(state.bangla, actions.onKey)
                DkButton(
                    text = stringResource(R.string.cash_entry_save),
                    onClick = actions.onSave,
                    enabled = state.ready && !state.saving && state.result !is CalcResult.Error,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KindChips(state: CashEntryFormUiState, onKind: (CashKind) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.cash_entry_type),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = Dk.colors.muted,
        )
        FlowRow(
            modifier = Modifier.semantics { selectableGroup() },
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            CASH_ENTRY_KINDS.forEach { kind ->
                KindChip(kind, selected = state.kind == kind, onClick = { onKind(kind) })
            }
        }
        Text(
            stringResource(if (state.cashIn) R.string.cash_entry_hint_in else R.string.cash_entry_hint_out),
            fontSize = 13.sp,
            color = if (state.cashIn) Dk.colors.primary else Dk.colors.gave,
        )
    }
}

@Composable
private fun KindChip(kind: CashKind, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val cashIn = cashEffect(kind, 1) > 0
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .height(40.dp)
                .clip(shape)
                .background(if (selected) Dk.colors.mintLight else Dk.colors.card)
                .border(1.dp, if (selected) Dk.colors.mintLight else Dk.colors.line, shape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                if (cashIn) "+" else "−",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = if (cashIn) Dk.colors.primary else Dk.colors.gave,
            )
            Text(
                stringResource(kind.label),
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) Dk.colors.primaryDark else Dk.colors.ink,
            )
        }
    }
}

@Composable
private fun AmountCard(state: CashEntryFormUiState, tone: Color, selected: Boolean, onClick: () -> Unit) {
    val result = state.result
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(Dk.colors.card)
            .border(if (selected) 2.dp else 1.dp, if (selected) tone else Dk.colors.line, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.l, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            stringResource(R.string.cash_entry_amount),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = Dk.colors.muted,
        )
        if (Calculator.hasOperator(state.expr)) {
            Text(showExpr(state.expr, state.bangla), fontSize = 14.sp, color = Dk.colors.muted)
        }
        Text(
            when (result) {
                is CalcResult.Ok -> BnFormat.money(result.paisa, state.bangla)
                CalcResult.Empty -> BnFormat.money(0, state.bangla)
                is CalcResult.Error -> "–"
            },
            modifier = Modifier.testTag(CASH_ENTRY_AMOUNT_TAG),
            fontSize = 32.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (result is CalcResult.Empty) Dk.colors.muted else tone,
        )
    }
}

@Composable
private fun DateChip(state: CashEntryFormUiState, onPick: (LocalDate) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val short = BnFormat.shortDate(state.date, state.bangla)
    val text = if (state.date == state.today) stringResource(R.string.cash_entry_date_today, short) else short
    val label = stringResource(R.string.cash_entry_date_change, text)
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .clickable(onClick = { picking = true })
            .semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .height(40.dp)
                .clip(shape)
                .background(Dk.colors.card)
                .border(1.dp, Dk.colors.line, shape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(DkIcons.Calendar, contentDescription = null, tint = Dk.colors.primary, modifier = Modifier.size(18.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Dk.colors.ink)
        }
    }
    if (picking) {
        DkPastDatePickerDialog(
            today = state.today,
            selected = state.date,
            onPick = onPick,
            onDismiss = { picking = false },
        )
    }
}

/** "৳৮০০", or "−৳২০০" below zero. */
internal fun signedMoney(paisa: Long, bangla: Boolean): String =
    (if (paisa < 0) "−" else "") + BnFormat.money(paisa, bangla)

private fun showExpr(expr: String, bangla: Boolean): String =
    BnFormat.digits(expr.map { if (it in CalcOp.ALL) " $it " else "$it" }.joinToString(""), bangla)

/** Chip and row names; also used by S10's drill-down. */
internal val CashKind.label: Int
    get() = when (this) {
        CashKind.CASH_SALE -> R.string.cashbox_row_cash_sale
        CashKind.CASH_PURCHASE -> R.string.cashbox_row_cash_purchase
        CashKind.EXPENSE -> R.string.cashbox_row_expense
        CashKind.OWNER_IN -> R.string.cashbox_row_owner_in
        CashKind.OWNER_OUT -> R.string.cashbox_row_owner_out
        CashKind.OPENING_CASH -> R.string.cashbox_row_opening
        CashKind.ADJUSTMENT -> R.string.cash_entry_title_adjust
    }

private val InputError.message: Int
    get() = when (this) {
        InputError.AMOUNT_ZERO -> R.string.cash_entry_error_zero
        InputError.AMOUNT_NEGATIVE -> R.string.cash_entry_error_negative
        InputError.AMOUNT_TOO_LARGE -> R.string.cash_entry_error_too_large
        InputError.DIVIDE_BY_ZERO -> R.string.cash_entry_error_divide_zero
        InputError.FUTURE_DATE -> R.string.cash_entry_error_future
        InputError.NOTE_TOO_LONG -> R.string.cash_entry_error_note
        else -> R.string.cash_entry_error_invalid
    }

private fun previewState(kind: CashKind) = CashEntryFormUiState(
    ready = true,
    kind = kind,
    expr = "800",
    date = LocalDate(2026, 12, 15),
    today = LocalDate(2026, 12, 15),
    cashBefore = 80_000,
)

@Composable
private fun Preview(dark: Boolean, kind: CashKind) = DokandarTheme(darkTheme = dark) {
    CashEntryFormScreen(previewState(kind), rememberTextFieldState(), CashEntryFormActions())
}

@Preview(name = "Sale light", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun CashEntrySaleLight() = Preview(dark = false, kind = CashKind.CASH_SALE)

@Preview(name = "Sale dark", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun CashEntrySaleDark() = Preview(dark = true, kind = CashKind.CASH_SALE)

@Preview(name = "Expense light", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun CashEntryExpenseLight() = Preview(dark = false, kind = CashKind.EXPENSE)

@Preview(name = "Expense dark", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun CashEntryExpenseDark() = Preview(dark = true, kind = CashKind.EXPENSE)
