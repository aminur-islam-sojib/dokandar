package com.dokandar.feature.khata.party

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.SavedStateHandle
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
import com.dokandar.core.domain.repository.ContactReader
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.core.domain.repository.PhotoStore
import com.dokandar.core.domain.repository.PickedContact
import com.dokandar.core.domain.repository.SettingsRepository
import com.dokandar.core.domain.rules.InputError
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

private class FakeParties : PartyRepository {
    val parties = mutableMapOf<String, Party>()
    val updates = mutableListOf<Party>()
    override fun observeBalances(businessId: String): Flow<List<PartyBalance>> = emptyFlow()
    override fun observeHomeTotals(businessId: String): Flow<HomeTotals> = emptyFlow()
    override fun observeLedger(partyId: String): Flow<PartyLedger?> = flowOf(null)
    override suspend fun getParty(partyId: String): Party? = parties[partyId]
    override suspend fun partiesWithPhone(businessId: String, phone: String): List<Party> =
        parties.values.filter { it.phone == phone }
    override suspend fun addParty(businessId: String, party: Party): String {
        val id = "p${parties.size + 1}"
        parties[id] = party.copy(id = id)
        return id
    }
    override suspend fun updateParty(party: Party) {
        updates += party
        parties[party.id] = party
    }
    override suspend fun deleteParty(partyId: String) = Unit
    override suspend fun restoreParty(partyId: String) = Unit
    override suspend fun getTxn(txnId: String): PartyTxn? = null
    override suspend fun addTxn(businessId: String, txn: PartyTxn): String = error("unused")
    override suspend fun updateTxn(txn: PartyTxn) = Unit
    override suspend fun deleteTxn(txnId: String) = Unit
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

private class FakeContacts : ContactReader {
    var next: PickedContact? = null
    override suspend fun read(uri: String): PickedContact? = next
}

private class FakePhotos : PhotoStore {
    var next: String? = "photos/a.jpg"
    override suspend fun import(uri: String): String? = next
    override fun file(relativePath: String): String = "/files/$relativePath"
    override suspend fun cameraTarget(): String? = "content://test.files/camera/1.jpg"

    override suspend fun delete(relativePath: String) = Unit
}

@OptIn(ExperimentalCoroutinesApi::class)
class PartyFormViewModelTest {
    private val parties = FakeParties()
    private val contacts = FakeContacts()
    private val photos = FakePhotos()

    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    private fun form(partyId: String? = null) = PartyFormViewModel(
        SavedStateHandle(if (partyId == null) emptyMap() else mapOf("partyId" to partyId)),
        parties,
        FakeBusinesses(),
        FakeSettings(),
        contacts,
        photos,
    ) { NOW }

    private fun type(field: androidx.compose.foundation.text.input.TextFieldState, text: String) {
        field.setTextAndPlaceCursorAtEnd(text)
        Snapshot.sendApplyNotifications()
    }

    @Test
    fun newFormIsCustomerWithPaboPresetAndToday() {
        val s = form().state.value
        assertFalse(s.editing)
        assertEquals(PartyType.CUSTOMER, s.type)
        assertEquals(BalanceSide.PABO, s.openingSide)
        assertEquals(TODAY, s.openingDate)
    }

    @Test
    fun typePresetsSideUntilTheOwnerPicksOne() {
        val vm = form()
        vm.setType(PartyType.SUPPLIER)
        assertEquals(BalanceSide.DEBO, vm.state.value.openingSide)
        vm.setOpeningSide(BalanceSide.PABO)
        vm.setType(PartyType.CUSTOMER)
        vm.setType(PartyType.SUPPLIER)
        assertEquals(BalanceSide.PABO, vm.state.value.openingSide)
    }

    @Test
    fun savesCustomerWithOpeningDueAsPabo() = runTest {
        val vm = form()
        type(vm.name, "  সাদিক ")
        type(vm.phone, "+৮৮০ ১৭১১-০০০০০০")
        type(vm.opening, "৫০০")
        vm.setOpeningDate(LocalDate(2026, 12, 14))
        vm.save()
        val id = vm.saved.first()
        val saved = parties.parties.getValue(id)
        assertEquals("সাদিক", saved.name)
        assertEquals("01711000000", saved.phone)
        assertEquals(-50_000L, saved.openingAmount)
        assertEquals(LocalDate(2026, 12, 14), saved.openingDate)
        assertEquals(PartyType.CUSTOMER, saved.type)
    }

    @Test
    fun supplierOpeningIsDeboAndEmptyOpeningIsZero() = runTest {
        val vm = form()
        vm.setType(PartyType.SUPPLIER)
        type(vm.name, "প্রাণ")
        type(vm.opening, "১০০")
        vm.save()
        assertEquals(10_000L, parties.parties.getValue(vm.saved.first()).openingAmount)

        val second = form()
        type(second.name, "করিম")
        second.save()
        val p = parties.parties.getValue(second.saved.first())
        assertEquals(0L, p.openingAmount)
        assertNull(p.phone)
    }

    @Test
    fun badInputBlocksSavingWithTheRightError() {
        val vm = form()
        vm.save()
        assertEquals(InputError.NAME_EMPTY, vm.state.value.nameError)

        type(vm.name, "ক".repeat(61))
        vm.save()
        assertEquals(InputError.NAME_TOO_LONG, vm.state.value.nameError)

        type(vm.name, "রহিম")
        assertNull(vm.state.value.nameError)
        type(vm.phone, "01711")
        vm.save()
        assertTrue(vm.state.value.phoneInvalid)

        type(vm.phone, "")
        assertFalse(vm.state.value.phoneInvalid)
        type(vm.opening, "12.345")
        vm.save()
        assertEquals(InputError.AMOUNT_TOO_MANY_DECIMALS, vm.state.value.openingError)
        type(vm.opening, "200000000")
        vm.save()
        assertEquals(InputError.AMOUNT_TOO_LARGE, vm.state.value.openingError)
        assertTrue(parties.parties.isEmpty())
    }

    @Test
    fun openingDateCannotMoveIntoTheFuture() {
        val vm = form()
        vm.setOpeningDate(LocalDate(2026, 12, 17))
        assertEquals(TODAY, vm.state.value.openingDate)
        vm.setOpeningDate(LocalDate(2025, 1, 1))
        assertEquals(LocalDate(2025, 1, 1), vm.state.value.openingDate)
    }

    @Test
    fun duplicatePhoneWarnsButStillSaves() = runTest {
        parties.parties["old"] = Party("old", PartyType.CUSTOMER, "রহিম", "01711000000", openingDate = TODAY)
        val vm = form()
        type(vm.phone, "০১৭১১ ০০০০০০")
        assertEquals(listOf(DuplicateParty("old", "রহিম")), vm.state.value.duplicates)
        type(vm.phone, "01711 00000")
        assertTrue(vm.state.value.duplicates.isEmpty())
        type(vm.phone, "01711000000")
        type(vm.name, "রহিম ২")
        vm.save()
        assertEquals("01711000000", parties.parties.getValue(vm.saved.first()).phone)
    }

    @Test
    fun pickedContactFillsNameAndNormalisedPhone() = runTest {
        val vm = form()
        contacts.next = PickedContact("রহিম ভাই", "+880 1711-000000")
        vm.onContactPicked("content://x/1")
        assertEquals("রহিম ভাই", vm.name.text.toString())
        assertEquals("01711000000", vm.phone.text.toString())
        // A number that is not a BD mobile stays as picked, for the owner to fix.
        contacts.next = PickedContact(null, "+1 555 0100")
        vm.onContactPicked("content://x/2")
        assertEquals("রহিম ভাই", vm.name.text.toString())
        assertEquals("+1 555 0100", vm.phone.text.toString())
    }

    @Test
    fun unreadableContactOrPhotoGivesANote() = runTest {
        val vm = form()
        contacts.next = null
        vm.onContactPicked("content://x/9")
        assertEquals(PartyFormNote.CONTACT_UNREADABLE, vm.notes.first())
        photos.next = null
        vm.onPhotoPicked("content://media/1")
        assertEquals(PartyFormNote.PHOTO_UNREADABLE, vm.notes.first())
        assertNull(vm.state.value.photoPath)
    }

    @Test
    fun photoIsStoredOnTheParty() = runTest {
        val vm = form()
        vm.onPhotoPicked("content://media/1")
        assertEquals("photos/a.jpg", vm.state.value.photoPath)
        type(vm.name, "সাদিক")
        vm.save()
        assertEquals("photos/a.jpg", parties.parties.getValue(vm.saved.first()).photoPath)
    }

    @Test
    fun editLoadsThePartyAndKeepsItsId() = runTest {
        parties.parties["s"] = Party(
            "s",
            PartyType.CUSTOMER,
            "সাদিক",
            "01711000000",
            openingAmount = -45_050,
            openingDate = LocalDate(2026, 12, 14),
            photoPath = "photos/s.jpg",
        )
        val vm = form("s")
        val s = vm.state.value
        assertTrue(s.editing && s.ready)
        assertEquals("সাদিক", vm.name.text.toString())
        assertEquals("৪৫০.৫০", vm.opening.text.toString())
        assertEquals(BalanceSide.PABO, s.openingSide)
        assertEquals("photos/s.jpg", s.photoPath)
        // Its own number is not a duplicate.
        assertTrue(s.duplicates.isEmpty())

        type(vm.name, "সাদিক মিয়া")
        vm.setOpeningSide(BalanceSide.DEBO)
        vm.save()
        assertEquals("s", vm.saved.first())
        val updated = parties.updates.single()
        assertEquals("সাদিক মিয়া", updated.name)
        assertEquals(45_050L, updated.openingAmount)
        assertEquals(1, parties.parties.size)
    }
}
