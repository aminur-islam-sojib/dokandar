package com.dokandar.feature.settings.bin

import com.dokandar.core.domain.model.AppLanguage
import com.dokandar.core.domain.model.AppSettings
import com.dokandar.core.domain.model.Business
import com.dokandar.core.domain.model.CashKind
import com.dokandar.core.domain.model.DeletedItem
import com.dokandar.core.domain.model.DigitsMode
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.model.PinHash
import com.dokandar.core.domain.model.RestoreResult
import com.dokandar.core.domain.model.ThemeMode
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.PhotoStore
import com.dokandar.core.domain.repository.RecycleBinRepository
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.rules.DAY_MILLIS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** 2026-12-16 06:00 UTC. */
private const val NOW = 1_797_400_800_000L

private class FakeBin : RecycleBinRepository {
    val items = MutableStateFlow<List<DeletedItem>>(emptyList())
    var restoreResult: RestoreResult = RestoreResult.Ok
    val deleted = mutableListOf<DeletedItem>()
    var purged: Pair<Long, String?>? = null

    override fun observe(businessId: String): Flow<List<DeletedItem>> = items.map { list ->
        if (businessId == "demo") list else emptyList()
    }

    override suspend fun restore(item: DeletedItem): RestoreResult {
        if (restoreResult == RestoreResult.Ok) items.update { it - item }
        return restoreResult
    }

    override suspend fun delete(item: DeletedItem): Boolean {
        deleted += item
        items.update { it + item }
        return true
    }

    override suspend fun purge(before: Long, businessId: String?): List<String> {
        purged = before to businessId
        items.value = emptyList()
        return listOf("photos/a.jpg")
    }
}

private class FakePhotos : PhotoStore {
    val deleted = mutableListOf<String>()
    override suspend fun import(uri: String): String? = null
    override fun file(relativePath: String) = relativePath
    override suspend fun cameraTarget(): String? = null
    override suspend fun delete(relativePath: String) {
        deleted += relativePath
    }
}

private class FakeSettings : SettingsRepository {
    val state = MutableStateFlow(AppSettings())
    override val settings: Flow<AppSettings> = state
    override suspend fun setLanguage(language: AppLanguage) = state.update { it.copy(language = language) }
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

private class FakeBusinesses : BusinessRepository {
    val shop = MutableStateFlow<Business?>(Business("demo", "সজীব স্টোর"))
    override fun observeActive(): Flow<Business?> = shop
    override suspend fun active(): Business? = shop.value
    override suspend fun create(name: String, phone: String?, id: String?): String = error("unused")
    override suspend fun update(business: Business) = Unit
}

@OptIn(ExperimentalCoroutinesApi::class)
class RecycleBinViewModelTest {
    private val bin = FakeBin()
    private val photos = FakePhotos()
    private val settings = FakeSettings()

    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): RecycleBinViewModel {
        val vm = RecycleBinViewModel(bin, FakeBusinesses(), photos, settings) { NOW }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    private fun RecycleBinViewModel.rows() = (state.value as RecycleBinUiState.Ready).rows

    /** Deleted 2026-12-12 12:00 UTC, so the date is ১২ ডিসে in any zone within ±11 h. */
    private val entry = DeletedItem.EntryItem("e", NOW - 3 * DAY_MILLIS - 18 * 3_600_000, "করিম", 20_000, 0)
    private val party = DeletedItem.PartyItem("p", NOW - 27 * DAY_MILLIS - 3_600_000, "জামাল", PartyType.CUSTOMER, 4)

    @Test
    fun rowsShowDaysLeftAndFormattedValues() = runTest {
        bin.items.value = listOf(
            entry,
            party,
            DeletedItem.MoveItem("m", NOW, "চাল", "কেজি", MoveDirection.OUT, 2_500),
            DeletedItem.CashItem("c", NOW, CashKind.EXPENSE, 90_000),
        )
        val rows = viewModel().rows()

        assertEquals(listOf(27, 3, 30, 30), rows.map { it.daysLeft })
        assertEquals(listOf("২৭", "৩", "৩০", "৩০"), rows.map { it.daysText })
        assertEquals(listOf(false, true, false, false), rows.map { it.soon })
        assertEquals("৳২০০", rows[0].first)
        assertNull(rows[0].second)
        assertEquals("১২ ডিসে", rows[0].deletedOn)
        assertEquals("৪", rows[1].count)
        assertEquals("২.৫", rows[2].first)
        assertEquals("৳৯০০", rows[3].first)
    }

    @Test
    fun englishDigitsFollowTheSetting() = runTest {
        settings.state.value = AppSettings(language = AppLanguage.ENGLISH)
        bin.items.value = listOf(entry)
        val row = viewModel().rows().single()
        assertEquals("27", row.daysText)
        assertEquals("৳200", row.first)
    }

    @Test
    fun restoreReportsAndUndoDeletesAgain() = runTest {
        bin.items.value = listOf(entry)
        val vm = viewModel()
        vm.restore(entry)
        assertEquals(BinEvent.Restored(entry), vm.events.first())
        assertTrue(vm.rows().isEmpty())

        vm.undoRestore(entry)
        assertEquals(listOf(entry), bin.deleted)
        assertEquals(1, vm.rows().size)
    }

    @Test
    fun refusedStockRestoreStaysInTheBin() = runTest {
        val move = DeletedItem.MoveItem("m", NOW, "চাল", "কেজি", MoveDirection.OUT, 2_500)
        bin.items.value = listOf(move)
        bin.restoreResult = RestoreResult.StockShort
        val vm = viewModel()
        vm.restore(move)
        assertEquals(BinEvent.StockShort, vm.events.first())
        assertEquals(1, vm.rows().size)
    }

    @Test
    fun emptyingPurgesThisShopNowWithPhotos() = runTest {
        bin.items.value = listOf(entry, party)
        val vm = viewModel()
        vm.emptyBin()
        assertEquals(BinEvent.Emptied, vm.events.first())
        assertEquals(Long.MAX_VALUE to "demo", bin.purged)
        assertEquals(listOf("photos/a.jpg"), photos.deleted)
        assertTrue(vm.rows().isEmpty())
        assertFalse(bin.deleted.isNotEmpty())
    }
}
