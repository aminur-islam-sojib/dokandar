package com.dokandar.app

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dokandar.app.testing.AppTest
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val isTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

private fun tab(label: String) = isTab and (hasText(label) or hasAnyDescendant(hasText(label)))

/** After onboarding the app opens on খাতা and each bottom-bar tab shows its own screen. */
abstract class AppTabsTestBase(theme: String) : AppTest(theme) {
    @Test
    fun opensOnKhataAndSwitchesTabs() {
        runBlocking {
            businesses.create("সজীব স্টোর", phone = null)
            settings.setOnboardingDone(true)
        }
        launch()

        compose.onAllNodes(isTab).assertCountEquals(4)
        compose.onNode(tab("খাতা")).assertIsSelected()
        // The party list loads from Room off the main thread.
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("খাতা এখনো খালি")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("খাতা এখনো খালি").assertIsDisplayed()
        shot("tabs-khata")

        listOf(
            Triple("cashbox", "ক্যাশবক্স", "আজ ক্যাশবক্সে কত টাকা আছে?"),
            Triple("stock", "স্টক", "এখনো কোনো প্রোডাক্ট নেই"),
            Triple("menu", "মেন্যু", "দোকানের তথ্য, ব্যাকআপ আর সেটিংস এখানে আসবে।"),
        ).forEach { (slug, label, message) ->
            compose.onNode(tab(label)).performClick()
            compose.onNode(tab(label)).assertIsSelected()
            // ক্যাশবক্স reads Room before it asks for the opening cash.
            compose.waitUntil(10_000) { compose.onAllNodes(hasText(message)).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(message).assertIsDisplayed()
            shot("tabs-$slug")
        }
    }
}

@HiltAndroidTest
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-xhdpi")
@RunWith(RobolectricTestRunner::class)
class AppTabsLightTest : AppTabsTestBase("light")

@HiltAndroidTest
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-night-xhdpi")
@RunWith(RobolectricTestRunner::class)
class AppTabsDarkTest : AppTabsTestBase("dark")
