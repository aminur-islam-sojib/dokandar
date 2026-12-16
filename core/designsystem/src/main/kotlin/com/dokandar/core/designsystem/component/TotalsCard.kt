package com.dokandar.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.Spacing

/** One half of the totals card: "মোট পাবো / ৳১,৬৫০ / কাস্টমারের কাছে". */
data class TotalItem(val label: String, val amount: String, val caption: String)

/**
 * The green totals card (S04, S10, S13). All text is one colour (onGreenCard):
 * the words carry the direction, so colour never has to.
 */
@Composable
fun DkTotalsCard(start: TotalItem, end: TotalItem, modifier: Modifier = Modifier, hidden: Boolean = false) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Dk.colors.greenCard, MaterialTheme.shapes.medium)
            .padding(Spacing.l)
            .height(IntrinsicSize.Min),
    ) {
        TotalColumn(start, hidden, Modifier.weight(1f))
        Box(
            Modifier
                .padding(horizontal = Spacing.l)
                .width(1.dp)
                .fillMaxHeight()
                .background(Dk.colors.onGreenCard.copy(alpha = 0.35f)),
        )
        TotalColumn(end, hidden, Modifier.weight(1f))
    }
}

@Composable
private fun TotalColumn(item: TotalItem, hidden: Boolean, modifier: Modifier = Modifier) {
    val on = Dk.colors.onGreenCard
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {
        },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(item.label, style = MaterialTheme.typography.labelLarge, color = on)
        Text(
            if (hidden) HIDDEN_AMOUNT else item.amount,
            style = MaterialTheme.typography.displaySmall.copy(fontSize = 24.sp, lineHeight = 34.sp),
            fontWeight = FontWeight.SemiBold,
            color = on,
        )
        Text(item.caption, style = MaterialTheme.typography.bodySmall, color = on)
    }
}
