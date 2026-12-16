package com.dokandar.app

import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dokandar.app.testing.AppTest
import com.dokandar.core.domain.model.Party
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.repository.PartyRepository
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * M2.3 done-when: a customer added with a ৳500 opening due shows পাবো ৳500 and a শুরু row.
 * Also the duplicate-phone warning and editing a party.
 */
abstract class AddPartyFlowBase(theme: String) : AppTest(theme) {
    @Inject
    lateinit var parties: PartyRepository

    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label))

    private fun waitFor(text: String) =
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun count(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().size

    private fun openShop(vararg existing: Party) {
        runBlocking {
            val shop = businesses.create("সজীব স্টোর", phone = null)
            existing.forEach { parties.addParty(shop, it) }
            settings.setOnboardingDone(true)
        }
        launch()
    }

    @Test
    fun customerWithOpeningDueShowsPaboAndShuruRow() {
        openShop()
        waitFor("খাতা এখনো খালি")
        compose.onNodeWithText("নতুন কাস্টমার/সাপ্লায়ার", useUnmergedTree = true).performClick()

        // US-02: S05 opens with কাস্টমার selected; save waits for a name; the opening due appears after it.
        waitFor("কাস্টমারের নাম *")
        compose.onNode(hasText("কাস্টমার") and isSelectable()).assertIsSelected()
        compose.onNodeWithText("সেভ করুন").assertIsNotEnabled()
        assertTrue(count("পূর্বের বাকি (জের)") == 0)
        shot("s05-party-form-empty")

        field("কাস্টমারের নাম *").performTextInput("সাদিক")
        field("পূর্বের বাকি (জের)").performTextInput("৫০০")
        compose.onNode(hasText("আমি পাবো") and isSelectable()).assertIsSelected()
        shot("s05-party-form-filled")
        compose.onNodeWithText("সেভ করুন").assertIsEnabled().performClick()

        // Saving opens S06 for the new party.
        waitFor("শুরু · পূর্বের বাকি")
        compose.onNodeWithText("আমি পাবো").assertIsDisplayed()
        compose.onNodeWithText("পাবো ৳৫০০").assertIsDisplayed()
        // Header, the দিলাম cell of the শুরু line, and the দিলাম total.
        assertTrue(count("৳৫০০") >= 3)
        shot("s06-new-party-ledger")

        // Back goes to the list (the form is gone from the back stack), now with সাদিক.
        compose.onNodeWithContentDescription("পেছনে যান").performClick()
        waitFor("সাদিক")
        compose.onNodeWithText("কাস্টমার ১ / সাপ্লায়ার ০").assertIsDisplayed()
        assertTrue(count("৳৫০০") >= 2)
    }

    @Test
    fun duplicatePhoneWarnsAndLinksToTheOtherParty() {
        openShop(Party("", PartyType.CUSTOMER, "রহিম", "01711000000", openingDate = LocalDate(2026, 12, 1)))
        waitFor("রহিম")
        compose.onNodeWithText("নতুন কাস্টমার/সাপ্লায়ার", useUnmergedTree = true).performClick()
        waitFor("কাস্টমারের নাম *")
        compose.onNodeWithText("সাপ্লায়ার").performClick()
        compose.onNode(hasText("সাপ্লায়ার") and isSelectable()).assertIsSelected()
        field("সাপ্লায়ারের নাম *").performTextInput("ACI")
        compose.onNode(hasText("আমি দেবো") and isSelectable()).assertIsSelected()
        field("মোবাইল নম্বর (ঐচ্ছিক)").performTextInput("০১৭১১-০০০০০০")
        waitFor("এই নম্বর আগে থেকেই রহিম-এর নামে আছে। তবুও সেভ করা যাবে।")
        shot("s05-duplicate-phone")

        compose.onNodeWithText("দেখুন").performClick()
        waitFor("হিসাব মিটে গেছে")
        compose.onNodeWithText("রহিম").assertIsDisplayed()
    }

    @Test
    fun editRenamesAndFlipsTheOpeningSide() {
        openShop(
            Party(
                "",
                PartyType.CUSTOMER,
                "সাদিক",
                null,
                openingAmount = -50_000,
                openingDate = LocalDate(2026, 12, 14),
            ),
        )
        waitFor("সাদিক")
        compose.onNodeWithText("সাদিক").performClick()
        waitFor("শুরু · পূর্বের বাকি")
        compose.onNodeWithContentDescription("আরও অপশন").performClick()
        compose.onNodeWithText("এডিট").performClick()

        waitFor("পার্টির তথ্য বদলান")
        assertTrue(count("ফোনবুক থেকে যোগ করি") == 0)
        field("কাস্টমারের নাম *").performTextClearance()
        field("কাস্টমারের নাম *").performTextInput("সাদিক মিয়া")
        compose.onNodeWithText("আমি দেবো").performClick()
        compose.onNodeWithText("সেভ করুন").performClick()

        // Back on S06 with the new name and side.
        waitFor("দেবো ৳৫০০")
        compose.onNodeWithText("সাদিক মিয়া").assertIsDisplayed()
        compose.onNodeWithText("আমি দেবো").assertIsDisplayed()
    }
}

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-xhdpi")
class AddPartyFlowLightTest : AddPartyFlowBase("light")

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-night-xhdpi")
class AddPartyFlowDarkTest : AddPartyFlowBase("dark")

/** M2.3 done-when and the MVP rule: the merged manifest asks for neither contacts nor camera. */
@RunWith(AndroidJUnit4::class)
class ManifestPermissionsTest {
    @Test
    fun noContactsOrCameraPermission() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val requested = info.requestedPermissions.orEmpty().toList()
        assertFalse(requested.toString(), "android.permission.READ_CONTACTS" in requested)
        assertFalse(requested.toString(), "android.permission.WRITE_CONTACTS" in requested)
        assertFalse(requested.toString(), "android.permission.CAMERA" in requested)
    }
}
