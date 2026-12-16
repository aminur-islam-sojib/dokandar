package com.dokandar.app

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.dokandar.app.testing.AppTest
import com.dokandar.core.domain.model.AppLanguage
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val isTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

/**
 * M2.1 done-when: a fresh install reaches S03 with no network (the app makes no network calls at all),
 * and switching language changes every visible string.
 */
abstract class OnboardingFlowBase(theme: String) : AppTest(theme) {
    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label))

    @Test
    fun freshInstallReachesKhata() {
        launch()
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("দোকানদার")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("দোকানদার").assertIsDisplayed()
        compose.onNode(
            hasText("বাংলা") and SemanticsMatcher.expectValue(SemanticsProperties.Selected, true),
        ).assertIsDisplayed()
        shot("s01-welcome")

        compose.onNodeWithText("শুরু করি").performClick()
        compose.onNodeWithText("আপনার দোকানের নাম দিন").assertIsDisplayed()
        compose.onNodeWithText("সেভ করে শুরু করি").assertIsNotEnabled()

        field("দোকানের নাম *").performTextInput("সজীব স্টোর")
        field("মোবাইল নম্বর (ঐচ্ছিক)").performTextInput("০১৭১১")
        compose.onNodeWithText("সেভ করে শুরু করি").assertIsEnabled().performClick()
        compose.onNodeWithText("০১ দিয়ে শুরু ১১ সংখ্যার নম্বর দিন।").assertIsDisplayed()
        shot("s02-phone-error")

        field("মোবাইল নম্বর (ঐচ্ছিক)").performTextInput("-০০০০০০")
        compose.onNodeWithText("সেভ করে শুরু করি").performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(isTab).fetchSemanticsNodes().isNotEmpty() }

        compose.onNode(isTab and (hasText("খাতা") or hasAnyDescendant(hasText("খাতা")))).assertIsSelected()
        runBlocking {
            val shop = businesses.active()!!
            assertEquals("সজীব স্টোর", shop.name)
            assertEquals("01711000000", shop.phone)
            assertTrue(settings.settings.first().onboardingDone)
        }
    }

    @Test
    fun choosingEnglishSwitchesEveryLabel() {
        launch()
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("শুরু করি")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("শুরু করি").assertIsDisplayed()
        compose.onNodeWithText("English").performClick()
        compose.waitUntil(5_000) { languages.pending == AppLanguage.ENGLISH }

        applyPendingLanguage()
        compose.onNode(
            hasText("English") and SemanticsMatcher.expectValue(SemanticsProperties.Selected, true),
        ).assertIsDisplayed()

        compose.onNodeWithText("Dokandar").assertIsDisplayed()
        compose.onNodeWithText("Restore from backup").assertIsDisplayed()
        compose.onNodeWithText("শুরু করি").assertDoesNotExist()
        shot("s01-welcome-en")

        compose.onNodeWithText("Get started").performClick()
        compose.onNodeWithText("Name your shop").assertIsDisplayed()
        compose.onNodeWithText("Save and start").assertIsNotEnabled()
        shot("s02-shop-setup-en")

        // And back: the S02 screen survives the switch and turns Bangla again.
        compose.onNodeWithContentDescription("Go back").performClick()
        compose.onNodeWithText("বাংলা").performClick()
        compose.waitUntil(5_000) { languages.pending == AppLanguage.BANGLA }
        applyPendingLanguage()
        compose.onNodeWithText("শুরু করি").assertIsDisplayed()
    }
}

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-xhdpi")
class OnboardingFlowLightTest : OnboardingFlowBase("light")

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-night-xhdpi")
class OnboardingFlowDarkTest : OnboardingFlowBase("dark")
