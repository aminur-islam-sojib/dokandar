package com.dokandar.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.then
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme

/**
 * The outlined field from the design (S02, S05): 56dp, 12dp corners, label on the border.
 * [error] replaces [supporting] and turns the border to the negative colour.
 */
@Composable
fun DkTextField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    supporting: String? = null,
    error: String? = null,
    maxLength: Int? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    inputTransformation: InputTransformation? = null,
    onKeyboardAction: (() -> Unit)? = null,
    multiLine: Boolean = false,
    /** Shown after the text, such as the unit beside a quantity (S16). */
    suffix: String? = null,
) {
    val limit = maxLength?.let { InputTransformation.maxLength(it) }
    val transformation = when {
        limit != null && inputTransformation != null -> limit.then(inputTransformation)
        else -> limit ?: inputTransformation
    }
    val c = Dk.colors
    OutlinedTextField(
        state = state,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        suffix = suffix?.let { { Text(it, color = c.muted) } },
        supportingText = (error ?: supporting)?.let { { Text(it) } },
        isError = error != null,
        lineLimits = if (multiLine) TextFieldLineLimits.MultiLine(3, 8) else TextFieldLineLimits.SingleLine,
        inputTransformation = transformation,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        onKeyboardAction = onKeyboardAction?.let { action -> { action() } },
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = MaterialTheme.shapes.medium,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = c.ink,
            unfocusedTextColor = c.ink,
            focusedBorderColor = c.primary,
            unfocusedBorderColor = c.muted,
            focusedLabelColor = c.primary,
            unfocusedLabelColor = c.muted,
            cursorColor = c.primary,
            errorBorderColor = c.negative,
            errorLabelColor = c.negative,
            errorSupportingTextColor = c.negative,
            errorCursorColor = c.negative,
            focusedSupportingTextColor = c.muted,
            unfocusedSupportingTextColor = c.muted,
            focusedPlaceholderColor = c.muted,
            unfocusedPlaceholderColor = c.muted,
        ),
    )
}

@Preview(showBackground = true)
@Composable
private fun DkTextFieldPreview() = DokandarTheme {
    DkTextField(rememberTextFieldState("সজীব স্টোর"), label = "দোকানের নাম *", supporting = "রসিদে ছাপা হবে")
}
