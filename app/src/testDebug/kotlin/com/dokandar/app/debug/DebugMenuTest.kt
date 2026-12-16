package com.dokandar.app.debug

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dokandar.app.MainActivity
import com.dokandar.core.data.seed.SeedResult
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.domain.model.HomeTotals
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val demoState = DebugMenuState(
    shopName = "সজীব স্টোর",
    totals = HomeTotals(totalPabo = 30_000, totalDebo = 30_000),
    lastResult = SeedResult("demo", 2, 2, 2, 1, 2, millis = 48),
)

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "bn-w360dp-h780dp-xhdpi")
class DebugMenuTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun showsShopTotalsAndResult() {
        compose.setContent { DokandarTheme(darkTheme = false) { DebugMenuContent(demoState, {}, {}, {}) } }
        compose.onNodeWithText("এখন খোলা দোকান: সজীব স্টোর").assertIsDisplayed()
        compose.onNodeWithText("২ পার্টি · ৪ লেনদেন · ১ পণ্য · ৪৮ ms").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/screenshots/debug-menu-light.png")
    }

    @Test
    fun buttonsAreOffWhileSeeding() {
        compose.setContent {
            DokandarTheme(darkTheme = true) { DebugMenuContent(demoState.copy(running = true), {}, {}, {}) }
        }
        compose.onNodeWithText("রিপোর্টের ডেমো ডাটা যোগ করুন").assertIsNotEnabled()
        compose.onNodeWithText("যোগ হচ্ছে…").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/screenshots/debug-menu-dark-running.png")
    }
}

/** In debug builds the মেন্যু tab offers the seed screen. (Opening it needs SQLCipher, so not on the JVM.) */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "bn-w360dp-h780dp-xhdpi")
class DebugMenuEntryTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun menuTabShowsDeveloperButton() {
        compose.onNodeWithText("মেন্যু").performClick()
        compose.onNodeWithText("ডেভেলপার: ডেমো ডাটা").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/screenshots/menu-debug-entry.png")
    }
}
