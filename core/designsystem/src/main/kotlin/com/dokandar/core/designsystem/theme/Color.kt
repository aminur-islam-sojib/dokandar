package com.dokandar.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** The Dokandar palette. Feature code reads it through [Dk.colors], never as hex. */
@Immutable
data class DokandarColors(
    val primary: Color,
    val primaryDark: Color,
    val onPrimary: Color,
    val greenCard: Color,
    val onGreenCard: Color,
    val mint: Color,
    val mintLight: Color,
    val mintPale: Color,
    val heroFrom: Color,
    val heroTo: Color,
    val background: Color,
    val card: Color,
    val line: Color,
    val ink: Color,
    val muted: Color,
    val gold: Color,
    val onGold: Color,
    val guestDot: Color,
    val negative: Color,
    val off: Color,
    val offTrack: Color,
) {
    /** দিলাম, পাবো */
    val gave: Color get() = negative

    /** পেলাম, দেবো */
    val got: Color get() = primary
}

val LightDokandarColors = DokandarColors(
    primary = Color(0xFF04765F),
    primaryDark = Color(0xFF035948),
    onPrimary = Color(0xFFFFFFFF),
    greenCard = Color(0xFF04765F),
    onGreenCard = Color(0xFFFFFFFF),
    mint = Color(0xFF67BFB1),
    mintLight = Color(0xFFA6E3D7),
    mintPale = Color(0xFFDDF5EF),
    heroFrom = Color(0xFFC3F4EC),
    heroTo = Color(0xFFE8FDF9),
    background = Color(0xFFF2FBF8),
    card = Color(0xFFFFFFFF),
    line = Color(0xFFE3EFEB),
    ink = Color(0xFF0F1F1B),
    muted = Color(0xFF4A6A66),
    gold = Color(0xFFF6DD82),
    onGold = Color(0xFF4A3700),
    guestDot = Color(0xFFE0A91B),
    negative = Color(0xFFA85808),
    off = Color(0xFFD3DDDA),
    offTrack = Color(0xFFC9D6D2),
)

val DarkDokandarColors = DokandarColors(
    primary = Color(0xFF3CC4A6),
    primaryDark = Color(0xFFA6E3D7),
    onPrimary = Color(0xFF0C1A17),
    greenCard = Color(0xFF0F5A4A),
    onGreenCard = Color(0xFFE6F4F0),
    mint = Color(0xFF3E8F82),
    mintLight = Color(0xFF1E4A41),
    mintPale = Color(0xFF183129),
    heroFrom = Color(0xFF123D35),
    heroTo = Color(0xFF13261F),
    background = Color(0xFF0C1A17),
    card = Color(0xFF13261F),
    line = Color(0xFF22392F),
    ink = Color(0xFFE6F4F0),
    muted = Color(0xFF93B3AC),
    gold = Color(0xFFF6DD82),
    onGold = Color(0xFF4A3700),
    guestDot = Color(0xFFE0A91B),
    negative = Color(0xFFF0A060),
    off = Color(0xFF2C403A),
    offTrack = Color(0xFF2C403A),
)

val LocalDokandarColors = staticCompositionLocalOf { LightDokandarColors }

fun DokandarColors.toColorScheme(dark: Boolean): ColorScheme =
    (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = mintLight,
        onPrimaryContainer = ink,
        secondary = mint,
        secondaryContainer = mintPale,
        onSecondaryContainer = ink,
        tertiary = gold,
        onTertiary = onGold,
        background = background,
        onBackground = ink,
        surface = card,
        onSurface = ink,
        surfaceVariant = mintPale,
        onSurfaceVariant = muted,
        surfaceContainer = card,
        outline = line,
        outlineVariant = line,
        error = negative,
        onError = onPrimary,
    )
