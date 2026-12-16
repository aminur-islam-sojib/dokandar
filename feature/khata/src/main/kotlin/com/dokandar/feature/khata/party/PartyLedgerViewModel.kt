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
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.core.domain.repository.PrivacyState
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.rules.reminderAmount
import com.dokandar.core.domain.rules.sideOf
import com.dokandar.core.domain.util.NowMillis
import com.dokandar.feature.khata.navigation.PartyDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Instant
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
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
    parties: PartyRepository,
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
    }
}
