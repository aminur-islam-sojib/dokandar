package com.dokandar.feature.stock.move

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.core.domain.model.StockMove
import com.dokandar.core.domain.model.StockResult
import com.dokandar.core.domain.model.StockState
import com.dokandar.core.domain.model.useBanglaDigits
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.repository.StockRepository
import com.dokandar.core.domain.rules.InputError
import com.dokandar.core.domain.rules.MoneyParse
import com.dokandar.core.domain.rules.MoveCheck
import com.dokandar.core.domain.rules.QtyParse
import com.dokandar.core.domain.rules.averageCostPerUnit
import com.dokandar.core.domain.rules.checkMove
import com.dokandar.core.domain.rules.parseMoney
import com.dokandar.core.domain.rules.parseQuantity
import com.dokandar.core.domain.rules.validateStockMove
import com.dokandar.core.domain.util.NowMillis
import com.dokandar.feature.stock.navigation.StockMoveForm
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Instant
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** The ID S16 gives a new move while checking it; the repository assigns the real one. */
private const val NEW_MOVE = "new-move"

/** R-S4, R-S6: a later sale the change would leave without stock. */
@Immutable
data class LaterSaleUi(val date: String, val available: String)

@Immutable
data class StockMoveFormUiState(
    val ready: Boolean = false,
    val editing: Boolean = false,
    val productName: String = "",
    val unit: String = "",
    /** Stock now, before this form saves ("১০"). */
    val inStock: String = "",
    val stockIn: Boolean = true,
    val date: LocalDate,
    val today: LocalDate,
    val bangla: Boolean = true,
    /** Field errors show once save was tried, then follow the typing. */
    val qtyError: InputError? = null,
    val costError: InputError? = null,
    val noteError: InputError? = null,
    /** R-S6: this sale is above the stock on its date; the formatted quantity in stock then. */
    val tooMuch: String? = null,
    /** R-S4: the change breaks a later sale. */
    val laterSale: LaterSaleUi? = null,
    /** Stock after saving, quantity and value ("৫", "৳৩০০"); null until the form is valid. */
    val afterQty: String? = null,
    val afterValue: String? = null,
    /** Cost per unit of this purchase ("৳৬০"). */
    val perUnit: String? = null,
    /** Deleting this purchase would break a later sale. */
    val deleteBlocked: LaterSaleUi? = null,
    val saving: Boolean = false,
) {
    val blocked: Boolean get() = tooMuch != null || laterSale != null
}

/** S16 stock in or out (F16, F17, US-18, US-19, R-S4, R-S6). */
@HiltViewModel
class StockMoveFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val stock: StockRepository,
    private val businesses: BusinessRepository,
    settings: SettingsRepository,
    private val now: NowMillis,
) : ViewModel() {
    /** Read by key so plain JVM tests need no Bundle. */
    private val productId: String = checkNotNull(savedStateHandle.get<String>(StockMoveForm::productId.name))
    private val moveId: String? = savedStateHandle.get<String>(StockMoveForm::moveId.name)
    private val zone = TimeZone.currentSystemDefault()
    private val today = Instant.fromEpochMilliseconds(now()).toLocalDateTime(zone).date

    val qty = TextFieldState()
    val cost = TextFieldState()
    val note = TextFieldState()

    private val _state = MutableStateFlow(
        StockMoveFormUiState(
            editing = moveId != null,
            stockIn = savedStateHandle.get<String>(StockMoveForm::direction.name) != MoveDirection.OUT.name,
            date = today,
            today = today,
        ),
    )
    val state: StateFlow<StockMoveFormUiState> = _state.asStateFlow()

    private var moves: List<StockMove> = emptyList()
    private var loaded: StockMove? = null
    private var shopId: String? = null
    private var showErrors = false

    private val _saved = Channel<String>(Channel.BUFFERED)

    /** Emits the move's ID once saved; S15 is shown again. */
    val saved = _saved.receiveAsFlow()

    private val _deleted = Channel<String>(Channel.BUFFERED)

    /** Emits the deleted move's ID; S15 then offers আনডু. */
    val deleted = _deleted.receiveAsFlow()

    init {
        viewModelScope.launch {
            settings.settings.map { useBanglaDigits(it.language, it.digits) }.distinctUntilChanged().collect { bn ->
                _state.update { it.copy(bangla = bn) }
                refresh()
            }
        }
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val first = stock.observeLedger(productId).first() ?: return
        shopId = businesses.active()?.id
        moves = first.moves
        loaded = moveId?.let { id -> first.moves.firstOrNull { it.id == id } }
        loaded?.let { m ->
            qty.setTextAndPlaceCursorAtEnd(BnFormat.quantity(m.qtyMilli, bangla = false).replace(",", ""))
            m.totalCost?.let { cost.setTextAndPlaceCursorAtEnd(plainMoney(it)) }
            m.note?.let { note.setTextAndPlaceCursorAtEnd(it) }
            _state.update { it.copy(stockIn = m.direction == MoveDirection.IN, date = m.date) }
        }
        _state.update {
            it.copy(productName = first.product.name, unit = first.product.unitName)
        }
        viewModelScope.launch {
            stock.observeLedger(productId).collect { ledger ->
                if (ledger != null) {
                    moves = ledger.moves
                    _state.update { s -> s.copy(inStock = BnFormat.quantity(ledger.state.qtyMilli, s.bangla)) }
                    refresh()
                }
            }
        }
        viewModelScope.launch {
            combine(
                snapshotFlow { qty.text.toString() },
                snapshotFlow { cost.text.toString() },
                snapshotFlow { note.text.toString() },
            ) { _, _, _ -> }.collect { refresh() }
        }
        _state.update { it.copy(ready = true) }
    }

    fun setStockIn(value: Boolean) {
        _state.update { it.copy(stockIn = value) }
        refresh()
    }

    /** R-D1: future dates are refused, as in the calendar. */
    fun setDate(value: LocalDate) {
        if (value > today) return
        _state.update { it.copy(date = value) }
        refresh()
    }

    fun save() {
        val s = _state.value
        if (!s.ready || s.saving) return
        showErrors = true
        refresh()
        val checked = _state.value
        val move = candidate() ?: return
        if (checked.qtyError != null || checked.costError != null || checked.noteError != null ||
            checked.blocked
        ) {
            return
        }
        val shop = shopId ?: return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val result = if (loaded == null) {
                stock.addMove(shop, move.copy(id = ""))
            } else {
                stock.updateMove(move)
            }
            when (result) {
                is StockResult.Ok -> _saved.send(moveId ?: "")

                // The history changed since the last check (another screen): show why and stay.
                is StockResult.Insufficient -> {
                    _state.update { it.copy(saving = false) }
                    refresh()
                }
            }
        }
    }

    /** R-S4: refused, with the reason, when a later sale needs this purchase. */
    fun delete() {
        val id = moveId ?: return
        if (_state.value.saving) return
        when (val check = checkMove(moves, null, deleteId = id)) {
            is MoveCheck.BreaksLaterSale -> _state.update { it.copy(deleteBlocked = check.toUi(it.bangla)) }

            else -> {
                _state.update { it.copy(saving = true) }
                viewModelScope.launch {
                    when (val r = stock.deleteMove(id)) {
                        is StockResult.Ok -> _deleted.send(id)

                        is StockResult.Insufficient -> _state.update {
                            it.copy(
                                saving = false,
                                deleteBlocked = LaterSaleUi(date(r.move.date), qty(r.availableMilli)),
                            )
                        }
                    }
                }
            }
        }
    }

    fun dismissDeleteBlocked() = _state.update { it.copy(deleteBlocked = null) }

    private fun bangla() = _state.value.bangla

    private fun qty(milli: Long) = BnFormat.quantity(milli, bangla())

    private fun date(d: LocalDate) = BnFormat.shortDate(d, bangla())

    private fun MoveCheck.BreaksLaterSale.toUi(bn: Boolean) =
        LaterSaleUi(BnFormat.shortDate(sale.date, bn), BnFormat.quantity(availableMilli, bn))

    /** The move as typed, or null while the quantity (or a purchase's cost) cannot be read. */
    private fun candidate(): StockMove? {
        val s = _state.value
        val milli = (parseQuantity(qty.text.toString()) as? QtyParse.Ok)?.milli ?: return null
        val paisa = if (s.stockIn) {
            (parseMoney(cost.text.toString()) as? MoneyParse.Ok)?.paisa?.takeIf { it > 0 } ?: return null
        } else {
            null
        }
        val direction = if (s.stockIn) MoveDirection.IN else MoveDirection.OUT
        val base = loaded
        return StockMove(
            id = base?.id ?: NEW_MOVE,
            productId = productId,
            direction = direction,
            qtyMilli = milli,
            totalCost = paisa,
            date = s.date,
            createdAt = base?.createdAt ?: now(),
            note = note.text.toString().trim().ifEmpty { null },
        )
    }

    private fun refresh() {
        val s = _state.value
        val qtyParse = parseQuantity(qty.text.toString())
        val costParse = parseMoney(cost.text.toString())
        val qtyError = (qtyParse as? QtyParse.Error)?.error?.takeIf { showErrors || qty.text.isNotBlank() }
        val costError = when {
            !s.stockIn -> null
            costParse == MoneyParse.Empty -> InputError.COST_MISSING.takeIf { showErrors }
            costParse is MoneyParse.Error -> costParse.error
            costParse is MoneyParse.Ok && costParse.paisa == 0L -> InputError.AMOUNT_ZERO.takeIf { showErrors }
            else -> null
        }
        val move = candidate()
        val noteError = move?.let {
            validateStockMove(it.qtyMilli, s.stockIn, it.totalCost, it.date, today, it.note)
                ?.takeIf { e -> e == InputError.NOTE_TOO_LONG }
        }
        val check = move?.let { checkMove(moves, it) }
        val bn = s.bangla
        _state.update {
            it.copy(
                qtyError = qtyError,
                costError = costError,
                noteError = noteError,
                tooMuch = (check as? MoveCheck.TooMuch)?.let { c -> BnFormat.quantity(c.availableMilli, bn) },
                laterSale = (check as? MoveCheck.BreaksLaterSale)?.toUi(bn),
                afterQty = (check as? MoveCheck.Ok)?.let { c -> BnFormat.quantity(c.after.qtyMilli, bn) },
                afterValue = (check as? MoveCheck.Ok)?.let { c -> BnFormat.money(c.after.valuePaisa, bn) },
                perUnit = move?.takeIf { m -> m.direction == MoveDirection.IN }?.let { m ->
                    averageCostPerUnit(StockState(m.qtyMilli, m.totalCost ?: 0))?.let { p -> BnFormat.money(p, bn) }
                },
            )
        }
    }

    private fun plainMoney(paisa: Long): String =
        (paisa / 100).toString() + if (paisa % 100 != 0L) "." + (paisa % 100).toString().padStart(2, '0') else ""
}
