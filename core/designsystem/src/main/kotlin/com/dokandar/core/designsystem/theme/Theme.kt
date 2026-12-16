package com.dokandar.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

@Composable
fun DokandarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkDokandarColors else LightDokandarColors
    CompositionLocalProvider(LocalDokandarColors provides colors) {
        MaterialTheme(
            colorScheme = colors.toColorScheme(darkTheme),
            typography = DokandarTypography,
            shapes = DokandarShapes,
            content = content,
        )
    }
}

/** Short accessor for the brand palette: `Dk.colors.gave`. */
object Dk {
    val colors: DokandarColors
        @Composable @ReadOnlyComposable
        get() = LocalDokandarColors.current
}
