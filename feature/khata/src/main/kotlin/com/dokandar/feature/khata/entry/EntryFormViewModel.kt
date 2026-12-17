package com.dokandar.feature.khata.entry

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokandar.core.domain.model.CashEntry
import com.dokandar.core.domain.model.LowCash
import com.dokandar.core.domain.model.PartyTxn
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.model.useBanglaDigits
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.CashRepository
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.core.domain.repository.PhotoStore
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.repository.TransactionRunner
import com.dokandar.core.domain.rules.CalcResult
import com.dokandar.core.domain.rules.Calculator
import com.dokandar.core.domain.rules.InputError
import com.dokandar.core.domain.rules.cashOutAmount
import com.dokandar.core.domain.rules.checkEntryDate
import com.dokandar.core.domain.rules.shortfall
import com.dokandar.core.domain.rules.validatePartyTxn
import com.dokandar.core.domain.util.NowMillis
import com.dokandar.feature.khata.navigation.AddEditEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Instant
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Which amount card the keypad types into. */
enum class EntryField { GAVE, GOT }

@Immutable
data class EntryFormUiState(
    /** False until the party (and, when editing, the entry) has loaded. */
    val ready: Boolean = false,
    val editing: Boolean = false,
    val partyName: String = "",
    val partyType: PartyType = PartyType.CUSTOMER,
    /** Keypad expressions, for example "120×5" ([Calculator]). */
    val gaveExpr: String = "",
    val gotExpr: String = "",
    val field: EntryField = EntryField.GAVE,
    /** The party's balance without this entry: the preview's আগে (R-P1). */
    val before: Long = 0,
    val date: LocalDate,
    val today: LocalDate,
    /** Relative path under filesDir, as stored on the entry. */
    val photoPath: String? = null,
    val bangla: Boolean = true,
    /** Why the last save was refused; cleared by the next key. */
    val saveError: InputError? = null,
    val saving: Boolean = false,
    /** S12 is up: a supplier দিলাম would leave the drawer below zero (R-C4). */
    val lowCash: LowCash? = null,
    /** The মালিক দিল R-C4 added for the entry being edited, if any: delete asks about it (M4.3). */
    val linkedOwnerIn: Long? = null,
) {
    val gave: CalcResult get() = Calculator.evaluate(gaveExpr)
    val got: CalcResult get() = Calculator.evaluate(gotExpr)

    /** The preview's এখন: আগে + পেলাম − দিলাম, counting an amount that cannot be read as zero. */
    val after: Long get() = before + got.paisaOrZero() - gave.paisaOrZero()

    /** A sum that cannot be used shows at once; otherwise the save error, if any. */
    val error: InputError? get() = (gave as? CalcResult.Error)?.error ?: (got as? CalcResult.Error)?.error ?: saveError
}

private fun CalcResult.paisaOrZero(): Long = (this as? CalcResult.Ok)?.paisa ?: 0L

/** An entry S07 deleted, with the মালিক দিল deleted along with it, for S06's আনডু. */
data class DeletedEntry(val txnId: String, val ownerInId: String? = null)

/** One-off notes for the snackbar. */
enum class EntryFormNote { PHOTO_UNREADABLE, CAMERA_UNAVAILABLE }

/** S07 add or edit a দিলাম / পেলাম entry (F03, F06, US-05). */
@HiltViewModel
class EntryFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val parties: PartyRepository,
    private val cash: CashRepository,
    private val transactions: TransactionRunner,
    private val businesses: BusinessRepository,
    private val settings: SettingsRepository,
    private val photos: PhotoStore,
    private val now: NowMillis,
) : ViewModel() {
    /** Read by key so plain JVM tests need no Bundle. */
    private val partyId: String = checkNotNull(savedStateHandle.get<String>(AddEditEntry::partyId.name))
    private val txnId: String? = savedStateHandle.get<String>(AddEditEntry::txnId.name)
    private val focusGot: Boolean = savedStateHandle.get<Boolean>(AddEditEntry::focusGot.name) ?: false

    val note = TextFieldState()

    private val today = Instant.fromEpochMilliseconds(now()).toLocalDateTime(TimeZone.currentSystemDefault()).date
    private val _state = MutableStateFlow(
        EntryFormUiState(
            editing = txnId != null,
            field = if (focusGot) EntryField.GOT else EntryField.GAVE,
            date = today,
            today = today,
        ),
    )
    val state: StateFlow<EntryFormUiState> = _state.asStateFlow()

    private var loaded: PartyTxn? = null
    private var linked: CashEntry? = null

    /** The content URI handed to the camera app, kept here so it survives a configuration change. */
    private var cameraUri: String? = null

    private val _saved = Channel<String>(Channel.BUFFERED)

    /** Emits the entry's ID once saved. */
    val saved = _saved.receiveAsFlow()

    private val _deleted = Channel<DeletedEntry>(Channel.BUFFERED)

    /** Emits what was deleted (US-08); S06 then offers আনডু. */
    val deleted = _deleted.receiveAsFlow()

    private val _notes = Channel<EntryFormNote>(Channel.BUFFERED)
    val notes = _notes.receiveAsFlow()

    init {
        viewModelScope.launch {
            settings.settings.map { useBanglaDigits(it.language, it.digits) }.distinctUntilChanged().collect { bn ->
                _state.update { it.copy(bangla = bn) }
            }
        }
        viewModelScope.launch { load() }
        viewModelScope.launch {
            snapshotFlow { note.text.toString() }.drop(1).collect { _state.update { it.copy(saveError = null) } }
        }
    }

    private suspend fun load() {
        val ledger = parties.observeLedger(partyId).first() ?: return
        val txn = txnId?.let { parties.getTxn(it) }
        loaded = txn
        linked = txn?.let { cash.linkedOwnerIn(it.id) }
        // Editing: the preview's আগে is the balance without this entry's old amounts.
        val before = ledger.balance - (txn?.let { it.got - it.gave } ?: 0L)
        txn?.note?.let { note.setTextAndPlaceCursorAtEnd(it) }
        _state.update { s ->
            s.copy(
                ready = true,
                partyName = ledger.party.name,
                partyType = ledger.party.type,
                before = before,
                gaveExpr = txn?.gave?.takeIf { it > 0 }?.let(Calculator::plain) ?: s.gaveExpr,
                gotExpr = txn?.got?.takeIf { it > 0 }?.let(Calculator::plain) ?: s.gotExpr,
                field = when {
                    txn == null -> s.field
                    txn.gave > 0 -> EntryField.GAVE
                    else -> EntryField.GOT
                },
                date = txn?.entryDate ?: s.date,
                photoPath = txn?.photoPath,
                linkedOwnerIn = linked?.amount,
            )
        }
    }

    fun selectField(field: EntryField) = _state.update { it.copy(field = field) }

    /** A keypad key ([Calculator.press]) on the selected card. */
    fun press(key: String) = _state.update { s ->
        when (s.field) {
            EntryField.GAVE -> s.copy(gaveExpr = Calculator.press(s.gaveExpr, key), saveError = null)
            EntryField.GOT -> s.copy(gotExpr = Calculator.press(s.gotExpr, key), saveError = null)
        }
    }

    /** R-D1: the date may move back, never past today. Returns false if refused. */
    fun setDate(date: LocalDate): Boolean {
        val refused = checkEntryDate(date, today)
        _state.update { if (refused == null) it.copy(date = date, saveError = null) else it.copy(saveError = refused) }
        return refused == null
    }

    fun onPhotoPicked(uri: String) {
        viewModelScope.launch {
            val path = photos.import(uri)
            if (path ==
                null
            ) {
                _notes.send(EntryFormNote.PHOTO_UNREADABLE)
            } else {
                _state.update { it.copy(photoPath = path) }
            }
        }
    }

    /** A fresh URI for the camera app, or null (with a note) if none can be made. */
    suspend fun prepareCamera(): String? = photos.cameraTarget().also {
        cameraUri = it
        if (it == null) _notes.send(EntryFormNote.CAMERA_UNAVAILABLE)
    }

    /** The camera app came back; [taken] is false when the owner cancelled. */
    fun onCameraResult(taken: Boolean) {
        val uri = cameraUri ?: return
        cameraUri = null
        if (taken) onPhotoPicked(uri)
    }

    fun cameraUnavailable() {
        cameraUri = null
        viewModelScope.launch { _notes.send(EntryFormNote.CAMERA_UNAVAILABLE) }
    }

    fun removePhoto() = _state.update { it.copy(photoPath = null) }

    fun save() {
        val s = _state.value
        if (s.saving || !s.ready) return
        val gave = s.gave
        val got = s.got
        if (gave is CalcResult.Error || got is CalcResult.Error) return
        val gavePaisa = gave.paisaOrZero()
        val gotPaisa = got.paisaOrZero()
        val noteText = note.text.toString().trim().ifEmpty { null }
        validatePartyTxn(gavePaisa, gotPaisa, s.date, today, noteText)?.let { e ->
            _state.update { it.copy(saveError = e) }
            return
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val draft = Draft(gavePaisa, gotPaisa, s.date, noteText, s.photoPath)
            // R-C4: a supplier দিলাম may not quietly push the drawer below zero on its date.
            val out = cashOutAmount(s.partyType, gavePaisa, gotPaisa)
            if (out > 0) {
                val shop = checkNotNull(businesses.active()) { "No active shop" }
                val before = cash.cashInHand(shop.id, s.date, excludingPartyTxnId = loaded?.id)
                val short = shortfall(before, out)
                if (short > 0) {
                    pending = draft
                    _state.update { it.copy(saving = false, lowCash = LowCash(before, out, short)) }
                    return@launch
                }
            }
            persist(draft, ownerIn = 0)
        }
    }

    /** S12 "হ্যাঁ, মালিক দিল": the entry plus a মালিক দিল for exactly the shortfall, in one transaction. */
    fun coverWithOwnerIn() = resolveLowCash(withOwnerIn = true)

    /** S12 "না, তবুও সেভ করুন": the entry alone; cash shows below zero. */
    fun saveDespiteLowCash() = resolveLowCash(withOwnerIn = false)

    /** S12 Back or tap outside: nothing saved, the form stays as it was. */
    fun dismissLowCash() {
        pending = null
        _state.update { it.copy(lowCash = null) }
    }

    private fun resolveLowCash(withOwnerIn: Boolean) {
        val low = _state.value.lowCash ?: return
        val draft = pending ?: return
        pending = null
        _state.update { it.copy(lowCash = null, saving = true) }
        viewModelScope.launch { persist(draft, ownerIn = if (withOwnerIn) low.shortfall else 0) }
    }

    /** What the owner asked to save, held while S12 is up. */
    private data class Draft(val gave: Long, val got: Long, val date: LocalDate, val note: String?, val photo: String?)

    private var pending: Draft? = null

    private suspend fun persist(d: Draft, ownerIn: Long) {
        val shop = checkNotNull(businesses.active()) { "No active shop" }
        val id = transactions.run {
            val old = loaded
            val id = if (old == null) {
                parties.addTxn(
                    shop.id,
                    PartyTxn(
                        id = "",
                        partyId = partyId,
                        gave = d.gave,
                        got = d.got,
                        entryDate = d.date,
                        createdAt = 0,
                        note = d.note,
                        photoPath = d.photo,
                    ),
                )
            } else {
                parties.updateTxn(
                    old.copy(gave = d.gave, got = d.got, entryDate = d.date, note = d.note, photoPath = d.photo),
                )
                old.id
            }
            if (ownerIn > 0) cash.coverShortfall(shop.id, id, ownerIn, d.date)
            id
        }
        _saved.send(id)
    }

    /**
     * Moves the entry being edited to the recycle bin (R-D2). With [alsoOwnerIn], the মালিক দিল
     * R-C4 added for it goes too, in the same transaction (M4.3).
     */
    fun delete(alsoOwnerIn: Boolean = false) {
        val old = loaded ?: return
        if (_state.value.saving) return
        _state.update { it.copy(saving = true) }
        val ownerIn = linked?.takeIf { alsoOwnerIn }
        viewModelScope.launch {
            transactions.run {
                parties.deleteTxn(old.id)
                ownerIn?.let { cash.deleteEntry(it.id) }
            }
            _deleted.send(DeletedEntry(old.id, ownerIn?.id))
        }
    }
}
