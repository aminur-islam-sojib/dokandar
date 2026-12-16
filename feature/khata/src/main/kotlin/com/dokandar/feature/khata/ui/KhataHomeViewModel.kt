package com.dokandar.feature.khata.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.format.RelativeTime
import com.dokandar.core.domain.format.relativeTime
import com.dokandar.core.domain.model.BalanceSide
import com.dokandar.core.domain.model.HomeTotals
import com.dokandar.core.domain.model.PartyBalance
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.model.useBanglaDigits
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.core.domain.repository.PrivacyState
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.rules.PartyCounts
import com.dokandar.core.domain.rules.PartyFilter
import com.dokandar.core.domain.rules.PartySort
import com.dokandar.core.domain.rules.partyCounts
import com.dokandar.core.domain.rules.partyList
import com.dokandar.core.domain.rules.sideOf
import com.dokandar.core.domain.util.NowMillis
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** One party row on S04, already formatted except for the words that come from string resources. */
@Immutable
data class PartyRowUi(
    val id: String,
    val name: String,
    val type: PartyType,
    /** "৳১,২০০", unsigned: [side] carries the direction. */
    val amount: String,
    val side: BalanceSide,
    val lastActivity: RelativeTime,
)

sealed interface KhataHomeUiState {
    data object Loading : KhataHomeUiState

    @Immutable
    data class Ready(
        val shopName: String,
        val today: LocalDate,
        val bangla: Boolean,
        val totalPabo: String,
        val totalDebo: String,
        val counts: PartyCounts,
        /** False on S03: no parties at all, before any search or filter. */
        val hasParties: Boolean,
        val rows: List<PartyRowUi>,
        val filter: PartyFilter,
        val sort: PartySort,
        val amountsHidden: Boolean,
    ) : KhataHomeUiState
}

/** S03/S04 খাতা home: totals, counts, and the searched, filtered and sorted party list (US-04). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class KhataHomeViewModel @Inject constructor(
    businesses: BusinessRepository,
    private val parties: PartyRepository,
    settings: SettingsRepository,
    private val privacy: PrivacyState,
    private val now: NowMillis,
) : ViewModel() {
    /** The search box. Results follow every keystroke (US-04). */
    val query = TextFieldState()

    private val filter = MutableStateFlow(PartyFilter.ALL)
    private val sort = MutableStateFlow(PartySort.RECENT)

    private val shopData = businesses.observeActive().flatMapLatest { shop ->
        if (shop == null) {
            flowOf(null)
        } else {
            combine(parties.observeBalances(shop.id), parties.observeHomeTotals(shop.id)) { list, totals ->
                ShopData(shop.name, list, totals)
            }
        }
    }

    private val controls = combine(filter, sort, snapshotFlow { query.text.toString() }) { f, s, q ->
        Controls(f, s, q)
    }

    private val bangla = settings.settings.map { useBanglaDigits(it.language, it.digits) }

    val state: StateFlow<KhataHomeUiState> =
        combine(shopData, controls, bangla, privacy.hidden) { data, c, bn, hidden ->
            if (data == null) KhataHomeUiState.Loading else build(data, c, bn, hidden)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), KhataHomeUiState.Loading)

    fun setFilter(value: PartyFilter) {
        filter.value = value
    }

    fun setSort(value: PartySort) {
        sort.value = value
    }

    fun toggleAmounts() = privacy.toggle()

    /** আনডু for a party just deleted in S06: it comes back with its entries (US-09). */
    fun restoreParty(partyId: String) {
        viewModelScope.launch { parties.restoreParty(partyId) }
    }

    private fun build(data: ShopData, c: Controls, bangla: Boolean, hidden: Boolean): KhataHomeUiState.Ready {
        val nowMillis = now()
        val zone = TimeZone.currentSystemDefault()
        return KhataHomeUiState.Ready(
            shopName = data.shopName,
            today = Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(zone).date,
            bangla = bangla,
            totalPabo = BnFormat.money(data.totals.totalPabo, bangla),
            totalDebo = BnFormat.money(data.totals.totalDebo, bangla),
            counts = partyCounts(data.parties),
            hasParties = data.parties.isNotEmpty(),
            rows = partyList(data.parties, c.query, c.filter, c.sort).map { it.toRow(bangla, nowMillis, zone) },
            filter = c.filter,
            sort = c.sort,
            amountsHidden = hidden,
        )
    }

    private fun PartyBalance.toRow(bangla: Boolean, nowMillis: Long, zone: TimeZone) = PartyRowUi(
        id = id,
        name = name,
        type = type,
        amount = BnFormat.money(balance, bangla),
        side = sideOf(balance),
        lastActivity = relativeTime(lastActivity, nowMillis, zone),
    )

    private data class ShopData(val shopName: String, val parties: List<PartyBalance>, val totals: HomeTotals)

    private data class Controls(val filter: PartyFilter, val sort: PartySort, val query: String)

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
