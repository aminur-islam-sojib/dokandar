package com.dokandar.app.debug

import androidx.compose.ui.test.assertIsDisplayed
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

/** In debug builds the মেন্যু tab offers the seed screen. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, qualifiers = "bn-w360dp-h780dp-xhdpi")
class DebugMenuEntryTest : AppTest("light") {
    @Test
    fun menuTabShowsDeveloperButtonAndOpensSeedScreen() {
        runBlocking {
            businesses.create("সজীব স্টোর", phone = null)
            settings.setOnboardingDone(true)
        }
        launch()
        compose.onNodeWithText("মেন্যু").performClick()
        compose.onNodeWithText("ডেভেলপার: ডেমো ডাটা").assertIsDisplayed()
        shot("menu-debug-entry")

        compose.onNodeWithText("ডেভেলপার: ডেমো ডাটা").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("এখন খোলা দোকান: সজীব স্টোর")).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
