package com.dokandar.feature.cashbox.ui

import androidx.lifecycle.SavedStateHandle
import com.dokandar.core.domain.model.AppLanguage
import com.dokandar.core.domain.model.AppSettings
import com.dokandar.core.domain.model.Business
import com.dokandar.core.domain.model.CashDay
import com.dokandar.core.domain.model.CashDayBreakdown
import com.dokandar.core.domain.model.CashEntry
import com.dokandar.core.domain.model.CashKind
import com.dokandar.core.domain.model.CashRow
import com.dokandar.core.domain.model.CashRowItem
import com.dokandar.core.domain.model.DigitsMode
import com.dokandar.core.domain.model.PartyCashEntry
import com.dokandar.core.domain.model.PartyTxn
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.model.PinHash
import com.dokandar.core.domain.model.ThemeMode
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.CashRepository
import com.dokandar.core.domain.repository.InMemoryPrivacyState
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.repository.TransactionRunner
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private val TODAY = LocalDate(2026, 12, 16)
private val DEMO_DAY = LocalDate(2026, 12, 15)

/** Noon UTC on 16 December: the same date in every zone the tests run in. */
private val NOW = Instant.parse("2026-12-16T12:00:00Z").toEpochMilliseconds()

private class FakeCash : CashRepository {
    val days = mutableMapOf<LocalDate, CashDayBreakdown>()
    val asked = mutableListOf<LocalDate>()
    var hasOpening = false
    var opening: Pair<Long, LocalDate>? = null

    override fun observeBreakdown(businessId: String, date: LocalDate): Flow<CashDayBreakdown> {
        asked += date
        return flowOf(days[date] ?: CashDayBreakdown(CashDay(date, 0, 0, 0, 0), emptyMap()))
    }

    override suspend fun setOpeningCash(businessId: String, amount: Long, date: LocalDate): Boolean {
        if (hasOpening) return false
        hasOpening = true
        opening = amount to date
        return true
    }

    override suspend fun hasOpeningCash(businessId: String) = hasOpening
    override fun observeDay(businessId: String, date: LocalDate): Flow<CashDay> = error("unused")
    override fun observeEntries(businessId: String, date: LocalDate): Flow<List<CashEntry>> = error("unused")
    override suspend fun cashInHand(
        businessId: String,
        date: LocalDate,
        excludingPartyTxnId: String?,
        excludingCashEntryId: String?,
    ): Long = error("unused")
    override suspend fun getEntry(entryId: String): CashEntry? = null
    override suspend fun addEntry(businessId: String, entry: CashEntry): String = error("unused")
    override suspend fun updateEntry(entry: CashEntry) = Unit
    override suspend fun deleteEntry(entryId: String) = Unit
    val restored = mutableListOf<String>()
    override suspend fun restoreEntry(entryId: String) {
        restored += entryId
    }
    override suspend fun linkedOwnerIn(entryId: String): CashEntry? = null
    override suspend fun coverShortfall(businessId: String, linkedEntryId: String, amount: Long, date: LocalDate) =
        error("unused")
}

private class FakeSettings : SettingsRepository {
    val state = MutableStateFlow(AppSettings())
    override val settings: Flow<AppSettings> = state
    override suspend fun setLanguage(language: AppLanguage) = state.update { it.copy(language = language) }
    override suspend fun setDigits(digits: DigitsMode) = state.update { it.copy(digits = digits) }
    override suspend fun setTheme(theme: ThemeMode) = Unit
    override suspend fun setActiveBusiness(businessId: String) = Unit
    override suspend fun setOnboardingDone(done: Boolean) = Unit
    override suspend fun dismissTip(tipId: String) = Unit
    override suspend fun setAutoBackup(enabled: Boolean, driveAccount: String?) = Unit
    override suspend fun recordBackup(at: Long, ok: Boolean) = Unit
    override suspend fun setBiometric(enabled: Boolean) = Unit
    override suspend fun setPin(pin: PinHash?) = Unit
    override suspend fun pin(): PinHash? = null
}

private class FakeBusinesses(shop: Business?) : BusinessRepository {
    val active = MutableStateFlow(shop)
    override fun observeActive(): Flow<Business?> = active
    override suspend fun active(): Business? = active.value
    override suspend fun create(name: String, phone: String?, id: String?): String = error("unused")
    override suspend fun update(business: Business) = Unit
}

@OptIn(ExperimentalCoroutinesApi::class)
class CashboxHomeViewModelTest {
    private val cash = FakeCash().apply {
        hasOpening = true
        // The demo day (report §US-13): ৳1,000 put in by the owner, ৳800 sold, ৳1,000 paid to প্রাণ.
        days[DEMO_DAY] = CashDayBreakdown(
            day = CashDay(DEMO_DAY, cashIn = 180_000, cashOut = 100_000, sale = 80_000, cashInHand = 80_000),
            rows = mapOf(
                CashRow.CASH_SALE to 80_000,
                CashRow.OWNER_IN to 100_000,
                CashRow.SUPPLIER_PAYMENT to 100_000,
            ),
            partyNames = mapOf(CashRow.SUPPLIER_PAYMENT to listOf("প্রাণ")),
        )
    }
    private val settings = FakeSettings()
    private val businesses = FakeBusinesses(Business("demo", "সজীব স্টোর"))
    private val privacy = InMemoryPrivacyState()
    private val transactions = object : TransactionRunner {
        override suspend fun <T> run(block: suspend () -> T): T = block()
    }

    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    private fun vm(handle: SavedStateHandle = SavedStateHandle()) =
        CashboxHomeViewModel(handle, cash, transactions, businesses, settings, privacy) { NOW }

    private fun TestScope.ready(vm: CashboxHomeViewModel): () -> CashboxUiState.Ready {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return { vm.state.value as CashboxUiState.Ready }
    }

    @Test
    fun opensOnTodayAndCannotGoForward() = runTest {
        val vm = vm()
        val state = ready(vm)
        assertEquals(TODAY, state().date)
        assertEquals(DayName.TODAY, state().dayName)
        assertEquals("১৬ ডিসেম্বর, বুধবার", state().dateText)
        assertFalse(state().canGoForward)
        vm.nextDay()
        assertEquals(TODAY, state().date)
        vm.setDate(LocalDate(2026, 12, 20))
        assertEquals(TODAY, state().date)
    }

    @Test
    fun demoDayShowsCashSaleInAndOut() = runTest {
        val vm = vm()
        val state = ready(vm)
        vm.previousDay()
        val s = state()
        assertEquals(DEMO_DAY, s.date)
        assertEquals(DayName.YESTERDAY, s.dayName)
        assertTrue(s.canGoForward)
        assertEquals("৳৮০০", s.cashInHand)
        assertEquals("৳৮০০", s.sale)
        assertEquals("৳১,৮০০", s.totalIn)
        assertEquals("৳১,০০০", s.totalOut)
        assertEquals(
            listOf(CashRow.CASH_SALE, CashRow.DUE_COLLECTED, CashRow.OWNER_IN),
            s.inRows.map { it.row },
        )
        assertEquals(
            listOf(CashRow.CASH_PURCHASE, CashRow.EXPENSE, CashRow.SUPPLIER_PAYMENT, CashRow.OWNER_OUT),
            s.outRows.map { it.row },
        )
        val payment = s.outRows.single { it.row == CashRow.SUPPLIER_PAYMENT }
        assertEquals(listOf("প্রাণ"), payment.parties)
        assertFalse(payment.zero)
        assertTrue(s.inRows.single { it.row == CashRow.DUE_COLLECTED }.zero)
        vm.nextDay()
        assertEquals(TODAY, state().date)
    }

    @Test
    fun oldDaysAreNamedByDateAndRememberedInTheHandle() = runTest {
        val handle = SavedStateHandle()
        val vm = vm(handle)
        val state = ready(vm)
        vm.setDate(LocalDate(2026, 12, 1))
        assertEquals(DayName.OTHER, state().dayName)
        assertEquals("2026-12-01", handle.get<String>("date"))
        val again = ready(vm(handle))
        assertEquals(LocalDate(2026, 12, 1), again().date)
    }

    @Test
    fun englishDigitsAndHiddenAmounts() = runTest {
        settings.setLanguage(AppLanguage.ENGLISH)
        settings.setDigits(DigitsMode.ENGLISH)
        val vm = vm(SavedStateHandle(mapOf("date" to DEMO_DAY.toString())))
        val state = ready(vm)
        assertEquals("৳800", state().cashInHand)
        assertEquals("15 December, Tuesday", state().dateText)
        vm.toggleAmounts()
        assertTrue(state().amountsHidden)
    }

    @Test
    fun manyPartiesShowTwoNamesAndACount() = runTest {
        cash.days[TODAY] = CashDayBreakdown(
            day = CashDay(TODAY, 90_000, 0, 0, 90_000),
            rows = mapOf(CashRow.DUE_COLLECTED to 90_000, CashRow.OPENING to 0),
            partyNames = mapOf(CashRow.DUE_COLLECTED to listOf("সাদিক", "করিম", "রহিম", "জলিল")),
        )
        val state = ready(vm())
        val row = state().inRows.single { it.row == CashRow.DUE_COLLECTED }
        assertEquals(listOf("সাদিক", "করিম"), row.parties)
        assertEquals("২", row.moreParties)
        // A ৳0 opening count is not worth a row.
        assertFalse(state().inRows.any { it.row == CashRow.OPENING })
    }

    @Test
    fun negativeDrawerIsFlagged() = runTest {
        cash.days[TODAY] = CashDayBreakdown(CashDay(TODAY, 0, 50_000, 0, -50_000), mapOf(CashRow.EXPENSE to 50_000))
        val state = ready(vm())
        assertTrue(state().cashNegative)
        assertEquals("৳৫০০", state().cashInHand)
    }

    @Test
    fun openingPromptAsksOnceAndSavesTheSum() = runTest {
        cash.hasOpening = false
        val vm = vm()
        ready(vm)
        assertEquals(OpeningPromptUi(), vm.opening.value)
        listOf("1", "5", "0", "0", "+", "2", "0", "0").forEach(vm::pressOpening)
        assertEquals(170_000L, vm.opening.value?.paisa)
        vm.saveOpening()
        assertNull(vm.opening.value)
        assertEquals(170_000L to TODAY, cash.opening)
        // Next visit: already answered.
        val next = vm()
        ready(next)
        assertNull(next.opening.value)
    }

    @Test
    fun emptyOpeningSavesZero() = runTest {
        cash.hasOpening = false
        val vm = vm()
        ready(vm)
        vm.saveOpening()
        assertEquals(0L to TODAY, cash.opening)
    }

    @Test
    fun laterClosesThePromptWithoutSaving() = runTest {
        cash.hasOpening = false
        val vm = vm()
        ready(vm)
        vm.skipOpening()
        assertNull(vm.opening.value)
        assertNull(cash.opening)
    }

    @Test
    fun noShopShowsNothing() = runTest {
        businesses.active.value = null
        val vm = vm()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        assertEquals(CashboxUiState.Loading, vm.state.value)
        assertNull(vm.opening.value)
    }

    @Test
    fun tappingARowListsItsEntriesAndPartyLinesSayWhereToEdit() = runTest {
        val sale = CashEntry("s1", CashKind.CASH_SALE, 80_000, DEMO_DAY, createdAt = NOW, note = "সকালের বেচা")
        val payment = PartyTxn("t1", "demo-pran", gave = 100_000, got = 120_000, DEMO_DAY, createdAt = NOW)
        val pran = PartyCashEntry(PartyType.SUPPLIER, "প্রাণ", payment)
        cash.days[DEMO_DAY] = cash.days.getValue(DEMO_DAY).copy(
            items = mapOf(
                CashRow.CASH_SALE to listOf(CashRowItem.Cash(sale)),
                CashRow.SUPPLIER_PAYMENT to listOf(CashRowItem.Party(pran, 100_000)),
            ),
        )
        val vm = vm(SavedStateHandle(mapOf("date" to DEMO_DAY.toString())))
        val state = ready(vm)
        assertNull(state().sheet)

        vm.openRow(CashRow.CASH_SALE)
        val sales = checkNotNull(state().sheet)
        assertEquals("৳৮০০", sales.total)
        val line = sales.items.single()
        assertEquals("s1", line.cashEntryId)
        assertEquals("সকালের বেচা", line.note)
        assertEquals("৳৮০০", line.amount)

        vm.openRow(CashRow.SUPPLIER_PAYMENT)
        val party = checkNotNull(state().sheet).items.single()
        assertEquals("প্রাণ", party.party)
        assertEquals("demo-pran", party.partyId)
        assertEquals("t1", party.txnId)
        assertNull(party.cashEntryId)

        vm.openRow(CashRow.EXPENSE)
        assertTrue(checkNotNull(state().sheet).items.isEmpty())
        // Moving to another day closes the list.
        vm.previousDay()
        assertNull(state().sheet)
    }

    @Test
    fun aZeroOpeningCountStillHasARowToOpen() = runTest {
        val opening = CashEntry("o", CashKind.OPENING_CASH, 0, TODAY, createdAt = NOW)
        cash.days[TODAY] = CashDayBreakdown(
            CashDay(TODAY, 0, 0, 0, 0),
            mapOf(CashRow.OPENING to 0L),
            items = mapOf(CashRow.OPENING to listOf(CashRowItem.Cash(opening))),
        )
        val state = ready(vm())
        assertEquals(CashRow.OPENING, state().inRows.first().row)
    }

    @Test
    fun undoRestoresTheEntryAndItsOwnerIn() = runTest {
        val vm = vm()
        ready(vm)
        vm.restoreEntry("e1", ownerInId = "own")
        assertEquals(listOf("e1", "own"), cash.restored)
    }
}
