package com.dokandar.feature.khata.receipt

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.model.useBanglaDigits
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.core.domain.repository.ReceiptCard
import com.dokandar.core.domain.repository.ReceiptImages
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.rules.balanceBefore
import com.dokandar.feature.khata.navigation.EntrySaved
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

sealed interface EntrySavedUiState {
    data object Loading : EntrySavedUiState

    /** The entry or its party is gone. */
    data object Gone : EntrySavedUiState

    /** Amounts are paisa with the shop's signs (R-P1); the screen formats them. */
    @Immutable
    data class Ready(
        val partyId: String,
        val partyName: String,
        val partyType: PartyType,
        /** Saved phone, 01XXXXXXXXX; null sends WhatsApp and SMS to the party form. */
        val phone: String?,
        val shopName: String,
        val shopPhone: String?,
        val entryDate: LocalDate,
        val hour: Int,
        val minute: Int,
        val note: String?,
        /**
         * The party's balance before this entry. Worked out from the current balance, so the
         * receipt always ends on what the party owes now, even for a backdated entry (R-P4).
         */
        val previous: Long,
        val gave: Long,
        val got: Long,
        val balance: Long,
        val bangla: Boolean,
    ) : EntrySavedUiState
}

/** S08 entry saved: the receipt and ways to send it (F08, US-06). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class EntrySavedViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    parties: PartyRepository,
    businesses: BusinessRepository,
    settings: SettingsRepository,
    private val images: ReceiptImages,
) : ViewModel() {
    /** Read by key so plain JVM tests need no Bundle. */
    private val txnId: String = checkNotNull(savedStateHandle.get<String>(EntrySaved::txnId.name))

    val state: StateFlow<EntrySavedUiState> = flow { emit(parties.getTxn(txnId)) }
        .flatMapLatest { txn ->
            if (txn == null) {
                flowOf(EntrySavedUiState.Gone)
            } else {
                // The ledger is watched, so a phone added from here shows on return.
                combine(
                    parties.observeLedger(txn.partyId),
                    businesses.observeActive(),
                    settings.settings.map { useBanglaDigits(it.language, it.digits) },
                ) { ledger, shop, bangla ->
                    if (ledger == null) return@combine EntrySavedUiState.Gone
                    val created = Instant.fromEpochMilliseconds(
                        txn.createdAt,
                    ).toLocalDateTime(TimeZone.currentSystemDefault())
                    EntrySavedUiState.Ready(
                        partyId = ledger.party.id,
                        partyName = ledger.party.name,
                        partyType = ledger.party.type,
                        phone = ledger.party.phone,
                        shopName = shop?.name.orEmpty(),
                        shopPhone = shop?.phone,
                        entryDate = txn.entryDate,
                        hour = created.hour,
                        minute = created.minute,
                        note = txn.note?.takeIf { it.isNotBlank() },
                        previous = balanceBefore(ledger.balance, txn.gave, txn.got),
                        gave = txn.gave,
                        got = txn.got,
                        balance = ledger.balance,
                        bangla = bangla,
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), EntrySavedUiState.Loading)

    /** US-06 অন্যান্য: the receipt as a PNG content URI, or null if it could not be drawn. */
    suspend fun receiptImage(card: ReceiptCard): String? = images.render(card)

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
