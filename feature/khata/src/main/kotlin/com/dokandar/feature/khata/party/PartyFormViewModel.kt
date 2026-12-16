package com.dokandar.feature.khata.party

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.model.BalanceSide
import com.dokandar.core.domain.model.PAISA_PER_TAKA
import com.dokandar.core.domain.model.Party
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.model.useBanglaDigits
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.ContactReader
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.core.domain.repository.PhotoStore
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.rules.InputError
import com.dokandar.core.domain.rules.MoneyParse
import com.dokandar.core.domain.rules.PhoneParse
import com.dokandar.core.domain.rules.checkEntryDate
import com.dokandar.core.domain.rules.checkName
import com.dokandar.core.domain.rules.defaultOpeningSide
import com.dokandar.core.domain.rules.parseMoney
import com.dokandar.core.domain.rules.parsePhone
import com.dokandar.core.domain.rules.signedOpening
import com.dokandar.core.domain.util.NowMillis
import com.dokandar.feature.khata.navigation.AddEditParty
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.abs
import kotlin.time.Instant
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Another live party that already has the typed phone number (US-02 duplicate warning). */
data class DuplicateParty(val id: String, val name: String)

data class PartyFormUiState(
    val editing: Boolean = false,
    /** False while an edited party is still loading. */
    val ready: Boolean = true,
    val type: PartyType = PartyType.CUSTOMER,
    val openingSide: BalanceSide = BalanceSide.PABO,
    val openingDate: LocalDate,
    val today: LocalDate,
    val bangla: Boolean = true,
    /** Relative path under filesDir, as stored on the party. */
    val photoPath: String? = null,
    val nameError: InputError? = null,
    val phoneInvalid: Boolean = false,
    val openingError: InputError? = null,
    val duplicates: List<DuplicateParty> = emptyList(),
    val saving: Boolean = false,
)

/** One-off notes for the snackbar. */
enum class PartyFormNote { CONTACT_UNREADABLE, PHOTO_UNREADABLE }

/** S05 add or edit a party (F01, F02, US-02, US-03). */
@HiltViewModel
class PartyFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val parties: PartyRepository,
    private val businesses: BusinessRepository,
    private val settings: SettingsRepository,
    private val contacts: ContactReader,
    private val photos: PhotoStore,
    private val now: NowMillis,
) : ViewModel() {
    /** [AddEditParty.partyId]; read by key so plain JVM tests need no Bundle. */
    private val partyId: String? = savedStateHandle.get<String>(AddEditParty::partyId.name)

    val name = TextFieldState()
    val phone = TextFieldState()
    val opening = TextFieldState()

    private val today = Instant.fromEpochMilliseconds(now()).toLocalDateTime(TimeZone.currentSystemDefault()).date
    private val _state = MutableStateFlow(
        PartyFormUiState(editing = partyId != null, ready = partyId == null, openingDate = today, today = today),
    )
    val state: StateFlow<PartyFormUiState> = _state.asStateFlow()

    /** Once the owner picks a side, changing the type no longer resets it (R-P2 preset only). */
    private var sideChosen = partyId != null
    private var loaded: Party? = null

    private val _saved = Channel<String>(Channel.BUFFERED)

    /** Emits the party ID once saved: a new party opens S06, an edit goes back. */
    val saved = _saved.receiveAsFlow()

    private val _notes = Channel<PartyFormNote>(Channel.BUFFERED)
    val notes = _notes.receiveAsFlow()

    init {
        viewModelScope.launch {
            settings.settings.map { useBanglaDigits(it.language, it.digits) }.distinctUntilChanged().collect { bn ->
                _state.update { it.copy(bangla = bn) }
            }
        }
        if (partyId != null) viewModelScope.launch { load(partyId) }
        viewModelScope.launch {
            snapshotFlow { name.text.toString() }.collect { _state.update { it.copy(nameError = null) } }
        }
        viewModelScope.launch {
            snapshotFlow { opening.text.toString() }.collect { _state.update { it.copy(openingError = null) } }
        }
        viewModelScope.launch {
            snapshotFlow { phone.text.toString() }.distinctUntilChanged().collect { text ->
                _state.update { it.copy(phoneInvalid = false) }
                val found = when (val p = parsePhone(text)) {
                    is PhoneParse.Ok -> duplicatesOf(p.phone)
                    else -> emptyList()
                }
                _state.update { it.copy(duplicates = found) }
            }
        }
    }

    private suspend fun load(id: String) {
        val party = parties.getParty(id) ?: return
        loaded = party
        val bangla = settings.settings.first().let { useBanglaDigits(it.language, it.digits) }
        name.setTextAndPlaceCursorAtEnd(party.name)
        phone.setTextAndPlaceCursorAtEnd(party.phone.orEmpty())
        if (party.openingAmount != 0L) opening.setTextAndPlaceCursorAtEnd(plainAmount(abs(party.openingAmount), bangla))
        _state.update {
            it.copy(
                ready = true,
                type = party.type,
                openingSide = when {
                    party.openingAmount > 0 -> BalanceSide.DEBO
                    party.openingAmount < 0 -> BalanceSide.PABO
                    else -> defaultOpeningSide(party.type)
                },
                openingDate = party.openingDate,
                photoPath = party.photoPath,
            )
        }
    }

    private suspend fun duplicatesOf(number: String): List<DuplicateParty> {
        val shop = businesses.active() ?: return emptyList()
        return parties.partiesWithPhone(shop.id, number).filter {
            it.id != partyId
        }.map { DuplicateParty(it.id, it.name) }
    }

    fun setType(type: PartyType) = _state.update {
        it.copy(type = type, openingSide = if (sideChosen) it.openingSide else defaultOpeningSide(type))
    }

    fun setOpeningSide(side: BalanceSide) {
        sideChosen = true
        _state.update { it.copy(openingSide = side) }
    }

    /** R-D1: an opening date may move back, never past today. */
    fun setOpeningDate(date: LocalDate) {
        if (checkEntryDate(date, today) == null) _state.update { it.copy(openingDate = date) }
    }

    /** US-03: the picked contact fills name and phone; both stay editable. */
    fun onContactPicked(uri: String) {
        viewModelScope.launch {
            val contact = contacts.read(uri)
            if (contact == null || (contact.name == null && contact.phone == null)) {
                _notes.send(PartyFormNote.CONTACT_UNREADABLE)
                return@launch
            }
            contact.name?.let { name.setTextAndPlaceCursorAtEnd(it.take(MAX_NAME_INPUT)) }
            contact.phone?.let { raw ->
                phone.setTextAndPlaceCursorAtEnd((parsePhone(raw) as? PhoneParse.Ok)?.phone ?: raw)
            }
        }
    }

    fun onPhotoPicked(uri: String) {
        viewModelScope.launch {
            val path = photos.import(uri)
            if (path ==
                null
            ) {
                _notes.send(PartyFormNote.PHOTO_UNREADABLE)
            } else {
                _state.update { it.copy(photoPath = path) }
            }
        }
    }

    fun removePhoto() = _state.update { it.copy(photoPath = null) }

    fun photoFile(relativePath: String): String = photos.file(relativePath)

    fun save() {
        val s = _state.value
        if (s.saving || !s.ready) return
        val nameText = name.text.toString()
        checkName(nameText)?.let { e ->
            _state.update { it.copy(nameError = e) }
            return
        }
        val phoneValue = when (val p = parsePhone(phone.text.toString())) {
            PhoneParse.Empty -> null

            is PhoneParse.Ok -> p.phone

            PhoneParse.Invalid -> {
                _state.update { it.copy(phoneInvalid = true) }
                return
            }
        }
        val openingPaisa = when (val m = parseMoney(opening.text.toString())) {
            MoneyParse.Empty -> 0L

            is MoneyParse.Ok -> m.paisa

            is MoneyParse.Error -> {
                _state.update { it.copy(openingError = m.error) }
                return
            }
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val signed = signedOpening(openingPaisa, s.openingSide)
            val old = loaded
            val id = if (old == null) {
                val shop = checkNotNull(businesses.active()) { "No active shop" }
                parties.addParty(
                    shop.id,
                    Party(
                        id = "",
                        type = s.type,
                        name = nameText.trim(),
                        phone = phoneValue,
                        openingAmount = signed,
                        openingDate = s.openingDate,
                        photoPath = s.photoPath,
                    ),
                )
            } else {
                parties.updateParty(
                    old.copy(
                        type = s.type,
                        name = nameText.trim(),
                        phone = phoneValue,
                        openingAmount = signed,
                        openingDate = s.openingDate,
                        photoPath = s.photoPath,
                    ),
                )
                old.id
            }
            _saved.send(id)
        }
    }

    private companion object {
        /** A little over R-L1's 60 so an over-long contact name shows its error instead of being cut silently. */
        const val MAX_NAME_INPUT = 80

        /** 45050 → "450.50", 45000 → "450", in Bangla digits when [bangla]. */
        fun plainAmount(paisa: Long, bangla: Boolean): String {
            val frac = paisa % PAISA_PER_TAKA
            val body = "${paisa / PAISA_PER_TAKA}" + if (frac != 0L) "." + frac.toString().padStart(2, '0') else ""
            return BnFormat.digits(body, bangla)
        }
    }
}
