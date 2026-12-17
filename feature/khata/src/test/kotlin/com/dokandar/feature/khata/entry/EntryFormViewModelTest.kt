package com.dokandar.feature.khata.entry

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
import com.dokandar.core.domain.model.HomeTotals
import com.dokandar.core.domain.model.LowCash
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
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.core.domain.repository.PhotoStore
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.repository.TransactionRunner
import com.dokandar.core.domain.rules.CalcOp
import com.dokandar.core.domain.rules.Calculator
import com.dokandar.core.domain.rules.InputError
import com.dokandar.core.domain.rules.runningBalances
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

/** 2026-12-16 06:00 UTC: the same calendar day in Dhaka and in UTC. */
private const val NOW = 1_797_400_800_000L
private val TODAY = LocalDate(2026, 12, 16)

/** The report's প্রাণ: supplier, opening দেবো ৳100, one entry দিলাম ৳1,000 / পেলাম ৳1,200 → দেবো ৳300. */
private val PRAN =
    Party("pran", PartyType.SUPPLIER, "প্রাণ", openingAmount = 10_000, openingDate = LocalDate(2026, 12, 1))
private val PRAN_TXN = PartyTxn(
    id = "t1",
    partyId = "pran",
    gave = 100_000,
    got = 120_000,
    entryDate = LocalDate(2026, 12, 15),
    createdAt = 1,
    note = "মাল পেলাম, টাকা দিলাম",
)

private class FakeParties : PartyRepository {
    val added = mutableListOf<PartyTxn>()
    val updated = mutableListOf<PartyTxn>()
    override fun observeBalances(businessId: String): Flow<List<PartyBalance>> = emptyFlow()
    override fun observeHomeTotals(businessId: String): Flow<HomeTotals> = emptyFlow()
    override fun observeLedger(partyId: String): Flow<PartyLedger?> =
        flowOf(PartyLedger(PRAN, runningBalances(PRAN.openingAmount, listOf(PRAN_TXN))))
    override suspend fun getParty(partyId: String): Party? = PRAN
    override suspend fun partiesWithPhone(businessId: String, phone: String): List<Party> = emptyList()
    override suspend fun addParty(businessId: String, party: Party): String = error("unused")
    override suspend fun updateParty(party: Party) = Unit
    override suspend fun deleteParty(partyId: String) = Unit
    override suspend fun restoreParty(partyId: String) = Unit
    override suspend fun getTxn(txnId: String): PartyTxn? = PRAN_TXN.takeIf { it.id == txnId }
    override suspend fun addTxn(businessId: String, txn: PartyTxn): String {
        added += txn
        return "new"
    }
    override suspend fun updateTxn(txn: PartyTxn) {
        updated += txn
    }
    val deleted = mutableListOf<String>()
    override suspend fun deleteTxn(txnId: String) {
        deleted += txnId
    }
    override suspend fun restoreTxn(txnId: String) = Unit

    override suspend fun txnHistory(txnId: String) = emptyList<TxnVersion>()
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

private class FakePhotos : PhotoStore {
    var next: String? = "photos/bill.jpg"
    val imported = mutableListOf<String>()
    override suspend fun import(uri: String): String? = next.also { imported += uri }
    override fun file(relativePath: String): String = "/files/$relativePath"
    override suspend fun cameraTarget(): String? = "content://test.files/camera/1.jpg"

    override suspend fun delete(relativePath: String) = Unit
}

/** Only what S07 uses: R-C4's cash check and the linked মালিক দিল. */
private class FakeCash : CashRepository {
    /** Plenty, so the low-cash prompt stays away unless a test lowers it. */
    var inHand = 100_000_000L
    var excluded: String? = null
    val covered = mutableListOf<Triple<String, Long, LocalDate>>()
    override suspend fun cashInHand(
        businessId: String,
        date: LocalDate,
        excludingPartyTxnId: String?,
        excludingCashEntryId: String?,
    ): Long {
        excluded = excludingPartyTxnId
        return inHand
    }
    override suspend fun coverShortfall(businessId: String, linkedEntryId: String, amount: Long, date: LocalDate) =
        "owner-in".also { covered += Triple(linkedEntryId, amount, date) }
    override fun observeDay(businessId: String, date: LocalDate): Flow<CashDay> = emptyFlow()
    override fun observeBreakdown(businessId: String, date: LocalDate): Flow<CashDayBreakdown> = emptyFlow()
    override suspend fun setOpeningCash(businessId: String, amount: Long, date: LocalDate) = false
    override fun observeEntries(businessId: String, date: LocalDate): Flow<List<CashEntry>> = emptyFlow()
    override suspend fun hasOpeningCash(businessId: String) = true
    override suspend fun getEntry(entryId: String): CashEntry? = null
    override suspend fun addEntry(businessId: String, entry: CashEntry): String = error("unused")
    override suspend fun updateEntry(entry: CashEntry) = Unit
    val deletedEntries = mutableListOf<String>()
    override suspend fun deleteEntry(entryId: String) {
        deletedEntries += entryId
    }
    override suspend fun restoreEntry(entryId: String) = Unit
    var linked: CashEntry? = null
    override suspend fun linkedOwnerIn(entryId: String): CashEntry? = linked?.takeIf { it.linkedEntryId == entryId }
}

/** Runs the block at once; counts how many writes shared one transaction. */
private class FakeTransactions : TransactionRunner {
    var runs = 0
    override suspend fun <T> run(block: suspend () -> T): T {
        runs++
        return block()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class EntryFormViewModelTest {
    private val parties = FakeParties()
    private val cash = FakeCash()
    private val transactions = FakeTransactions()
    private val photos = FakePhotos()

    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    private fun form(focusGot: Boolean = false, txnId: String? = null) = EntryFormViewModel(
        SavedStateHandle(
            buildMap {
                put("partyId", "pran")
                put("focusGot", focusGot)
                if (txnId != null) put("txnId", txnId)
            },
        ),
        parties,
        cash,
        transactions,
        FakeBusinesses(),
        FakeSettings(),
        photos,
    ) { NOW }

    private fun EntryFormViewModel.type(keys: String) = keys.forEach { press("$it") }

    @Test
    fun opensOnTheRequestedCardWithThePartyAndToday() {
        val gave = form().state.value
        assertTrue(gave.ready)
        assertEquals(EntryField.GAVE, gave.field)
        assertEquals("প্রাণ", gave.partyName)
        assertEquals(PartyType.SUPPLIER, gave.partyType)
        assertEquals(30_000, gave.before)
        assertEquals(TODAY, gave.date)
        assertEquals(EntryField.GOT, form(focusGot = true).state.value.field)
    }

    @Test
    fun oneTwentyTimesFiveSavesSixHundred() = runTest {
        // M3.2 done-when.
        val vm = form()
        vm.type("120${CalcOp.TIMES}5")
        assertEquals("120×5", vm.state.value.gaveExpr)
        // Preview: আগে দেবো ৳300 → এখন পাবো ৳300.
        assertEquals(-30_000, vm.state.value.after)
        vm.save()
        assertEquals("new", vm.saved.first())
        val txn = parties.added.single()
        assertEquals(60_000, txn.gave)
        assertEquals(0, txn.got)
        assertEquals(TODAY, txn.entryDate)
        assertEquals("pran", txn.partyId)
        assertNull(txn.note)
    }

    @Test
    fun bothAmountsNoteAndPhotoAreSaved() = runTest {
        val vm = form()
        vm.type("1000")
        vm.selectField(EntryField.GOT)
        vm.type("1000+200")
        vm.note.setTextAndPlaceCursorAtEnd("  মাল কেনা  ")
        Snapshot.sendApplyNotifications()
        vm.onPhotoPicked("content://picker/1")
        assertEquals("photos/bill.jpg", vm.state.value.photoPath)
        // 300 + 1,200 − 1,000 = দেবো ৳500.
        assertEquals(50_000, vm.state.value.after)
        vm.save()
        vm.saved.first()
        val txn = parties.added.single()
        assertEquals(100_000, txn.gave)
        assertEquals(120_000, txn.got)
        assertEquals("মাল কেনা", txn.note)
        assertEquals("photos/bill.jpg", txn.photoPath)
    }

    @Test
    fun futureDateIsRefusedAndPastIsAllowed() {
        val vm = form()
        assertFalse(vm.setDate(LocalDate(2026, 12, 17)))
        assertEquals(TODAY, vm.state.value.date)
        assertEquals(InputError.FUTURE_DATE, vm.state.value.error)
        assertTrue(vm.setDate(LocalDate(2026, 11, 30)))
        assertEquals(LocalDate(2026, 11, 30), vm.state.value.date)
        assertNull(vm.state.value.error)
    }

    @Test
    fun emptyOrBadSumsAreNotSaved() {
        val vm = form()
        vm.save()
        assertEquals(InputError.BOTH_AMOUNTS_ZERO, vm.state.value.error)
        vm.type("5")
        assertNull("a key clears the save error", vm.state.value.error)
        vm.type("${CalcOp.DIVIDE}0")
        assertEquals(InputError.DIVIDE_BY_ZERO, vm.state.value.error)
        vm.save()
        vm.press(Calculator.KEY_BACKSPACE)
        vm.press(Calculator.KEY_BACKSPACE)
        vm.type("${CalcOp.MINUS}9")
        assertEquals(InputError.AMOUNT_NEGATIVE, vm.state.value.error)
        vm.save()
        assertTrue(parties.added.isEmpty())
    }

    @Test
    fun cameraPictureIsImportedOnlyWhenTaken() = runTest {
        val vm = form()
        assertEquals("content://test.files/camera/1.jpg", vm.prepareCamera())
        vm.onCameraResult(taken = false)
        assertTrue(photos.imported.isEmpty())
        vm.prepareCamera()
        vm.onCameraResult(taken = true)
        assertEquals(listOf("content://test.files/camera/1.jpg"), photos.imported)
        assertEquals("photos/bill.jpg", vm.state.value.photoPath)
        vm.removePhoto()
        assertNull(vm.state.value.photoPath)
    }

    @Test
    fun editingLoadsTheEntryAndPreviewsWithoutIt() = runTest {
        val vm = form(txnId = "t1")
        val s = vm.state.value
        assertTrue(s.editing)
        assertEquals("1000", s.gaveExpr)
        assertEquals("1200", s.gotExpr)
        assertEquals(LocalDate(2026, 12, 15), s.date)
        assertEquals("মাল পেলাম, টাকা দিলাম", vm.note.text.toString())
        // Without this entry the balance is the ৳100 opening; with it, ৳300 again.
        assertEquals(10_000, s.before)
        assertEquals(30_000, s.after)
        vm.press(Calculator.KEY_BACKSPACE)
        vm.save()
        vm.saved.first()
        assertEquals(10_000, parties.updated.single().gave)
        assertEquals("t1", parties.updated.single().id)
        assertTrue(parties.added.isEmpty())
    }

    @Test
    fun deletingTheEditedEntryMovesItToTheBin() = runTest {
        val vm = form(txnId = "t1")
        assertNull(vm.state.value.linkedOwnerIn)
        vm.delete()
        assertEquals(DeletedEntry("t1"), vm.deleted.first())
        assertEquals(listOf("t1"), parties.deleted)
        assertTrue(vm.state.value.saving)
    }

    @Test
    fun deletingAPaymentWithItsOwnerInDeletesBothInOneTransaction() = runTest {
        // M4.3 done-when: the supplier payment's মালিক দিল is asked about.
        cash.linked = CashEntry("own", CashKind.OWNER_IN, 40_000, LocalDate(2026, 12, 15), 0, linkedEntryId = "t1")
        val vm = form(txnId = "t1")
        assertEquals(40_000L, vm.state.value.linkedOwnerIn)
        vm.delete(alsoOwnerIn = true)
        assertEquals(DeletedEntry("t1", ownerInId = "own"), vm.deleted.first())
        assertEquals(listOf("t1"), parties.deleted)
        assertEquals(listOf("own"), cash.deletedEntries)
        assertEquals(1, transactions.runs)
    }

    @Test
    fun deletingAPaymentCanKeepItsOwnerIn() = runTest {
        cash.linked = CashEntry("own", CashKind.OWNER_IN, 40_000, LocalDate(2026, 12, 15), 0, linkedEntryId = "t1")
        val vm = form(txnId = "t1")
        vm.delete(alsoOwnerIn = false)
        assertEquals(DeletedEntry("t1"), vm.deleted.first())
        assertTrue(cash.deletedEntries.isEmpty())
    }

    @Test
    fun aNewEntryCannotBeDeleted() = runTest {
        val vm = form()
        vm.delete()
        assertTrue(parties.deleted.isEmpty())
    }

    @Test
    fun supplierPaymentWithEmptyDrawerAsksFirstAndYesAddsOwnerIn() = runTest {
        // M4.2 done-when: cash ৳0, a ৳1,000 supplier payment.
        cash.inHand = 0
        val vm = form()
        vm.type("1000")
        vm.save()
        assertEquals(LowCash(cashInHand = 0, outAmount = 100_000, shortfall = 100_000), vm.state.value.lowCash)
        assertTrue(parties.added.isEmpty())
        assertFalse(vm.state.value.saving)

        vm.coverWithOwnerIn()
        assertEquals("new", vm.saved.first())
        assertNull(vm.state.value.lowCash)
        assertEquals(100_000L, parties.added.single().gave)
        assertEquals(listOf(Triple("new", 100_000L, TODAY)), cash.covered)
        assertEquals(1, transactions.runs)
    }

    @Test
    fun partOfThePaymentInTheDrawerAsksOnlyForTheRest() = runTest {
        cash.inHand = 60_000
        val vm = form()
        vm.type("1000")
        vm.save()
        assertEquals(40_000L, vm.state.value.lowCash?.shortfall)
        vm.saveDespiteLowCash()
        assertEquals("new", vm.saved.first())
        assertTrue(cash.covered.isEmpty())
        assertEquals(1, parties.added.size)
    }

    @Test
    fun dismissingTheLowCashPromptSavesNothing() = runTest {
        cash.inHand = 0
        val vm = form()
        vm.type("1000")
        vm.save()
        vm.dismissLowCash()
        assertNull(vm.state.value.lowCash)
        assertTrue(parties.added.isEmpty())
        assertTrue(cash.covered.isEmpty())
        assertEquals("1000", vm.state.value.gaveExpr)
    }

    @Test
    fun goodsOnCreditTouchNoCash() = runTest {
        cash.inHand = 0
        val vm = form(focusGot = true)
        vm.type("500")
        vm.save()
        assertNull(vm.state.value.lowCash)
        assertEquals("new", vm.saved.first())
    }

    @Test
    fun editingLeavesTheEntryItselfOutOfTheCheck() = runTest {
        cash.inHand = 50_000
        val vm = form(txnId = "t1")
        vm.save()
        assertEquals("t1", cash.excluded)
        // ৳1,000 out of a drawer of ৳500 without it.
        assertEquals(50_000L, vm.state.value.lowCash?.shortfall)
        vm.coverWithOwnerIn()
        assertEquals("t1", vm.saved.first())
        assertEquals(listOf(Triple("t1", 50_000L, LocalDate(2026, 12, 15))), cash.covered)
    }
}
