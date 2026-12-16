package com.dokandar.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing

data class Choice<T>(val value: T, val label: String, val hint: String? = null)

/** S01 language picker (and S17 later): 56dp radio cards; the chosen one is outlined in primary on mint. */
@Composable
fun <T> DkChoiceCards(choices: List<Choice<T>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        choices.forEach { choice ->
            val on = choice.value == selected
            Surface(
                color = if (on) Dk.colors.mintPale else Dk.colors.card,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(if (on) 2.dp else 1.dp, if (on) Dk.colors.primary else Dk.colors.line),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .selectable(selected = on, role = Role.RadioButton, onClick = { onSelect(choice.value) }),
            ) {
                Row(
                    Modifier.padding(horizontal = Spacing.m),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    RadioButton(
                        selected = on,
                        onClick = null,
                        colors = RadioButtonDefaults.colors(
                            selectedColor = Dk.colors.primary,
                            unselectedColor = Dk.colors.muted,
                        ),
                    )
                    Text(
                        choice.label,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Dk.colors.ink,
                    )
                    choice.hint?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = Dk.colors.muted) }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DkChoiceCardsPreview() = DokandarTheme {
    DkChoiceCards(listOf(Choice(1, "বাংলা", "অ আ ক খ"), Choice(2, "English", "A B C")), selected = 1, onSelect = {})
}
