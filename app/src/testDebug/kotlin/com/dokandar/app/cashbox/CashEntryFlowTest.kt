package com.dokandar.app.cashbox

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.dokandar.app.testing.AppTest
import com.dokandar.core.designsystem.component.KEYPAD_TAG
import com.dokandar.core.domain.model.CashKind
import com.dokandar.core.domain.model.CashRow
import com.dokandar.core.domain.model.Party
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.repository.CashRepository
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.feature.cashbox.entry.CASH_ENTRY_AFTER_TAG
import com.dokandar.feature.cashbox.ui.CASHBOX_IN_HAND_TAG
import com.dokandar.feature.cashbox.ui.cashRowTag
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

/**
 * M4.2 (F10, F11, US-14, US-15): S11 adds cash entries from S10; S12 appears when a cash-out entry
 * or a supplier দিলাম would leave the drawer below zero. Done-when: with cash ৳0, a ৳1,000 supplier
 * payment shows the dialog; "হ্যাঁ" adds OWNER_IN ৳1,000 and cash stays ৳0.
 */
abstract class CashEntryFlowTestBase(theme: String) : AppTest(theme) {
    @Inject
    lateinit var parties: PartyRepository

    @Inject
    lateinit var cash: CashRepository

    private val today get() = Clock.System.todayIn(TimeZone.currentSystemDefault())

    private fun count(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().size

    private fun waitFor(text: String) = compose.waitUntil(10_000) { count(text) > 0 }

    private fun key(label: String): SemanticsNodeInteraction = compose.onNode(
        (hasText(label) or hasContentDescription(label)) and hasAnyAncestor(hasTestTag(KEYPAD_TAG)),
    )

    private fun keys(vararg labels: String) = labels.forEach { key(it).performClick() }

    /**
     * Waits until the node tagged [tag] reads [text]: Room updates reach the screen a frame or two later.
     * Unmerged, because S10 rows are buttons that merge their amount (M4.3).
     */
    private fun waitTag(tag: String, text: String) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasTestTag(tag) and hasText(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    /** The FAB's label is only in the unmerged tree (as on খাতা). */
    private fun openCashEntry() {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("ক্যাশ এন্ট্রি", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("ক্যাশ এন্ট্রি", useUnmergedTree = true).performClick()
    }

    /** A shop with an empty drawer (opening ৳0 today) and one supplier. */
    private fun emptyDrawerShop(): Pair<String, String> = runBlocking {
        val shop = businesses.create("সজীব স্টোর", phone = null)
        settings.setOnboardingDone(true)
        cash.setOpeningCash(shop, 0, today)
        shop to parties.addParty(shop, Party("", PartyType.SUPPLIER, "প্রাণ", openingDate = today))
    }

    @Test
    fun supplierPaymentWithEmptyDrawerAddsOwnerIn() {
        val (shop, pran) = emptyDrawerShop()
        launch()
        waitFor("প্রাণ")
        compose.onNodeWithText("প্রাণ").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText("দিলাম") and hasClickAction()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText("দিলাম") and hasClickAction()).performClick()
        waitFor("সাপ্লায়ার · নতুন লেনদেন")
        keys("১", "০", "০", "০")
        compose.onNodeWithText("সেভ করুন").performClick()

        waitFor("ক্যাশে টাকা কম")
        compose.onNodeWithText("“হ্যাঁ” দিলে ক্যাশবক্সে “মালিক দিল ৳১,০০০” নিজে থেকেই যোগ হবে।").assertExists()
        compose.onNode(isDialog()).assertExists()
        shot("s12-low-cash")
        compose.onNodeWithText("হ্যাঁ, মালিক দিল").performClick()
        waitFor("লেনদেন সেভ হয়েছে")

        runBlocking {
            val txn = checkNotNull(parties.observeLedger(pran).first()).rows.single().txn
            assertEquals(100_000L, txn.gave)
            val ownerIn = checkNotNull(cash.linkedOwnerIn(txn.id))
            assertEquals(CashKind.OWNER_IN, ownerIn.kind)
            assertEquals(100_000L, ownerIn.amount)
            assertEquals(0L, cash.cashInHand(shop, today))
        }
    }

    @Test
    fun backOnTheLowCashDialogSavesNothing() {
        val (shop, pran) = emptyDrawerShop()
        launch()
        waitFor("প্রাণ")
        compose.onNodeWithText("প্রাণ").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText("দিলাম") and hasClickAction()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText("দিলাম") and hasClickAction()).performClick()
        waitFor("সাপ্লায়ার · নতুন লেনদেন")
        keys("৫", "০", "০")
        compose.onNodeWithText("সেভ করুন").performClick()
        waitFor("ক্যাশে টাকা কম")
        androidx.test.espresso.Espresso.pressBack()
        compose.waitUntil(10_000) { count("ক্যাশে টাকা কম") == 0 }
        compose.onNodeWithText("সাপ্লায়ার · নতুন লেনদেন").assertExists()
        runBlocking {
            assertEquals(0, checkNotNull(parties.observeLedger(pran).first()).rows.size)
            assertEquals(0L, cash.cashInHand(shop, today))
        }
    }

    @Test
    fun cashEntriesFromTheCashbox() {
        val (shop, _) = emptyDrawerShop()
        launch()
        waitFor("প্রাণ")
        compose.onNode(hasText("ক্যাশবক্স") and hasClickAction()).performClick()
        waitFor("ক্যাশে আছে")

        // ক্যাশ বেচা ৳800 (the default type).
        openCashEntry()
        waitFor("কী ধরনের হিসাব?")
        compose.onNode(hasText("ক্যাশ বেচা") and hasClickAction()).assertIsSelected()
        keys("৮", "০", "০")
        waitTag(CASH_ENTRY_AFTER_TAG, "৳৮০০")
        compose.onNodeWithText("নোট (ঐচ্ছিক)").performTextInput("সকালের বেচা")
        shot("s11-cash-sale")
        compose.onNodeWithText("সেভ করুন").performClick()
        waitFor("ক্যাশে আছে")
        waitTag(CASHBOX_IN_HAND_TAG, "৳৮০০")
        waitTag(cashRowTag(CashRow.CASH_SALE), "৳৮০০")

        // খরচ ৳1,000: ৳200 short. "না, তবুও সেভ করুন" leaves the drawer at −৳200.
        openCashEntry()
        waitFor("কী ধরনের হিসাব?")
        compose.onNode(hasText("খরচ") and hasClickAction()).performClick()
        waitFor("ক্যাশবক্স থেকে টাকা যাবে")
        keys("১", "০", "০", "০")
        waitTag(CASH_ENTRY_AFTER_TAG, "−৳২০০")
        shot("s11-expense")
        compose.onNodeWithText("সেভ করুন").performClick()
        waitFor("ক্যাশে টাকা কম")
        compose.onNodeWithText("না, তবুও সেভ করুন").performClick()
        waitFor("ক্যাশে আছে")
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag(CASHBOX_IN_HAND_TAG) and hasText("−৳২০০")).fetchSemanticsNodes().isNotEmpty()
        }
        waitTag(cashRowTag(CashRow.EXPENSE), "৳১,০০০")
        shot("s10-below-zero")

        // মালিক নিল ৳100 with "হ্যাঁ": ৳300 put in, the drawer is back to ৳0.
        openCashEntry()
        waitFor("কী ধরনের হিসাব?")
        compose.onNode(hasText("মালিক নিল") and hasClickAction()).performClick()
        keys("১", "০", "০")
        compose.onNodeWithText("সেভ করুন").performClick()
        waitFor("ক্যাশে টাকা কম")
        compose.onNodeWithText("হ্যাঁ, মালিক দিল").performClick()
        waitFor("ক্যাশে আছে")
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag(CASHBOX_IN_HAND_TAG) and hasText("৳০")).fetchSemanticsNodes().isNotEmpty()
        }
        waitTag(cashRowTag(CashRow.OWNER_IN), "৳৩০০")
        runBlocking {
            assertEquals(0L, cash.cashInHand(shop, today))
            assertEquals(5, cash.observeEntries(shop, today).first().size)
        }
    }
}

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-xhdpi")
class CashEntryFlowLightTest : CashEntryFlowTestBase("light")

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-night-xhdpi")
class CashEntryFlowDarkTest : CashEntryFlowTestBase("dark")
