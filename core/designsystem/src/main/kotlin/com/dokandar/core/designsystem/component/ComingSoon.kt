package com.dokandar.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing

/** Temporary tab content until each screen is built. */
@Composable
fun ComingSoon(title: String, message: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Dk.colors.background)
            .padding(Spacing.xl),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = Dk.colors.ink)
        Text(
            message,
            modifier = Modifier.padding(top = Spacing.s),
            style = MaterialTheme.typography.bodyMedium,
            color = Dk.colors.muted,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview(name = "Light", showBackground = true)
@Composable
private fun ComingSoonLight() = DokandarTheme(darkTheme = false) {
    ComingSoon("খাতা", "শীঘ্রই আসছে")
}

@Preview(name = "Dark", showBackground = true)
@Composable
private fun ComingSoonDark() = DokandarTheme(darkTheme = true) {
    ComingSoon("খাতা", "শীঘ্রই আসছে")
}
