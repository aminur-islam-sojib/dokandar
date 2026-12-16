package com.dokandar.feature.khata.receipt

import androidx.lifecycle.SavedStateHandle
import com.dokandar.core.domain.model.AppLanguage
import com.dokandar.core.domain.model.AppSettings
import com.dokandar.core.domain.model.Business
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
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.core.domain.repository.ReceiptCard
import com.dokandar.core.domain.repository.ReceiptImages
import com.dokandar.core.domain.repository.ReceiptTone
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.rules.runningBalances
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** The report's প্রাণ entry: দিলাম ৳1,000, পেলাম ৳1,200 on an opening দেবো ৳100. */
private val TXN = PartyTxn(
    id = "t1",
    partyId = "pran",
    gave = 100_000,
    got = 120_000,
    entryDate = LocalDate(2026, 12, 15),
    createdAt = 1_797_349_800_000L,
    note = "মাল পেলাম, টাকা দিলাম",
)

private class SavedParties : PartyRepository {
    val party = MutableStateFlow(
        Party("pran", PartyType.SUPPLIER, "প্রাণ", openingAmount = 10_000, openingDate = LocalDate(2026, 12, 1)),
    )
    override fun observeBalances(businessId: String): Flow<List<PartyBalance>> = emptyFlow()
    override fun observeHomeTotals(businessId: String): Flow<HomeTotals> = emptyFlow()
    override fun observeLedger(partyId: String): Flow<PartyLedger?> =
        party.map { PartyLedger(it, runningBalances(it.openingAmount, listOf(TXN))) }
    override suspend fun getParty(partyId: String): Party? = party.value
    override suspend fun partiesWithPhone(businessId: String, phone: String): List<Party> = emptyList()
    override suspend fun addParty(businessId: String, party: Party): String = error("unused")
    override suspend fun updateParty(party: Party) = Unit
    override suspend fun deleteParty(partyId: String) = Unit
    override suspend fun restoreParty(partyId: String) = Unit
    override suspend fun getTxn(txnId: String): PartyTxn? = TXN.takeIf { it.id == txnId }
    override suspend fun addTxn(businessId: String, txn: PartyTxn): String = error("unused")
    override suspend fun updateTxn(txn: PartyTxn) = Unit
    override suspend fun deleteTxn(txnId: String) = Unit
    override suspend fun restoreTxn(txnId: String) = Unit

    override suspend fun txnHistory(txnId: String) = emptyList<TxnVersion>()
}

private class SavedBusinesses : BusinessRepository {
    override fun observeActive(): Flow<Business?> = flowOf(Business("demo", "সজীব স্টোর", phone = "01000000000"))
    override suspend fun active(): Business? = null
    override suspend fun create(name: String, phone: String?, id: String?): String = error("unused")
    override suspend fun update(business: Business) = Unit
}

private class SavedSettings : SettingsRepository {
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

private class FakeImages : ReceiptImages {
    var drawn: ReceiptCard? = null
    override suspend fun render(card: ReceiptCard): String? {
        drawn = card
        return "content://test.files/receipts/r.png"
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class EntrySavedViewModelTest {
    private val parties = SavedParties()
    private val images = FakeImages()

    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    private fun TestScope.viewModel(txnId: String = "t1"): EntrySavedViewModel {
        val vm =
            EntrySavedViewModel(
                SavedStateHandle(mapOf("txnId" to txnId)),
                parties,
                SavedBusinesses(),
                SavedSettings(),
                images,
            )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    @Test
    fun receiptShowsPreviousEntryAndCurrentBalance() = runTest {
        val s = viewModel().state.value as EntrySavedUiState.Ready
        assertEquals("প্রাণ", s.partyName)
        assertEquals(PartyType.SUPPLIER, s.partyType)
        assertEquals("সজীব স্টোর", s.shopName)
        assertEquals("01000000000", s.shopPhone)
        // দেবো ৳100 → দেবো ৳300, as in the report.
        assertEquals(10_000, s.previous)
        assertEquals(100_000, s.gave)
        assertEquals(120_000, s.got)
        assertEquals(30_000, s.balance)
        assertEquals(LocalDate(2026, 12, 15), s.entryDate)
        assertEquals("মাল পেলাম, টাকা দিলাম", s.note)
        assertNull(s.phone)
    }

    @Test
    fun aPhoneAddedFromTheReceiptShowsAtOnce() = runTest {
        val vm = viewModel()
        parties.party.value = parties.party.value.copy(phone = "01000000000")
        assertEquals("01000000000", (vm.state.value as EntrySavedUiState.Ready).phone)
    }

    @Test
    fun missingEntryIsGone() = runTest {
        assertEquals(EntrySavedUiState.Gone, viewModel(txnId = "nope").state.value)
    }

    @Test
    fun imageGoesThroughTheRenderer() = runTest {
        val card = ReceiptCard(
            shopName = "সজীব স্টোর",
            shopPhone = null,
            tag = "রসিদ",
            subtitle = "প্রাণ",
            rows = emptyList(),
            totalLabel = "বর্তমান ব্যালেন্স",
            totalValue = "দেবো ৳৩০০",
            totalTone = ReceiptTone.GOT,
            footer = "",
        )
        assertEquals("content://test.files/receipts/r.png", viewModel().receiptImage(card))
        assertEquals(card, images.drawn)
    }
}
