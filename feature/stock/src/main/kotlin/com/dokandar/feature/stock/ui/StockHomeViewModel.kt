package com.dokandar.feature.stock.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.core.domain.model.ProductStock
import com.dokandar.core.domain.model.useBanglaDigits
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.PrivacyState
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.repository.StockRepository
import com.dokandar.core.domain.rules.stockList
import com.dokandar.core.domain.rules.totalStockValue
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The latest stock move, for the row's second line ("শেষ বেচা ১৫ ডিসে"). */
@Immutable
data class LastMoveUi(val stockIn: Boolean, val date: String)

/** One S13 row. [unit] is the stored unit name; the screen shows built-in units in the app's language. */
@Immutable
data class ProductRowUi(
    val id: String,
    val name: String,
    /** "১০", "২.৫". */
    val quantity: String,
    val unit: String,
    val value: String,
    /** US-20: nothing in stock ("স্টক শেষ"). */
    val outOfStock: Boolean,
    val lastMove: LastMoveUi?,
)

sealed interface StockUiState {
    data object Loading : StockUiState

    @Immutable
    data class Ready(
        /** R-S3: মোট স্টকের দাম of every product, whatever the search. */
        val total: String,
        /** All products, formatted ("৩"). */
        val count: String,
        val hasProducts: Boolean,
        val rows: List<ProductRowUi>,
        val query: String,
        val amountsHidden: Boolean,
    ) : StockUiState
}

/** S13 স্টক (F15, F17, F14, US-20). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StockHomeViewModel @Inject constructor(
    private val stock: StockRepository,
    businesses: BusinessRepository,
    settings: SettingsRepository,
    private val privacy: PrivacyState,
) : ViewModel() {
    val query = TextFieldState()

    val state: StateFlow<StockUiState> = combine(
        businesses.observeActive().map { it?.id }.distinctUntilChanged().flatMapLatest { id ->
            if (id == null) flowOf(null) else stock.observeProducts(id)
        },
        settings.settings.map { useBanglaDigits(it.language, it.digits) },
        privacy.hidden,
        snapshotFlow { query.text.toString() },
    ) { products, bangla, hidden, q ->
        products?.toUi(bangla, hidden, q) ?: StockUiState.Loading
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StockUiState.Loading)

    fun toggleAmounts() = privacy.toggle()

    /** আনডু after S14 deleted a product: it comes back with the moves deleted with it. */
    fun restoreProduct(productId: String) {
        viewModelScope.launch { stock.restoreProduct(productId) }
    }

    private fun List<ProductStock>.toUi(bangla: Boolean, hidden: Boolean, q: String) = StockUiState.Ready(
        total = BnFormat.money(totalStockValue(map { it.state }), bangla),
        count = BnFormat.digits(size.toString(), bangla),
        hasProducts = isNotEmpty(),
        rows = stockList(this, q).map { p ->
            ProductRowUi(
                id = p.product.id,
                name = p.product.name,
                quantity = BnFormat.quantity(p.state.qtyMilli, bangla),
                unit = p.product.unitName,
                value = BnFormat.money(p.state.valuePaisa, bangla),
                outOfStock = p.state.qtyMilli <= 0,
                lastMove = p.lastMove?.let {
                    LastMoveUi(it.direction == MoveDirection.IN, BnFormat.shortDate(it.date, bangla))
                },
            )
        },
        query = q.trim(),
        amountsHidden = hidden,
    )

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
