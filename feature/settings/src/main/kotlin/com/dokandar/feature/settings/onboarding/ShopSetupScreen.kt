package com.dokandar.feature.settings.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokandar.core.designsystem.component.DkButton
import com.dokandar.core.designsystem.component.DkTextField
import com.dokandar.core.designsystem.component.DkTopBar
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.core.domain.rules.Limits
import com.dokandar.feature.settings.R

/** Digits in either script, and the separators people type in phone numbers. */
private val PhoneChars = InputTransformation {
    val bad = asCharSequence().any { !(it.isDigit() || it in "০১২৩৪৫৬৭৮৯+- ") }
    if (bad || length > 16) revertAllChanges()
}

@Composable
internal fun ShopSetupRoute(
    onBackClick: () -> Unit,
    onFinish: () -> Unit,
    viewModel: ShopSetupViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val finish by rememberUpdatedState(onFinish)
    LaunchedEffect(viewModel) { viewModel.saved.collect { finish() } }
    ShopSetupScreen(
        name = viewModel.name,
        phone = viewModel.phone,
        state = state,
        onSaveClick = viewModel::save,
        onBackClick = onBackClick,
    )
}

/** S02: shop name (required, 1–60) and phone (optional, 11 digits starting with 01). */
@Composable
fun ShopSetupScreen(
    name: TextFieldState,
    phone: TextFieldState,
    state: ShopSetupUiState,
    onSaveClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(Dk.colors.background)
            .imePadding()
            .navigationBarsPadding(),
    ) {
        DkTopBar(
            title = stringResource(R.string.shop_setup_title),
            onBackClick = onBackClick,
            backLabel = stringResource(R.string.action_back),
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.xl, end = Spacing.xl, top = Spacing.l),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(R.string.shop_setup_heading),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    color = Dk.colors.ink,
                )
                Text(
                    stringResource(R.string.shop_setup_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Dk.colors.muted,
                )
            }
            DkTextField(
                state = name,
                label = stringResource(R.string.shop_setup_name_label),
                maxLength = Limits.MAX_NAME_LENGTH,
            )
            DkTextField(
                state = phone,
                label = stringResource(R.string.shop_setup_phone_label),
                placeholder = stringResource(R.string.shop_setup_phone_placeholder),
                supporting = stringResource(R.string.shop_setup_phone_hint),
                error = if (state.phoneInvalid) stringResource(R.string.shop_setup_phone_error) else null,
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Done,
                inputTransformation = PhoneChars,
                onKeyboardAction = onSaveClick,
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Dk.colors.mintPale, MaterialTheme.shapes.medium)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(DkIcons.Lock, contentDescription = null, tint = Dk.colors.primary, modifier = Modifier.size(22.dp))
                Text(
                    stringResource(R.string.shop_setup_privacy),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Dk.colors.ink,
                )
            }
            Spacer(Modifier.weight(1f))
        }
        DkButton(
            text = stringResource(R.string.shop_setup_save),
            onClick = onSaveClick,
            enabled = name.text.isNotBlank() && !state.saving,
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.xl),
        )
    }
}

@Preview(name = "Light", showBackground = true, heightDp = 800)
@Composable
private fun ShopSetupLight() = DokandarTheme(darkTheme = false) {
    ShopSetupScreen(rememberTextFieldState("সজীব স্টোর"), rememberTextFieldState(), ShopSetupUiState(), {}, {})
}

@Preview(name = "Dark", showBackground = true, heightDp = 800)
@Composable
private fun ShopSetupDark() = DokandarTheme(darkTheme = true) {
    ShopSetupScreen(rememberTextFieldState(), rememberTextFieldState("০১৭১"), ShopSetupUiState(phoneInvalid = true), {
    }, {})
}
