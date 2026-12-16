package com.dokandar.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dokandar.core.designsystem.R
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.rules.CalcOp
import com.dokandar.core.domain.rules.Calculator

/** Test tag of the keypad, so tests can tell its keys from other text on screen. */
const val KEYPAD_TAG = "entry_keypad"

private data class Key(val id: String, val label: String, val description: String? = null, val op: Boolean = false)

/**
 * The calculator keypad of S07, S10's opening count and S11 ([Calculator] keys), 5 columns; = spans the last three rows:
 * ৭ ৮ ৯ ÷ ⌫ / ৪ ৫ ৬ × = / ১ ২ ৩ − = / ০০ ০ . + =
 */
@Composable
fun DkKeypad(bangla: Boolean, onKey: (String) -> Unit, modifier: Modifier = Modifier) {
    fun digit(d: Char) = Key("$d", BnFormat.digits("$d", bangla))
    val divide = Key("${CalcOp.DIVIDE}", "${CalcOp.DIVIDE}", stringResource(R.string.dk_key_divide), op = true)
    val times = Key("${CalcOp.TIMES}", "${CalcOp.TIMES}", stringResource(R.string.dk_key_times), op = true)
    val minus = Key("${CalcOp.MINUS}", "${CalcOp.MINUS}", stringResource(R.string.dk_key_minus), op = true)
    val plus = Key("${CalcOp.PLUS}", "${CalcOp.PLUS}", stringResource(R.string.dk_key_plus), op = true)
    val backspace = Key(Calculator.KEY_BACKSPACE, "", stringResource(R.string.dk_key_backspace))
    val equals = Key(Calculator.KEY_EQUALS, "=", stringResource(R.string.dk_key_equals), op = true)
    val gap = 6.dp
    Column(
        Modifier
            .fillMaxWidth()
            .then(modifier)
            .testTag(KEYPAD_TAG),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        // Both parts are split 4 + 1 the same way, so the columns line up.
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            Row(Modifier.weight(4f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                listOf(digit('7'), digit('8'), digit('9'), divide).forEach { KeyButton(it, onKey) }
            }
            KeyButton(backspace, onKey)
        }
        Row(Modifier.height(KEY_HEIGHT * 3 + gap * 2), horizontalArrangement = Arrangement.spacedBy(gap)) {
            Column(Modifier.weight(4f), verticalArrangement = Arrangement.spacedBy(gap)) {
                listOf(
                    listOf(digit('4'), digit('5'), digit('6'), times),
                    listOf(digit('1'), digit('2'), digit('3'), minus),
                    listOf(
                        Key(Calculator.KEY_DOUBLE_ZERO, BnFormat.digits("00", bangla)),
                        digit('0'),
                        Key(Calculator.KEY_POINT, "."),
                        plus,
                    ),
                ).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) { row.forEach { KeyButton(it, onKey) } }
                }
            }
            KeyButton(equals, onKey, height = null)
        }
    }
}

private val KEY_HEIGHT: Dp = 50.dp

@Composable
private fun RowScope.KeyButton(key: Key, onKey: (String) -> Unit, height: Dp? = KEY_HEIGHT) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .weight(1f)
            .then(if (height == null) Modifier.fillMaxHeight() else Modifier.height(height))
            .clip(shape)
            .background(if (key.op) Dk.colors.mintPale else Dk.colors.card)
            .border(1.dp, Dk.colors.line, shape)
            .clickable(role = Role.Button) { onKey(key.id) }
            .then(
                if (key.description !=
                    null
                ) {
                    Modifier.semantics { contentDescription = key.description }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (key.id == Calculator.KEY_BACKSPACE) {
            Icon(DkIcons.Backspace, contentDescription = null, tint = Dk.colors.ink)
        } else {
            Text(
                key.label,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
                color = if (key.op) Dk.colors.primary else Dk.colors.ink,
            )
        }
    }
}

@Preview(name = "Keypad light", showBackground = true)
@Composable
private fun DkKeypadLight() = DokandarTheme(darkTheme = false) { DkKeypad(bangla = true, onKey = {}) }

@Preview(name = "Keypad dark", showBackground = true)
@Composable
private fun DkKeypadDark() = DokandarTheme(darkTheme = true) { DkKeypad(bangla = true, onKey = {}) }
