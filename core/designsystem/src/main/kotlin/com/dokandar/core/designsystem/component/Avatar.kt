package com.dokandar.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dokandar.core.designsystem.theme.Dk

/** Round initials avatar: mintLight with primaryDark text. A photo version comes with F02/F03. */
@Composable
fun DkAvatar(name: String, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Box(
        modifier = modifier
            .size(size)
            .background(Dk.colors.mintLight, CircleShape)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initialsOf(name),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 22.sp),
            fontWeight = FontWeight.SemiBold,
            color = Dk.colors.primaryDark,
        )
    }
}

/**
 * The first written syllable of a name: "প্রাণ" → "প্রা", "সাদিক" → "সা", "rahim" → "R".
 * Hand-written instead of BreakIterator so old Android versions split conjuncts the same way.
 */
fun initialsOf(name: String): String {
    val s = name.trim()
    if (s.isEmpty()) return "?"
    var end = 1
    while (end < s.length) {
        val c = s[end]
        val afterVirama = s[end - 1] == VIRAMA && c in 'ক'..'হ'
        if (c.isBengaliMark() || c == ZWJ || c == ZWNJ || afterVirama) end++ else break
    }
    return s.substring(0, end).uppercase()
}

private const val VIRAMA = '্'
private const val ZWJ = '‍'
private const val ZWNJ = '‌'

private fun Char.isBengaliMark(): Boolean =
    this in 'ঁ'..'ঃ' || this == '়' || this in 'া'..'্' || this == 'ৗ'
