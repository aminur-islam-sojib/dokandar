package com.dokandar.feature.khata.ui

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import com.dokandar.core.domain.format.RelativeTime
import com.dokandar.core.domain.model.AppLanguage
import com.dokandar.core.domain.model.AppSettings
import com.dokandar.core.domain.model.BalanceSide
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
import com.dokandar.core.domain.repository.InMemoryPrivacyState
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.rules.PartyCounts
import com.dokandar.core.domain.rules.PartyFilter
import com.dokandar.core.domain.rules.PartySort
import com.dokandar.core.domain.rules.homeTotals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private const val HOUR = 3_600_000L

/** 2026-12-16 12:00 UTC; the row times below are relative to it. */
private const val NOW = 1_797_422_400_000L

private class FakeParties(initial: List<PartyBalance>) : PartyRepository {
    val list = MutableStateFlow(initial)
    override fun observeBalances(businessId: String): Flow<List<PartyBalance>> = list
    override fun observeHomeTotals(businessId: String): Flow<HomeTotals> =
        list.map { l -> homeTotals(l.map { it.balance }) }
    override fun observeLedger(partyId: String): Flow<PartyLedger?> = flowOf(null)
    override suspend fun getParty(partyId: String): Party? = null
    override suspend fun partiesWithPhone(businessId: String, phone: String): List<Party> = emptyList()
    override suspend fun addParty(businessId: String, party: Party): String = error("unused")
    override suspend fun updateParty(party: Party) = Unit
    override suspend fun deleteParty(partyId: String) = Unit
    override suspend fun restoreParty(partyId: String) = Unit
    override suspend fun getTxn(txnId: String): PartyTxn? = null
    override suspend fun addTxn(businessId: String, txn: PartyTxn): String = error("unused")
    override suspend fun updateTxn(txn: PartyTxn) = Unit
    override suspend fun deleteTxn(txnId: String) = Unit
    override suspend fun restoreTxn(txnId: String) = Unit

    override suspend fun txnHistory(txnId: String) = emptyList<TxnVersion>()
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
class KhataHomeViewModelTest {
    private val pran = PartyBalance("1", PartyType.SUPPLIER, "প্রাণ", "01000000001", 30_000, NOW - 2 * HOUR)
    private val sadik = PartyBalance("2", PartyType.CUSTOMER, "সাদিক", "01711000000", -30_000, NOW - 5 * 60_000)
    private val karim = PartyBalance("3", PartyType.CUSTOMER, "করিম", null, 0, NOW - 30 * 24 * HOUR)

    private val parties = FakeParties(listOf(pran, sadik, karim))
    private val settings = FakeSettings()
    private val businesses = FakeBusinesses(Business("demo", "সজীব স্টোর"))
    private val privacy = InMemoryPrivacyState()

    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): KhataHomeViewModel {
        val vm = KhataHomeViewModel(businesses, parties, settings, privacy) { NOW }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    private fun KhataHomeViewModel.ready() = state.value as KhataHomeUiState.Ready

    private fun KhataHomeViewModel.search(text: String) {
        query.setTextAndPlaceCursorAtEnd(text)
        Snapshot.sendApplyNotifications()
    }

    @Test
    fun showsDemoTotalsCountsAndRowsByLatestActivity() = runTest {
        val s = viewModel().ready()
        assertEquals("সজীব স্টোর", s.shopName)
        assertEquals("৳৩০০", s.totalPabo)
        assertEquals("৳৩০০", s.totalDebo)
        assertEquals(PartyCounts(customers = 2, suppliers = 1), s.counts)
        assertEquals(listOf("সাদিক", "প্রাণ", "করিম"), s.rows.map { it.name })
        assertEquals(listOf(BalanceSide.PABO, BalanceSide.DEBO, BalanceSide.SETTLED), s.rows.map { it.side })
        assertEquals(listOf("৳৩০০", "৳৩০০", "৳০"), s.rows.map { it.amount })
        assertEquals(RelativeTime.MinutesAgo(5), s.rows[0].lastActivity)
        assertEquals(RelativeTime.HoursAgo(2), s.rows[1].lastActivity)
        assertTrue(s.rows[2].lastActivity is RelativeTime.On)
        assertTrue(s.hasParties)
    }

    @Test
    fun searchFilterAndSortNarrowTheList() = runTest {
        val vm = viewModel()
        vm.search("০১৭১১")
        assertEquals(listOf("সাদিক"), vm.ready().rows.map { it.name })
        vm.search("")
        vm.setFilter(PartyFilter.SUPPLIERS)
        assertEquals(listOf("প্রাণ"), vm.ready().rows.map { it.name })
        vm.setFilter(PartyFilter.CUSTOMERS)
        vm.setSort(PartySort.NAME)
        assertEquals(listOf("করিম", "সাদিক"), vm.ready().rows.map { it.name })
        // Counts stay the whole khata's, whatever the chip or search.
        assertEquals(PartyCounts(customers = 2, suppliers = 1), vm.ready().counts)
    }

    @Test
    fun englishDigitsSettingAppliesToAmounts() = runTest {
        val vm = viewModel()
        settings.setDigits(DigitsMode.ENGLISH)
        assertEquals("৳300", vm.ready().totalPabo)
        assertFalse(vm.ready().bangla)
    }

    @Test
    fun eyeHidesAmountsThroughTheSharedSwitch() = runTest {
        val vm = viewModel()
        vm.toggleAmounts()
        assertTrue(vm.ready().amountsHidden)
        assertTrue(privacy.hidden.value)
        // Another screen's ViewModel sees the same switch (US-16: applies to all tabs).
        val other = viewModel()
        assertTrue(other.ready().amountsHidden)
    }

    @Test
    fun noPartiesIsTheEmptyKhata() = runTest {
        parties.list.value = emptyList()
        val s = viewModel().ready()
        assertFalse(s.hasParties)
        assertEquals("৳০", s.totalPabo)
    }

    @Test
    fun newEntriesUpdateTheList() = runTest {
        val vm = viewModel()
        parties.list.update { it + PartyBalance("4", PartyType.CUSTOMER, "রহিম", null, -120_000, NOW) }
        assertEquals("রহিম", vm.ready().rows.first().name)
        assertEquals("৳১,৫০০", vm.ready().totalPabo)
    }
}
