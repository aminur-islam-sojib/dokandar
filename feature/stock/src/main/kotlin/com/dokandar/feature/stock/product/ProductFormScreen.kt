package com.dokandar.feature.stock.product

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokandar.core.designsystem.component.DkBanner
import com.dokandar.core.designsystem.component.DkButton
import com.dokandar.core.designsystem.component.DkConfirmDialog
import com.dokandar.core.designsystem.component.DkTextButton
import com.dokandar.core.designsystem.component.DkTextField
import com.dokandar.core.designsystem.component.DkTopBar
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.core.domain.model.StockUnit
import com.dokandar.core.domain.rules.InputError
import com.dokandar.core.domain.rules.Limits
import com.dokandar.feature.stock.R
import com.dokandar.feature.stock.ui.unitLabel

const val PRODUCT_UNIT_TAG = "product_unit"
const val PRODUCT_UNIT_SHEET_TAG = "product_unit_sheet"

/** The S14 form's actions. */
@Immutable
data class ProductFormActions(
    val onClose: () -> Unit = {},
    val onPickUnit: (String) -> Unit = {},
    /** Returns false when the name is refused, so the dialog stays open. */
    val onAddUnit: (String) -> Boolean = { true },
    val onSave: () -> Unit = {},
    /** Only while editing: asks first, then deletes the product with its moves (F06). */
    val onDelete: () -> Unit = {},
)

@Composable
fun ProductFormRoute(
    onClose: () -> Unit,
    onFinish: (productId: String) -> Unit,
    modifier: Modifier = Modifier,
    onDelete: (DeletedProduct) -> Unit = {},
    viewModel: ProductFormViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val finish by rememberUpdatedState(onFinish)
    val deleted by rememberUpdatedState(onDelete)
    LaunchedEffect(viewModel) { viewModel.saved.collect { finish(it) } }
    LaunchedEffect(viewModel) { viewModel.deleted.collect { deleted(it) } }
    ProductFormScreen(
        state = state,
        name = viewModel.name,
        qty = viewModel.qty,
        cost = viewModel.cost,
        actions = ProductFormActions(
            onClose = onClose,
            onPickUnit = viewModel::pickUnit,
            onAddUnit = viewModel::addUnit,
            onSave = viewModel::save,
            onDelete = viewModel::delete,
        ),
        modifier = modifier,
    )
}

/** S14: name, unit (built-in or custom), optional opening stock, save. */
@Composable
fun ProductFormScreen(
    state: ProductFormUiState,
    name: TextFieldState,
    qty: TextFieldState,
    cost: TextFieldState,
    actions: ProductFormActions,
    modifier: Modifier = Modifier,
    startWithSheet: Boolean = false,
) {
    var picking by rememberSaveable { mutableStateOf(startWithSheet) }
    var addingUnit by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxSize()
            .background(Dk.colors.background)
            .imePadding(),
    ) {
        DkTopBar(
            title = stringResource(if (state.editing) R.string.product_title_edit else R.string.product_title_new),
            onBackClick = actions.onClose,
            backLabel = stringResource(R.string.product_close),
            navigationIcon = DkIcons.Close,
            actions = {
                if (state.editing) {
                    IconButton(onClick = { confirmDelete = true }, enabled = state.ready && !state.saving) {
                        Icon(
                            DkIcons.Delete,
                            contentDescription = stringResource(R.string.product_delete),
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
                .padding(horizontal = Spacing.l, vertical = Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            DkTextField(
                state = name,
                label = stringResource(R.string.product_name),
                error = state.nameError?.let { stringResource(it.message) },
                maxLength = Limits.MAX_NAME_LENGTH + 1,
            )
            UnitField(state, onClick = { picking = true })
            if (state.duplicate) {
                DkBanner(stringResource(R.string.product_duplicate), icon = DkIcons.Warning)
            }
            if (!state.editing) {
                OpeningFields(state, qty, cost)
            }
        }
        DkButton(
            text = stringResource(R.string.product_save),
            onClick = actions.onSave,
            enabled = state.ready && !state.saving,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.xl),
        )
    }
    if (picking) {
        UnitSheet(
            units = state.units,
            selected = state.unitId,
            onPick = {
                picking = false
                actions.onPickUnit(it)
            },
            onNewUnit = {
                picking = false
                addingUnit = true
            },
            onDismiss = { picking = false },
        )
    }
    if (confirmDelete) {
        DkConfirmDialog(
            title = stringResource(R.string.product_delete_title, name.text.toString().trim()),
            message = stringResource(R.string.product_delete_message),
            confirmText = stringResource(R.string.move_delete_confirm),
            cancelText = stringResource(R.string.product_cancel),
            onConfirm = {
                confirmDelete = false
                actions.onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
    if (addingUnit) {
        NewUnitDialog(
            onAdd = { actions.onAddUnit(it).also { added -> if (added) addingUnit = false } },
            onDismiss = { addingUnit = false },
        )
    }
}

@Composable
private fun UnitField(state: ProductFormUiState, onClick: () -> Unit) {
    val label = stringResource(R.string.product_unit)
    val value = state.unit?.let { unitLabel(it.name) }
    val error = state.unitMissing
    val border = if (error) Dk.colors.negative else Dk.colors.muted
    Column {
        Box {
            Row(
                Modifier
                    .padding(top = 6.dp)
                    .fillMaxWidth()
                    .height(56.dp)
                    .border(1.dp, border, MaterialTheme.shapes.medium)
                    .clickable(role = Role.Button, onClick = onClick)
                    .semantics { contentDescription = "$label ${value ?: ""}".trim() }
                    .testTag(PRODUCT_UNIT_TAG)
                    .padding(start = Spacing.l, end = Spacing.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    value ?: stringResource(R.string.product_unit_pick),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (value == null) Dk.colors.muted else Dk.colors.ink,
                )
                Icon(
                    DkIcons.ArrowDown,
                    contentDescription = null,
                    tint = Dk.colors.muted,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                label,
                modifier = Modifier
                    .offset(x = 12.dp, y = (-3).dp)
                    .background(Dk.colors.background)
                    .padding(horizontal = Spacing.xs),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = if (error) Dk.colors.negative else Dk.colors.muted,
            )
        }
        if (error) {
            Text(
                stringResource(R.string.product_error_unit),
                modifier = Modifier.padding(start = Spacing.l, top = Spacing.xs),
                style = MaterialTheme.typography.bodySmall,
                color = Dk.colors.negative,
            )
        }
    }
}

@Composable
private fun OpeningFields(state: ProductFormUiState, qty: TextFieldState, cost: TextFieldState) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DkTextField(
                state = qty,
                label = stringResource(R.string.product_opening_qty),
                modifier = Modifier.weight(1f),
                error = state.qtyError?.let { stringResource(it.message) },
                keyboardType = KeyboardType.Decimal,
                maxLength = 12,
            )
            DkTextField(
                state = cost,
                label = stringResource(R.string.product_opening_cost),
                modifier = Modifier.weight(1f),
                error = state.costError?.let { stringResource(it.message) },
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done,
                maxLength = 16,
            )
        }
        val unit = state.unit
        Text(
            if (state.average != null && unit != null) {
                stringResource(R.string.product_opening_average, unitLabel(unit.name), state.average)
            } else {
                stringResource(R.string.product_opening_help)
            },
            modifier = Modifier.padding(horizontal = Spacing.xs),
            fontSize = 12.sp,
            color = Dk.colors.muted,
        )
    }
}

/** "ইউনিট বাছুন": the built-in units, then the shop's own, three to a row, and "নতুন ইউনিট". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnitSheet(
    units: List<StockUnit>,
    selected: String?,
    onPick: (String) -> Unit,
    onNewUnit: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Dk.colors.card,
        modifier = Modifier.testTag(PRODUCT_UNIT_SHEET_TAG),
    ) {
        Column(
            Modifier.padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Text(
                stringResource(R.string.product_unit_choose),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                color = Dk.colors.ink,
            )
            val cells: List<StockUnit?> = units + null
            cells.chunked(UNITS_PER_ROW).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    row.forEach { unit ->
                        if (unit == null) {
                            NewUnitCell(onNewUnit, Modifier.weight(1f))
                        } else {
                            UnitCell(unit, unit.id == selected, onClick = { onPick(unit.id) }, Modifier.weight(1f))
                        }
                    }
                    repeat(UNITS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private const val UNITS_PER_ROW = 3

@Composable
private fun UnitCell(unit: StockUnit, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = unitLabel(unit.name)
    val selectedLabel = stringResource(R.string.product_unit_selected, label)
    Box(
        modifier
            .height(44.dp)
            .background(if (selected) Dk.colors.mintLight else Dk.colors.card, MaterialTheme.shapes.small)
            .border(1.dp, if (selected) Dk.colors.mintLight else Dk.colors.line, MaterialTheme.shapes.small)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                this.selected = selected
                if (selected) contentDescription = selectedLabel
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) Dk.colors.primaryDark else Dk.colors.ink,
            maxLines = 1,
        )
    }
}

@Composable
private fun NewUnitCell(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = Dk.colors.primary
    Row(
        modifier
            .height(44.dp)
            .drawBehind {
                val stroke = 1.5.dp.toPx()
                drawRoundRect(
                    color = color,
                    cornerRadius = CornerRadius(12.dp.toPx()),
                    style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
                )
            }
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(DkIcons.Plus, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(Spacing.xs))
        Text(
            stringResource(R.string.product_unit_new),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}

@Composable
private fun NewUnitDialog(onAdd: (String) -> Boolean, onDismiss: () -> Unit) {
    val field = remember { TextFieldState() }
    var refused by remember { mutableStateOf(false) }
    val tryAdd = { refused = !onAdd(field.text.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Dk.colors.card,
        title = {
            Text(stringResource(R.string.product_unit_new), color = Dk.colors.ink, fontWeight = FontWeight.SemiBold)
        },
        text = {
            DkTextField(
                state = field,
                label = stringResource(R.string.product_unit_new_label),
                placeholder = stringResource(R.string.product_unit_new_hint),
                error = if (refused) stringResource(R.string.product_error_unit_name) else null,
                maxLength = MAX_UNIT_LENGTH + 1,
                imeAction = ImeAction.Done,
                onKeyboardAction = tryAdd,
            )
        },
        confirmButton = { DkTextButton(text = stringResource(R.string.product_unit_add), onClick = tryAdd) },
        dismissButton = {
            DkTextButton(text = stringResource(R.string.product_cancel), onClick = onDismiss, color = Dk.colors.ink)
        },
    )
}

private val InputError.message: Int
    get() = when (this) {
        InputError.NAME_EMPTY -> R.string.product_error_name_empty
        InputError.NAME_TOO_LONG -> R.string.product_error_name_long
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

private val previewUnits = listOf("কেজি", "গ্রাম", "লিটার", "পিস", "টি", "ডজন", "বস্তা", "কার্টন").mapIndexed { i, n ->
    StockUnit("u$i", n, builtIn = true, sortOrder = i)
} + StockUnit("c", "হালি", builtIn = false, sortOrder = Int.MAX_VALUE)

private val previewState = ProductFormUiState(ready = true, units = previewUnits, unitId = "u6", average = "৳৬০")

@Composable
private fun FormPreview(state: ProductFormUiState, sheet: Boolean = false) = ProductFormScreen(
    state = state,
    name = remember { TextFieldState("চাউল") },
    qty = remember { TextFieldState("২০") },
    cost = remember { TextFieldState("১২০০") },
    actions = ProductFormActions(),
    startWithSheet = sheet,
)

@Preview(name = "Light", showBackground = true, heightDp = 800)
@Composable
private fun ProductFormLight() = DokandarTheme(darkTheme = false) { FormPreview(previewState) }

@Preview(name = "Dark", showBackground = true, heightDp = 800)
@Composable
private fun ProductFormDark() = DokandarTheme(darkTheme = true) { FormPreview(previewState) }

@Preview(name = "Errors", showBackground = true, heightDp = 800)
@Composable
private fun ProductFormErrors() = DokandarTheme(darkTheme = false) {
    FormPreview(
        previewState.copy(
            unitId = null,
            unitMissing = true,
            costError = InputError.COST_MISSING,
            average = null,
            duplicate = true,
        ),
    )
}

@Preview(name = "Unit sheet", showBackground = true, heightDp = 800)
@Composable
private fun ProductFormUnitSheet() = DokandarTheme(darkTheme = false) { FormPreview(previewState, sheet = true) }
