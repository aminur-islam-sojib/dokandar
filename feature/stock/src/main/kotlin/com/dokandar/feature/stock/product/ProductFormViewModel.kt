package com.dokandar.feature.stock.product

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.core.domain.model.Product
import com.dokandar.core.domain.model.StockMove
import com.dokandar.core.domain.model.StockState
import com.dokandar.core.domain.model.StockUnit
import com.dokandar.core.domain.model.useBanglaDigits
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.repository.StockRepository
import com.dokandar.core.domain.repository.TransactionRunner
import com.dokandar.core.domain.rules.InputError
import com.dokandar.core.domain.rules.OpeningField
import com.dokandar.core.domain.rules.OpeningStock
import com.dokandar.core.domain.rules.averageCostPerUnit
import com.dokandar.core.domain.rules.checkName
import com.dokandar.core.domain.rules.isDuplicateProduct
import com.dokandar.core.domain.rules.parseOpeningStock
import com.dokandar.core.domain.util.NowMillis
import com.dokandar.feature.stock.navigation.ProductForm
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Instant
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** What S14 deleted, for S13's আনডু. */
data class DeletedProduct(val id: String, val name: String)

/** A custom unit name: short enough for a chip and a list row. */
const val MAX_UNIT_LENGTH = 20

@Immutable
data class ProductFormUiState(
    val ready: Boolean = false,
    val editing: Boolean = false,
    val units: List<StockUnit> = emptyList(),
    val unitId: String? = null,
    /** Errors show once save was tried, then follow the typing. */
    val nameError: InputError? = null,
    val unitMissing: Boolean = false,
    val qtyError: InputError? = null,
    val costError: InputError? = null,
    /** US-17: same name and unit as another product. A warning only. */
    val duplicate: Boolean = false,
    /** Average cost per unit of the opening stock, formatted ("৳৬০"), once both fields are valid. */
    val average: String? = null,
    val saving: Boolean = false,
) {
    val unit: StockUnit? get() = units.firstOrNull { it.id == unitId }
}

/** S14 add or edit a product (F15, US-17), with an optional opening stock saved as the first stock-in. */
@HiltViewModel
class ProductFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val stock: StockRepository,
    private val transactions: TransactionRunner,
    private val businesses: BusinessRepository,
    private val settings: SettingsRepository,
    private val now: NowMillis,
) : ViewModel() {
    /** Read by key so plain JVM tests need no Bundle. */
    private val productId: String? = savedStateHandle.get<String>(ProductForm::productId.name)

    val name = TextFieldState()
    val qty = TextFieldState()
    val cost = TextFieldState()

    private val _state = MutableStateFlow(ProductFormUiState(editing = productId != null))
    val state: StateFlow<ProductFormUiState> = _state.asStateFlow()

    private var shopId: String? = null
    private var others: List<Product> = emptyList()
    private var bangla = true
    private var showErrors = false

    private val _saved = Channel<String>(Channel.BUFFERED)

    /** Emits the product's ID once saved. */
    val saved = _saved.receiveAsFlow()

    private val _deleted = Channel<DeletedProduct>(Channel.BUFFERED)

    /** Emits the deleted product; S13 then offers আনডু. */
    val deleted = _deleted.receiveAsFlow()

    private var loadedName: String = ""

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val shop = businesses.active() ?: return
        shopId = shop.id
        stock.ensureBuiltInUnits(shop.id)
        val product = productId?.let { stock.getProduct(it) }
        product?.let {
            loadedName = it.name
            name.setTextAndPlaceCursorAtEnd(it.name)
            _state.update { s -> s.copy(unitId = it.unitId) }
        }
        viewModelScope.launch {
            stock.observeUnits(shop.id).collect { units -> _state.update { it.copy(units = units) } }
        }
        viewModelScope.launch {
            stock.observeProducts(shop.id).collect { list ->
                others = list.map { it.product }
                refresh()
            }
        }
        viewModelScope.launch {
            settings.settings.map { useBanglaDigits(it.language, it.digits) }.distinctUntilChanged().collect {
                bangla = it
                refresh()
            }
        }
        viewModelScope.launch {
            combine(
                snapshotFlow { name.text.toString() },
                snapshotFlow { qty.text.toString() },
                snapshotFlow { cost.text.toString() },
            ) { _, _, _ -> }.collect { refresh() }
        }
        _state.update { it.copy(ready = true) }
    }

    fun pickUnit(unitId: String) {
        _state.update { it.copy(unitId = unitId) }
        refresh()
    }

    /** "নতুন ইউনিট": adds it for every product (or finds the one with that name) and picks it. */
    fun addUnit(unitName: String): Boolean {
        val trimmed = unitName.trim()
        if (checkName(trimmed) != null || trimmed.length > MAX_UNIT_LENGTH) return false
        val shop = shopId ?: return false
        viewModelScope.launch { pickUnit(stock.addUnit(shop, trimmed)) }
        return true
    }

    fun save() {
        val s = _state.value
        val shop = shopId ?: return
        if (!s.ready || s.saving) return
        showErrors = true
        refresh()
        val checked = _state.value
        val unitId = checked.unitId
        if (checked.nameError != null || unitId == null || checked.qtyError != null || checked.costError != null) return
        val opening = if (productId == null) parseOpeningStock(qty.text.toString(), cost.text.toString()) else null
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val trimmed = name.text.toString().trim()
            val id = transactions.run {
                val id = productId?.also { stock.updateProduct(it, trimmed, unitId) }
                    ?: stock.addProduct(shop, trimmed, unitId)
                if (opening is OpeningStock.Ok) {
                    stock.addMove(
                        shop,
                        StockMove("", id, MoveDirection.IN, opening.qtyMilli, opening.totalCost, today(), 0),
                    )
                }
                id
            }
            _saved.send(id)
        }
    }

    /** F06: the product and its moves go to the recycle bin together. */
    fun delete() {
        val id = productId ?: return
        if (_state.value.saving) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            stock.deleteProduct(id)
            _deleted.send(DeletedProduct(id, loadedName))
        }
    }

    private fun today() = Instant.fromEpochMilliseconds(now()).toLocalDateTime(TimeZone.currentSystemDefault()).date

    private fun refresh() {
        val typed = name.text.toString()
        val opening = if (productId == null) parseOpeningStock(qty.text.toString(), cost.text.toString()) else null
        val error = opening as? OpeningStock.Error
        _state.update { s ->
            s.copy(
                nameError = checkName(typed).takeIf { showErrors },
                unitMissing = showErrors && s.unitId == null,
                qtyError = error?.takeIf { showErrors && it.field == OpeningField.QTY }?.error,
                costError = error?.takeIf { showErrors && it.field == OpeningField.COST }?.error,
                duplicate = isDuplicateProduct(others, typed, s.unitId, exceptId = productId),
                average = (opening as? OpeningStock.Ok)?.let {
                    averageCostPerUnit(StockState(it.qtyMilli, it.totalCost))?.let { avg ->
                        BnFormat.money(avg, bangla)
                    }
                },
            )
        }
    }
}
