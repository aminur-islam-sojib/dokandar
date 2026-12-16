package com.dokandar.app.khata

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dokandar.app.testing.AppTest
import com.dokandar.core.data.seed.DebugSeeder
import com.dokandar.core.designsystem.component.HIDDEN_AMOUNT
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** M3.1 done-when: the Pran demo shows 100 → 300 দেবো exactly as in the report. */
abstract class PartyLedgerTestBase(theme: String) : AppTest(theme) {
    @Inject
    lateinit var seeder: DebugSeeder

    private fun count(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().size

    private fun waitFor(text: String) = compose.waitUntil(10_000) { count(text) > 0 }

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    private fun openDemoParty(name: String) {
        runBlocking {
            seeder.seedDemo()
            settings.setOnboardingDone(true)
        }
        launch()
        waitFor(name)
        compose.onNodeWithText(name).performClick()
        waitFor("তারিখ ও বিবরণ")
    }

    @Test
    fun pranShows100Then300Debo() {
        openDemoParty("প্রাণ")
        compose.onNodeWithText("আমি দেবো").assertIsDisplayed()
        compose.onNodeWithText("সাপ্লায়ার").assertIsDisplayed()

        // Running balance: শুরু দেবো ৳100, then the 15 Dec entry দেবো ৳300, newest first.
        compose.onNodeWithText("দেবো ৳১০০").assertIsDisplayed()
        compose.onNodeWithText("দেবো ৳৩০০").assertIsDisplayed()
        assertTrue("newest first", top("দেবো ৳৩০০") < top("দেবো ৳১০০"))
        compose.onNodeWithText("শুরু · পূর্বের বাকি").assertIsDisplayed()
        compose.onNodeWithText("মাল পেলাম, টাকা দিলাম").assertIsDisplayed()

        // দিলাম ৳1,000 (entry and total); পেলাম ৳1,200 (entry) and ৳1,300 total with the opening.
        assertEquals(2, count("৳১,০০০"))
        assertEquals(1, count("৳১,২০০"))
        assertEquals(1, count("৳১,৩০০"))
        assertTrue(count("৳১০০") >= 1)

        // F09: no তাগাদা when we owe them; no call button without a phone.
        compose.onNode(hasText("তাগাদা") and hasClickAction()).assertIsNotEnabled()
        compose.onNodeWithText("তাগাদা শুধু তখনই, যখন আপনি টাকা পাবেন।").assertIsDisplayed()
        assertEquals(0, count("কল"))
        shot("s06-pran-ledger")

        // The eye on খাতা hides amounts here too (US-16).
        compose.onNodeWithContentDescription("পেছনে যান").performClick()
        waitFor("মোট পাবো")
        compose.onNodeWithContentDescription("টাকার অংক লুকান").performClick()
        compose.onNodeWithText("প্রাণ").performClick()
        waitFor("তারিখ ও বিবরণ")
        assertEquals(0, count("৳৩০০"))
        assertTrue(count(HIDDEN_AMOUNT) >= 4)
    }

    @Test
    fun sadiqOwesUsSoTagadaIsOn() {
        openDemoParty("সাদিক")
        compose.onNodeWithText("আমি পাবো").assertIsDisplayed()
        compose.onNodeWithText("পাবো ৳৫০০").assertIsDisplayed()
        compose.onNodeWithText("পাবো ৳৩০০").assertIsDisplayed()
        compose.onNode(hasText("তাগাদা") and hasClickAction()).assertIsEnabled()
        assertEquals(0, count("তাগাদা শুধু তখনই, যখন আপনি টাকা পাবেন।"))
        // দিলাম total is the ৳500 opening; পেলাম total the ৳200 payment.
        assertEquals(2, count("৳২০০"))
        shot("s06-sadiq-ledger")

        // M3.2: দিলাম opens S07 for this party; a customer's পেলাম card has no "কেনা".
        compose.onNode(hasText("দিলাম") and hasClickAction()).performClick()
        waitFor("কাস্টমার · নতুন লেনদেন")
        compose.onNodeWithText("সাদিক").assertIsDisplayed()
        assertEquals(0, count("পেলাম / কেনা"))
    }
}

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-xhdpi")
class PartyLedgerLightTest : PartyLedgerTestBase("light")

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-night-xhdpi")
class PartyLedgerDarkTest : PartyLedgerTestBase("dark")
