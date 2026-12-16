package com.dokandar.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.dokandar.core.designsystem.R
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing

/** Test tag of the S12 dialog. */
const val LOW_CASH_DIALOG_TAG = "low_cash_dialog"

/**
 * S12 (R-C4): a cash-out entry would leave the drawer below zero on its date. [cashInHand],
 * [amount] and [shortfall] come formatted by BnFormat. "হ্যাঁ, মালিক দিল" ([onOwnerIn]) saves a
 * মালিক দিল for the shortfall with the entry; "না, তবুও সেভ করুন" ([onSaveAnyway]) saves the
 * entry alone. Back or a tap outside ([onDismiss]) saves nothing.
 */
@Composable
fun DkLowCashDialog(
    cashInHand: String,
    amount: String,
    shortfall: String,
    onOwnerIn: () -> Unit,
    onSaveAnyway: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 312.dp)
                .fillMaxWidth()
                .background(Dk.colors.card, MaterialTheme.shapes.large)
                .padding(Spacing.xl)
                .testTag(LOW_CASH_DIALOG_TAG),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .background(Dk.colors.gold, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(DkIcons.Warning, contentDescription = null, tint = Dk.colors.onGold)
            }
            Text(
                stringResource(R.string.dk_low_cash_title),
                modifier = Modifier.semantics { heading() },
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = Dk.colors.ink,
            )
            Text(
                boldArgs(
                    stringResource(R.string.dk_low_cash_body),
                    listOf(cashInHand to Dk.colors.ink, amount to Dk.colors.gave, shortfall to Dk.colors.ink),
                ),
                fontSize = 15.sp,
                lineHeight = 23.sp,
                color = Dk.colors.ink,
            )
            Text(
                stringResource(R.string.dk_low_cash_hint, shortfall),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Dk.colors.mintPale, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = Spacing.s),
                fontSize = 13.sp,
                color = Dk.colors.muted,
            )
            Column(
                modifier = Modifier.padding(top = Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                DkButton(
                    text = stringResource(R.string.dk_low_cash_yes),
                    onClick = onOwnerIn,
                    modifier = Modifier.fillMaxWidth(),
                )
                DkOutlineButton(
                    text = stringResource(R.string.dk_low_cash_no),
                    onClick = onSaveAnyway,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Fills %1$s, %2$s … in [template] with [args], each in semibold and its own colour. */
private fun boldArgs(template: String, args: List<Pair<String, Color>>): AnnotatedString = buildAnnotatedString {
    var at = 0
    Regex("%(\\d)\\\$s").findAll(template).forEach { m ->
        append(template.substring(at, m.range.first))
        val (text, color) = args[m.groupValues[1].toInt() - 1]
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = color)) { append(text) }
        at = m.range.last + 1
    }
    append(template.substring(at))
}

@Preview(name = "Low cash light", showBackground = true)
@Composable
private fun DkLowCashDialogLight() = DokandarTheme(darkTheme = false) {
    DkLowCashDialog("৳০", "৳১,০০০", "৳১,০০০", {}, {}, {})
}

@Preview(name = "Low cash dark", showBackground = true)
@Composable
private fun DkLowCashDialogDark() = DokandarTheme(darkTheme = true) {
    DkLowCashDialog("৳০", "৳১,০০০", "৳১,০০০", {}, {}, {})
}
