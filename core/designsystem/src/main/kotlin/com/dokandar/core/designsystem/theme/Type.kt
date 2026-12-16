package com.dokandar.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.dokandar.core.designsystem.R

val HindSiliguri = FontFamily(
    Font(R.font.hind_siliguri_regular, FontWeight.Normal),
    Font(R.font.hind_siliguri_medium, FontWeight.Medium),
    Font(R.font.hind_siliguri_semibold, FontWeight.SemiBold),
    Font(R.font.hind_siliguri_bold, FontWeight.Bold),
)

// Line heights are about 1.45 × size: Bangla vowel signs and conjuncts reach
// above and below the Latin box.
private fun style(size: Int, lineHeight: Int, weight: FontWeight) = TextStyle(
    fontFamily = HindSiliguri,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
)

val DokandarTypography = Typography().run {
    copy(
        displaySmall = style(28, 40, FontWeight.SemiBold),
        headlineSmall = style(22, 32, FontWeight.SemiBold),
        titleLarge = style(18, 26, FontWeight.SemiBold),
        titleMedium = style(16, 24, FontWeight.Medium),
        titleSmall = style(14, 21, FontWeight.Medium),
        bodyLarge = style(16, 24, FontWeight.Normal),
        bodyMedium = style(14, 21, FontWeight.Normal),
        bodySmall = style(12, 18, FontWeight.Normal),
        labelLarge = style(13, 19, FontWeight.Medium),
        labelMedium = style(12, 18, FontWeight.Medium),
        labelSmall = style(11, 16, FontWeight.Medium),
    )
}
