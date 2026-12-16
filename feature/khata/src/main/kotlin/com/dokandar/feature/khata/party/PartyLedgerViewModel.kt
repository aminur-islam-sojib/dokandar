package com.dokandar.feature.khata.party

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.model.BalanceSide
import com.dokandar.core.domain.model.PartyLedger
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.model.useBanglaDigits
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.core.domain.repository.PrivacyState
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.rules.sideOf
import com.dokandar.feature.khata.navigation.PartyDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** One S06 line: an entry, or the শুরু (opening) line, with the balance after it. */
@Immutable
data class LedgerLineUi(
    val key: String,
    val date: String,
    val opening: Boolean,
    val gave: String?,
    val got: String?,
    val note: String?,
    val balanceAfter: String,
    val sideAfter: BalanceSide,
)

sealed interface PartyLedgerUiState {
    data object Loading : PartyLedgerUiState

    /** The party was deleted while open. */
    data object Gone : PartyLedgerUiState

    @Immutable
    data class Ready(
        val name: String,
        val type: PartyType,
        val phone: String?,
        val balance: String,
        val side: BalanceSide,
        /** Newest first; the শুরু line, when there is an opening due, is last. */
        val lines: List<LedgerLineUi>,
        val amountsHidden: Boolean,
    ) : PartyLedgerUiState
}

/**
 * S06 as far as M2.3 needs it: balance header and the lines with running balances (R-P4).
 * Actions, footer totals and the call button come with M3.1.
 */
@HiltViewModel
class PartyLedgerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    parties: PartyRepository,
    settings: SettingsRepository,
    privacy: PrivacyState,
) : ViewModel() {
    /** [PartyDetail.partyId]; read by key so plain JVM tests need no Bundle. */
    val partyId: String = checkNotNull(savedStateHandle.get<String>(PartyDetail::partyId.name))

    val state: StateFlow<PartyLedgerUiState> = combine(
        parties.observeLedger(partyId),
        settings.settings.map { useBanglaDigits(it.language, it.digits) },
        privacy.hidden,
    ) { ledger, bangla, hidden ->
        if (ledger == null) PartyLedgerUiState.Gone else ledger.toUi(bangla, hidden)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PartyLedgerUiState.Loading)

    private fun PartyLedger.toUi(bangla: Boolean, hidden: Boolean): PartyLedgerUiState.Ready {
        fun money(paisa: Long) = BnFormat.money(paisa, bangla)
        val entries = rows.map { row ->
            LedgerLineUi(
                key = row.txn.id,
                date = BnFormat.shortDate(row.txn.entryDate, bangla),
                opening = false,
                gave = row.txn.gave.takeIf { it > 0 }?.let(::money),
                got = row.txn.got.takeIf { it > 0 }?.let(::money),
                note = row.txn.note,
                balanceAfter = money(row.balanceAfter),
                sideAfter = sideOf(row.balanceAfter),
            )
        }
        val openingLine = party.openingAmount.takeIf { it != 0L }?.let { amount ->
            LedgerLineUi(
                key = "opening",
                date = BnFormat.shortDate(party.openingDate, bangla),
                opening = true,
                // A পাবো opening is money the party owes, like a দিলাম; a দেবো opening is like a পেলাম.
                gave = if (amount < 0) money(amount) else null,
                got = if (amount > 0) money(amount) else null,
                note = null,
                balanceAfter = money(amount),
                sideAfter = sideOf(amount),
            )
        }
        return PartyLedgerUiState.Ready(
            name = party.name,
            type = party.type,
            phone = party.phone,
            balance = money(balance),
            side = sideOf(balance),
            lines = entries.reversed() + listOfNotNull(openingLine),
            amountsHidden = hidden,
        )
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
