package com.dokandar.app.stock

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.dokandar.app.testing.AppTest
import com.dokandar.core.domain.model.MoveDirection
import com.dokandar.core.domain.model.StockMove
import com.dokandar.core.domain.repository.StockRepository
import com.dokandar.core.domain.rules.totalStockValue
import com.dokandar.feature.stock.product.PRODUCT_UNIT_SHEET_TAG
import com.dokandar.feature.stock.product.PRODUCT_UNIT_TAG
import com.dokandar.feature.stock.ui.STOCK_TOTAL_TAG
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
 * M5.1 (F15, F17, US-17, US-20): S14 adds products with built-in and custom units and an optional
 * opening stock; S13 lists them. Done-when: the list shows quantity, unit and value, and a correct
 * total stock value.
 */
abstract class StockHomeTestBase(theme: String) : AppTest(theme) {
    @Inject
    lateinit var stock: StockRepository

    private fun count(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().size

    private fun waitFor(text: String) = compose.waitUntil(10_000) { count(text) > 0 }

    private fun waitTag(tag: String, text: String) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasTestTag(tag) and hasText(text), useUnmergedTree = true)
            .fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitRow(vararg texts: String) = compose.waitUntil(10_000) {
        val matcher = texts.map { hasText(it) }.reduce { a, b -> a and b } and hasClickAction()
        compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
    }

    private fun openForm() {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("নতুন প্রোডাক্ট", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("নতুন প্রোডাক্ট", useUnmergedTree = true).performClick()
        waitFor("প্রোডাক্টের নাম *")
        // Saving is enabled once the units are loaded.
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText("সেভ করুন") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** Saving a new product opens its S15 (M5.2); back goes to S13. */
    private fun saveNewProduct(name: String) {
        compose.onNodeWithText("সেভ করুন").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText(name) and isHeading()).fetchSemanticsNodes().isNotEmpty() &&
                count("স্টকে আছে") > 0
        }
        val back = hasContentDescription("পেছনে যান") and hasClickAction()
        compose.waitUntil(10_000) { compose.onAllNodes(back).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(back).performClick()
        waitFor("মোট স্টকের দাম")
    }

    private fun pickUnit(label: String) {
        compose.onNodeWithTag(PRODUCT_UNIT_TAG).performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag(PRODUCT_UNIT_SHEET_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText(label) and hasClickAction() and hasAnyAncestor(hasTestTag(PRODUCT_UNIT_SHEET_TAG)))
            .performClick()
    }

    private fun shop(): String = runBlocking {
        val id = businesses.create("সজীব স্টোর", phone = null)
        settings.setOnboardingDone(true)
        id
    }

    private fun openStock() {
        launch()
        waitFor("স্টক")
        compose.onNode(hasText("স্টক") and hasClickAction()).performClick()
    }

    @Test
    fun productsWithBuiltInAndCustomUnitsAndTheTotal() {
        val shop = shop()
        openStock()
        waitFor("এখনো কোনো প্রোডাক্ট নেই")
        waitTag(STOCK_TOTAL_TAG, "৳০")
        shot("s13-empty")

        // চাউল, 20 বস্তা for ৳1,200 (US-18's example): ৳60 a bag.
        openForm()
        shot("s14-new")
        compose.onNodeWithText("প্রোডাক্টের নাম *").performTextInput("চাউল")
        pickUnit("বস্তা")
        compose.onNodeWithText("শুরুর স্টক").performTextInput("20")
        compose.onNodeWithText("মোট কেনা দাম").performTextInput("১২০০")
        waitFor("প্রতি বস্তা গড়ে ৳৬০ · পরে কেনা বা বেচা যোগ করা যাবে।")
        shot("s14-opening-stock")
        saveNewProduct("চাউল")
        waitRow("চাউল", "২০ বস্তা", "৳১,২০০")
        waitTag(STOCK_TOTAL_TAG, "৳১,২০০")

        // ডিম in a custom unit, হালি: 10 for ৳300.
        openForm()
        compose.onNodeWithText("প্রোডাক্টের নাম *").performTextInput("ডিম")
        compose.onNodeWithTag(PRODUCT_UNIT_TAG).performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag(PRODUCT_UNIT_SHEET_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        shot("s14-unit-sheet")
        compose.onNode(hasText("নতুন ইউনিট") and hasClickAction()).performClick()
        waitFor("ইউনিটের নাম")
        compose.onNodeWithText("ইউনিটের নাম").performTextInput("হালি")
        compose.onNodeWithText("যোগ করুন").performClick()
        compose.waitUntil(10_000) { count("ইউনিটের নাম") == 0 }
        compose.onNodeWithText("শুরুর স্টক").performTextInput("10")
        compose.onNodeWithText("মোট কেনা দাম").performTextInput("300")
        waitFor("প্রতি হালি গড়ে ৳৩০ · পরে কেনা বা বেচা যোগ করা যাবে।")
        saveNewProduct("ডিম")
        waitRow("ডিম", "১০ হালি", "৳৩০০")
        waitTag(STOCK_TOTAL_TAG, "৳১,৫০০")

        // A product with no stock, then 10 bags of rice sold (S16 arrives in M5.2): ৳600 left (R-S2).
        openForm()
        compose.onNodeWithText("প্রোডাক্টের নাম *").performTextInput("চিনি")
        pickUnit("কেজি")
        saveNewProduct("চিনি")
        waitRow("চিনি", "স্টক শেষ")
        runBlocking {
            val rice = stock.observeProducts(shop).first().single { it.product.name == "চাউল" }.product.id
            val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
            stock.addMove(shop, StockMove("", rice, MoveDirection.OUT, 10_000, null, today, 0))
        }
        waitRow("চাউল", "১০ বস্তা", "৳৬০০")
        waitTag(STOCK_TOTAL_TAG, "৳৯০০")
        compose.onNodeWithText("৩টি প্রোডাক্ট · কেনা দামে").assertExists()
        runBlocking {
            assertEquals(90_000L, totalStockValue(stock.observeProducts(shop).first().map { it.state }))
        }
        shot("s13-stock")

        // US-20 search.
        compose.onNodeWithText("প্রোডাক্টের নাম দিয়ে খুঁজুন").performTextInput("ডি")
        compose.waitUntil(10_000) { count("চাউল") == 0 }
        compose.onNode(hasText("ডিম") and hasClickAction()).assertExists()
        waitTag(STOCK_TOTAL_TAG, "৳৯০০")
    }

    @Test
    fun theFormAsksForANameAndUnitAndWarnsAboutADuplicate() {
        val shop = shop()
        runBlocking {
            val kg = stock.observeUnits(shop).first().first { it.name == "কেজি" }.id
            stock.addProduct(shop, "ডাল", kg)
        }
        openStock()
        waitRow("ডাল", "স্টক শেষ")
        openForm()
        compose.onNodeWithText("সেভ করুন").performClick()
        waitFor("প্রোডাক্টের নাম লিখুন")
        compose.onNodeWithText("ইউনিট বাছুন").assertExists()
        compose.onNodeWithText("প্রোডাক্টের নাম *").performTextInput("ডাল")
        pickUnit("কেজি")
        waitFor("এই নাম আর ইউনিটে একটি প্রোডাক্ট আগেই আছে। তবুও সেভ করা যাবে।")
        compose.onNodeWithText("শুরুর স্টক").performTextInput("5")
        compose.onNodeWithText("সেভ করুন").performClick()
        waitFor("মোট কেনা দাম লিখুন")
        shot("s14-errors")
        runBlocking { assertEquals(1, stock.observeProducts(shop).first().size) }
    }

    @Test
    fun theLedgerEditsTheProduct() {
        val shop = shop()
        runBlocking {
            val kg = stock.observeUnits(shop).first().first { it.name == "কেজি" }.id
            stock.addProduct(shop, "ডাল", kg)
        }
        openStock()
        waitRow("ডাল", "স্টক শেষ")
        compose.onNode(hasText("ডাল") and hasClickAction()).performClick()
        waitFor("ইউনিট: কেজি")
        val edit = hasContentDescription("প্রোডাক্ট এডিট করুন") and hasClickAction()
        compose.waitUntil(10_000) { compose.onAllNodes(edit).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(edit).performClick()
        waitFor("প্রোডাক্ট এডিট")
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText("ডাল") and hasText("প্রোডাক্টের নাম *")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("শুরুর স্টক").assertDoesNotExist()
        compose.onNodeWithText("প্রোডাক্টের নাম *").performTextInput(" বুট")
        compose.onNodeWithText("সেভ করুন").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText("ডাল বুট") and isHeading()).fetchSemanticsNodes().isNotEmpty()
        }
        val back = hasContentDescription("পেছনে যান") and hasClickAction()
        compose.waitUntil(10_000) { compose.onAllNodes(back).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(back).performClick()
        waitRow("ডাল বুট", "স্টক শেষ")
    }
}

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-xhdpi")
class StockHomeLightTest : StockHomeTestBase("light")

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-night-xhdpi")
class StockHomeDarkTest : StockHomeTestBase("dark")
