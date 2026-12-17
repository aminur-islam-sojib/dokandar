package com.dokandar.core.data

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.dokandar.core.domain.model.AppLanguage
import com.dokandar.core.domain.model.AppSettings
import com.dokandar.core.domain.model.BUILT_IN_UNITS
import com.dokandar.core.domain.model.Business
import com.dokandar.core.domain.model.DigitsMode
import com.dokandar.core.domain.model.PinHash
import com.dokandar.core.domain.model.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsAndBusinessTest : DbTest() {
    @Test
    fun freshInstallHasBanglaDefaults() = runTest {
        assertEquals(AppSettings(), settings.settings.first())
        assertEquals(AppLanguage.BANGLA, settings.settings.first().language)
        assertEquals(DigitsMode.FOLLOW_LANGUAGE, settings.settings.first().digits)
    }

    @Test
    fun settingsAreSavedAndRead() = runTest {
        settings.setLanguage(AppLanguage.ENGLISH)
        settings.setDigits(DigitsMode.ENGLISH)
        settings.setTheme(ThemeMode.DARK)
        settings.setOnboardingDone(true)
        settings.dismissTip("khata-swipe")
        settings.dismissTip("cash-opening")
        settings.setAutoBackup(true, "shop@example.com")
        settings.recordBackup(at = 99, ok = true)

        val s = settings.settings.first()
        assertEquals(AppLanguage.ENGLISH, s.language)
        assertEquals(DigitsMode.ENGLISH, s.digits)
        assertEquals(ThemeMode.DARK, s.theme)
        assertTrue(s.onboardingDone)
        assertEquals(setOf("khata-swipe", "cash-opening"), s.dismissedTips)
        assertEquals("shop@example.com", s.driveAccount)
        assertEquals(99L, s.lastBackupAt)
        assertEquals(true, s.lastBackupOk)

        settings.setAutoBackup(false, null)
        assertNull(settings.settings.first().driveAccount)
    }

    @Test
    fun removingThePinAlsoTurnsBiometricsOff() = runTest {
        settings.setPin(PinHash("aGFzaA==", "c2FsdA=="))
        settings.setBiometric(true)
        assertTrue(settings.settings.first().appLockEnabled)
        assertEquals(PinHash("aGFzaA==", "c2FsdA=="), settings.pin())

        settings.setPin(null)
        val s = settings.settings.first()
        assertFalse(s.appLockEnabled)
        assertFalse(s.biometricEnabled)
        assertNull(settings.pin())
    }

    @Test
    fun unknownStoredValueFallsBackToDefault() = runTest {
        settingsStore.edit { it[stringPreferencesKey("theme")] = "SEPIA" }
        assertEquals(ThemeMode.SYSTEM, settings.settings.first().theme)
    }

    @Test
    fun createdShopBecomesActiveWithBuiltInUnits() = runTest {
        // DbTest already inserted SHOP directly; with no active ID, the first shop is active.
        assertEquals(SHOP, businesses.active()?.id)

        val id = businesses.create("  নতুন দোকান ", phone = "01000000000")

        assertEquals(id, settings.settings.first().activeBusinessId)
        assertEquals(Business(id, "নতুন দোকান", phone = "01000000000"), businesses.observeActive().first())
        assertEquals(BUILT_IN_UNITS, stock.observeUnits(id).first().map { it.name })

        settings.setActiveBusiness(SHOP)
        assertEquals(SHOP, businesses.observeActive().first()?.id)
    }

    @Test
    fun shopProfileUpdates() = runTest {
        val id = businesses.create("সজীব স্টোর", phone = null)
        businesses.update(Business(id, "সজীব স্টোর", address = "মিরপুর ১০", paymentNumber = "01000000001"))

        val b = businesses.active()!!
        assertEquals("মিরপুর ১০", b.address)
        assertEquals("01000000001", b.paymentNumber)
    }
}
