package com.dokandar.feature.settings.onboarding

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.dokandar.core.domain.model.AppLanguage
import com.dokandar.core.domain.model.AppSettings
import com.dokandar.core.domain.model.Business
import com.dokandar.core.domain.model.DigitsMode
import com.dokandar.core.domain.model.PinHash
import com.dokandar.core.domain.model.ThemeMode
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.LanguageController
import com.dokandar.core.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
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

private class FakeSettings : SettingsRepository {
    val state = MutableStateFlow(AppSettings())
    override val settings: Flow<AppSettings> = state

    override suspend fun setLanguage(language: AppLanguage) = state.update { it.copy(language = language) }
    override suspend fun setDigits(digits: DigitsMode) = state.update { it.copy(digits = digits) }
    override suspend fun setTheme(theme: ThemeMode) = state.update { it.copy(theme = theme) }
    override suspend fun setActiveBusiness(businessId: String) = state.update { it.copy(activeBusinessId = businessId) }
    override suspend fun setOnboardingDone(done: Boolean) = state.update { it.copy(onboardingDone = done) }
    override suspend fun dismissTip(tipId: String) = Unit
    override suspend fun setAutoBackup(enabled: Boolean, driveAccount: String?) = Unit
    override suspend fun recordBackup(at: Long, ok: Boolean) = Unit
    override suspend fun setBiometric(enabled: Boolean) = Unit
    override suspend fun setPin(pin: PinHash?) = Unit
    override suspend fun pin(): PinHash? = null
}

private class FakeBusinesses : BusinessRepository {
    val shops = mutableListOf<Business>()
    override fun observeActive(): Flow<Business?> = MutableStateFlow(shops.firstOrNull())
    override suspend fun active(): Business? = shops.firstOrNull()
    override suspend fun create(name: String, phone: String?, id: String?): String =
        (id ?: "shop-${shops.size + 1}").also { shops += Business(it, name, phone) }
    override suspend fun update(business: Business) {
        shops.replaceAll { if (it.id == business.id) business else it }
    }
}

private class FakeLanguages : LanguageController {
    var language = AppLanguage.BANGLA
    override fun current() = language
    override fun apply(language: AppLanguage) {
        this.language = language
    }
    override fun applyDefaultIfUnset() = Unit
}

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {
    private val settings = FakeSettings()
    private val businesses = FakeBusinesses()

    @Before
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun reset() = Dispatchers.resetMain()

    @Test
    fun welcomeStartsInBanglaAndSwitchingAppliesAndSaves() = runTest {
        val languages = FakeLanguages()
        val vm = WelcomeViewModel(languages, settings)
        assertEquals(AppLanguage.BANGLA, vm.language.value)

        vm.selectLanguage(AppLanguage.ENGLISH)

        assertEquals(AppLanguage.ENGLISH, vm.language.value)
        assertEquals(AppLanguage.ENGLISH, languages.language)
        assertEquals(AppLanguage.ENGLISH, settings.state.value.language)
    }

    @Test
    fun blankNameSavesNothing() = runTest {
        val vm = ShopSetupViewModel(businesses, settings)
        vm.name.setTextAndPlaceCursorAtEnd("   ")
        vm.save()
        assertTrue(businesses.shops.isEmpty())
        assertFalse(settings.state.value.onboardingDone)
    }

    @Test
    fun badPhoneShowsErrorUntilEdited() = runTest {
        val vm = ShopSetupViewModel(businesses, settings)
        vm.name.setTextAndPlaceCursorAtEnd("সজীব স্টোর")
        vm.phone.setTextAndPlaceCursorAtEnd("০১৭১১")

        vm.save()
        assertTrue(vm.state.value.phoneInvalid)
        assertTrue(businesses.shops.isEmpty())

        vm.phone.setTextAndPlaceCursorAtEnd("০১৭১১০০০০০০")
        kotlinx.coroutines.yield()
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        assertFalse(vm.state.value.phoneInvalid)
    }

    @Test
    fun savingCreatesTheShopAndFinishesOnboarding() = runTest {
        val vm = ShopSetupViewModel(businesses, settings)
        vm.name.setTextAndPlaceCursorAtEnd("  সজীব স্টোর ")
        vm.phone.setTextAndPlaceCursorAtEnd("০১৭১১-০০০০০০")

        vm.save()

        assertEquals(listOf(Business("shop-1", "সজীব স্টোর", "01711000000")), businesses.shops)
        assertTrue(settings.state.value.onboardingDone)
        assertEquals(Unit, vm.saved.first())
    }

    @Test
    fun anUnfinishedEarlierSetupIsRenamedNotDuplicated() = runTest {
        businesses.create("পুরনো নাম", null)
        val vm = ShopSetupViewModel(businesses, settings)
        vm.name.setTextAndPlaceCursorAtEnd("নতুন নাম")

        vm.save()

        assertEquals(1, businesses.shops.size)
        assertEquals("নতুন নাম", businesses.shops.single().name)
        assertNull(businesses.shops.single().phone)
    }
}
