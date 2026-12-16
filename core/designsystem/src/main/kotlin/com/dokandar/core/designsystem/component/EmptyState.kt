package com.dokandar.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.Spacing

/** Empty list: the open-ledger drawing, a title and one line of help, plus an optional action. */
@Composable
fun DkEmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    illustrationLabel: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.l, vertical = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LedgerIllustration(
            Modifier
                .size(width = 180.dp, height = 135.dp)
                .then(
                    if (illustrationLabel !=
                        null
                    ) {
                        Modifier.semantics { contentDescription = illustrationLabel }
                    } else {
                        Modifier
                    },
                ),
        )
        Text(
            title,
            modifier = Modifier.padding(top = Spacing.m),
            style = MaterialTheme.typography.titleLarge,
            color = Dk.colors.ink,
            textAlign = TextAlign.Center,
        )
        Text(
            message,
            modifier = Modifier.padding(top = Spacing.xs),
            style = MaterialTheme.typography.bodyMedium,
            color = Dk.colors.muted,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Column(Modifier.padding(top = Spacing.l)) { action() }
        }
    }
}

private fun path(d: String): Path = PathParser().parsePathString(d).toPath()

/** The design's original drawing: an open ledger, a pencil and a plus, in mint and primary only. */
@Composable
private fun LedgerIllustration(modifier: Modifier = Modifier) {
    val colors = Dk.colors
    val pages = remember {
        listOf(
            path("M28 56c24-10 48-10 72 0v66c-24-10-48-10-72 0z"),
            path("M172 56c-24-10-48-10-72 0v66c24-10 48-10 72 0z"),
        )
    }
    val lines = remember {
        path(
            "M42 72c14-5 30-5 44 0M42 86c14-5 30-5 44 0M42 100c10-3 20-3 30 0M114 72c14-5 30-5 44 0M114 86c10-3 20-3 30 0",
        )
    }
    val pencilTip = remember { path("M144 120h12l-6 12z") }
    val plus = remember { path("M160 27v14M153 34h14") }
    Canvas(modifier) {
        // Artwork is drawn on a 200 × 150 grid.
        scale(size.width / 200f, size.height / 150f, pivot = Offset.Zero) {
            drawCircle(colors.mintPale, radius = 66f, center = Offset(100f, 78f))
            pages.forEach {
                drawPath(it, colors.card)
                drawPath(it, colors.primary, style = Stroke(width = 2.5f, join = StrokeJoin.Round))
            }
            drawPath(lines, colors.mintLight, style = Stroke(width = 3f, cap = StrokeCap.Round))
            rotate(35f, pivot = Offset(150f, 104f)) {
                drawRoundRect(
                    colors.mint,
                    topLeft = Offset(144f, 64f),
                    size = androidx.compose.ui.geometry.Size(12f, 56f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f),
                )
                drawPath(pencilTip, colors.primaryDark)
            }
            drawCircle(colors.primary, radius = 16f, center = Offset(160f, 34f))
            drawPath(plus, colors.onPrimary, style = Stroke(width = 2.5f, cap = StrokeCap.Round))
        }
    }
}
