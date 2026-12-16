package com.dokandar.app

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val isTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

private fun tab(label: String) = isTab and (hasText(label) or hasAnyDescendant(hasText(label)))

/** The app opens on খাতা and each bottom-bar tab shows its own screen. */
abstract class AppTabsTestBase(private val theme: String) {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun opensOnKhataAndSwitchesTabs() {
        compose.onAllNodes(isTab).assertCountEquals(4)
        compose.onNode(tab("খাতা")).assertIsSelected()
        compose.onNodeWithText("কাস্টমার আর সাপ্লায়ারের হিসাব এখানে আসবে।").assertIsDisplayed()
        shot("khata")

        listOf(
            Triple("cashbox", "ক্যাশবক্স", "দিনের নগদ হিসাব এখানে আসবে।"),
            Triple("stock", "স্টক", "মালের হিসাব এখানে আসবে।"),
            Triple("menu", "মেন্যু", "দোকানের তথ্য, ব্যাকআপ আর সেটিংস এখানে আসবে।"),
        ).forEach { (slug, label, message) ->
            compose.onNode(tab(label)).performClick()
            compose.onNode(tab(label)).assertIsSelected()
            compose.onNodeWithText(message).assertIsDisplayed()
            shot(slug)
        }
    }

    private fun shot(name: String) {
        compose.onRoot().captureRoboImage("build/screenshots/tabs-$theme-$name.png")
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "bn-w360dp-h780dp-xhdpi")
class AppTabsLightTest : AppTabsTestBase("light")

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "bn-w360dp-h780dp-night-xhdpi")
class AppTabsDarkTest : AppTabsTestBase("dark")
