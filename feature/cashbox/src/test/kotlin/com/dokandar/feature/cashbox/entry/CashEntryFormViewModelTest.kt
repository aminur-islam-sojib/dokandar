package com.dokandar.feature.cashbox.entry

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.SavedStateHandle
import com.dokandar.core.domain.model.AppLanguage
import com.dokandar.core.domain.model.AppSettings
import com.dokandar.core.domain.model.Business
import com.dokandar.core.domain.model.CashDay
import com.dokandar.core.domain.model.CashDayBreakdown
import com.dokandar.core.domain.model.CashEntry
import com.dokandar.core.domain.model.CashKind
import com.dokandar.core.domain.model.DigitsMode
import com.dokandar.core.domain.model.LowCash
import com.dokandar.core.domain.model.PinHash
import com.dokandar.core.domain.model.ThemeMode
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.CashRepository
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.repository.TransactionRunner
import com.dokandar.core.domain.rules.InputError
import com.dokandar.core.domain.rules.cashEffect
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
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
private val NOW = Instant.parse("2026-12-16T12:00:00Z").toEpochMilliseconds()

/** Cash entries in memory; cash in hand follows R-C1 over them. */
private class FakeCash : CashRepository {
    val entries = mutableListOf<CashEntry>()
    private var ids = 0

    override suspend fun cashInHand(
        businessId: String,
        date: LocalDate,
        excludingPartyTxnId: String?,
        excludingCashEntryId: String?,
    ): Long = entries.filter {
        it.date <= date && it.id != excludingCashEntryId
    }.sumOf { cashEffect(it.kind, it.amount) }

    override suspend fun addEntry(businessId: String, entry: CashEntry): String {
        val id = "c${++ids}"
        entries += entry.copy(id = id)
        return id
    }

    override suspend fun updateEntry(entry: CashEntry) {
        entries.replaceAll { if (it.id == entry.id) entry else it }
    }

    override suspend fun getEntry(entryId: String): CashEntry? = entries.firstOrNull { it.id == entryId }

    override suspend fun coverShortfall(businessId: String, linkedEntryId: String, amount: Long, date: LocalDate) =
        addEntry(businessId, CashEntry("", CashKind.OWNER_IN, amount, date, 0, linkedEntryId = linkedEntryId))

    override fun observeDay(businessId: String, date: LocalDate): Flow<CashDay> = emptyFlow()
    override fun observeBreakdown(businessId: String, date: LocalDate): Flow<CashDayBreakdown> = emptyFlow()
    override suspend fun setOpeningCash(businessId: String, amount: Long, date: LocalDate) = false
    override fun observeEntries(businessId: String, date: LocalDate): Flow<List<CashEntry>> = emptyFlow()
    override suspend fun hasOpeningCash(businessId: String) = true
    val deleted = mutableListOf<String>()
    override suspend fun deleteEntry(entryId: String) {
        deleted += entryId
        entries.removeAll { it.id == entryId }
    }
    override suspend fun restoreEntry(entryId: String) = Unit
    override suspend fun linkedOwnerIn(entryId: String): CashEntry? =
        entries.firstOrNull { it.linkedEntryId == entryId }
}

private class FakeTransactions : TransactionRunner {
    var runs = 0
    override suspend fun <T> run(block: suspend () -> T): T {
        runs++
        return block()
    }
}

private class FakeBusinesses : BusinessRepository {
    private val shop = Business("demo", "সজীব স্টোর")
    override fun observeActive(): Flow<Business?> = flowOf(shop)
    override suspend fun active(): Business? = shop
    override suspend fun create(name: String, phone: String?, id: String?): String = error("unused")
    override suspend fun update(business: Business) = Unit
}

private class FakeSettings : SettingsRepository {
    override val settings: Flow<AppSettings> = MutableStateFlow(AppSettings())
    override suspend fun setLanguage(language: AppLanguage) = Unit
    override suspend fun setDigits(digits: DigitsMode) = Unit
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

@OptIn(ExperimentalCoroutinesApi::class)
class CashEntryFormViewModelTest {
    private val cash = FakeCash()
    private val transactions = FakeTransactions()

    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    private fun form(entryId: String? = null, kind: String? = null, date: String? = null) = CashEntryFormViewModel(
        SavedStateHandle(
            buildMap {
                entryId?.let { put("entryId", it) }
                kind?.let { put("kind", it) }
                date?.let { put("date", it) }
            },
        ),
        cash,
        transactions,
        FakeBusinesses(),
        FakeSettings(),
    ) { NOW }

    private fun CashEntryFormViewModel.type(keys: String) = keys.forEach { press("$it") }

    private fun seed(kind: CashKind, amount: Long, date: LocalDate = TODAY) =
        cash.entries.add(CashEntry("s${cash.entries.size}", kind, amount, date, 0))

    @Test
    fun opensOnCashSaleForTheDayS10Shows() {
        val s = form(date = "2026-12-15").state.value
        assertTrue(s.ready)
        assertFalse(s.editing)
        assertEquals(CashKind.CASH_SALE, s.kind)
        assertEquals(LocalDate(2026, 12, 15), s.date)
        assertTrue(s.cashIn)
        // A future date from the route is pulled back to today.
        assertEquals(TODAY, form(date = "2026-12-30").state.value.date)
    }

    @Test
    fun saleSavesAndPreviewShowsCashAfter() = runTest {
        seed(CashKind.OWNER_IN, 100_000)
        val vm = form()
        assertEquals(100_000L, vm.state.value.cashBefore)
        vm.type("800")
        assertEquals(180_000L, vm.state.value.cashAfter)
        Snapshot.withMutableSnapshot { vm.note.setTextAndPlaceCursorAtEnd("সকালের বেচা") }
        vm.save()
        val id = vm.saved.first()
        val saved = cash.entries.single { it.id == id }
        assertEquals(CashEntry(id, CashKind.CASH_SALE, 80_000, TODAY, 0, note = "সকালের বেচা"), saved)
    }

    @Test
    fun outKindsLowerTheCashAfter() {
        seed(CashKind.OWNER_IN, 100_000)
        val vm = form()
        vm.type("300")
        vm.selectKind(CashKind.EXPENSE)
        assertFalse(vm.state.value.cashIn)
        assertEquals(70_000L, vm.state.value.cashAfter)
        // Opening and adjustment are not chips.
        vm.selectKind(CashKind.OPENING_CASH)
        assertEquals(CashKind.EXPENSE, vm.state.value.kind)
    }

    @Test
    fun zeroAndFutureAreRefused() {
        val vm = form()
        vm.save()
        assertEquals(InputError.AMOUNT_ZERO, vm.state.value.error)
        assertFalse(vm.setDate(LocalDate(2026, 12, 17)))
        assertEquals(InputError.FUTURE_DATE, vm.state.value.error)
        assertTrue(cash.entries.isEmpty())
    }

    @Test
    fun expenseBeyondTheDrawerAsksAndYesAddsOwnerInForTheShortfall() = runTest {
        seed(CashKind.OWNER_IN, 20_000)
        val vm = form(kind = CashKind.EXPENSE.name)
        vm.type("500")
        vm.save()
        assertEquals(LowCash(cashInHand = 20_000, outAmount = 50_000, shortfall = 30_000), vm.state.value.lowCash)
        assertEquals(1, cash.entries.size)

        vm.coverWithOwnerIn()
        val id = vm.saved.first()
        assertNull(vm.state.value.lowCash)
        val ownerIn = cash.linkedOwnerIn(id)!!
        assertEquals(30_000L, ownerIn.amount)
        assertEquals(TODAY, ownerIn.date)
        assertEquals(0L, cash.cashInHand("demo", TODAY, null, null))
        assertEquals(1, transactions.runs)
    }

    @Test
    fun saveAnywayLeavesCashBelowZero() = runTest {
        val vm = form(kind = CashKind.OWNER_OUT.name)
        vm.type("100")
        vm.save()
        assertEquals(10_000L, vm.state.value.lowCash?.shortfall)
        vm.saveDespiteLowCash()
        vm.saved.first()
        assertEquals(-10_000L, cash.cashInHand("demo", TODAY, null, null))
    }

    @Test
    fun dismissSavesNothing() {
        val vm = form(kind = CashKind.CASH_PURCHASE.name)
        vm.type("100")
        vm.save()
        vm.dismissLowCash()
        assertNull(vm.state.value.lowCash)
        assertFalse(vm.state.value.saving)
        assertTrue(cash.entries.isEmpty())
    }

    @Test
    fun laterDaysAreNotChecked() = runTest {
        // R-C4: only the entry's own date. Money arriving tomorrow does not help a payment today.
        seed(CashKind.OWNER_IN, 100_000, LocalDate(2026, 12, 16))
        val vm = form(kind = CashKind.EXPENSE.name, date = "2026-12-15")
        vm.type("100")
        vm.save()
        assertEquals(10_000L, vm.state.value.lowCash?.shortfall)
    }

    @Test
    fun editingLoadsTheEntryAndLeavesItOutOfTheCheck() = runTest {
        seed(CashKind.OWNER_IN, 50_000)
        seed(CashKind.EXPENSE, 40_000)
        val vm = form(entryId = "s1")
        val s = vm.state.value
        assertTrue(s.editing)
        assertEquals(CashKind.EXPENSE, s.kind)
        assertEquals("400", s.expr)
        assertEquals(50_000L, s.cashBefore)
        vm.press("del")
        vm.press("del")
        vm.press("del")
        vm.type("450")
        vm.save()
        assertEquals("s1", vm.saved.first())
        assertEquals(45_000L, cash.getEntry("s1")?.amount)
        assertEquals(2, cash.entries.size)
    }

    @Test
    fun openingCountKeepsItsTypeAndMayBeZero() = runTest {
        cash.entries += CashEntry("o", CashKind.OPENING_CASH, 1_000, TODAY, 0)
        val vm = form(entryId = "o")
        assertTrue(vm.state.value.kindFixed)
        vm.press("del")
        vm.press("del")
        vm.save()
        assertEquals("o", vm.saved.first())
        assertEquals(0L, cash.getEntry("o")?.amount)
    }

    @Test
    fun adjustmentKeepsItsSign() = runTest {
        cash.entries += CashEntry("a", CashKind.OWNER_IN, 100_000, TODAY, 0)
        cash.entries += CashEntry("adj", CashKind.ADJUSTMENT, -5_000, TODAY, 0)
        val vm = form(entryId = "adj")
        assertFalse(vm.state.value.cashIn)
        assertEquals("50", vm.state.value.expr)
        vm.press("0")
        vm.save()
        vm.saved.first()
        assertEquals(-50_000L, cash.getEntry("adj")?.amount)
    }

    @Test
    fun deletingAnExpenseWithItsOwnerInDeletesBoth() = runTest {
        cash.entries += CashEntry("e", CashKind.EXPENSE, 50_000, TODAY, 0)
        cash.entries += CashEntry("own", CashKind.OWNER_IN, 50_000, TODAY, 0, linkedEntryId = "e")
        val vm = form(entryId = "e")
        assertEquals(50_000L, vm.state.value.linkedOwnerIn)
        vm.delete(alsoOwnerIn = true)
        assertEquals(DeletedCash("e", ownerInId = "own"), vm.deleted.first())
        assertEquals(listOf("e", "own"), cash.deleted)
        assertEquals(0L, cash.cashInHand("demo", TODAY, null, null))
        assertEquals(1, transactions.runs)
    }

    @Test
    fun deletingAnExpenseCanKeepItsOwnerIn() = runTest {
        cash.entries += CashEntry("e", CashKind.EXPENSE, 50_000, TODAY, 0)
        cash.entries += CashEntry("own", CashKind.OWNER_IN, 50_000, TODAY, 0, linkedEntryId = "e")
        val vm = form(entryId = "e")
        vm.delete()
        assertEquals(DeletedCash("e"), vm.deleted.first())
        // The owner's ৳500 stays in the drawer.
        assertEquals(50_000L, cash.cashInHand("demo", TODAY, null, null))
    }

    @Test
    fun aNewEntryCannotBeDeleted() {
        val vm = form()
        vm.delete()
        assertTrue(cash.deleted.isEmpty())
        assertFalse(vm.state.value.saving)
    }
}
