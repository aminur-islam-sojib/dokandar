package com.dokandar.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.dokandar.core.designsystem.R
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

/**
 * Deleting an entry that R-C4 gave a মালিক দিল of [ownerIn] (formatted): delete both
 * ([onDeleteBoth]), delete the entry and keep the মালিক দিল ([onKeepOwnerIn]), or cancel. Either
 * choice leaves cash in hand as the rules compute it from what remains.
 */
@Composable
fun DkDeleteLinkedDialog(
    title: String,
    ownerIn: String,
    onDeleteBoth: () -> Unit,
    onKeepOwnerIn: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Dk.colors.card,
        title = { Text(title, color = Dk.colors.ink, fontWeight = FontWeight.SemiBold) },
        text = {
            Text(
                stringResource(R.string.dk_linked_message, ownerIn),
                color = Dk.colors.ink,
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                DkTextButton(
                    text = stringResource(R.string.dk_linked_delete_both),
                    onClick = onDeleteBoth,
                    color = Dk.colors.gave,
                )
                DkTextButton(text = stringResource(R.string.dk_linked_keep_owner_in), onClick = onKeepOwnerIn)
                DkTextButton(text = stringResource(R.string.dk_cancel), onClick = onDismiss, color = Dk.colors.ink)
            }
        },
    )
}

@Preview(name = "Confirm light", showBackground = true)
@Composable
private fun DkConfirmDialogLight() = DokandarTheme(darkTheme = false) {
    DkConfirmDialog("লেনদেনটি ডিলিট করবেন?", "রিসাইকেল বিনে যাবে।", "ডিলিট করুন", "বাতিল", {}, {})
}

@Preview(name = "Linked light", showBackground = true)
@Composable
private fun DkDeleteLinkedDialogLight() = DokandarTheme(darkTheme = false) {
    DkDeleteLinkedDialog("লেনদেনটি ডিলিট করবেন?", "৳১,০০০", {}, {}, {})
}

@Preview(name = "Linked dark", showBackground = true)
@Composable
private fun DkDeleteLinkedDialogDark() = DokandarTheme(darkTheme = true) {
    DkDeleteLinkedDialog("লেনদেনটি ডিলিট করবেন?", "৳১,০০০", {}, {}, {})
}

@Preview(name = "Confirm dark", showBackground = true)
@Composable
private fun DkConfirmDialogDark() = DokandarTheme(darkTheme = true) {
    DkConfirmDialog("লেনদেনটি ডিলিট করবেন?", "রিসাইকেল বিনে যাবে।", "ডিলিট করুন", "বাতিল", {}, {})
}
