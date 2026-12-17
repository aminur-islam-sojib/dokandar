package com.dokandar.app.cashbox

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dokandar.app.testing.AppTest
import com.dokandar.core.data.seed.DebugSeeder
import com.dokandar.core.domain.model.CashKind
import com.dokandar.core.domain.model.CashRow
import com.dokandar.core.domain.repository.CashRepository
import com.dokandar.feature.cashbox.ui.CASHBOX_IN_HAND_TAG
import com.dokandar.feature.cashbox.ui.CASHBOX_NEXT_TAG
import com.dokandar.feature.cashbox.ui.CASHBOX_OPENING_TAG
import com.dokandar.feature.cashbox.ui.CASHBOX_PREVIOUS_TAG
import com.dokandar.feature.cashbox.ui.CASHBOX_SALE_TAG
import com.dokandar.feature.cashbox.ui.CASHBOX_TOTAL_IN_TAG
import com.dokandar.feature.cashbox.ui.CASHBOX_TOTAL_OUT_TAG
import com.dokandar.feature.cashbox.ui.cashRowTag
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import javax.inject.Inject
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.todayIn
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * M4.1 (F12, F13, S10): the first visit asks for the drawer count (US-12); the demo day
 * (১৫ ডিসেম্বর) shows cash ৳800, sale ৳800, in ৳1,800, out ৳1,000, with পেমেন্ট দেয়া প্রাণ (US-13).
 */
abstract class CashboxHomeTestBase(theme: String) : AppTest(theme) {
    @Inject
    lateinit var seeder: DebugSeeder

    @Inject
    lateinit var cash: CashRepository

    private fun count(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().size

    private fun waitFor(text: String) = compose.waitUntil(10_000) { count(text) > 0 }

    private fun openCashbox() {
        runBlocking {
            seeder.seedDemo()
            settings.setOnboardingDone(true)
        }
        launch()
        compose.waitUntil(10_000) { count("সাদিক") > 0 }
        compose.onNode(hasText("ক্যাশবক্স") and hasClickAction()).performClick()
        waitFor("আজ ক্যাশবক্সে কত টাকা আছে?")
    }

    @Test
    fun demoDayShowsTheBreakdown() {
        openCashbox()
        shot("s10-opening-prompt")
        compose.onNodeWithText("পরে").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(CASHBOX_OPENING_TAG).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("আজ").assertIsDisplayed()
        compose.onNodeWithTag(CASHBOX_NEXT_TAG).assertIsNotEnabled()

        // The demo day is a fixed date; step back to it one day at a time with ◀.
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        repeat(DEMO_DAY.daysUntil(today)) { compose.onNodeWithTag(CASHBOX_PREVIOUS_TAG).performClick() }
        waitFor("১৫ ডিসেম্বর, মঙ্গলবার")

        compose.onNodeWithTag(CASHBOX_IN_HAND_TAG).assertTextEquals("৳৮০০")
        compose.onNodeWithTag(CASHBOX_SALE_TAG).assertTextEquals("৳৮০০")
        compose.onNodeWithTag(CASHBOX_TOTAL_IN_TAG).assertTextEquals("৳১,৮০০")
        compose.onNodeWithTag(CASHBOX_TOTAL_OUT_TAG).assertTextEquals("৳১,০০০")
        compose.onNodeWithTag(cashRowTag(CashRow.CASH_SALE), useUnmergedTree = true).assertTextEquals("৳৮০০")
        compose.onNodeWithTag(cashRowTag(CashRow.OWNER_IN), useUnmergedTree = true).assertTextEquals("৳১,০০০")
        compose.onNodeWithTag(cashRowTag(CashRow.SUPPLIER_PAYMENT), useUnmergedTree = true).assertTextEquals("৳১,০০০")
        compose.onNodeWithText("পেমেন্ট দেয়া").assertIsDisplayed()
        compose.onNodeWithText("প্রাণ").assertIsDisplayed()
        shot("s10-demo-day")

        // F14: the eye hides every amount.
        compose.onNode(hasClickAction() and hasContentDescription("টাকার অংক লুকান"))
            .performClick()
        compose.onNodeWithTag(CASHBOX_IN_HAND_TAG).assertTextEquals("৳ • • • •")
        shot("s10-hidden")
    }

    @Test
    fun openingCashIsSavedOnce() {
        openCashbox()
        listOf("১", "৫", "০", "০").forEach { compose.onNode(hasText(it) and hasClickAction()).performClick() }
        compose.onNodeWithText("৳১,৫০০").assertIsDisplayed()
        compose.onNodeWithText("সেভ করুন").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(CASHBOX_OPENING_TAG).fetchSemanticsNodes().isEmpty() }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(
                cashRowTag(CashRow.OPENING),
                useUnmergedTree = true,
            ).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(cashRowTag(CashRow.OPENING), useUnmergedTree = true).assertTextEquals("৳১,৫০০")
        compose.onNodeWithText("শুরুর ক্যাশ").assertIsDisplayed()
        shot("s10-today")

        runBlocking {
            val shop = checkNotNull(businesses.active()).id
            val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
            val openings = cash.observeEntries(shop, today).first().filter { it.kind == CashKind.OPENING_CASH }
            assertEquals(listOf(150_000L), openings.map { it.amount })
        }

        // Back on খাতা and again on ক্যাশবক্স: not asked a second time.
        compose.onNode(hasText("খাতা") and hasClickAction()).performClick()
        compose.waitUntil(10_000) { count("সাদিক") > 0 }
        compose.onNode(hasText("ক্যাশবক্স") and hasClickAction()).performClick()
        waitFor("ক্যাশে আছে")
        assertEquals(0, compose.onAllNodesWithTag(CASHBOX_OPENING_TAG).fetchSemanticsNodes().size)
    }

    private companion object {
        val DEMO_DAY = LocalDate(2026, 12, 15)
    }
}

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-xhdpi")
class CashboxHomeLightTest : CashboxHomeTestBase("light")

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-night-xhdpi")
class CashboxHomeDarkTest : CashboxHomeTestBase("dark")
