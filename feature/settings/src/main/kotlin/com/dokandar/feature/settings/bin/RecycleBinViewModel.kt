package com.dokandar.feature.settings.bin

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.model.DeletedItem
import com.dokandar.core.domain.model.RestoreResult
import com.dokandar.core.domain.model.useBanglaDigits
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.PhotoStore
import com.dokandar.core.domain.repository.RecycleBinRepository
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.rules.binDaysLeft
import com.dokandar.core.domain.rules.binExpiresSoon
import com.dokandar.core.domain.util.NowMillis
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * One S20 row. Numbers are formatted here (BnFormat); the screen puts them into its strings.
 * [first] and [second] depend on the item: an entry's দিলাম / পেলাম, a cash entry's amount,
 * a stock move's quantity.
 */
@Immutable
data class BinRowUi(
    val item: DeletedItem,
    /** "১২ ডিসে". */
    val deletedOn: String,
    val daysLeft: Int,
    /** [daysLeft] in the reader's digits. */
    val daysText: String,
    val soon: Boolean,
    val first: String? = null,
    val second: String? = null,
    /** A party's entry count, formatted. */
    val count: String? = null,
)

sealed interface RecycleBinUiState {
    data object Loading : RecycleBinUiState

    @Immutable
    data class Ready(val rows: List<BinRowUi>) : RecycleBinUiState
}

sealed interface BinEvent {
    /** [item] is back; S20 offers আনডু. */
    data class Restored(val item: DeletedItem) : BinEvent

    data object StockShort : BinEvent

    data object Emptied : BinEvent
}

/** S20 recycle bin (F06, US-27, R-D2). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RecycleBinViewModel @Inject constructor(
    private val bin: RecycleBinRepository,
    private val businesses: BusinessRepository,
    private val photos: PhotoStore,
    settings: SettingsRepository,
    private val now: NowMillis,
) : ViewModel() {
    val state: StateFlow<RecycleBinUiState> = combine(
        businesses.observeActive().flatMapLatest { shop -> shop?.let { bin.observe(it.id) } ?: flowOf(emptyList()) },
        settings.settings.map { useBanglaDigits(it.language, it.digits) },
    ) { items, bangla ->
        RecycleBinUiState.Ready(items.map { it.toRow(bangla) })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), RecycleBinUiState.Loading)

    private val _events = Channel<BinEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun restore(item: DeletedItem) {
        viewModelScope.launch {
            val event = when (bin.restore(item)) {
                RestoreResult.Ok -> BinEvent.Restored(item)
                RestoreResult.StockShort -> BinEvent.StockShort
            }
            _events.send(event)
        }
    }

    /** আনডু after a restore. */
    fun undoRestore(item: DeletedItem) {
        viewModelScope.launch { bin.delete(item) }
    }

    /** "সব স্থায়ীভাবে মুছে ফেলুন": purges this shop's bin now, photos included. */
    fun emptyBin() {
        viewModelScope.launch {
            val shop = businesses.observeActive().first() ?: return@launch
            bin.purge(before = Long.MAX_VALUE, businessId = shop.id).forEach { photos.delete(it) }
            _events.send(BinEvent.Emptied)
        }
    }

    private fun DeletedItem.toRow(bangla: Boolean): BinRowUi {
        val at = now()
        val days = binDaysLeft(deletedAt, at)
        val date = Instant.fromEpochMilliseconds(deletedAt).toLocalDateTime(TimeZone.currentSystemDefault()).date
        val row = BinRowUi(
            item = this,
            deletedOn = BnFormat.shortDate(date, bangla),
            daysLeft = days,
            daysText = BnFormat.digits(days.toString(), bangla),
            soon = binExpiresSoon(days),
        )
        fun money(paisa: Long) = BnFormat.money(paisa, bangla)
        return when (this) {
            is DeletedItem.PartyItem -> row.copy(count = BnFormat.digits(entryCount.toString(), bangla))

            is DeletedItem.EntryItem ->
                row.copy(first = gave.takeIf { it > 0 }?.let(::money), second = got.takeIf { it > 0 }?.let(::money))

            is DeletedItem.ProductItem -> row

            is DeletedItem.MoveItem -> row.copy(first = BnFormat.quantity(qtyMilli, bangla))

            is DeletedItem.CashItem -> row.copy(first = money(amount))
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
