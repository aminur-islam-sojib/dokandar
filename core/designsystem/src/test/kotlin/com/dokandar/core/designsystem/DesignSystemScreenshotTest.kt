package com.dokandar.core.designsystem

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dokandar.core.designsystem.catalog.BanglaSpecimen
import com.dokandar.core.designsystem.catalog.DesignSystemCatalog
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val PHONE = "bn-w360dp-h2000dp-xhdpi"

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class DesignSystemScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun catalogLight() = shoot("catalog-light") { DokandarTheme(darkTheme = false) { DesignSystemCatalog(it) } }

    @Test
    fun catalogDark() = shoot("catalog-dark") { DokandarTheme(darkTheme = true) { DesignSystemCatalog(it) } }

    @Test
    fun specimenNormal() {
        shoot("specimen-100") { DokandarTheme(darkTheme = false) { BanglaSpecimen(it) } }
        assertNoTextOverflowsItsBox()
    }

    @Test
    @Config(qualifiers = PHONE, fontScale = 1.3f)
    fun specimenAt130Percent() {
        shoot("specimen-130") { DokandarTheme(darkTheme = false) { BanglaSpecimen(it) } }
        assertNoTextOverflowsItsBox()
    }

    @Test
    @Config(qualifiers = "bn-w360dp-h2000dp-night-xhdpi", fontScale = 1.3f)
    fun specimenAt130PercentDark() {
        shoot("specimen-130-dark") { DokandarTheme(darkTheme = true) { BanglaSpecimen(it) } }
        assertNoTextOverflowsItsBox()
    }

    private fun shoot(name: String, content: @androidx.compose.runtime.Composable (Modifier) -> Unit) {
        compose.setContent { content(Modifier.width(360.dp).fillMaxWidth()) }
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    /** Every Text must fit the height it was given: a fixed-height row may not cut a line. */
    private fun assertNoTextOverflowsItsBox() {
        val nodes = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult))
            .fetchSemanticsNodes()
        assertTrue("expected text nodes", nodes.isNotEmpty())
        nodes.forEach { node ->
            val results = mutableListOf<TextLayoutResult>()
            node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
            results.forEach { r ->
                assertTrue("Text cut off vertically: \"${r.layoutInput.text}\"", !r.didOverflowHeight)
            }
        }
    }
}
