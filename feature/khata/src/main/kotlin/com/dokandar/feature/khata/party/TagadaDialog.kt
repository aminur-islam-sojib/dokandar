package com.dokandar.feature.khata.party

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import com.dokandar.core.designsystem.component.DkButton
import com.dokandar.core.designsystem.component.DkOutlineButton
import com.dokandar.core.designsystem.component.DkTextButton
import com.dokandar.core.designsystem.component.DkTextField
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.feature.khata.R

/**
 * US-11: the তাগাদা message, editable before it goes to WhatsApp or SMS. [message] is the
 * PRD template filled in; the owner's edits stay while the dialog is open.
 */
@Composable
fun TagadaDialog(message: String, onWhatsApp: (String) -> Unit, onSms: (String) -> Unit, onDismiss: () -> Unit) {
    val text: TextFieldState = rememberTextFieldState(message)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Dk.colors.card,
        title = { Text(stringResource(R.string.tagada_title), color = Dk.colors.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                DkTextField(
                    state = text,
                    label = stringResource(R.string.tagada_message),
                    multiLine = true,
                    imeAction = ImeAction.Default,
                )
                Text(
                    stringResource(R.string.tagada_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = Dk.colors.muted,
                )
            }
        },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                DkButton(
                    text = stringResource(R.string.ledger_whatsapp),
                    onClick = { onWhatsApp(text.text.toString()) },
                    icon = DkIcons.Chat,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    DkOutlineButton(
                        text = stringResource(R.string.saved_sms),
                        onClick = { onSms(text.text.toString()) },
                        icon = DkIcons.Sms,
                        modifier = Modifier.weight(1f),
                    )
                    DkTextButton(
                        text = stringResource(R.string.tagada_cancel),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
    )
}

@Preview(name = "তাগাদা", showBackground = true)
@Composable
private fun TagadaDialogPreview() = DokandarTheme {
    TagadaDialog(
        message = "সম্মানিত সাদিক, সজীব স্টোর-এ আপনার বাকি ৳৩০০। সুবিধামতো পরিশোধের অনুরোধ রইল।\nধন্যবাদ।",
        onWhatsApp = {},
        onSms = {},
        onDismiss = {},
    )
}
