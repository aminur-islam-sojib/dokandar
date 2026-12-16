package com.dokandar.feature.cashbox.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.model.CashDayBreakdown
import com.dokandar.core.domain.model.CashRow
import com.dokandar.core.domain.model.useBanglaDigits
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.CashRepository
import com.dokandar.core.domain.repository.PrivacyState
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.rules.CalcResult
import com.dokandar.core.domain.rules.Calculator
import com.dokandar.core.domain.rules.InputError
import com.dokandar.core.domain.util.NowMillis
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** How the date switcher names the day: আজ, গতকাল, or only the date. */
enum class DayName { TODAY, YESTERDAY, OTHER }

/** One S10 row. [amount] is formatted; [parties] names who paid or was paid, for the party rows. */
@Immutable
data class CashRowUi(
    val row: CashRow,
    val amount: String,
    val zero: Boolean,
    val parties: List<String> = emptyList(),
    /** Names beyond [parties], formatted ("২"), or null. */
    val moreParties: String? = null,
)

sealed interface CashboxUiState {
    data object Loading : CashboxUiState

    @Immutable
    data class Ready(
        val date: LocalDate,
        val today: LocalDate,
        val dayName: DayName,
        /** "১৫ ডিসেম্বর, মঙ্গলবার". */
        val dateText: String,
        val cashInHand: String,
        /** True if the drawer is below zero: shown with a minus sign. */
        val cashNegative: Boolean,
        val sale: String,
        val totalIn: String,
        val totalOut: String,
        val inRows: List<CashRowUi>,
        val outRows: List<CashRowUi>,
        val bangla: Boolean,
        val amountsHidden: Boolean,
    ) : CashboxUiState {
        val canGoForward: Boolean get() = date < today
    }
}

/** US-12: the first drawer count, typed on the keypad. An empty sum is ৳0. */
@Immutable
data class OpeningPromptUi(val expr: String = "", val saving: Boolean = false) {
    val result: CalcResult get() = Calculator.evaluate(expr)
    val paisa: Long? get() = when (val r = result) {
        CalcResult.Empty -> 0L
        is CalcResult.Ok -> r.paisa
        is CalcResult.Error -> null
    }
    val error: InputError? get() = (result as? CalcResult.Error)?.error
}

/** The rows S10 always shows, in order; the others only when they hold money that day. */
private val IN_ROWS =
    listOf(CashRow.OPENING, CashRow.CASH_SALE, CashRow.DUE_COLLECTED, CashRow.OWNER_IN, CashRow.ADJUST_IN)
private val OUT_ROWS =
    listOf(CashRow.CASH_PURCHASE, CashRow.EXPENSE, CashRow.SUPPLIER_PAYMENT, CashRow.OWNER_OUT, CashRow.ADJUST_OUT)
private val OPTIONAL_ROWS = setOf(CashRow.OPENING, CashRow.ADJUST_IN, CashRow.ADJUST_OUT)

/** Party names shown on a row before "+n". */
private const val NAMES_SHOWN = 2

/** S10 ক্যাশবক্স (F12, F13, F14, US-12, US-13). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CashboxHomeViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val cash: CashRepository,
    private val businesses: BusinessRepository,
    settings: SettingsRepository,
    private val privacy: PrivacyState,
    private val now: NowMillis,
) : ViewModel() {
    private val zone = TimeZone.currentSystemDefault()
    private val today: LocalDate get() = Instant.fromEpochMilliseconds(now()).toLocalDateTime(zone).date

    private val date = MutableStateFlow(
        savedStateHandle.get<String>(DATE_KEY)?.let(LocalDate::parse)?.coerceAtMost(today) ?: today,
    )

    private val _opening = MutableStateFlow<OpeningPromptUi?>(null)

    /** The opening-cash prompt while it is open (US-12). */
    val opening: StateFlow<OpeningPromptUi?> = _opening.asStateFlow()

    private val shopId = businesses.observeActive().map { it?.id }.distinctUntilChanged()

    val state: StateFlow<CashboxUiState> = combine(
        shopId.flatMapLatest { id ->
            if (id == null) flowOf(null) else date.flatMapLatest { d -> cash.observeBreakdown(id, d) }
        },
        settings.settings.map { useBanglaDigits(it.language, it.digits) },
        privacy.hidden,
    ) { breakdown, bangla, hidden ->
        breakdown?.toUi(bangla, hidden) ?: CashboxUiState.Loading
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CashboxUiState.Loading)

    init {
        viewModelScope.launch {
            val id = shopId.filterNotNull().first()
            if (!cash.hasOpeningCash(id)) _opening.value = OpeningPromptUi()
        }
    }

    fun previousDay() = setDate(date.value.minus(DatePeriod(days = 1)))

    fun nextDay() = setDate(date.value.plus(DatePeriod(days = 1)))

    /** Future days are refused, as in the calendar. */
    fun setDate(value: LocalDate) {
        if (value > today) return
        date.value = value
        savedStateHandle[DATE_KEY] = value.toString()
    }

    fun toggleAmounts() = privacy.toggle()

    fun pressOpening(key: String) = _opening.update { it?.copy(expr = Calculator.press(it.expr, key)) }

    /** R-C5: one OPENING_CASH entry dated today. */
    fun saveOpening() {
        val prompt = _opening.value ?: return
        val amount = prompt.paisa ?: return
        if (prompt.saving) return
        _opening.value = prompt.copy(saving = true)
        viewModelScope.launch {
            val id = shopId.filterNotNull().first()
            cash.setOpeningCash(id, amount, today)
            _opening.value = null
        }
    }

    /** "পরে": closes the prompt for now; it comes back the next time S10 opens. */
    fun skipOpening() {
        _opening.value = null
    }

    private fun CashDayBreakdown.toUi(bangla: Boolean, hidden: Boolean): CashboxUiState.Ready {
        fun money(paisa: Long) = BnFormat.money(paisa, bangla)
        fun rows(order: List<CashRow>) = order.mapNotNull { row ->
            val amount = amount(row)
            if (amount == 0L && row in OPTIONAL_ROWS) return@mapNotNull null
            val names = partyNames[row].orEmpty()
            CashRowUi(
                row = row,
                amount = money(amount),
                zero = amount == 0L,
                parties = names.take(NAMES_SHOWN),
                moreParties = (names.size - NAMES_SHOWN).takeIf { it > 0 }?.let { BnFormat.digits("$it", bangla) },
            )
        }
        val d = day.date
        val now = today
        return CashboxUiState.Ready(
            date = d,
            today = now,
            dayName = when (d) {
                now -> DayName.TODAY
                now.minus(DatePeriod(days = 1)) -> DayName.YESTERDAY
                else -> DayName.OTHER
            },
            dateText = BnFormat.dayMonthWeekday(d, bangla),
            cashInHand = money(day.cashInHand),
            cashNegative = day.cashInHand < 0,
            sale = money(day.sale),
            totalIn = money(day.cashIn),
            totalOut = money(day.cashOut),
            inRows = rows(IN_ROWS),
            outRows = rows(OUT_ROWS),
            bangla = bangla,
            amountsHidden = hidden,
        )
    }

    private companion object {
        const val DATE_KEY = "date"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
