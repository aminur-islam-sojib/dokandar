package com.dokandar.app.stock

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.dokandar.app.testing.AppTest
import com.dokandar.core.data.seed.DebugSeeder
import com.dokandar.core.domain.repository.StockRepository
import com.dokandar.feature.stock.ledger.LEDGER_BUY_TAG
import com.dokandar.feature.stock.ledger.LEDGER_QTY_TAG
import com.dokandar.feature.stock.ledger.LEDGER_SELL_TAG
import com.dokandar.feature.stock.ledger.LEDGER_VALUE_TAG
import com.dokandar.feature.stock.ui.STOCK_TOTAL_TAG
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * M5.2 (F16, F17, US-18, US-19, US-20, R-S4, R-S6): S15 and S16 on the demo rice (20 বস্তা for ৳1,200
 * on 15 Dec, 10 sold on 16 Dec). Done-when: the rice shows 10 বস্তা, ৳600; selling 11 is blocked;
 * an edit that breaks a later sale is refused.
 */
abstract class ProductLedgerTestBase(theme: String) : AppTest(theme) {
    @Inject
    lateinit var seeder: DebugSeeder

    @Inject
    lateinit var stock: StockRepository

    private fun count(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().size

    private fun waitFor(text: String) = compose.waitUntil(10_000) { count(text) > 0 }

    private fun waitTag(tag: String, text: String) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasTestTag(tag) and hasText(text), useUnmergedTree = true)
            .fetchSemanticsNodes().isNotEmpty()
    }

    private fun click(text: String, substring: Boolean = false) {
        val node = hasText(text, substring = substring) and hasClickAction()
        compose.waitUntil(10_000) { compose.onAllNodes(node).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(node).performClick()
    }

    private fun clickIcon(description: String) {
        val node = hasContentDescription(description) and isEnabled()
        compose.waitUntil(10_000) { compose.onAllNodes(node).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(node).performClick()
    }

    private fun saveEnabled(enabled: Boolean) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasText("সেভ করুন") and if (enabled) isEnabled() else isNotEnabled())
            .fetchSemanticsNodes().isNotEmpty()
    }

    private fun openRice(): String {
        val shop = runBlocking {
            seeder.seedDemo()
            settings.setOnboardingDone(true)
            checkNotNull(businesses.active()).id
        }
        launch()
        waitFor("স্টক")
        click("স্টক")
        click("মিনিকেট চাল")
        waitFor("ইউনিট: বস্তা")
        return shop
    }

    @Test
    fun riceDemoSellingElevenIsBlocked() {
        openRice()
        waitTag(LEDGER_QTY_TAG, "১০ বস্তা")
        waitTag(LEDGER_VALUE_TAG, "৳৬০০")
        compose.onNodeWithText("গড় কেনা দাম ৳৬০ / বস্তা · মোট কেনা ২০ · মোট বেচা ১০").assertExists()
        compose.onNode(hasText("কেনা · মোট ৳১,২০০") and hasClickAction()).assertExists()
        shot("s15-rice")

        compose.onNode(hasTestTag(LEDGER_SELL_TAG)).performClick()
        waitFor("স্টকে আছে ১০ বস্তা")
        compose.onNodeWithText("পরিমাণ *").performTextInput("11")
        compose.waitUntil(10_000) { count("স্টকে আছে ১০ বস্তা") >= 2 } // subtitle and the error
        saveEnabled(false)
        shot("s16-sell-eleven")

        compose.onNodeWithText("পরিমাণ *").performTextReplacement("5")
        waitFor("৫ বস্তা · ৳৩০০")
        saveEnabled(true)
        compose.onNodeWithText("সেভ করুন").performClick()
        waitTag(LEDGER_QTY_TAG, "৫ বস্তা")
        waitTag(LEDGER_VALUE_TAG, "৳৩০০")
    }

    @Test
    fun anEditThatBreaksALaterSaleIsRefused() {
        val shop = openRice()
        click("কেনা · মোট ৳১,২০০")
        waitFor("পরিমাণ *")
        saveEnabled(true)
        compose.onNodeWithText("পরিমাণ *").performTextReplacement("8")
        waitFor("এই বদলে ১৬ ডিসে তারিখের বেচার সময় স্টকে থাকবে মাত্র ৮ বস্তা, তাই সেভ করা যাবে না।")
        saveEnabled(false)
        shot("s16-edit-refused")

        // Deleting that purchase is refused too (R-S4).
        clickIcon("এন্ট্রি ডিলিট করুন")
        click("ডিলিট করুন")
        waitFor("ডিলিট করা যাবে না")
        click("ঠিক আছে")
        runBlocking {
            val rice = stock.observeProducts(shop).first().single { it.product.name == "মিনিকেট চাল" }
            assertEquals(10_000L, rice.state.qtyMilli)
            assertEquals(60_000L, rice.state.valuePaisa)
        }
    }

    @Test
    fun buyDeleteAndUndoRecomputeTheStock() {
        val shop = openRice()
        // কেনা 10 for ৳800: ৳600 + ৳800 = ৳1,400 for 20 bags (R-S1).
        compose.onNode(hasTestTag(LEDGER_BUY_TAG)).performClick()
        waitFor("পরিমাণ *")
        compose.onNodeWithText("পরিমাণ *").performTextInput("10")
        compose.onNodeWithText("মোট কেনা দাম *").performTextInput("৮০০")
        waitFor("প্রতি বস্তা ৳৮০ · স্টকের দাম হবে ৳১,৪০০")
        compose.onNodeWithText("নোট (ঐচ্ছিক)").performTextInput("প্রাণ থেকে এল")
        shot("s16-buy")
        compose.onNodeWithText("সেভ করুন").performClick()
        waitTag(LEDGER_QTY_TAG, "২০ বস্তা")
        waitTag(LEDGER_VALUE_TAG, "৳১,৪০০")

        // Delete the old sale: 30 bags, ৳2,000; আনডু brings it back.
        click("১৬ ডিসে ·", substring = true)
        waitFor("পরিমাণ *")
        clickIcon("এন্ট্রি ডিলিট করুন")
        click("ডিলিট করুন")
        waitFor("এন্ট্রি ডিলিট হয়েছে")
        waitTag(LEDGER_QTY_TAG, "৩০ বস্তা")
        waitTag(LEDGER_VALUE_TAG, "৳২,০০০")
        click("আনডু")
        waitTag(LEDGER_QTY_TAG, "২০ বস্তা")
        waitTag(LEDGER_VALUE_TAG, "৳১,৪০০")

        // S13 total matches the replay.
        clickIcon("পেছনে যান")
        waitTag(STOCK_TOTAL_TAG, "৳১,৪০০")
        runBlocking {
            assertEquals(140_000L, stock.observeProducts(shop).first().sumOf { it.state.valuePaisa })
        }
    }
}

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-xhdpi")
class ProductLedgerLightTest : ProductLedgerTestBase("light")

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-night-xhdpi")
class ProductLedgerDarkTest : ProductLedgerTestBase("dark")
