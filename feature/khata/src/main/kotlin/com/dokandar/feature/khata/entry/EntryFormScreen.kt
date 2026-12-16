package com.dokandar.feature.khata.entry

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokandar.core.designsystem.component.DkButton
import com.dokandar.core.designsystem.component.DkConfirmDialog
import com.dokandar.core.designsystem.component.DkSnackbarHost
import com.dokandar.core.designsystem.component.DkTextField
import com.dokandar.core.designsystem.component.DkTopBar
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.rules.CalcOp
import com.dokandar.core.domain.rules.CalcResult
import com.dokandar.core.domain.rules.Calculator
import com.dokandar.core.domain.rules.InputError
import com.dokandar.core.domain.rules.Limits
import com.dokandar.feature.khata.R
import com.dokandar.feature.khata.common.PastDatePickerDialog
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** Test tag of the keypad, so tests can tell its keys from other text on screen. */
const val ENTRY_KEYPAD_TAG = "entry_keypad"

/** What the entry screen can be told to do, apart from note edits. */
data class EntryFormActions(
    val onClose: () -> Unit = {},
    val onSelectField: (EntryField) -> Unit = {},
    val onKey: (String) -> Unit = {},
    val onDateChange: (LocalDate) -> Unit = {},
    val onGalleryClick: () -> Unit = {},
    val onCameraClick: () -> Unit = {},
    val onRemovePhoto: () -> Unit = {},
    val onSave: () -> Unit = {},
    /** Only while editing: asks first, then deletes (US-08). */
    val onDelete: () -> Unit = {},
)

/** S07 route. [onFinish] gets the entry's ID after saving. */
@Composable
fun EntryFormRoute(
    onClose: () -> Unit,
    onFinish: (String) -> Unit,
    modifier: Modifier = Modifier,
    onDelete: (String) -> Unit = {},
    viewModel: EntryFormViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val finish by rememberUpdatedState(onFinish)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val photoUnreadable = stringResource(R.string.entry_photo_unreadable)
    val cameraUnavailable = stringResource(R.string.entry_camera_unavailable)

    val deleted by rememberUpdatedState(onDelete)
    LaunchedEffect(viewModel) { viewModel.saved.collect { finish(it) } }
    LaunchedEffect(viewModel) { viewModel.deleted.collect { deleted(it) } }
    LaunchedEffect(viewModel) {
        viewModel.notes.collect {
            snackbar.showSnackbar(if (it == EntryFormNote.PHOTO_UNREADABLE) photoUnreadable else cameraUnavailable)
        }
    }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { viewModel.onPhotoPicked(it.toString()) }
    }
    // Tech spec §Photos: the camera app writes into our FileProvider URI, so no CAMERA permission.
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        viewModel.onCameraResult(taken)
    }

    Box(modifier.fillMaxSize()) {
        EntryFormScreen(
            state = state,
            note = viewModel.note,
            actions = EntryFormActions(
                onClose = onClose,
                onSelectField = viewModel::selectField,
                onKey = viewModel::press,
                onDateChange = { viewModel.setDate(it) },
                onGalleryClick = {
                    pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onCameraClick = {
                    scope.launch {
                        val uri = viewModel.prepareCamera() ?: return@launch
                        try {
                            takePicture.launch(uri.toUri())
                        } catch (_: ActivityNotFoundException) {
                            viewModel.cameraUnavailable()
                        }
                    }
                },
                onRemovePhoto = viewModel::removePhoto,
                onSave = viewModel::save,
                onDelete = viewModel::delete,
            ),
        )
        DkSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 320.dp))
    }
}

@Composable
fun EntryFormScreen(
    state: EntryFormUiState,
    note: TextFieldState,
    actions: EntryFormActions,
    modifier: Modifier = Modifier,
) {
    val focus = LocalFocusManager.current
    var noteFocused by remember { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    if (confirmDelete) {
        DkConfirmDialog(
            title = stringResource(R.string.entry_delete_title),
            message = stringResource(R.string.entry_delete_message),
            confirmText = stringResource(R.string.delete_confirm),
            cancelText = stringResource(R.string.delete_cancel),
            onConfirm = {
                confirmDelete = false
                actions.onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
    val selectCard = { field: EntryField ->
        focus.clearFocus()
        actions.onSelectField(field)
    }
    Column(
        modifier
            .fillMaxSize()
            .background(Dk.colors.background)
            .imePadding(),
    ) {
        val typeName = stringResource(
            if (state.partyType == PartyType.SUPPLIER) R.string.khata_type_supplier else R.string.khata_type_customer,
        )
        DkTopBar(
            title = state.partyName,
            subtitle = stringResource(
                if (state.editing) R.string.entry_subtitle_edit else R.string.entry_subtitle_new,
                typeName,
            ),
            onBackClick = actions.onClose,
            backLabel = stringResource(R.string.entry_back),
            actions = {
                if (state.editing) {
                    IconButton(onClick = { confirmDelete = true }, enabled = state.ready && !state.saving) {
                        Icon(
                            DkIcons.Delete,
                            contentDescription = stringResource(R.string.entry_delete),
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
                .padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AmountCard(
                    label = stringResource(R.string.entry_gave),
                    expr = state.gaveExpr,
                    result = state.gave,
                    color = Dk.colors.gave,
                    selected = state.field == EntryField.GAVE && !noteFocused,
                    bangla = state.bangla,
                    onClick = { selectCard(EntryField.GAVE) },
                )
                AmountCard(
                    label = stringResource(
                        if (state.partyType == PartyType.SUPPLIER) R.string.entry_got_supplier else R.string.entry_got,
                    ),
                    expr = state.gotExpr,
                    result = state.got,
                    color = Dk.colors.got,
                    selected = state.field == EntryField.GOT && !noteFocused,
                    bangla = state.bangla,
                    onClick = { selectCard(EntryField.GOT) },
                )
            }
            state.error?.let {
                Text(stringResource(it.message), style = MaterialTheme.typography.bodySmall, color = Dk.colors.negative)
            }
            PreviewStrip(state)
            DkTextField(
                state = note,
                label = stringResource(R.string.entry_note),
                modifier = Modifier.onFocusChanged { noteFocused = it.hasFocus },
                maxLength = Limits.MAX_NOTE_LENGTH,
                onKeyboardAction = { focus.clearFocus() },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                DateChip(state, actions.onDateChange)
                PhotoChip(state.photoPath != null, actions)
            }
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
                if (!noteFocused) Keypad(state.bangla, actions.onKey)
                DkButton(
                    text = stringResource(R.string.entry_save),
                    onClick = actions.onSave,
                    enabled = state.ready && !state.saving,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** "120×5" → "১২০ × ৫". */
private fun showExpr(expr: String, bangla: Boolean): String =
    BnFormat.digits(expr.map { if (it in CalcOp.ALL) " $it " else "$it" }.joinToString(""), bangla)

@Composable
private fun RowScope.AmountCard(
    label: String,
    expr: String,
    result: CalcResult,
    color: Color,
    selected: Boolean,
    bangla: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val typing = stringResource(R.string.entry_card_selected)
    Column(
        Modifier
            .weight(1f)
            .height(100.dp)
            .clip(shape)
            .background(Dk.colors.card)
            .border(if (selected) 2.dp else 1.dp, if (selected) color else Dk.colors.line, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { if (selected) stateDescription = typing }
            .padding(horizontal = Spacing.m, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = color)
        Column {
            Text(
                if (Calculator.hasOperator(expr)) showExpr(expr, bangla) else "",
                style = MaterialTheme.typography.bodySmall,
                color = Dk.colors.muted,
                maxLines = 1,
            )
            val shown = when (result) {
                is CalcResult.Ok -> BnFormat.money(result.paisa, bangla)
                CalcResult.Empty -> BnFormat.money(0, bangla)
                is CalcResult.Error -> "–"
            }
            Text(
                shown,
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (result is CalcResult.Empty) Dk.colors.muted else color,
                maxLines = 1,
            )
        }
    }
}

/** US-05: আগে → এখন, before saving. A zero balance reads হিসাব মিটে গেছে. */
@Composable
private fun PreviewStrip(state: EntryFormUiState) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Dk.colors.mintPale)
            .padding(horizontal = Spacing.m, vertical = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        BalanceText(stringResource(R.string.entry_before), state.before, state.bangla)
        Icon(DkIcons.ArrowRight, contentDescription = null, tint = Dk.colors.muted, modifier = Modifier.size(16.dp))
        BalanceText(stringResource(R.string.entry_after), state.after, state.bangla)
    }
}

@Composable
private fun BalanceText(prefix: String, balance: Long, bangla: Boolean) {
    val word = when {
        balance > 0 -> stringResource(
            R.string.ledger_tag,
            stringResource(R.string.khata_debo),
            BnFormat.money(balance, bangla),
        )

        balance < 0 -> stringResource(
            R.string.ledger_tag,
            stringResource(R.string.khata_pabo),
            BnFormat.money(balance, bangla),
        )

        else -> stringResource(R.string.khata_settled)
    }
    val color = when {
        balance > 0 -> Dk.colors.got
        balance < 0 -> Dk.colors.gave
        else -> Dk.colors.muted
    }
    Text(
        buildAnnotatedString {
            append("$prefix ")
            withStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold)) { append(word) }
        },
        style = MaterialTheme.typography.bodyMedium,
        color = Dk.colors.ink,
    )
}

@Composable
private fun EntryChip(text: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .clickable(onClick = onClick),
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
            Icon(icon, contentDescription = null, tint = Dk.colors.primary, modifier = Modifier.size(18.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Dk.colors.ink)
        }
    }
}

@Composable
private fun DateChip(state: EntryFormUiState, onPick: (LocalDate) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val short = BnFormat.shortDate(state.date, state.bangla)
    val text = if (state.date == state.today) stringResource(R.string.entry_date_today, short) else short
    val label = stringResource(R.string.entry_date_change, text)
    EntryChip(
        text = text,
        icon = DkIcons.Calendar,
        onClick = { picking = true },
        modifier = Modifier.semantics { contentDescription = label },
    )
    if (picking) {
        PastDatePickerDialog(
            today = state.today,
            selected = state.date,
            onPick = onPick,
            onDismiss = { picking = false },
        )
    }
}

@Composable
private fun PhotoChip(hasPhoto: Boolean, actions: EntryFormActions) {
    var open by remember { mutableStateOf(false) }
    Box {
        EntryChip(
            text = stringResource(if (hasPhoto) R.string.entry_photo_added else R.string.entry_photo),
            icon = if (hasPhoto) DkIcons.Check else DkIcons.Camera,
            onClick = { open = true },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = Dk.colors.card) {
            MenuItem(stringResource(R.string.entry_photo_gallery), DkIcons.Image) {
                open = false
                actions.onGalleryClick()
            }
            MenuItem(stringResource(R.string.entry_photo_camera), DkIcons.Camera) {
                open = false
                actions.onCameraClick()
            }
            if (hasPhoto) {
                MenuItem(stringResource(R.string.entry_photo_remove), DkIcons.Delete) {
                    open = false
                    actions.onRemovePhoto()
                }
            }
        }
    }
}

@Composable
private fun MenuItem(text: String, icon: ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, style = MaterialTheme.typography.bodyLarge, color = Dk.colors.ink) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = Dk.colors.primary) },
        onClick = onClick,
    )
}

private data class Key(val id: String, val label: String, val description: String? = null, val op: Boolean = false)

/**
 * S07 keypad, 5 columns; = spans the last three rows:
 * ৭ ৮ ৯ ÷ ⌫ / ৪ ৫ ৬ × = / ১ ২ ৩ − = / ০০ ০ . + =
 */
@Composable
private fun Keypad(bangla: Boolean, onKey: (String) -> Unit) {
    fun digit(d: Char) = Key("$d", BnFormat.digits("$d", bangla))
    val divide = Key("${CalcOp.DIVIDE}", "${CalcOp.DIVIDE}", stringResource(R.string.entry_key_divide), op = true)
    val times = Key("${CalcOp.TIMES}", "${CalcOp.TIMES}", stringResource(R.string.entry_key_times), op = true)
    val minus = Key("${CalcOp.MINUS}", "${CalcOp.MINUS}", stringResource(R.string.entry_key_minus), op = true)
    val plus = Key("${CalcOp.PLUS}", "${CalcOp.PLUS}", stringResource(R.string.entry_key_plus), op = true)
    val backspace = Key(Calculator.KEY_BACKSPACE, "", stringResource(R.string.entry_key_backspace))
    val equals = Key(Calculator.KEY_EQUALS, "=", stringResource(R.string.entry_key_equals), op = true)
    val gap = 6.dp
    Column(
        Modifier
            .fillMaxWidth()
            .testTag(ENTRY_KEYPAD_TAG),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        // Both parts are split 4 + 1 the same way, so the columns line up.
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            Row(Modifier.weight(4f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                listOf(digit('7'), digit('8'), digit('9'), divide).forEach { KeyButton(it, onKey) }
            }
            KeyButton(backspace, onKey)
        }
        Row(Modifier.height(KEY_HEIGHT * 3 + gap * 2), horizontalArrangement = Arrangement.spacedBy(gap)) {
            Column(Modifier.weight(4f), verticalArrangement = Arrangement.spacedBy(gap)) {
                listOf(
                    listOf(digit('4'), digit('5'), digit('6'), times),
                    listOf(digit('1'), digit('2'), digit('3'), minus),
                    listOf(
                        Key(Calculator.KEY_DOUBLE_ZERO, BnFormat.digits("00", bangla)),
                        digit('0'),
                        Key(Calculator.KEY_POINT, "."),
                        plus,
                    ),
                ).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) { row.forEach { KeyButton(it, onKey) } }
                }
            }
            KeyButton(equals, onKey, height = null)
        }
    }
}

private val KEY_HEIGHT: Dp = 50.dp

@Composable
private fun RowScope.KeyButton(key: Key, onKey: (String) -> Unit, height: Dp? = KEY_HEIGHT) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .weight(1f)
            .then(if (height == null) Modifier.fillMaxHeight() else Modifier.height(height))
            .clip(shape)
            .background(if (key.op) Dk.colors.mintPale else Dk.colors.card)
            .border(1.dp, Dk.colors.line, shape)
            .clickable(role = Role.Button) { onKey(key.id) }
            .then(
                if (key.description !=
                    null
                ) {
                    Modifier.semantics { contentDescription = key.description }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (key.id == Calculator.KEY_BACKSPACE) {
            Icon(DkIcons.Backspace, contentDescription = null, tint = Dk.colors.ink)
        } else {
            Text(
                key.label,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
                color = if (key.op) Dk.colors.primary else Dk.colors.ink,
            )
        }
    }
}

private val InputError.message: Int
    get() = when (this) {
        InputError.BOTH_AMOUNTS_ZERO -> R.string.entry_error_both_zero
        InputError.AMOUNT_NEGATIVE -> R.string.entry_error_negative
        InputError.AMOUNT_TOO_LARGE -> R.string.entry_error_too_large
        InputError.DIVIDE_BY_ZERO -> R.string.entry_error_divide_zero
        InputError.FUTURE_DATE -> R.string.entry_error_future
        InputError.NOTE_TOO_LONG -> R.string.entry_error_note
        else -> R.string.entry_error_invalid
    }

@Composable
private fun EntryPreview(dark: Boolean) = DokandarTheme(darkTheme = dark) {
    EntryFormScreen(
        state = EntryFormUiState(
            ready = true,
            partyName = "প্রাণ",
            partyType = PartyType.SUPPLIER,
            gotExpr = "1000+200",
            field = EntryField.GOT,
            before = -90_000,
            date = LocalDate(2026, 12, 16),
            today = LocalDate(2026, 12, 16),
        ),
        note = remember { TextFieldState("মাল কেনা, জুস ও বিস্কুট") },
        actions = EntryFormActions(),
    )
}

@Preview(name = "S07 light", showBackground = true, heightDp = 800)
@Composable
private fun EntryFormLight() = EntryPreview(dark = false)

@Preview(name = "S07 dark", showBackground = true, heightDp = 800)
@Composable
private fun EntryFormDark() = EntryPreview(dark = true)
