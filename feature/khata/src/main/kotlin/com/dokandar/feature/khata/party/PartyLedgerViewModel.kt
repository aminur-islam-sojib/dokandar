package com.dokandar.feature.khata.party

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.format.RelativeTime
import com.dokandar.core.domain.format.relativeTime
import com.dokandar.core.domain.model.BalanceSide
import com.dokandar.core.domain.model.PartyLedger
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.model.useBanglaDigits
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.CashRepository
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.core.domain.repository.PrivacyState
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.repository.TransactionRunner
import com.dokandar.core.domain.rules.reminderAmount
import com.dokandar.core.domain.rules.sideOf
import com.dokandar.core.domain.util.NowMillis
import com.dokandar.feature.khata.navigation.PartyDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Instant
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** One S06 line: an entry, or the শুরু (opening) line, with the running balance after it (R-P4). */
@Immutable
data class LedgerLineUi(
    val key: String,
    /** "১৫ ডিসে". */
    val date: String,
    /** "বিকাল ৪:১০"; null on the শুরু line. */
    val time: String?,
    val opening: Boolean,
    val note: String?,
    /** Formatted amount, or null for "–". */
    val gave: String?,
    val got: String?,
    val balanceAfter: String,
    val sideAfter: BalanceSide,
    val hasPhoto: Boolean = false,
    val edited: Boolean = false,
)

/** One version of an entry in the R-D3 history dialog. */
@Immutable
data class EntryVersionUi(
    /** When these values were replaced ("১৫ ডিসে, বিকাল ৪:১০"); null for the current values. */
    val until: String?,
    val gave: String,
    val got: String,
    val date: String,
    val note: String?,
    val hadPhoto: Boolean,
)

/** R-D3: an edited entry now, then its earlier values, newest first. */
@Immutable
data class EntryHistoryUi(val versions: List<EntryVersionUi>)

sealed interface PartyLedgerUiState {
    data object Loading : PartyLedgerUiState

    /** The party was deleted while open. */
    data object Gone : PartyLedgerUiState

    @Immutable
    data class Ready(
        val name: String,
        val type: PartyType,
        /** "০১৭১১-০০০০০০" for display; null with no phone. */
        val phone: String?,
        /** 01711000000, for the dialler. */
        val dialNumber: String?,
        val balance: String,
        val side: BalanceSide,
        /** "শেষ লেনদেন": when the newest entry was saved; null with no entries. */
        val lastEntry: RelativeTime?,
        /** Newest first; the শুরু line, when there is an opening due, is last. */
        val lines: List<LedgerLineUi>,
        /** Footer: entries plus the opening on its side, so পেলাম − দিলাম = balance. */
        val totalGave: String,
        val totalGot: String,
        val bangla: Boolean,
        val amountsHidden: Boolean,
        /** F09: what a তাগাদা asks for, in paisa; null unless the balance is পাবো. */
        val reminderAmount: Long? = null,
        val shopName: String = "",
        /** bKash / Nagad number from the shop profile, for the reminder. */
        val paymentNumber: String? = null,
    ) : PartyLedgerUiState
}

/** S06 party ledger (F03, F04, US-07). */
@HiltViewModel
class PartyLedgerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val parties: PartyRepository,
    private val cash: CashRepository,
    private val transactions: TransactionRunner,
    settings: SettingsRepository,
    privacy: PrivacyState,
    businesses: BusinessRepository,
    private val now: NowMillis,
) : ViewModel() {
    /** [PartyDetail.partyId]; read by key so plain JVM tests need no Bundle. */
    val partyId: String = checkNotNull(savedStateHandle.get<String>(PartyDetail::partyId.name))

    val state: StateFlow<PartyLedgerUiState> = combine(
        parties.observeLedger(partyId),
        settings.settings.map { useBanglaDigits(it.language, it.digits) },
        privacy.hidden,
        businesses.observeActive(),
    ) { ledger, bangla, hidden, shop ->
        if (ledger == null) {
            PartyLedgerUiState.Gone
        } else {
            ledger.toUi(bangla, hidden).copy(
                reminderAmount = reminderAmount(ledger.balance),
                shopName = shop?.name.orEmpty(),
                paymentNumber = shop?.paymentNumber,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PartyLedgerUiState.Loading)

    private val _history = MutableStateFlow<EntryHistoryUi?>(null)

    /** The open edit-history dialog, if any. */
    val history: StateFlow<EntryHistoryUi?> = _history.asStateFlow()

    private val _partyDeleted = Channel<String>(Channel.BUFFERED)

    /** Emits the party's name once the owner deleted it here (US-09). */
    val partyDeleted = _partyDeleted.receiveAsFlow()

    /** True once the owner deleted the party on this screen, so S06 leaves through [partyDeleted], not as Gone. */
    var deletedHere: Boolean = false
        private set

    fun showHistory(txnId: String) {
        viewModelScope.launch {
            val txn = parties.getTxn(txnId) ?: return@launch
            val bangla = (state.value as? PartyLedgerUiState.Ready)?.bangla ?: true
            val zone = TimeZone.currentSystemDefault()
            fun money(paisa: Long) = if (paisa > 0) BnFormat.money(paisa, bangla) else NONE
            val current = EntryVersionUi(
                until = null,
                gave = money(txn.gave),
                got = money(txn.got),
                date = BnFormat.shortDate(txn.entryDate, bangla),
                note = txn.note,
                hadPhoto = txn.photoPath != null,
            )
            val earlier = parties.txnHistory(txnId).map { v ->
                val at = Instant.fromEpochMilliseconds(v.changedAt).toLocalDateTime(zone)
                EntryVersionUi(
                    until = BnFormat.shortDate(at.date, bangla) + ", " + BnFormat.time(at.hour, at.minute, bangla),
                    gave = money(v.gave),
                    got = money(v.got),
                    date = BnFormat.shortDate(v.entryDate, bangla),
                    note = v.note,
                    hadPhoto = v.hasPhoto,
                )
            }
            _history.value = EntryHistoryUi(listOf(current) + earlier)
        }
    }

    fun closeHistory() {
        _history.value = null
    }

    /** US-09: the party and its entries go to the recycle bin (R-D2). */
    fun deleteParty() {
        val name = (state.value as? PartyLedgerUiState.Ready)?.name ?: return
        if (deletedHere) return
        deletedHere = true
        viewModelScope.launch {
            parties.deleteParty(partyId)
            _partyDeleted.send(name)
        }
    }

    /** আনডু after deleting an entry in S07, with the মালিক দিল deleted along with it, if any. */
    fun restoreTxn(txnId: String, ownerInId: String? = null) {
        viewModelScope.launch {
            transactions.run {
                parties.restoreTxn(txnId)
                ownerInId?.let { cash.restoreEntry(it) }
            }
        }
    }

    private fun PartyLedger.toUi(bangla: Boolean, hidden: Boolean): PartyLedgerUiState.Ready {
        val zone = TimeZone.currentSystemDefault()
        fun money(paisa: Long) = BnFormat.money(paisa, bangla)
        val entries = rows.map { row ->
            val created = Instant.fromEpochMilliseconds(row.txn.createdAt).toLocalDateTime(zone)
            LedgerLineUi(
                key = row.txn.id,
                date = BnFormat.shortDate(row.txn.entryDate, bangla),
                time = BnFormat.time(created.hour, created.minute, bangla),
                opening = false,
                note = row.txn.note?.takeIf { it.isNotBlank() },
                gave = row.txn.gave.takeIf { it > 0 }?.let(::money),
                got = row.txn.got.takeIf { it > 0 }?.let(::money),
                balanceAfter = money(row.balanceAfter),
                sideAfter = sideOf(row.balanceAfter),
                hasPhoto = row.txn.photoPath != null,
                edited = row.txn.edited,
            )
        }
        val openingLine = party.openingAmount.takeIf { it != 0L }?.let { amount ->
            LedgerLineUi(
                key = "opening",
                date = BnFormat.shortDate(party.openingDate, bangla),
                time = null,
                opening = true,
                note = null,
                // A পাবো opening is money they owe, shown like a দিলাম; a দেবো opening like a পেলাম.
                gave = if (amount < 0) money(amount) else null,
                got = if (amount > 0) money(amount) else null,
                balanceAfter = money(amount),
                sideAfter = sideOf(amount),
            )
        }
        return PartyLedgerUiState.Ready(
            name = party.name,
            type = party.type,
            phone = party.phone?.let { BnFormat.phone(it, bangla) },
            dialNumber = party.phone,
            balance = money(balance),
            side = sideOf(balance),
            lastEntry = lastEntryAt?.let { relativeTime(it, now(), zone) },
            lines = entries.reversed() + listOfNotNull(openingLine),
            totalGave = money(gaveColumn),
            totalGot = money(gotColumn),
            bangla = bangla,
            amountsHidden = hidden,
        )
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val NONE = "–"
    }
}
