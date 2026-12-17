package com.dokandar.feature.stock.ledger

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.core.domain.model.ProductLedger
import com.dokandar.core.domain.model.useBanglaDigits
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.repository.StockRepository
import com.dokandar.core.domain.rules.averageCostPerUnit
import com.dokandar.core.domain.rules.stockLines
import com.dokandar.core.domain.rules.stockTotals
import com.dokandar.feature.stock.navigation.ProductLedger as ProductLedgerRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Instant
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** One S15 line: a move and the stock after it. Quantities are formatted without the unit. */
@Immutable
data class MoveLineUi(
    val id: String,
    /** "১৫ ডিসে · দুপুর ১:২০". */
    val dateTime: String,
    val stockIn: Boolean,
    val note: String?,
    /** Total cost of a purchase ("৳১,২০০"); null for a sale. */
    val cost: String?,
    val qty: String,
    val after: String,
)

sealed interface ProductLedgerUiState {
    data object Loading : ProductLedgerUiState

    /** The product was deleted (or never existed): S15 closes. */
    data object Gone : ProductLedgerUiState

    @Immutable
    data class Ready(
        val productId: String,
        val name: String,
        val unit: String,
        val qty: String,
        val value: String,
        /** Per whole unit; null when nothing is in stock. */
        val average: String?,
        val bought: String,
        val sold: String,
        /** Newest first (US-20). */
        val lines: List<MoveLineUi>,
    ) : ProductLedgerUiState
}

/** S15 product ledger (F16, F17, US-20). */
@HiltViewModel
class ProductLedgerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val stock: StockRepository,
    settings: SettingsRepository,
) : ViewModel() {
    /** Read by key so plain JVM tests need no Bundle. */
    private val productId: String = checkNotNull(savedStateHandle.get<String>(ProductLedgerRoute::productId.name))

    private val zone = TimeZone.currentSystemDefault()

    val state: StateFlow<ProductLedgerUiState> = combine(
        stock.observeLedger(productId),
        settings.settings.map { useBanglaDigits(it.language, it.digits) },
    ) { ledger, bangla ->
        ledger?.toUi(bangla) ?: ProductLedgerUiState.Gone
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ProductLedgerUiState.Loading)

    /** আনডু after S16 deleted a move. It cannot fail here: the move was live a moment ago. */
    fun restoreMove(moveId: String) {
        viewModelScope.launch { stock.restoreMove(moveId) }
    }

    private fun ProductLedger.toUi(bangla: Boolean): ProductLedgerUiState.Ready {
        fun qty(milli: Long) = BnFormat.quantity(milli, bangla)
        val totals = stockTotals(moves)
        return ProductLedgerUiState.Ready(
            productId = product.id,
            name = product.name,
            unit = product.unitName,
            qty = qty(state.qtyMilli),
            value = BnFormat.money(state.valuePaisa, bangla),
            average = averageCostPerUnit(state)?.let { BnFormat.money(it, bangla) },
            bought = qty(totals.boughtMilli),
            sold = qty(totals.soldMilli),
            lines = stockLines(moves).asReversed().map { line ->
                val m = line.move
                val created = Instant.fromEpochMilliseconds(m.createdAt).toLocalDateTime(zone)
                MoveLineUi(
                    id = m.id,
                    dateTime = BnFormat.shortDate(m.date, bangla) + " · " +
                        BnFormat.time(created.hour, created.minute, bangla),
                    stockIn = m.direction == MoveDirection.IN,
                    note = m.note?.takeIf { it.isNotBlank() },
                    cost = m.totalCost?.takeIf { m.direction == MoveDirection.IN }?.let { BnFormat.money(it, bangla) },
                    qty = qty(m.qtyMilli),
                    after = qty(line.after.qtyMilli),
                )
            },
        )
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
