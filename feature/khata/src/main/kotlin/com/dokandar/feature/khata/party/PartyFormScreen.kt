package com.dokandar.feature.khata.party

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.BitmapFactory
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokandar.core.designsystem.component.BannerKind
import com.dokandar.core.designsystem.component.DkBanner
import com.dokandar.core.designsystem.component.DkButton
import com.dokandar.core.designsystem.component.DkFilterChip
import com.dokandar.core.designsystem.component.DkSegmented
import com.dokandar.core.designsystem.component.DkTextField
import com.dokandar.core.designsystem.component.DkTopBar
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.model.BalanceSide
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.rules.InputError
import com.dokandar.core.domain.rules.Limits
import com.dokandar.feature.khata.R
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime

private val PhoneChars = InputTransformation {
    val bad = asCharSequence().any { !(it.isDigit() || it in "০১২৩৪৫৬৭৮৯+- ") }
    if (bad || length > 18) revertAllChanges()
}

private val AmountChars = InputTransformation {
    val bad = asCharSequence().any { !(it in '0'..'9' || it in "০১২৩৪৫৬৭৮৯.,") }
    if (bad || length > 15) revertAllChanges()
}

/** What the form screen can be told to do, apart from field edits. */
data class PartyFormActions(
    val onClose: () -> Unit = {},
    val onTypeChange: (PartyType) -> Unit = {},
    val onPhonebookClick: () -> Unit = {},
    val onOpeningSideChange: (BalanceSide) -> Unit = {},
    val onOpeningDateChange: (LocalDate) -> Unit = {},
    val onPhotoClick: () -> Unit = {},
    val onRemovePhoto: () -> Unit = {},
    val onOpenDuplicate: (String) -> Unit = {},
    val onSave: () -> Unit = {},
)

/**
 * S05 route. [onFinish] gets the party's ID after saving; [onOpenParty] opens an existing party
 * from the duplicate-phone warning.
 */
@Composable
fun PartyFormRoute(
    onClose: () -> Unit,
    onFinish: (String) -> Unit,
    onOpenParty: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PartyFormViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val finish by rememberUpdatedState(onFinish)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val contactUnreadable = stringResource(R.string.party_form_contact_unreadable)
    val photoUnreadable = stringResource(R.string.party_form_photo_unreadable)

    LaunchedEffect(viewModel) { viewModel.saved.collect { finish(it) } }
    LaunchedEffect(viewModel) {
        viewModel.notes.collect {
            snackbar.showSnackbar(if (it == PartyFormNote.CONTACT_UNREADABLE) contactUnreadable else photoUnreadable)
        }
    }

    // US-03 / tech spec §Contact picker: ACTION_PICK on phone rows needs no contacts permission.
    val pickContact = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.data?.let { viewModel.onContactPicked(it.toString()) }
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { viewModel.onPhotoPicked(it.toString()) }
    }
    val photo by produceState<ImageBitmap?>(null, state.photoPath) {
        value = state.photoPath?.let { path ->
            withContext(Dispatchers.IO) { loadThumbnail(viewModel.photoFile(path)) }
        }
    }

    Box(modifier.fillMaxSize()) {
        PartyFormScreen(
            state = state,
            name = viewModel.name,
            phone = viewModel.phone,
            opening = viewModel.opening,
            photo = photo,
            actions = PartyFormActions(
                onClose = onClose,
                onTypeChange = viewModel::setType,
                onPhonebookClick = {
                    try {
                        pickContact.launch(Intent(Intent.ACTION_PICK, Phone.CONTENT_URI))
                    } catch (_: ActivityNotFoundException) {
                        scope.launch { snackbar.showSnackbar(contactUnreadable) }
                    }
                },
                onOpeningSideChange = viewModel::setOpeningSide,
                onOpeningDateChange = viewModel::setOpeningDate,
                onPhotoClick = {
                    pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onRemovePhoto = viewModel::removePhoto,
                onOpenDuplicate = onOpenParty,
                onSave = viewModel::save,
            ),
        )
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 88.dp))
    }
}

/** A 64 dp thumbnail: decode at a small sample size so a 1280 px photo stays cheap. */
private fun loadThumbnail(path: String): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= THUMB_PX) sample *= 2
    return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}

private const val THUMB_PX = 256

@Composable
fun PartyFormScreen(
    state: PartyFormUiState,
    name: TextFieldState,
    phone: TextFieldState,
    opening: TextFieldState,
    actions: PartyFormActions,
    modifier: Modifier = Modifier,
    photo: ImageBitmap? = null,
) {
    var nameTyped by remember { mutableStateOf(name.text.isNotBlank()) }
    LaunchedEffect(name) { snapshotFlow { name.text.isNotBlank() }.collect { nameTyped = it } }

    Column(
        modifier
            .fillMaxSize()
            .background(Dk.colors.background)
            .imePadding(),
    ) {
        DkTopBar(
            title = stringResource(
                if (state.editing) R.string.party_form_title_edit else R.string.party_form_title_new,
            ),
            onBackClick = actions.onClose,
            backLabel = stringResource(R.string.party_form_close),
            navigationIcon = DkIcons.Close,
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.l, vertical = Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            val typeLabel = stringResource(R.string.party_form_type)
            DkSegmented(
                options = listOf(
                    stringResource(R.string.khata_type_customer),
                    stringResource(R.string.khata_type_supplier),
                ),
                selectedIndex = if (state.type == PartyType.CUSTOMER) 0 else 1,
                onSelect = { actions.onTypeChange(if (it == 0) PartyType.CUSTOMER else PartyType.SUPPLIER) },
                modifier = Modifier.semantics { contentDescription = typeLabel },
            )
            if (!state.editing) PhonebookButton(actions.onPhonebookClick)
            DkTextField(
                state = name,
                label = stringResource(
                    if (state.type ==
                        PartyType.CUSTOMER
                    ) {
                        R.string.party_form_name_customer
                    } else {
                        R.string.party_form_name_supplier
                    },
                ),
                error = state.nameError?.let { stringResource(it.message) },
                maxLength = Limits.MAX_NAME_LENGTH + 20,
            )
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                DkTextField(
                    state = phone,
                    label = stringResource(R.string.party_form_phone),
                    error = if (state.phoneInvalid) stringResource(R.string.party_form_phone_error) else null,
                    keyboardType = KeyboardType.Phone,
                    inputTransformation = PhoneChars,
                )
                state.duplicates.firstOrNull()?.let { dup ->
                    DkBanner(
                        text = stringResource(R.string.party_form_duplicate, dup.name),
                        kind = BannerKind.Attention,
                        icon = DkIcons.Warning,
                        action = {
                            TextButton(onClick = { actions.onOpenDuplicate(dup.id) }) {
                                Text(stringResource(R.string.party_form_duplicate_open), color = Dk.colors.onGold)
                            }
                        },
                    )
                }
            }
            // US-02: the opening due appears once a name is typed.
            if (nameTyped || state.editing) OpeningSection(state, opening, actions)
            PhotoRow(photo, state.photoPath != null, actions)
        }
        DkButton(
            text = stringResource(R.string.party_form_save),
            onClick = actions.onSave,
            enabled = nameTyped && !state.saving && state.ready,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(Spacing.l),
        )
    }
}

@Composable
private fun PhonebookButton(onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, Dk.colors.primary),
        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
            containerColor = Dk.colors.mintPale,
            contentColor = Dk.colors.primary,
        ),
    ) {
        Icon(DkIcons.Contacts, contentDescription = null, modifier = Modifier.size(20.dp))
        Text(
            stringResource(R.string.party_form_phonebook),
            modifier = Modifier.padding(start = Spacing.s),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpeningSection(state: PartyFormUiState, opening: TextFieldState, actions: PartyFormActions) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val dateText = BnFormat.shortDate(state.openingDate, state.bangla)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.Top) {
            DkTextField(
                state = opening,
                label = stringResource(R.string.party_form_opening),
                modifier = Modifier.weight(1f),
                placeholder = BnFormat.digits("0", state.bangla),
                supporting = if (state.openingError == null) stringResource(R.string.party_form_opening_hint) else null,
                error = state.openingError?.let { stringResource(it.message) },
                keyboardType = KeyboardType.Decimal,
                inputTransformation = AmountChars,
            )
            val dateLabel = stringResource(R.string.party_form_opening_date, dateText)
            OutlinedButton(
                onClick = { picking = true },
                modifier = Modifier
                    .padding(top = 8.dp)
                    .heightIn(min = 56.dp)
                    .semantics { contentDescription = dateLabel },
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, Dk.colors.line),
                colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                    containerColor = Dk.colors.card,
                    contentColor = Dk.colors.ink,
                ),
            ) {
                Icon(
                    DkIcons.Calendar,
                    contentDescription = null,
                    tint = Dk.colors.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(dateText, modifier = Modifier.padding(start = 6.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(
                stringResource(R.string.party_form_opening_side),
                style = MaterialTheme.typography.bodySmall,
                color = Dk.colors.muted,
            )
            DkFilterChip(
                label = stringResource(R.string.party_form_side_pabo),
                selected = state.openingSide == BalanceSide.PABO,
                onClick = { actions.onOpeningSideChange(BalanceSide.PABO) },
            )
            DkFilterChip(
                label = stringResource(R.string.party_form_side_debo),
                selected = state.openingSide == BalanceSide.DEBO,
                onClick = { actions.onOpeningSideChange(BalanceSide.DEBO) },
            )
        }
    }
    if (picking) {
        val todayMillis = state.today.utcMillis()
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.openingDate.utcMillis(),
            selectableDates = object : SelectableDates {
                // R-D1: never after today.
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayMillis

                override fun isSelectableYear(year: Int) = year <= state.today.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { actions.onOpeningDateChange(it.utcDate()) }
                    picking = false
                }) { Text(stringResource(R.string.party_form_date_ok), color = Dk.colors.primary) }
            },
            dismissButton = {
                TextButton(onClick = { picking = false }) {
                    Text(stringResource(R.string.party_form_date_cancel), color = Dk.colors.primary)
                }
            },
        ) { DatePicker(pickerState) }
    }
}

@Composable
private fun PhotoRow(photo: ImageBitmap?, hasPhoto: Boolean, actions: PartyFormActions) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        val label = stringResource(if (hasPhoto) R.string.party_form_photo_change else R.string.party_form_photo_add)
        Box(
            Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(Dk.colors.card)
                .border(1.5.dp, Dk.colors.muted, CircleShape)
                .clickable(onClickLabel = label, onClick = actions.onPhotoClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            if (photo != null) {
                Image(
                    photo,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(DkIcons.Camera, contentDescription = null, tint = Dk.colors.muted)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.party_form_photo_title),
                style = MaterialTheme.typography.bodyMedium,
                color = Dk.colors.ink,
            )
            Text(
                stringResource(R.string.party_form_photo_hint),
                style = MaterialTheme.typography.bodySmall,
                color = Dk.colors.muted,
            )
        }
        if (hasPhoto) {
            TextButton(onClick = actions.onRemovePhoto) {
                Text(stringResource(R.string.party_form_photo_remove), color = Dk.colors.primary)
            }
        }
    }
}

private val InputError.message: Int
    get() = when (this) {
        InputError.NAME_EMPTY -> R.string.party_form_name_empty
        InputError.NAME_TOO_LONG -> R.string.party_form_name_too_long
        InputError.AMOUNT_TOO_MANY_DECIMALS -> R.string.party_form_opening_decimals
        InputError.AMOUNT_TOO_LARGE -> R.string.party_form_opening_too_large
        else -> R.string.party_form_opening_invalid
    }

private fun LocalDate.utcMillis(): Long = atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()

private fun Long.utcDate(): LocalDate = Instant.fromEpochMilliseconds(this).toLocalDateTime(TimeZone.UTC).date

@Composable
private fun FormPreview(dark: Boolean, editing: Boolean) = DokandarTheme(darkTheme = dark) {
    val today = LocalDate(2026, 12, 16)
    PartyFormScreen(
        state = PartyFormUiState(
            editing = editing,
            openingDate = LocalDate(2026, 12, 14),
            today = today,
            duplicates = if (editing) emptyList() else listOf(DuplicateParty("1", "রহিম")),
        ),
        name = remember { TextFieldState("সাদিক") },
        phone = remember { TextFieldState("০১৭১১-০০০০০০") },
        opening = remember { TextFieldState("৪৫০") },
        actions = PartyFormActions(),
    )
}

@Preview(name = "S05 light", showBackground = true, heightDp = 800)
@Composable
private fun PartyFormLight() = FormPreview(dark = false, editing = false)

@Preview(name = "S05 dark", showBackground = true, heightDp = 800)
@Composable
private fun PartyFormDark() = FormPreview(dark = true, editing = false)

@Preview(name = "S05 edit", showBackground = true, heightDp = 800)
@Composable
private fun PartyFormEdit() = FormPreview(dark = false, editing = true)
