package com.dokandar.core.designsystem.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarColors
import com.dokandar.core.designsystem.theme.DokandarTheme

/** S01 artwork: a shop with an awning and a khata beside it, in theme colours (works in dark mode). */
@Composable
fun DkWelcomeIllustration(contentDescription: String, modifier: Modifier = Modifier) {
    val colors = Dk.colors
    val vector = remember(colors) { welcomeVector(colors) }
    Image(vector, contentDescription, modifier.fillMaxWidth().aspectRatio(312f / 200f))
}

private fun rect(x: Float, y: Float, w: Float, h: Float, r: Float) =
    "M${x + r} ${y}h${w - 2 * r}a$r $r 0 0 1 $r ${r}v${h - 2 * r}a$r $r 0 0 1 -$r ${r}h${-(w - 2 * r)}" +
        "a$r $r 0 0 1 -$r -${r}v${-(h - 2 * r)}a$r $r 0 0 1 $r -${r}z"

private fun circle(cx: Float, cy: Float, r: Float) = "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 -${2 * r} 0z"

private fun welcomeVector(c: DokandarColors): ImageVector {
    val b = ImageVector.Builder("Welcome", 312.dp, 200.dp, 312f, 200f)
    fun fill(d: String, color: Color, stroke: Color? = null, width: Float = 0f) = b.addPath(
        pathData = PathParser().parsePathString(d).toNodes(),
        fill = SolidColor(color),
        stroke = stroke?.let { SolidColor(it) },
        strokeLineWidth = width,
    )
    fun line(d: String, color: Color, width: Float) = b.addPath(
        pathData = PathParser().parsePathString(d).toNodes(),
        stroke = SolidColor(color),
        strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    )

    fill("M16 182a140 14 0 1 0 280 0a140 14 0 1 0 -280 0z", c.mintPale)
    fill(rect(70f, 36f, 104f, 24f, 8f), c.primary)
    line("M92 48h60", c.onPrimary, 3f)
    fill(rect(62f, 84f, 120f, 96f, 6f), c.card, c.line, 2f)
    listOf(50, 78, 106, 134, 162).forEachIndexed { i, x ->
        fill("M$x 64h28v20a14 10 0 0 1-28 0z", if (i % 2 == 0) c.primary else c.mintLight)
    }
    fill(rect(74f, 108f, 34f, 28f, 4f), c.mintPale, c.mint, 2f)
    fill(rect(118f, 120f, 34f, 60f, 4f), c.mintLight)
    fill(circle(146f, 152f, 2.5f), c.primaryDark)
    b.group(rotate = -8f, pivotX = 236f, pivotY = 128f) {
        fill(rect(204f, 80f, 68f, 88f, 8f), c.card, c.primary, 2.5f)
        fill(rect(204f, 80f, 14f, 88f, 6f), c.primary)
        line("M228 102h32M228 116h24M228 130h28", c.mint, 3f)
        fill(circle(256f, 152f, 10f), c.mintLight)
        line("M251 152l3.5 3.5 6-7", c.primaryDark, 2.5f)
    }
    fill(circle(40f, 150f, 12f), c.mint)
    fill(circle(30f, 166f, 9f), c.mintLight)
    return b.build()
}

@Preview(showBackground = true)
@Composable
private fun DkWelcomeIllustrationPreview() = DokandarTheme { DkWelcomeIllustration("") }
