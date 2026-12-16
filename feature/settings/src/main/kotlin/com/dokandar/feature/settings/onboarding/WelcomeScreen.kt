package com.dokandar.feature.settings.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokandar.core.designsystem.component.Choice
import com.dokandar.core.designsystem.component.DkButton
import com.dokandar.core.designsystem.component.DkChoiceCards
import com.dokandar.core.designsystem.component.DkSnackbarHost
import com.dokandar.core.designsystem.component.DkTextButton
import com.dokandar.core.designsystem.component.DkWelcomeIllustration
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.core.domain.model.AppLanguage
import com.dokandar.feature.settings.R
import kotlinx.coroutines.launch

@Composable
internal fun WelcomeRoute(onStartClick: () -> Unit, viewModel: WelcomeViewModel = hiltViewModel()) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val restoreLater = stringResource(R.string.welcome_restore_later)
    WelcomeScreen(
        language = language,
        onLanguageSelect = viewModel::selectLanguage,
        onStartClick = onStartClick,
        // S18 restore arrives with backup (M6); until then say so instead of doing nothing.
        onRestoreClick = { scope.launch { snackbar.showSnackbar(restoreLater) } },
        snackbarHostState = snackbar,
    )
}

/** S01: app name, language choice, start, restore from backup. */
@Composable
fun WelcomeScreen(
    language: AppLanguage,
    onLanguageSelect: (AppLanguage) -> Unit,
    onStartClick: () -> Unit,
    onRestoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Box(
        modifier
            .fillMaxSize()
            .background(Dk.colors.background),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.xl, end = Spacing.xl, top = 48.dp, bottom = Spacing.xl),
        ) {
            DkWelcomeIllustration(stringResource(R.string.welcome_art))
            Text(
                stringResource(R.string.welcome_app_name),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.xl)
                    .semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                color = Dk.colors.ink,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.welcome_tagline),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = Dk.colors.muted,
                textAlign = TextAlign.Center,
            )
            Text(
                // Always both languages, so someone who reads only one can find the switch.
                stringResource(R.string.welcome_choose_language),
                modifier = Modifier.padding(top = 28.dp, bottom = 10.dp),
                style = MaterialTheme.typography.labelLarge,
                color = Dk.colors.muted,
            )
            DkChoiceCards(
                choices = listOf(
                    Choice(AppLanguage.BANGLA, "বাংলা", "অ আ ক খ"),
                    Choice(AppLanguage.ENGLISH, "English", "A B C"),
                ),
                selected = language,
                onSelect = onLanguageSelect,
            )
            Spacer(Modifier.weight(1f).height(Spacing.xl))
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                DkButton(
                    text = stringResource(R.string.welcome_start),
                    onClick = onStartClick,
                    modifier = Modifier.fillMaxWidth(),
                )
                DkTextButton(
                    text = stringResource(R.string.welcome_restore),
                    onClick = onRestoreClick,
                    modifier = Modifier.fillMaxWidth(),
                    icon = DkIcons.CloudUpload,
                )
                Text(
                    stringResource(R.string.welcome_offline_note),
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Dk.colors.muted,
                    textAlign = TextAlign.Center,
                )
            }
        }
        DkSnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).safeDrawingPadding())
    }
}

@Preview(name = "Light", showBackground = true, heightDp = 800)
@Composable
private fun WelcomeLight() = DokandarTheme(darkTheme = false) { WelcomeScreen(AppLanguage.BANGLA, {}, {}, {}) }

@Preview(name = "Dark", showBackground = true, heightDp = 800)
@Composable
private fun WelcomeDark() = DokandarTheme(darkTheme = true) { WelcomeScreen(AppLanguage.BANGLA, {}, {}, {}) }
