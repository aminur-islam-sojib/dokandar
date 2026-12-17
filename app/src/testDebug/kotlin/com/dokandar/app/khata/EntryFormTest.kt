package com.dokandar.app.khata

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.dokandar.app.testing.AppTest
import com.dokandar.core.data.seed.DebugSeeder
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.feature.khata.entry.ENTRY_KEYPAD_TAG
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import javax.inject.Inject
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** M3.2 done-when: on S07, typing 120×5 on the keypad saves ৳600 and S06 shows it. */
abstract class EntryFormTestBase(theme: String) : AppTest(theme) {
    @Inject
    lateinit var seeder: DebugSeeder

    @Inject
    lateinit var parties: PartyRepository

    private fun count(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().size

    private fun waitFor(text: String) = compose.waitUntil(10_000) { count(text) > 0 }

    private fun key(label: String): SemanticsNodeInteraction = compose.onNode(
        (hasText(label) or hasContentDescription(label)) and hasAnyAncestor(hasTestTag(ENTRY_KEYPAD_TAG)),
    )

    private fun keys(vararg labels: String) = labels.forEach { key(it).performClick() }

    private fun openPran() {
        runBlocking {
            seeder.seedDemo()
            settings.setOnboardingDone(true)
        }
        launch()
        waitFor("প্রাণ")
        compose.onNodeWithText("প্রাণ").performClick()
        waitFor("তারিখ ও বিবরণ")
    }

    @Test
    fun oneTwentyTimesFiveSavesSixHundred() {
        openPran()
        compose.onNode(hasText("দিলাম") and hasClickAction()).performClick()
        waitFor("সাপ্লায়ার · নতুন লেনদেন")

        // Opens on দিলাম, with the keypad up; the supplier's পেলাম card reads "পেলাম / কেনা".
        compose.onNode(hasText("দিলাম") and hasClickAction()).assertIsSelected()
        compose.onNodeWithText("পেলাম / কেনা").assertIsDisplayed()
        compose.onNodeWithText("আগে দেবো ৳৩০০").assertIsDisplayed()

        keys("১", "২", "০", "গুণ", "৫")
        compose.onNodeWithText("১২০ × ৫").assertIsDisplayed()
        compose.onNodeWithText("৳৬০০").assertIsDisplayed()
        compose.onNodeWithText("এখন পাবো ৳৩০০").assertIsDisplayed()
        compose.onNodeWithText("আজ, " + BnFormat.shortDate(Clock.System.todayIn(TimeZone.currentSystemDefault())))
            .assertIsDisplayed()
        shot("s07-entry-120x5")
        compose.onNodeWithText("বিবরণ (ঐচ্ছিক)").performTextInput("নগদ দিলাম")

        compose.onNodeWithText("সেভ করুন").performClick()
        // S08 receipt (M3.3), then back to S06 with the new line.
        waitFor("লেনদেন সেভ হয়েছে")
        compose.onNodeWithText("খাতায় ফিরে যান").performClick()
        waitFor("তারিখ ও বিবরণ")
        compose.onNodeWithText("নগদ দিলাম").assertIsDisplayed()
        compose.onNodeWithText("আমি পাবো").assertIsDisplayed()

        val saved = runBlocking {
            val shop = checkNotNull(businesses.active())
            val pran = parties.observeBalances(shop.id).first().single { it.name == "প্রাণ" }
            checkNotNull(parties.observeLedger(pran.id).first()).rows.last().txn
        }
        assertEquals(60_000, saved.gave)
        assertEquals(0, saved.got)
        assertEquals("নগদ দিলাম", saved.note)
    }

    @Test
    fun gotOpensOnTheGotCardAndRefusesNothingTyped() {
        openPran()
        compose.onNode(hasText("পেলাম") and hasClickAction()).performClick()
        waitFor("সাপ্লায়ার · নতুন লেনদেন")
        compose.onNode(hasText("পেলাম / কেনা") and hasClickAction()).assertIsSelected()

        compose.onNodeWithText("সেভ করুন").performClick()
        waitFor("দিলাম বা পেলাম, অন্তত একটিতে টাকা লিখুন।")

        // ৳300 owed + ৳300 bought settles nothing: দেবো ৳600. Then ÷0 is refused at once.
        keys("৩", "০০")
        compose.onNodeWithText("এখন দেবো ৳৬০০").assertIsDisplayed()
        assertEquals(0, count("দিলাম বা পেলাম, অন্তত একটিতে টাকা লিখুন।"))
        keys("ভাগ", "০")
        waitFor("শূন্য দিয়ে ভাগ করা যায় না।")
        keys("মুছুন", "মুছুন", "বিয়োগ", "৩", "০", "০")
        compose.onNodeWithText("এখন দেবো ৳৩০০").assertIsDisplayed()

        // Moving to দিলাম and typing the same amount settles the account.
        compose.onNode(hasText("দিলাম") and hasClickAction()).performClick()
        keys("৩", "০", "০")
        compose.onNodeWithText("এখন হিসাব মিটে গেছে").assertIsDisplayed()
        shot("s07-entry-settled")
    }
}

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-xhdpi")
class EntryFormLightTest : EntryFormTestBase("light")

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-night-xhdpi")
class EntryFormDarkTest : EntryFormTestBase("dark")
