package com.dokandar.feature.cashbox.entry

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokandar.core.domain.model.CashEntry
import com.dokandar.core.domain.model.CashKind
import com.dokandar.core.domain.model.LowCash
import com.dokandar.core.domain.model.useBanglaDigits
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.CashRepository
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.repository.TransactionRunner
import com.dokandar.core.domain.rules.CalcResult
import com.dokandar.core.domain.rules.Calculator
import com.dokandar.core.domain.rules.InputError
import com.dokandar.core.domain.rules.cashEffect
import com.dokandar.core.domain.rules.cashOutAmount
import com.dokandar.core.domain.rules.checkEntryDate
import com.dokandar.core.domain.rules.shortfall
import com.dokandar.core.domain.rules.validateCashEntry
import com.dokandar.core.domain.util.NowMillis
import com.dokandar.feature.cashbox.navigation.CashEntryForm
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.abs
import kotlin.time.Instant
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** The S11 type chips, in the design's order (US-14). ক্যাশ বেচা is the default. */
val CASH_ENTRY_KINDS = listOf(
    CashKind.CASH_SALE,
    CashKind.CASH_PURCHASE,
    CashKind.EXPENSE,
    CashKind.OWNER_IN,
    CashKind.OWNER_OUT,
)

@Immutable
data class CashEntryFormUiState(
    /** False until the entry being edited (if any) and the drawer figure have loaded. */
    val ready: Boolean = false,
    val editing: Boolean = false,
    val kind: CashKind = CashKind.CASH_SALE,
    val expr: String = "",
    val date: LocalDate,
    val today: LocalDate,
    /** Cash in hand at the end of [date] without this entry (R-C1). */
    val cashBefore: Long = 0,
    val bangla: Boolean = true,
    val saveError: InputError? = null,
    val saving: Boolean = false,
    /** S12 is up (R-C4). */
    val lowCash: LowCash? = null,
    /** Only for ADJUSTMENT, which keeps its sign: true if it took cash out. */
    val adjustOut: Boolean = false,
    /** The মালিক দিল R-C4 added for the entry being edited, if any: delete asks about it (M4.3). */
    val linkedOwnerIn: Long? = null,
) {
    val result: CalcResult get() = Calculator.evaluate(expr)

    /** The type chips are hidden for the opening count and adjustments: those keep their type. */
    val kindFixed: Boolean get() = kind !in CASH_ENTRY_KINDS

    /** Money coming in (+) or going out (−). */
    val cashIn: Boolean get() = if (kind == CashKind.ADJUSTMENT) !adjustOut else cashEffect(kind, 1) > 0

    /** The amount as stored: signed for ADJUSTMENT. Zero when the sum cannot be read. */
    val amount: Long get() {
        val paisa = (result as? CalcResult.Ok)?.paisa ?: 0L
        return if (kind == CashKind.ADJUSTMENT && adjustOut) -paisa else paisa
    }

    /** "সেভের পর ক্যাশে থাকবে". */
    val cashAfter: Long get() = cashBefore + cashEffect(kind, amount)

    val error: InputError? get() = (result as? CalcResult.Error)?.error ?: saveError
}

/** A cash entry S11 deleted, with the মালিক দিল deleted along with it, for S10's আনডু. */
data class DeletedCash(val entryId: String, val ownerInId: String? = null)

/** S11 add or edit a cash entry (F10, F11, US-14), with the S12 low-cash prompt (US-15). */
@HiltViewModel
class CashEntryFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val cash: CashRepository,
    private val transactions: TransactionRunner,
    private val businesses: BusinessRepository,
    settings: SettingsRepository,
    now: NowMillis,
) : ViewModel() {
    /** Read by key so plain JVM tests need no Bundle. */
    private val entryId: String? = savedStateHandle.get<String>(CashEntryForm::entryId.name)
    private val today = Instant.fromEpochMilliseconds(now()).toLocalDateTime(TimeZone.currentSystemDefault()).date

    val note = TextFieldState()

    private val _state = MutableStateFlow(
        CashEntryFormUiState(
            editing = entryId != null,
            kind = savedStateHandle.get<String>(CashEntryForm::kind.name)
                ?.let { k -> CASH_ENTRY_KINDS.firstOrNull { it.name == k } } ?: CashKind.CASH_SALE,
            date = savedStateHandle.get<String>(CashEntryForm::date.name)?.let(LocalDate::parse)
                ?.coerceAtMost(today) ?: today,
            today = today,
        ),
    )
    val state: StateFlow<CashEntryFormUiState> = _state.asStateFlow()

    private var loaded: CashEntry? = null
    private var linked: CashEntry? = null
    private var shopId: String? = null

    private val _saved = Channel<String>(Channel.BUFFERED)

    /** Emits the entry's ID once saved; S10 is then shown again. */
    val saved = _saved.receiveAsFlow()

    private val _deleted = Channel<DeletedCash>(Channel.BUFFERED)

    /** Emits what was deleted (F06); S10 then offers আনডু. */
    val deleted = _deleted.receiveAsFlow()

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
        val shop = businesses.active() ?: return
        shopId = shop.id
        val entry = entryId?.let { cash.getEntry(it) }
        loaded = entry
        linked = entry?.let { cash.linkedOwnerIn(it.id) }
        entry?.note?.let { note.setTextAndPlaceCursorAtEnd(it) }
        _state.update { s ->
            if (entry == null) {
                s
            } else {
                s.copy(
                    kind = entry.kind,
                    expr = abs(entry.amount).takeIf { it > 0 }?.let(Calculator::plain) ?: "",
                    date = entry.date,
                    adjustOut = entry.kind == CashKind.ADJUSTMENT && entry.amount < 0,
                    linkedOwnerIn = linked?.amount,
                )
            }
        }
        refreshCash()
        _state.update { it.copy(ready = true) }
    }

    private suspend fun refreshCash() {
        val shop = shopId ?: return
        val before = cash.cashInHand(shop, _state.value.date, excludingCashEntryId = loaded?.id)
        _state.update { it.copy(cashBefore = before) }
    }

    fun selectKind(kind: CashKind) {
        if (_state.value.kindFixed || kind !in CASH_ENTRY_KINDS) return
        _state.update { it.copy(kind = kind, saveError = null) }
    }

    fun press(key: String) = _state.update { it.copy(expr = Calculator.press(it.expr, key), saveError = null) }

    /** R-D1: back in time only. Returns false if refused. */
    fun setDate(date: LocalDate): Boolean {
        val refused = checkEntryDate(date, today)
        _state.update { if (refused == null) it.copy(date = date, saveError = null) else it.copy(saveError = refused) }
        if (refused == null) viewModelScope.launch { refreshCash() }
        return refused == null
    }

    fun save() {
        val s = _state.value
        if (s.saving || !s.ready || s.result is CalcResult.Error) return
        val noteText = note.text.toString().trim().ifEmpty { null }
        validateCashEntry(
            amount = s.amount,
            date = s.date,
            today = today,
            note = noteText,
            signed = s.kind == CashKind.ADJUSTMENT,
            zeroAllowed = s.kind == CashKind.OPENING_CASH,
        )?.let { e ->
            _state.update { it.copy(saveError = e) }
            return
        }
        val draft = (loaded ?: CashEntry("", s.kind, 0, s.date, createdAt = 0))
            .copy(kind = s.kind, amount = s.amount, date = s.date, note = noteText)
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val shop = shopId ?: return@launch
            // R-C4: checked on the entry's own date, without the entry itself.
            val out = cashOutAmount(draft.kind, draft.amount)
            if (out > 0) {
                val before = cash.cashInHand(shop, draft.date, excludingCashEntryId = loaded?.id)
                val short = shortfall(before, out)
                if (short > 0) {
                    pending = draft
                    _state.update { it.copy(saving = false, lowCash = LowCash(before, out, short)) }
                    return@launch
                }
            }
            persist(shop, draft, ownerIn = 0)
        }
    }

    /** S12 "হ্যাঁ, মালিক দিল". */
    fun coverWithOwnerIn() = resolveLowCash(withOwnerIn = true)

    /** S12 "না, তবুও সেভ করুন". */
    fun saveDespiteLowCash() = resolveLowCash(withOwnerIn = false)

    /** S12 Back or tap outside: nothing saved. */
    fun dismissLowCash() {
        pending = null
        _state.update { it.copy(lowCash = null) }
    }

    private var pending: CashEntry? = null

    private fun resolveLowCash(withOwnerIn: Boolean) {
        val low = _state.value.lowCash ?: return
        val draft = pending ?: return
        val shop = shopId ?: return
        pending = null
        _state.update { it.copy(lowCash = null, saving = true) }
        viewModelScope.launch { persist(shop, draft, ownerIn = if (withOwnerIn) low.shortfall else 0) }
    }

    private suspend fun persist(shop: String, entry: CashEntry, ownerIn: Long) {
        val id = transactions.run {
            val id = if (loaded == null) {
                cash.addEntry(shop, entry)
            } else {
                cash.updateEntry(entry)
                entry.id
            }
            if (ownerIn > 0) cash.coverShortfall(shop, id, ownerIn, entry.date)
            id
        }
        _saved.send(id)
    }

    /**
     * Moves the entry being edited to the recycle bin (R-D2). With [alsoOwnerIn], the মালিক দিল
     * R-C4 added for it goes too, in the same transaction.
     */
    fun delete(alsoOwnerIn: Boolean = false) {
        val old = loaded ?: return
        if (_state.value.saving) return
        _state.update { it.copy(saving = true) }
        val ownerIn = linked?.takeIf { alsoOwnerIn }
        viewModelScope.launch {
            transactions.run {
                cash.deleteEntry(old.id)
                ownerIn?.let { cash.deleteEntry(it.id) }
            }
            _deleted.send(DeletedCash(old.id, ownerIn?.id))
        }
    }
}
