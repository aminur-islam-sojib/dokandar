package com.dokandar.app.khata

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.dokandar.app.testing.AppTest
import com.dokandar.core.data.seed.DebugSeeder
import com.dokandar.core.designsystem.component.HIDDEN_AMOUNT
import com.dokandar.core.domain.model.Party
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.feature.khata.ui.KHATA_LIST_TAG
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * M2.2 done-when: search and filter return the right parties, the demo totals read
 * পাবো ৳300 and দেবো ৳300, and the 1,000-party stress set scrolls end to end.
 */
abstract class KhataHomeTestBase(theme: String) : AppTest(theme) {
    @Inject
    lateinit var seeder: DebugSeeder

    @Inject
    lateinit var parties: PartyRepository

    private val search get() = compose.onNode(hasSetTextAction())

    /** Room queries finish off the main thread, so the first frame may still be loading. */
    private fun waitFor(text: String) = compose.waitUntil(10_000) { count(text) > 0 }

    private fun count(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().size

    private fun seedDemo(extra: Boolean = false) = runBlocking {
        seeder.seedDemo()
        if (extra) {
            val day = LocalDate(2026, 12, 1)
            parties.addParty(
                DebugSeeder.DEMO_ID,
                Party("", PartyType.CUSTOMER, "রহিম", "01711000000", openingAmount = -120_000, openingDate = day),
            )
            parties.addParty(
                DebugSeeder.DEMO_ID,
                Party("", PartyType.CUSTOMER, "করিম", "01000000004", openingDate = day),
            )
            parties.addParty(
                DebugSeeder.DEMO_ID,
                Party("", PartyType.SUPPLIER, "ACI", "01000000005", openingAmount = 50_000, openingDate = day),
            )
        }
        settings.setOnboardingDone(true)
    }

    @Test
    fun demoTotalsReadPaboAndDebo() {
        seedDemo()
        launch()
        waitFor("প্রাণ")
        compose.onNodeWithText("সজীব স্টোর").assertIsDisplayed()
        compose.onNodeWithText("মোট পাবো").assertIsDisplayed()
        compose.onNodeWithText("মোট দেবো").assertIsDisplayed()
        // Two totals and two rows: প্রাণ দেবো ৳300, সাদিক পাবো ৳300.
        compose.onAllNodesWithText("৳৩০০").assertCountEquals(4)
        compose.onNodeWithText("পাবো").assertIsDisplayed()
        compose.onNodeWithText("দেবো").assertIsDisplayed()
        compose.onNodeWithText("কাস্টমার ১ / সাপ্লায়ার ১").assertIsDisplayed()
        shot("s04-khata-demo")

        // US-16: the eye hides every amount and the choice survives a tab switch.
        compose.onNodeWithContentDescription("টাকার অংক লুকান").performClick()
        compose.onAllNodesWithText(HIDDEN_AMOUNT).assertCountEquals(4)
        compose.onAllNodesWithText("৳৩০০").assertCountEquals(0)
        shot("s04-khata-hidden")
        compose.onNodeWithText("ক্যাশবক্স").performClick()
        compose.onNodeWithText("খাতা").performClick()
        compose.onAllNodesWithText(HIDDEN_AMOUNT).assertCountEquals(4)
        compose.onNodeWithContentDescription("টাকার অংক দেখান").performClick()
        compose.onAllNodesWithText("৳৩০০").assertCountEquals(4)
    }

    @Test
    fun searchAndFilterReturnTheRightParties() {
        seedDemo(extra = true)
        launch()
        waitFor("ACI")
        compose.onNodeWithText("কাস্টমার ৩ / সাপ্লায়ার ২").assertIsDisplayed()

        // Phone search with Bangla digits.
        search.performTextInput("০১৭১১")
        compose.waitUntil(5_000) { count("প্রাণ") == 0 }
        compose.onNodeWithText("রহিম").assertIsDisplayed()
        listOf("প্রাণ", "সাদিক", "করিম", "ACI").forEach { assertTrue(it, count(it) == 0) }
        shot("s04-khata-search")

        // Same number in English digits with +88.
        search.performTextClearance()
        search.performTextInput("+8801711")
        compose.onNodeWithText("রহিম").assertIsDisplayed()
        assertTrue(count("সাদিক") == 0)

        // Name search, partial.
        search.performTextClearance()
        search.performTextInput("সাদ")
        compose.onNodeWithText("সাদিক").assertIsDisplayed()
        assertTrue(count("রহিম") == 0)

        // Nothing matches.
        search.performTextInput("xyz")
        compose.onNodeWithText("এই নামে বা নম্বরে কাউকে পাওয়া যায়নি।").assertIsDisplayed()

        // Chips.
        search.performTextClearance()
        compose.onNodeWithText("সাপ্লায়ার").performClick()
        compose.onNodeWithText("সাপ্লায়ার").assertIsSelected()
        compose.onNodeWithText("প্রাণ").assertIsDisplayed()
        compose.onNodeWithText("ACI").assertIsDisplayed()
        listOf("রহিম", "সাদিক", "করিম").forEach { assertTrue(it, count(it) == 0) }

        compose.onNodeWithText("কাস্টমার").performClick()
        listOf("রহিম", "সাদিক", "করিম").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        assertTrue(count("প্রাণ") == 0)
        compose.onNodeWithText("হিসাব মিটে গেছে").assertIsDisplayed()

        // Sort by highest amount: রহিম ৳1,200 before সাদিক ৳300 before করিম ৳0.
        compose.onNodeWithContentDescription("সাজানোর ধরন বদলান").performClick()
        compose.onNodeWithText("বেশি টাকা আগে").performClick()
        val tops = listOf("রহিম", "সাদিক", "করিম").map {
            compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot.top
        }
        assertTrue("$tops", tops == tops.sorted())
        compose.onNodeWithText("বেশি টাকা আগে").assertIsDisplayed()
        shot("s04-khata-customers-by-amount")
    }

    @Test
    fun stressSetScrollsToTheEnd() {
        runBlocking {
            seeder.seedStress(LocalDate(2026, 12, 16))
            settings.setOnboardingDone(true)
        }
        launch()
        compose.waitUntil(20_000) {
            compose.onAllNodes(hasText("কাস্টমার ", substring = true)).fetchSemanticsNodes().size >
                1
        }
        compose.onNodeWithText("স্ট্রেস টেস্ট স্টোর").assertIsDisplayed()
        val list = compose.onNodeWithTag(KHATA_LIST_TAG)
        val started = System.nanoTime()
        // Header, controls, then 1,000 rows.
        listOf(250, 500, 750, 1_001).forEach { list.performScrollToIndex(it) }
        val millis = (System.nanoTime() - started) / 1_000_000
        println("Scrolled 1,000 parties in $millis ms (JVM, not a phone)")
        shot("s04-khata-stress-end")
    }
}

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-xhdpi")
class KhataHomeLightTest : KhataHomeTestBase("light")

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-night-xhdpi")
class KhataHomeDarkTest : KhataHomeTestBase("dark")
