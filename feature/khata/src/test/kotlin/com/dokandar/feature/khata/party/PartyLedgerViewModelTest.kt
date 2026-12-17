package com.dokandar.feature.khata.party

import androidx.lifecycle.SavedStateHandle
import com.dokandar.core.domain.format.RelativeTime
import com.dokandar.core.domain.model.AppLanguage
import com.dokandar.core.domain.model.AppSettings
import com.dokandar.core.domain.model.BalanceSide
import com.dokandar.core.domain.model.Business
import com.dokandar.core.domain.model.CashDay
import com.dokandar.core.domain.model.CashDayBreakdown
import com.dokandar.core.domain.model.CashEntry
import com.dokandar.core.domain.model.DigitsMode
import com.dokandar.core.domain.model.HomeTotals
import com.dokandar.core.domain.model.Party
import com.dokandar.core.domain.model.PartyBalance
import com.dokandar.core.domain.model.PartyLedger
import com.dokandar.core.domain.model.PartyTxn
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.model.PinHash
import com.dokandar.core.domain.model.ThemeMode
import com.dokandar.core.domain.model.TxnVersion
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.CashRepository
import com.dokandar.core.domain.repository.InMemoryPrivacyState
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.repository.TransactionRunner
import com.dokandar.core.domain.rules.runningBalances
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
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

private const val DAY = 86_400_000L

/** 2026-12-16 06:00 UTC. */
private const val NOW = 1_797_400_800_000L

private class LedgerParties : PartyRepository {
    val ledger = MutableStateFlow<PartyLedger?>(null)
    override fun observeBalances(businessId: String): Flow<List<PartyBalance>> = emptyFlow()
    override fun observeHomeTotals(businessId: String): Flow<HomeTotals> = emptyFlow()
    override fun observeLedger(partyId: String): Flow<PartyLedger?> = ledger
    override suspend fun getParty(partyId: String): Party? = null
    override suspend fun partiesWithPhone(businessId: String, phone: String): List<Party> = emptyList()
    override suspend fun addParty(businessId: String, party: Party): String = error("unused")
    override suspend fun updateParty(party: Party) = Unit
    val deletedParties = mutableListOf<String>()
    val restoredTxns = mutableListOf<String>()
    var txn: PartyTxn? = null
    var history = emptyList<TxnVersion>()
    override suspend fun deleteParty(partyId: String) {
        deletedParties += partyId
        ledger.value = null
    }
    override suspend fun restoreParty(partyId: String) = Unit
    override suspend fun getTxn(txnId: String): PartyTxn? = txn?.takeIf { it.id == txnId }
    override suspend fun addTxn(businessId: String, txn: PartyTxn): String = error("unused")
    override suspend fun updateTxn(txn: PartyTxn) = Unit
    override suspend fun deleteTxn(txnId: String) = Unit
    override suspend fun restoreTxn(txnId: String) {
        restoredTxns += txnId
    }

    override suspend fun txnHistory(txnId: String) = history
}

private class LedgerSettings : SettingsRepository {
    val state = MutableStateFlow(AppSettings())
    override val settings: Flow<AppSettings> = state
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

private class LedgerBusinesses : BusinessRepository {
    val shop = MutableStateFlow<Business?>(Business("demo", "সজীব স্টোর", paymentNumber = "01000000000"))
    override fun observeActive(): Flow<Business?> = shop
    override suspend fun active(): Business? = shop.value
    override suspend fun create(name: String, phone: String?, id: String?): String = error("unused")
    override suspend fun update(business: Business) = Unit
}

/** Only what S06 uses: restoring a মালিক দিল with আনডু. */
private class FakeCash : CashRepository {
    val restored = mutableListOf<String>()
    override suspend fun restoreEntry(entryId: String) {
        restored += entryId
    }
    override fun observeDay(businessId: String, date: LocalDate): Flow<CashDay> = emptyFlow()
    override fun observeBreakdown(businessId: String, date: LocalDate): Flow<CashDayBreakdown> = emptyFlow()
    override suspend fun setOpeningCash(businessId: String, amount: Long, date: LocalDate) = false
    override fun observeEntries(businessId: String, date: LocalDate): Flow<List<CashEntry>> = emptyFlow()
    override suspend fun cashInHand(
        businessId: String,
        date: LocalDate,
        excludingPartyTxnId: String?,
        excludingCashEntryId: String?,
    ): Long = 0
    override suspend fun hasOpeningCash(businessId: String) = true
    override suspend fun getEntry(entryId: String): CashEntry? = null
    override suspend fun addEntry(businessId: String, entry: CashEntry): String = error("unused")
    override suspend fun updateEntry(entry: CashEntry) = Unit
    override suspend fun deleteEntry(entryId: String) = Unit
    override suspend fun coverShortfall(businessId: String, linkedEntryId: String, amount: Long, date: LocalDate) =
        error("unused")
    override suspend fun linkedOwnerIn(entryId: String): CashEntry? = null
}

private class FakeTransactions : TransactionRunner {
    var runs = 0
    override suspend fun <T> run(block: suspend () -> T): T {
        runs++
        return block()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class PartyLedgerViewModelTest {
    private val parties = LedgerParties()
    private val cash = FakeCash()
    private val transactions = FakeTransactions()
    private val settings = LedgerSettings()
    private val privacy = InMemoryPrivacyState()
    private val businesses = LedgerBusinesses()

    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): PartyLedgerViewModel {
        val vm = PartyLedgerViewModel(
            SavedStateHandle(mapOf("partyId" to "pran")),
            parties,
            cash,
            transactions,
            settings,
            privacy,
            businesses,
        ) { NOW }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    private fun PartyLedgerViewModel.ready() = state.value as PartyLedgerUiState.Ready

    private fun pran(phone: String? = "01711000000", vararg txns: PartyTxn): PartyLedger {
        val party =
            Party(
                "pran",
                PartyType.SUPPLIER,
                "প্রাণ",
                phone,
                openingAmount = 10_000,
                openingDate = LocalDate(2026, 12, 14),
            )
        return PartyLedger(party, runningBalances(party.openingAmount, txns.toList()))
    }

    private val entry = PartyTxn(
        "t1",
        "pran",
        gave = 100_000,
        got = 120_000,
        entryDate = LocalDate(2026, 12, 15),
        createdAt = NOW - DAY,
        note = "মাল পেলাম, টাকা দিলাম",
        edited = true,
    )

    @Test
    fun pranLinesNewestFirstWithOpeningLastAndColumnTotals() = runTest {
        parties.ledger.value = pran(txns = arrayOf(entry))
        val s = viewModel().ready()
        assertEquals("৳৩০০", s.balance)
        assertEquals(BalanceSide.DEBO, s.side)
        assertEquals("০১৭১১-০০০০০০", s.phone)
        assertEquals("01711000000", s.dialNumber)
        assertEquals(RelativeTime.Yesterday, s.lastEntry)
        assertEquals(listOf("t1", "opening"), s.lines.map { it.key })

        val e = s.lines[0]
        assertEquals("১৫ ডিসে", e.date)
        assertEquals("৳১,০০০", e.gave)
        assertEquals("৳১,২০০", e.got)
        assertEquals("৳৩০০", e.balanceAfter)
        assertTrue(e.edited)
        assertFalse(e.hasPhoto)
        assertTrue(e.time!!.contains(":"))

        val o = s.lines[1]
        assertTrue(o.opening)
        assertNull(o.time)
        assertNull(o.gave)
        assertEquals("৳১০০", o.got)
        assertEquals(BalanceSide.DEBO, o.sideAfter)

        assertEquals("৳১,০০০", s.totalGave)
        assertEquals("৳১,৩০০", s.totalGot)
    }

    @Test
    fun noEntriesNoPhone() = runTest {
        parties.ledger.value = pran(phone = null)
        val s = viewModel().ready()
        assertNull(s.dialNumber)
        assertNull(s.lastEntry)
        assertEquals(listOf("opening"), s.lines.map { it.key })
    }

    @Test
    fun englishDigitsAndHiddenAmounts() = runTest {
        parties.ledger.value = pran(txns = arrayOf(entry))
        val vm = viewModel()
        settings.state.value = AppSettings(digits = DigitsMode.ENGLISH)
        privacy.toggle()
        assertEquals("৳300", vm.ready().balance)
        assertEquals("01711-000000", vm.ready().phone)
        assertTrue(vm.ready().amountsHidden)
    }

    @Test
    fun deletedPartyIsGone() = runTest {
        parties.ledger.value = pran()
        val vm = viewModel()
        parties.ledger.value = null
        assertEquals(PartyLedgerUiState.Gone, vm.state.value)
    }

    @Test
    fun tagadaAmountOnlyWhenTheyOweUs() = runTest {
        // প্রাণ: we দেবো ৳300, so no reminder.
        parties.ledger.value = pran(txns = arrayOf(entry))
        val vm = viewModel()
        assertNull(vm.ready().reminderAmount)
        assertEquals("সজীব স্টোর", vm.ready().shopName)
        assertEquals("01000000000", vm.ready().paymentNumber)
        // After a ৳500 দিলাম they owe us ৳200.
        parties.ledger.value =
            pran(txns = arrayOf(entry, entry.copy(id = "t2", gave = 50_000, got = 0, createdAt = NOW)))
        assertEquals(20_000L, vm.ready().reminderAmount)
        businesses.shop.value = null
        assertEquals("", vm.ready().shopName)
        assertNull(vm.ready().paymentNumber)
    }

    @Test
    fun historyShowsCurrentThenEarlierValues() = runTest {
        parties.ledger.value = pran(txns = arrayOf(entry.copy(gave = 110_000, edited = true)))
        parties.txn = entry.copy(gave = 110_000, edited = true, photoPath = null)
        val changed = NOW - DAY + 3_600_000 // 2026-12-15 07:00 UTC
        parties.history = listOf(TxnVersion(100_000, 120_000, LocalDate(2026, 12, 14), "আগের নোট", true, changed))
        val vm = viewModel()

        vm.showHistory("t1")

        val versions = checkNotNull(vm.history.value).versions
        assertEquals(2, versions.size)
        assertNull(versions[0].until)
        assertEquals("৳১,১০০", versions[0].gave)
        assertEquals("৳১,২০০", versions[0].got)
        assertEquals("৳১,০০০", versions[1].gave)
        assertEquals("১৪ ডিসে", versions[1].date)
        assertEquals("আগের নোট", versions[1].note)
        assertTrue(versions[1].hadPhoto)
        assertTrue(versions[1].until!!.startsWith("১৫ ডিসে, "))
        vm.closeHistory()
        assertNull(vm.history.value)
    }

    @Test
    fun deletingThePartyLeavesThroughTheEventNotAsGone() = runTest {
        parties.ledger.value = pran(txns = arrayOf(entry))
        val vm = viewModel()
        val names = mutableListOf<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.partyDeleted.collect { names += it } }

        vm.deleteParty()
        vm.deleteParty() // a second tap does nothing

        assertEquals(listOf("pran"), parties.deletedParties)
        assertEquals(listOf("প্রাণ"), names)
        assertTrue(vm.deletedHere)
        assertEquals(PartyLedgerUiState.Gone, vm.state.value)
    }

    @Test
    fun undoRestoresTheDeletedEntry() = runTest {
        parties.ledger.value = pran()
        val vm = viewModel()
        vm.restoreTxn("t1")
        assertEquals(listOf("t1"), parties.restoredTxns)
        assertTrue(cash.restored.isEmpty())
        assertFalse(vm.deletedHere)
    }

    @Test
    fun undoAlsoRestoresTheOwnerInDeletedWithIt() = runTest {
        parties.ledger.value = pran()
        val vm = viewModel()
        vm.restoreTxn("t1", ownerInId = "own")
        assertEquals(listOf("t1"), parties.restoredTxns)
        assertEquals(listOf("own"), cash.restored)
        assertEquals(1, transactions.runs)
    }
}
