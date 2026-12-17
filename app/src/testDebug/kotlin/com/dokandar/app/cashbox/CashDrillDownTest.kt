package com.dokandar.app.cashbox

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dokandar.app.testing.AppTest
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.model.CashEntry
import com.dokandar.core.domain.model.CashKind
import com.dokandar.core.domain.model.Party
import com.dokandar.core.domain.model.PartyTxn
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.repository.CashRepository
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.feature.cashbox.ui.CASHBOX_IN_HAND_TAG
import com.dokandar.feature.cashbox.ui.CASHBOX_SHEET_TAG
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import javax.inject.Inject
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * M4.3 (F10, F11, F06, US-13): S10 rows open the day's entries; cash entries can be edited and deleted
 * (with আনডু), and deleting a supplier payment asks about the মালিক দিল added for it. Done-when: both
 * choices leave the cash total consistent with the entries that remain.
 */
abstract class CashDrillDownTestBase(theme: String) : AppTest(theme) {
    @Inject
    lateinit var parties: PartyRepository

    @Inject
    lateinit var cash: CashRepository

    private val today get() = Clock.System.todayIn(TimeZone.currentSystemDefault())

    private fun count(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().size

    private fun waitFor(text: String) = compose.waitUntil(10_000) { count(text) > 0 }

    private fun waitGone(text: String) = compose.waitUntil(10_000) { count(text) == 0 }

    private fun waitTag(tag: String, text: String) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasTestTag(tag) and hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun clickWhenEnabled(description: String) {
        val node = hasContentDescription(description) and isEnabled()
        compose.waitUntil(10_000) { compose.onAllNodes(node).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(node).performClick()
    }

    private fun openCashbox() {
        waitFor("ক্যাশবক্স")
        compose.onNode(hasText("ক্যাশবক্স") and hasClickAction()).performClick()
        waitFor("ক্যাশে আছে")
    }

    private fun openRow(label: String) {
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText(label) and hasClickAction()).performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag(CASHBOX_SHEET_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun inSheet(text: String) = hasText(text) and hasAnyAncestor(hasTestTag(CASHBOX_SHEET_TAG))

    private data class Shop(val id: String, val pran: String, val txn: String)

    /** Opening ৳0; প্রাণ was paid ৳1,000 with "হ্যাঁ, মালিক দিল" (as in M4.2's done-when). */
    private fun paidSupplierShop(): Shop = runBlocking {
        val shop = businesses.create("সজীব স্টোর", phone = null)
        settings.setOnboardingDone(true)
        cash.setOpeningCash(shop, 0, today)
        val pran = parties.addParty(shop, Party("", PartyType.SUPPLIER, "প্রাণ", openingDate = today))
        val txn = parties.addTxn(shop, PartyTxn("", pran, gave = 100_000, got = 0, entryDate = today, createdAt = 1))
        cash.coverShortfall(shop, txn, 100_000, today)
        assertEquals(0L, cash.cashInHand(shop, today))
        Shop(shop, pran, txn)
    }

    @Test
    fun deletingTheSupplierPaymentCanDeleteItsOwnerInToo() {
        val shop = paidSupplierShop()
        launch()
        openCashbox()
        waitTag(CASHBOX_IN_HAND_TAG, "৳০")

        openRow("পেমেন্ট দেয়া")
        compose.onNode(inSheet("প্রাণ")).assertExists()
        compose.onNode(
            hasText("পার্টির খাতা থেকে বদলান", substring = true) and hasAnyAncestor(hasTestTag(CASHBOX_SHEET_TAG)),
            useUnmergedTree = true,
        ).assertExists()
        shot("s10-sheet-party")
        compose.onNode(inSheet("প্রাণ")).performClick()

        waitFor("সাপ্লায়ার · লেনদেন এডিট")
        clickWhenEnabled("লেনদেন ডিলিট করুন")
        waitFor("দুটোই ডিলিট করুন")
        compose.onNodeWithText("এই এন্ট্রির জন্য ক্যাশবক্সে “মালিক দিল ৳১,০০০” যোগ হয়েছিল। সেটিও ডিলিট করবেন?")
            .assertExists()
        shot("s07-delete-linked")
        compose.onNodeWithText("দুটোই ডিলিট করুন").performClick()

        waitFor("ক্যাশে আছে")
        waitTag(CASHBOX_IN_HAND_TAG, "৳০")
        runBlocking {
            assertEquals(0, checkNotNull(parties.observeLedger(shop.pran).first()).rows.size)
            assertNull(cash.linkedOwnerIn(shop.txn))
            assertEquals(0, cash.observeEntries(shop.id, today).first().count { it.kind == CashKind.OWNER_IN })
            assertEquals(0L, cash.cashInHand(shop.id, today))
        }
    }

    @Test
    fun deletingTheSupplierPaymentCanKeepItsOwnerIn() {
        val shop = paidSupplierShop()
        launch()
        waitFor("প্রাণ")
        compose.onNodeWithText("প্রাণ").performClick()
        val date = BnFormat.shortDate(today)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(date, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(date, substring = true).performClick()

        waitFor("সাপ্লায়ার · লেনদেন এডিট")
        clickWhenEnabled("লেনদেন ডিলিট করুন")
        waitFor("মালিক দিল রেখে দিন")
        compose.onNodeWithText("মালিক দিল রেখে দিন").performClick()
        waitGone("সাপ্লায়ার · লেনদেন এডিট")

        runBlocking {
            assertEquals(0, checkNotNull(parties.observeLedger(shop.pran).first()).rows.size)
            val ownerIn = cash.observeEntries(shop.id, today).first().single { it.kind == CashKind.OWNER_IN }
            assertEquals(100_000L, ownerIn.amount)
            assertEquals(100_000L, cash.cashInHand(shop.id, today))
        }
        compose.onNode(hasContentDescription("পেছনে যান") and hasClickAction()).performClick()
        openCashbox()
        waitTag(CASHBOX_IN_HAND_TAG, "৳১,০০০")
    }

    @Test
    fun cashEntryOpensFromItsRowAndDeletesWithUndo() {
        val (shop, _, _) = paidSupplierShop()
        runBlocking {
            cash.addEntry(shop, CashEntry("", CashKind.CASH_SALE, 80_000, today, createdAt = 2, note = "সকালের বেচা"))
        }
        launch()
        openCashbox()
        waitTag(CASHBOX_IN_HAND_TAG, "৳৮০০")

        openRow("ক্যাশ বেচা")
        compose.onNode(inSheet("সকালের বেচা")).assertExists()
        shot("s10-sheet-cash")
        compose.onNode(inSheet("সকালের বেচা")).performClick()

        waitFor("ক্যাশ এন্ট্রি এডিট")
        clickWhenEnabled("এন্ট্রি ডিলিট করুন")
        waitFor("এন্ট্রিটি ডিলিট করবেন?")
        compose.onNodeWithText("ডিলিট করুন").performClick()

        waitFor("এন্ট্রি ডিলিট হয়েছে")
        waitTag(CASHBOX_IN_HAND_TAG, "৳০")
        runBlocking { assertEquals(0L, cash.cashInHand(shop, today)) }
        compose.onNodeWithText("আনডু").performClick()
        waitTag(CASHBOX_IN_HAND_TAG, "৳৮০০")
        runBlocking { assertEquals(80_000L, cash.cashInHand(shop, today)) }
    }
}

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-xhdpi")
class CashDrillDownLightTest : CashDrillDownTestBase("light")

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-night-xhdpi")
class CashDrillDownDarkTest : CashDrillDownTestBase("dark")
