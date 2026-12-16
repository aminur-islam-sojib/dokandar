package com.dokandar.app.khata

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dokandar.app.testing.AppTest
import com.dokandar.core.data.seed.DebugSeeder
import com.dokandar.core.designsystem.component.UNDO_MILLIS
import com.dokandar.core.domain.model.HomeTotals
import com.dokandar.core.domain.repository.CashRepository
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.core.domain.repository.StockRepository
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * M3.4 (F06): an entry opened from S06 is deleted in S07 and comes back with আনডু (US-08); its
 * "এডিট করা" tag shows the earlier values (R-D3); a deleted party leaves every total and comes back
 * from S20 (US-09, US-27). Demo data: সাদিক পাবো ৳300 (opening ৳500, পেলাম ৳200 on ১৬ ডিসে),
 * প্রাণ দেবো ৳300.
 */
abstract class DeleteAndRestoreTestBase(theme: String) : AppTest(theme) {
    @Inject
    lateinit var seeder: DebugSeeder

    @Inject
    lateinit var parties: PartyRepository

    @Inject
    lateinit var stock: StockRepository

    @Inject
    lateinit var cash: CashRepository

    private fun count(text: String, substring: Boolean = false) =
        compose.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().size

    private fun waitFor(text: String, substring: Boolean = false) =
        compose.waitUntil(10_000) { count(text, substring) > 0 }

    private fun waitGone(text: String) = compose.waitUntil(10_000) { count(text) == 0 }

    /** S07's delete icon stays disabled until the entry has loaded from Room. */
    private fun clickDeleteOnceLoaded() {
        val delete = hasContentDescription("লেনদেন ডিলিট করুন") and isEnabled()
        compose.waitUntil(10_000) { compose.onAllNodes(delete).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(delete).performClick()
    }

    private fun seed() = runBlocking {
        seeder.seedDemo()
        settings.setOnboardingDone(true)
    }

    private fun totals() = runBlocking { parties.observeHomeTotals(checkNotNull(businesses.active()).id).first() }

    private fun openSadiq() {
        launch()
        waitFor("সাদিক")
        compose.onNodeWithText("সাদিক").performClick()
        waitFor("তারিখ ও বিবরণ")
    }

    private fun deleteSadiqFromLedger() {
        openSadiq()
        compose.onNodeWithContentDescription("আরও অপশন").performClick()
        compose.onNodeWithText("ডিলিট").performClick()
        waitFor("সাদিক ডিলিট করবেন?")
    }

    @Test
    fun deletingAnEntryOffersUndoThatBringsItBack() {
        seed()
        openSadiq()
        // US-08: tapping the entry opens it in S07 for editing.
        compose.onNodeWithText("১৬ ডিসে", substring = true).performClick()
        waitFor("কাস্টমার · লেনদেন এডিট")
        clickDeleteOnceLoaded()
        waitFor("লেনদেনটি ডিলিট করবেন?")
        shot("s07-delete-confirm")
        compose.onNodeWithText("ডিলিট করুন").performClick()

        // Back on S06: the entry is gone from the balance, with আনডু.
        waitFor("লেনদেন ডিলিট হয়েছে")
        waitFor("৳৫০০")
        assertEquals(HomeTotals(totalPabo = 50_000, totalDebo = 30_000), totals())
        shot("s06-undo")
        compose.onNodeWithText("আনডু").performClick()
        waitGone("লেনদেন ডিলিট হয়েছে")
        compose.waitUntil(10_000) { totals() == HomeTotals(totalPabo = 30_000, totalDebo = 30_000) }
        waitFor("১৬ ডিসে", substring = true)
    }

    @Test
    fun undoDisappearsAfterFiveSeconds() {
        seed()
        openSadiq()
        compose.onNodeWithText("১৬ ডিসে", substring = true).performClick()
        waitFor("কাস্টমার · লেনদেন এডিট")
        clickDeleteOnceLoaded()
        waitFor("লেনদেনটি ডিলিট করবেন?")
        compose.onNodeWithText("ডিলিট করুন").performClick()
        waitFor("আনডু")
        compose.mainClock.advanceTimeBy(UNDO_MILLIS + 1_000)
        waitGone("আনডু")
        // Too late for আনডু: the entry stays in the bin.
        assertEquals(HomeTotals(totalPabo = 50_000, totalDebo = 30_000), totals())
    }

    @Test
    fun editedTagShowsEarlierValues() {
        seed()
        runBlocking {
            val ledger = checkNotNull(parties.observeLedger("demo-pran").first())
            val txn = ledger.rows.single().txn
            parties.updateTxn(txn.copy(gave = 110_000, note = "হিসাব ঠিক করলাম"))
        }
        launch()
        waitFor("প্রাণ")
        compose.onNodeWithText("প্রাণ").performClick()
        waitFor("এডিট করা")
        compose.onNode(hasText("এডিট করা") and hasClickAction()).performClick()
        waitFor("এডিটের ইতিহাস")
        compose.onNodeWithText("দিলাম ৳১,১০০ · পেলাম ৳১,২০০").assertIsDisplayed()
        compose.onNodeWithText("দিলাম ৳১,০০০ · পেলাম ৳১,২০০").assertIsDisplayed()
        compose.onNodeWithText("মাল পেলাম, টাকা দিলাম").assertIsDisplayed()
        shot("s06-history")
        compose.onNodeWithText("ঠিক আছে").performClick()
        waitGone("এডিটের ইতিহাস")
    }

    @Test
    fun deletedPartyLeavesTotalsAndComesBackFromTheBin() {
        seed()
        deleteSadiqFromLedger()
        // US-09: the confirmation names the balance that is still open.
        compose.onNodeWithText("আমি পাবো ৳৩০০", substring = true).assertIsDisplayed()
        shot("s06-delete-party")
        compose.onNodeWithText("ডিলিট করুন").performClick()

        waitFor("সাদিক ডিলিট হয়েছে")
        assertEquals(HomeTotals(totalPabo = 0, totalDebo = 30_000), totals())
        compose.mainClock.advanceTimeBy(UNDO_MILLIS + 1_000)
        waitGone("সাদিক ডিলিট হয়েছে")

        compose.onNode(hasText("মেন্যু") and hasClickAction()).performClick()
        waitFor("রিসাইকেল বিন")
        compose.onNodeWithText("রিসাইকেল বিন").performClick()
        waitFor("সাদিক (কাস্টমার)")
        compose.onNodeWithText("পার্টি ও ১টি লেনদেন", substring = true).assertIsDisplayed()
        compose.onNodeWithText("আর ৩০ দিন").assertIsDisplayed()
        compose.onNode(hasContentDescription("সাদিক (কাস্টমার) ফিরিয়ে আনুন")).performClick()

        waitFor("সাদিক ফিরিয়ে আনা হয়েছে")
        waitFor("রিসাইকেল বিন খালি")
        // US-27: restoring the party restores its entry, so every total is back.
        assertEquals(HomeTotals(totalPabo = 30_000, totalDebo = 30_000), totals())
    }

    @Test
    fun deletedPartyUndoOnKhataHome() {
        seed()
        deleteSadiqFromLedger()
        compose.onNodeWithText("ডিলিট করুন").performClick()
        waitFor("সাদিক ডিলিট হয়েছে")
        shot("s03-party-undo")
        compose.onNodeWithText("আনডু").performClick()
        compose.waitUntil(10_000) { totals() == HomeTotals(totalPabo = 30_000, totalDebo = 30_000) }
        waitFor("সাদিক")
    }

    @Test
    fun binListsEveryKindAndEmptiesForGood() {
        seed()
        val shop = runBlocking { checkNotNull(businesses.active()).id }
        runBlocking {
            val rice = stock.observeProducts(shop).first().single().product.id
            stock.deleteProduct(rice)
            val sadiqEntry = checkNotNull(parties.observeLedger("demo-sadiq").first()).rows.single().txn.id
            parties.deleteTxn(sadiqEntry)
            parties.deleteParty("demo-pran")
        }
        launch()
        waitFor("মেন্যু")
        compose.onNode(hasText("মেন্যু") and hasClickAction()).performClick()
        shot("s17-menu")
        compose.onNodeWithText("রিসাইকেল বিন").performClick()
        waitFor("প্রাণ (সাপ্লায়ার)")
        compose.onNodeWithText("সাদিক · পেলাম ৳২০০").assertIsDisplayed()
        compose.onNodeWithText("মিনিকেট চাল").assertIsDisplayed()
        shot("s20-recycle-bin")

        compose.onNodeWithText("সব স্থায়ীভাবে মুছে ফেলুন").performClick()
        waitFor("সব স্থায়ীভাবে মুছে ফেলবেন?")
        compose.onNodeWithText("মুছে ফেলুন").performClick()
        waitFor("রিসাইকেল বিন খালি")
        shot("s20-empty")
        runBlocking {
            assertNull(parties.getParty("demo-pran"))
            assertEquals(0, stock.observeProducts(shop).first().size)
            assertNotNull(parties.getParty("demo-sadiq"))
        }
    }
}

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-xhdpi")
class DeleteAndRestoreLightTest : DeleteAndRestoreTestBase("light")

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-night-xhdpi")
class DeleteAndRestoreDarkTest : DeleteAndRestoreTestBase("dark")
