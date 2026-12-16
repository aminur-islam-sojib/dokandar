package com.dokandar.app.debug

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokandar.app.R
import com.dokandar.core.data.seed.SeedResult
import com.dokandar.core.designsystem.component.DkButton
import com.dokandar.core.designsystem.component.DkOutlineButton
import com.dokandar.core.designsystem.component.DkTextButton
import com.dokandar.core.designsystem.component.DkTotalsCard
import com.dokandar.core.designsystem.component.TotalItem
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.model.HomeTotals

@Composable
internal fun DebugMenuRoute(onBack: () -> Unit, viewModel: DebugMenuViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DebugMenuContent(
        state,
        onDemoClick = viewModel::seedDemo,
        onStressClick = viewModel::seedStress,
        onBackClick = onBack,
    )
}

@Composable
internal fun DebugMenuContent(
    state: DebugMenuState,
    onDemoClick: () -> Unit,
    onStressClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Dk.colors.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        Text(
            stringResource(R.string.debug_title),
            style = MaterialTheme.typography.headlineSmall,
            color = Dk.colors.ink,
        )
        Text(
            stringResource(R.string.debug_active_shop, state.shopName ?: stringResource(R.string.debug_no_shop)),
            style = MaterialTheme.typography.bodyLarge,
            color = Dk.colors.ink,
        )
        state.totals?.let { totals ->
            DkTotalsCard(
                start = TotalItem(stringResource(R.string.debug_total_pabo), BnFormat.money(totals.totalPabo), ""),
                end = TotalItem(stringResource(R.string.debug_total_debo), BnFormat.money(totals.totalDebo), ""),
            )
        }
        DkButton(
            text = stringResource(R.string.debug_seed_demo),
            onClick = onDemoClick,
            enabled = !state.running,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            stringResource(R.string.debug_seed_demo_hint),
            style = MaterialTheme.typography.bodySmall,
            color = Dk.colors.muted,
        )
        DkOutlineButton(
            text = stringResource(R.string.debug_seed_stress),
            onClick = onStressClick,
            enabled = !state.running,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            stringResource(R.string.debug_seed_stress_hint),
            style = MaterialTheme.typography.bodySmall,
            color = Dk.colors.muted,
        )
        when {
            state.running -> Text(stringResource(R.string.debug_running), color = Dk.colors.muted)
            state.error != null -> Text(stringResource(R.string.debug_failed, state.error), color = Dk.colors.negative)
            state.lastResult != null -> ResultLine(state.lastResult)
        }
        DkTextButton(text = stringResource(R.string.debug_back), onClick = onBackClick)
    }
}

@Composable
private fun ResultLine(result: SeedResult, modifier: Modifier = Modifier) {
    val text = if (!result.inserted) {
        stringResource(R.string.debug_already_there)
    } else {
        val n = { v: Int -> BnFormat.digits(BnFormat.groupLakh(v.toLong()), bangla = true) }
        listOf(
            pluralStringResource(R.plurals.debug_parties, result.parties, n(result.parties)),
            pluralStringResource(
                R.plurals.debug_entries,
                result.partyEntries + result.cashEntries,
                n(result.partyEntries + result.cashEntries),
            ),
            pluralStringResource(R.plurals.debug_products, result.products, n(result.products)),
            stringResource(R.string.debug_millis, n(result.millis.toInt())),
        ).joinToString(" · ")
    }
    Text(text, modifier = modifier, style = MaterialTheme.typography.bodyMedium, color = Dk.colors.ink)
}

private val previewState = DebugMenuState(
    shopName = "সজীব স্টোর",
    totals = HomeTotals(totalPabo = 30_000, totalDebo = 30_000),
    lastResult = SeedResult("demo", 2, 2, 2, 1, 2, millis = 48),
)

@Preview(name = "Light", showBackground = true)
@Composable
private fun DebugMenuLight() = DokandarTheme(darkTheme = false) { DebugMenuContent(previewState, {}, {}, {}) }

@Preview(name = "Dark", showBackground = true)
@Composable
private fun DebugMenuDark() = DokandarTheme(darkTheme = true) { DebugMenuContent(previewState, {}, {}, {}) }
