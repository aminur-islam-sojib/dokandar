package com.dokandar.core.designsystem.component

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme

/**
 * A yes / no question before something the owner may regret, such as a delete. A [destructive]
 * confirm is drawn in the gave colour; the cancel button always says what it does.
 */
@Composable
fun DkConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    cancelText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = true,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Dk.colors.card,
        title = { Text(title, color = Dk.colors.ink, fontWeight = FontWeight.SemiBold) },
        text = { Text(message, color = Dk.colors.ink, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            DkTextButton(
                text = confirmText,
                onClick = onConfirm,
                color = if (destructive) Dk.colors.gave else Dk.colors.primary,
            )
        },
        dismissButton = { DkTextButton(text = cancelText, onClick = onDismiss, color = Dk.colors.ink) },
    )
}

@Preview(name = "Confirm light", showBackground = true)
@Composable
private fun DkConfirmDialogLight() = DokandarTheme(darkTheme = false) {
    DkConfirmDialog("লেনদেনটি ডিলিট করবেন?", "রিসাইকেল বিনে যাবে।", "ডিলিট করুন", "বাতিল", {}, {})
}

@Preview(name = "Confirm dark", showBackground = true)
@Composable
private fun DkConfirmDialogDark() = DokandarTheme(darkTheme = true) {
    DkConfirmDialog("লেনদেনটি ডিলিট করবেন?", "রিসাইকেল বিনে যাবে।", "ডিলিট করুন", "বাতিল", {}, {})
}
