package com.dokandar.feature.stock.move

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokandar.core.designsystem.component.DkBanner
import com.dokandar.core.designsystem.component.DkButton
import com.dokandar.core.designsystem.component.DkConfirmDialog
import com.dokandar.core.designsystem.component.DkPastDatePickerDialog
import com.dokandar.core.designsystem.component.DkSegmented
import com.dokandar.core.designsystem.component.DkTextButton
import com.dokandar.core.designsystem.component.DkTextField
import com.dokandar.core.designsystem.component.DkTopBar
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.rules.InputError
import com.dokandar.core.domain.rules.Limits
import com.dokandar.feature.stock.R
import com.dokandar.feature.stock.ui.unitLabel
import kotlinx.datetime.LocalDate

const val MOVE_AFTER_TAG = "move_after"

/** The S16 form's actions. */
@Immutable
data class StockMoveFormActions(
    val onBack: () -> Unit = {},
    val onStockIn: (Boolean) -> Unit = {},
    val onPickDate: (LocalDate) -> Unit = {},
    val onSave: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onDismissDeleteBlocked: () -> Unit = {},
)

@Composable
fun StockMoveFormRoute(
    onBack: () -> Unit,
    onFinish: () -> Unit,
    onDelete: (moveId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StockMoveFormViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val finish by rememberUpdatedState(onFinish)
    val deleted by rememberUpdatedState(onDelete)
    LaunchedEffect(viewModel) { viewModel.saved.collect { finish() } }
    LaunchedEffect(viewModel) { viewModel.deleted.collect { deleted(it) } }
    StockMoveFormScreen(
        state = state,
        qty = viewModel.qty,
        cost = viewModel.cost,
        note = viewModel.note,
        actions = StockMoveFormActions(
            onBack = onBack,
            onStockIn = viewModel::setStockIn,
            onPickDate = viewModel::setDate,
            onSave = viewModel::save,
            onDelete = viewModel::delete,
            onDismissDeleteBlocked = viewModel::dismissDeleteBlocked,
        ),
        modifier = modifier,
    )
}

/** S16: কেনা or বেচা, quantity with the unit, total cost for a purchase, note and date. */
@Composable
fun StockMoveFormScreen(
    state: StockMoveFormUiState,
    qty: TextFieldState,
    cost: TextFieldState,
    note: TextFieldState,
    actions: StockMoveFormActions,
    modifier: Modifier = Modifier,
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val unit = unitLabel(state.unit)
    Column(
        modifier
            .fillMaxSize()
            .background(Dk.colors.background)
            .imePadding(),
    ) {
        DkTopBar(
            title = state.productName,
            subtitle = stringResource(R.string.move_in_stock, state.inStock, unit).takeIf { state.ready },
            onBackClick = actions.onBack,
            backLabel = stringResource(R.string.move_back),
            actions = {
                if (state.editing) {
                    IconButton(onClick = { confirmDelete = true }, enabled = state.ready && !state.saving) {
                        Icon(
                            DkIcons.Delete,
                            contentDescription = stringResource(R.string.move_delete),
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
                .padding(horizontal = Spacing.l, vertical = Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            val buy = Dk.colors.primary
            val sell = Dk.colors.gave
            DkSegmented(
                options = listOf(stringResource(R.string.move_buy), stringResource(R.string.move_sell)),
                selectedIndex = if (state.stockIn) 0 else 1,
                onSelect = { actions.onStockIn(it == 0) },
                accent = { if (it == 0) buy else sell },
            )
            DkTextField(
                state = qty,
                label = stringResource(R.string.move_qty),
                error = when {
                    state.qtyError != null -> stringResource(state.qtyError.message)
                    state.tooMuch != null -> stringResource(R.string.move_error_too_much, state.tooMuch, unit)
                    else -> null
                },
                keyboardType = KeyboardType.Decimal,
                maxLength = 12,
                suffix = unit,
            )
            if (state.stockIn) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    DkTextField(
                        state = cost,
                        label = stringResource(R.string.move_cost),
                        error = state.costError?.let { stringResource(it.message) },
                        keyboardType = KeyboardType.Decimal,
                        maxLength = 16,
                    )
                    if (state.perUnit != null && state.afterValue != null && state.costError == null) {
                        Text(
                            stringResource(R.string.move_cost_help, unit, state.perUnit, state.afterValue),
                            modifier = Modifier
                                .padding(horizontal = Spacing.xs)
                                .testTag(MOVE_AFTER_TAG),
                            fontSize = 12.sp,
                            color = Dk.colors.muted,
                        )
                    }
                }
            } else if (state.afterQty != null && state.afterValue != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Dk.colors.mintPale, MaterialTheme.shapes.small)
                        .padding(horizontal = 14.dp, vertical = Spacing.m),
                ) {
                    Text(
                        stringResource(R.string.move_after_sale),
                        modifier = Modifier.weight(1f),
                        fontSize = 14.sp,
                        color = Dk.colors.ink,
                    )
                    Text(
                        stringResource(R.string.move_after_value, state.afterQty, unit, state.afterValue),
                        modifier = Modifier.testTag(MOVE_AFTER_TAG),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Dk.colors.ink,
                    )
                }
            }
            state.laterSale?.let {
                DkBanner(
                    stringResource(R.string.move_error_later_sale, it.date, it.available, unit),
                    icon = DkIcons.Warning,
                )
            }
            DkTextField(
                state = note,
                label = stringResource(R.string.move_note),
                placeholder = stringResource(R.string.move_note_hint),
                error = state.noteError?.let { stringResource(R.string.move_error_note) },
                maxLength = Limits.MAX_NOTE_LENGTH + 1,
            )
            DateChip(state, actions.onPickDate)
        }
        DkButton(
            text = stringResource(R.string.move_save),
            onClick = actions.onSave,
            enabled = state.ready && !state.saving && !state.blocked,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.xl),
        )
    }
    if (confirmDelete) {
        DkConfirmDialog(
            title = stringResource(R.string.move_delete_title),
            message = stringResource(R.string.move_delete_message),
            confirmText = stringResource(R.string.move_delete_confirm),
            cancelText = stringResource(R.string.move_cancel),
            onConfirm = {
                confirmDelete = false
                actions.onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
    state.deleteBlocked?.let {
        AlertDialog(
            onDismissRequest = actions.onDismissDeleteBlocked,
            containerColor = Dk.colors.card,
            title = {
                Text(
                    stringResource(R.string.move_delete_blocked),
                    color = Dk.colors.ink,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(
                    stringResource(R.string.move_delete_blocked_message, it.date, it.available, unit),
                    color = Dk.colors.ink,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                DkTextButton(text = stringResource(R.string.move_ok), onClick = actions.onDismissDeleteBlocked)
            },
        )
    }
}

@Composable
private fun DateChip(state: StockMoveFormUiState, onPick: (LocalDate) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val short = BnFormat.shortDate(state.date, state.bangla)
    val text = if (state.date == state.today) stringResource(R.string.move_date_today, short) else short
    val label = stringResource(R.string.move_date_change, text)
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
            onPick = {
                picking = false
                onPick(it)
            },
            onDismiss = { picking = false },
        )
    }
}

private val InputError.message: Int
    get() = when (this) {
        InputError.QTY_ZERO -> R.string.product_error_qty_zero
        InputError.QTY_TOO_LARGE -> R.string.product_error_qty_large
        InputError.QTY_TOO_MANY_DECIMALS -> R.string.product_error_qty_decimals
        InputError.COST_MISSING -> R.string.product_error_cost_missing
        InputError.AMOUNT_ZERO -> R.string.product_error_cost_zero
        InputError.AMOUNT_TOO_LARGE -> R.string.product_error_cost_large
        InputError.AMOUNT_TOO_MANY_DECIMALS -> R.string.product_error_cost_decimals
        InputError.AMOUNT_INVALID, InputError.AMOUNT_NEGATIVE -> R.string.product_error_cost_invalid
        else -> R.string.product_error_qty_invalid
    }

private val today = LocalDate(2026, 12, 15)

private val buyState = StockMoveFormUiState(
    ready = true,
    productName = "চাউল",
    unit = "বস্তা",
    inStock = "১০",
    date = today,
    today = today,
    perUnit = "৳৬০",
    afterQty = "২০",
    afterValue = "৳১,২০০",
)

@Composable
private fun FormPreview(state: StockMoveFormUiState, qty: String, cost: String = "") = StockMoveFormScreen(
    state = state,
    qty = remember { TextFieldState(qty) },
    cost = remember { TextFieldState(cost) },
    note = remember { TextFieldState() },
    actions = StockMoveFormActions(),
)

@Preview(name = "Buy", showBackground = true, heightDp = 800)
@Composable
private fun StockMoveBuy() = DokandarTheme(darkTheme = false) { FormPreview(buyState, "১০", "৬০০") }

@Preview(name = "Sell dark", showBackground = true, heightDp = 800)
@Composable
private fun StockMoveSellDark() = DokandarTheme(darkTheme = true) {
    FormPreview(buyState.copy(stockIn = false, afterQty = "৫", afterValue = "৳৩০০", perUnit = null), "৫")
}

@Preview(name = "Too much", showBackground = true, heightDp = 800)
@Composable
private fun StockMoveTooMuch() = DokandarTheme(darkTheme = false) {
    FormPreview(buyState.copy(stockIn = false, tooMuch = "১০", afterQty = null, afterValue = null), "১১")
}
