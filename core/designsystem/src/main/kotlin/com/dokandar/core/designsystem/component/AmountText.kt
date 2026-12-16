package com.dokandar.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.dokandar.core.designsystem.theme.Dk

/** Which side an amount belongs to. The word always travels with the colour. */
enum class AmountTone {
    /** দিলাম, পাবো */
    Gave,

    /** পেলাম, দেবো */
    Got,

    /** হিসাব মিটে গেছে, or a neutral figure */
    Neutral,
}

/** What a hidden amount shows (F14). */
const val HIDDEN_AMOUNT = "৳ • • • •"

@Composable
fun AmountTone.color(): Color = when (this) {
    AmountTone.Gave -> Dk.colors.gave
    AmountTone.Got -> Dk.colors.got
    AmountTone.Neutral -> Dk.colors.muted
}

/**
 * An amount with its direction word underneath, right-aligned, as in a party row:
 * "৳৪৫০" over "পাবো". [amount] comes already formatted by BnFormat.
 */
@Composable
fun DkAmount(
    amount: String,
    word: String,
    tone: AmountTone,
    modifier: Modifier = Modifier,
    hidden: Boolean = false,
    style: TextStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
) {
    val color = tone.color()
    Column(modifier = modifier, horizontalAlignment = Alignment.End) {
        Text(if (hidden) HIDDEN_AMOUNT else amount, style = style, color = color)
        Text(word, style = MaterialTheme.typography.bodySmall, color = color)
    }
}

/** A word and amount on one line, as on receipts: "পাবো ৳৯০০". */
@Composable
fun DkAmountInline(
    amount: String,
    word: String,
    tone: AmountTone,
    modifier: Modifier = Modifier,
    hidden: Boolean = false,
    style: TextStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
) {
    Text(
        text = "$word ${if (hidden) HIDDEN_AMOUNT else amount}",
        modifier = modifier,
        style = style,
        color = tone.color(),
    )
}
