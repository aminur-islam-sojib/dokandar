package com.dokandar.app.khata

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.dokandar.app.testing.AppTest
import com.dokandar.core.data.seed.DebugSeeder
import com.dokandar.core.domain.repository.PartyRepository
import com.dokandar.feature.khata.entry.ENTRY_KEYPAD_TAG
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A made-up number in the unallocated 0100 range. */
private const val PHONE = "01000000000"

/**
 * M3.3: S07 save opens the S08 receipt; WhatsApp, SMS and অন্যান্য hand over the right intents
 * (US-06); S06 তাগাদা sends the reminder (US-11). Robolectric refuses any intent no installed
 * activity takes, so each test installs only the apps it means to have.
 */
abstract class ReceiptAndTagadaTestBase(theme: String) : AppTest(theme) {
    @Inject
    lateinit var seeder: DebugSeeder

    @Inject
    lateinit var parties: PartyRepository

    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    private fun count(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().size

    private fun waitFor(text: String) = compose.waitUntil(10_000) { count(text) > 0 }

    @Before
    fun refuseUnknownIntents() {
        shadowOf(app).checkActivities(true)
        // FileProvider caches paths per authority in a static map, but Robolectric gives each test
        // a new cacheDir: drop what an earlier test cached.
        val cache = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
        (cache.get(null) as MutableMap<*, *>).clear()
    }

    /** Robolectric resolves with MATCH_DEFAULT_ONLY, so every filter carries CATEGORY_DEFAULT. */
    private fun install(pkg: String, filter: IntentFilter) {
        filter.addCategory(Intent.CATEGORY_DEFAULT)
        val component = ComponentName(pkg, "$pkg.Main")
        shadowOf(app.packageManager).apply {
            addActivityIfNotPresent(component)
            addIntentFilterForActivity(component, filter)
        }
    }

    private fun installShareSheet() = install("android", IntentFilter(Intent.ACTION_CHOOSER))

    private fun installSms() = install("com.sms", IntentFilter(Intent.ACTION_SENDTO).apply { addDataScheme("smsto") })

    private fun installWhatsApp() = install(
        "com.whatsapp",
        IntentFilter(Intent.ACTION_VIEW).apply {
            addDataScheme("https")
            addDataAuthority("wa.me", null)
        },
    )

    private fun started(): Intent = checkNotNull(shadowOf(app).nextStartedActivity) { "No activity was started" }

    private fun seed(partyPhone: String?, paymentNumber: String? = null) = runBlocking {
        seeder.seedDemo()
        settings.setOnboardingDone(true)
        if (partyPhone != null) {
            listOf("demo-pran", "demo-sadiq").forEach { id ->
                parties.updateParty(checkNotNull(parties.getParty(id)).copy(phone = partyPhone))
            }
        }
        val shop = checkNotNull(businesses.active())
        businesses.update(shop.copy(phone = PHONE, paymentNumber = paymentNumber))
    }

    private fun key(label: String) = compose.onNode(
        (hasText(label) or hasContentDescription(label)) and hasAnyAncestor(hasTestTag(ENTRY_KEYPAD_TAG)),
    )

    /** S06 প্রাণ → দিলাম ১২০ × ৫ → সেভ → S08. */
    private fun saveSixHundredToPran() {
        launch()
        waitFor("প্রাণ")
        compose.onNodeWithText("প্রাণ").performClick()
        waitFor("তারিখ ও বিবরণ")
        compose.onNode(hasText("দিলাম") and hasClickAction()).performClick()
        waitFor("সাপ্লায়ার · নতুন লেনদেন")
        listOf("১", "২", "০", "গুণ", "৫").forEach { key(it).performClick() }
        compose.onNodeWithText("বিবরণ (ঐচ্ছিক)").performTextInput("নগদ দিলাম")
        compose.onNodeWithText("সেভ করুন").performClick()
        waitFor("লেনদেন সেভ হয়েছে")
    }

    @Test
    fun receiptSendsTextToWhatsAppAndSmsAndAnImageToOthers() {
        seed(partyPhone = PHONE)
        installWhatsApp()
        installSms()
        installShareSheet()
        saveSixHundredToPran()

        // US-06: shop, party, previous, gave, got and current balance.
        compose.onNodeWithText("সজীব স্টোর").assertIsDisplayed()
        compose.onNodeWithText("০১০০০-০০০০০০").assertIsDisplayed()
        compose.onNodeWithText("দেবো ৳৩০০").assertIsDisplayed()
        compose.onNodeWithText("৳৬০০").assertIsDisplayed()
        compose.onNodeWithText("৳০").assertIsDisplayed()
        compose.onNodeWithText("নগদ দিলাম").assertIsDisplayed()
        compose.onNodeWithText("পাবো ৳৩০০").assertIsDisplayed()
        compose.onNodeWithText("রসিদ পাঠান").assertIsDisplayed()
        shot("s08-receipt")

        val expected = listOf(
            "আগের পাওনা: ৳৩০০",
            "টাকা দিলাম: ৳৬০০",
            "আপনার কাছে আমাদের অগ্রিম: ৳৩০০",
        )
        compose.onNodeWithText("WhatsApp-এ পাঠান").performClick()
        val whatsApp = started()
        assertEquals(Intent.ACTION_VIEW, whatsApp.action)
        assertEquals("com.whatsapp", whatsApp.`package`)
        assertEquals("/8801000000000", whatsApp.data!!.path)
        val text = checkNotNull(whatsApp.data!!.getQueryParameter("text"))
        assertEquals("সজীব স্টোর", text.lines()[0])
        assertEquals("প্রাণ, লেনদেনের হিসাব:", text.lines()[2])
        assertEquals(expected, text.lines().drop(3))

        compose.onNodeWithText("SMS").performClick()
        val sms = started()
        assertEquals(Intent.ACTION_SENDTO, sms.action)
        assertEquals(Uri.parse("smsto:$PHONE"), sms.data)
        assertEquals(text, sms.getStringExtra("sms_body"))

        compose.onNodeWithText("অন্যান্য").performClick()
        compose.waitUntil(10_000) { shadowOf(app).peekNextStartedActivity() != null }
        val chooser = started()
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val send = checkNotNull(chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT))
        assertEquals("image/png", send.type)
        @Suppress("DEPRECATION")
        val image = checkNotNull(send.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        assertEquals("content", image.scheme)
        assertTrue(image.toString(), image.path!!.startsWith("/receipts/"))
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)

        // Close goes back to S06, which now shows the entry.
        compose.onNodeWithText("খাতায় ফিরে যান").performClick()
        waitFor("তারিখ ও বিবরণ")
        compose.onNodeWithText("নগদ দিলাম").assertIsDisplayed()
    }

    @Test
    fun noPhoneAsksForOneAndMissingWhatsAppFallsBackToTheShareSheet() {
        seed(partyPhone = null)
        installShareSheet()
        saveSixHundredToPran()
        assertEquals(0, count("WhatsApp-এ পাঠান"))
        assertEquals(0, count("SMS"))
        shot("s08-receipt-no-phone")

        compose.onNodeWithText("ফোন নম্বর যোগ করুন").performClick()
        waitFor("পার্টির তথ্য বদলান")
        compose.onNodeWithText("মোবাইল নম্বর (ঐচ্ছিক)").performTextInput(PHONE)
        compose.onNodeWithText("সেভ করুন").performClick()

        // Back on S08 with the number: WhatsApp is offered, but this phone has no WhatsApp.
        waitFor("WhatsApp-এ পাঠান")
        compose.onNodeWithText("লেনদেন সেভ হয়েছে").assertIsDisplayed()
        compose.onNodeWithText("WhatsApp-এ পাঠান").performClick()
        val chooser = started()
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val send = checkNotNull(chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT))
        assertEquals("text/plain", send.type)
        assertTrue(send.getStringExtra(Intent.EXTRA_TEXT)!!.contains("টাকা দিলাম: ৳৬০০"))
    }

    @Test
    fun tagadaSendsTheEditableReminderBySms() {
        seed(partyPhone = PHONE, paymentNumber = PHONE)
        installSms()
        launch()
        waitFor("সাদিক")
        compose.onNodeWithText("সাদিক").performClick()
        waitFor("তারিখ ও বিবরণ")
        compose.onNode(hasText("তাগাদা") and hasClickAction()).performClick()
        waitFor("তাগাদা পাঠান")
        val reminder = "সম্মানিত সাদিক, সজীব স্টোর-এ আপনার বাকি ৳৩০০। সুবিধামতো পরিশোধের অনুরোধ রইল।\n" +
            "বিকাশ/নগদ: $PHONE\nধন্যবাদ।"
        compose.onNodeWithText(reminder).assertIsDisplayed()
        shot("s06-tagada")

        // The owner adds a line before sending; typing goes in at the end.
        compose.onNodeWithText(reminder).performTextInput("\nআজই দিলে ভালো হয়।")
        compose.onNodeWithText("SMS").performClick()
        val sms = started()
        assertEquals(Uri.parse("smsto:$PHONE"), sms.data)
        assertEquals("$reminder\nআজই দিলে ভালো হয়।", sms.getStringExtra("sms_body"))
        assertEquals(0, count("তাগাদা পাঠান"))
    }

    @Test
    fun whatsAppOnTheLedgerOpensTheChat() {
        seed(partyPhone = PHONE)
        installWhatsApp()
        launch()
        waitFor("সাদিক")
        compose.onNodeWithText("সাদিক").performClick()
        waitFor("তারিখ ও বিবরণ")
        compose.onNode(hasText("WhatsApp") and hasClickAction()).performClick()
        val chat = started()
        assertEquals(Uri.parse("https://wa.me/8801000000000"), chat.data)
        assertEquals("com.whatsapp", chat.`package`)
    }
}

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-xhdpi")
class ReceiptAndTagadaLightTest : ReceiptAndTagadaTestBase("light")

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-night-xhdpi")
class ReceiptAndTagadaDarkTest : ReceiptAndTagadaTestBase("dark")
