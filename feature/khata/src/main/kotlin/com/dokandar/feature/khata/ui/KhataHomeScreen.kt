package com.dokandar.feature.khata.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokandar.core.designsystem.component.AmountTone
import com.dokandar.core.designsystem.component.DkAmount
import com.dokandar.core.designsystem.component.DkAvatar
import com.dokandar.core.designsystem.component.DkEmptyState
import com.dokandar.core.designsystem.component.DkFab
import com.dokandar.core.designsystem.component.DkFilterChip
import com.dokandar.core.designsystem.component.DkHeroHeader
import com.dokandar.core.designsystem.component.DkSearchField
import com.dokandar.core.designsystem.component.DkSnackbarHost
import com.dokandar.core.designsystem.component.DkTotalsCard
import com.dokandar.core.designsystem.component.TotalItem
import com.dokandar.core.designsystem.component.showUndo
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.format.RelativeTime
import com.dokandar.core.domain.model.BalanceSide
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.rules.PartyCounts
import com.dokandar.core.domain.rules.PartyFilter
import com.dokandar.core.domain.rules.PartySort
import com.dokandar.feature.khata.R
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** Test tag of the party list, for scrolling in UI tests. */
const val KHATA_LIST_TAG = "khata_list"

/**
 * S03/S04 route. [onAddPartyClick] and [onPartyClick] open S05 and S06; until those screens
 * exist (M2.3, M2.4) a null callback shows a "coming in the next update" note.
 */
@Composable
fun KhataHomeRoute(
    modifier: Modifier = Modifier,
    onAddPartyClick: (() -> Unit)? = null,
    onPartyClick: ((String) -> Unit)? = null,
    deletedParty: Pair<String, String>? = null,
    onConsumeDeletedParty: () -> Unit = {},
    viewModel: KhataHomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val nextStep = stringResource(R.string.khata_next_step)
    val resources = LocalResources.current
    val undo = stringResource(R.string.undo)
    val consumeDeleted by rememberUpdatedState(onConsumeDeletedParty)
    LaunchedEffect(deletedParty) {
        val (id, name) = deletedParty ?: return@LaunchedEffect
        consumeDeleted()
        val message = resources.getString(R.string.party_deleted, name)
        scope.launch { if (snackbar.showUndo(message, undo)) viewModel.restoreParty(id) }
    }
    val later: () -> Unit = { scope.launch { snackbar.showSnackbar(nextStep) } }
    Box(modifier.fillMaxSize()) {
        KhataHomeScreen(
            state = state,
            query = viewModel.query,
            onEyeClick = viewModel::toggleAmounts,
            onFilterChange = viewModel::setFilter,
            onSortChange = viewModel::setSort,
            onAddPartyClick = onAddPartyClick ?: later,
            onPartyClick = onPartyClick ?: { later() },
        )
        DkSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 88.dp))
    }
}

@Composable
fun KhataHomeScreen(
    state: KhataHomeUiState,
    query: TextFieldState,
    onEyeClick: () -> Unit,
    onFilterChange: (PartyFilter) -> Unit,
    onSortChange: (PartySort) -> Unit,
    onAddPartyClick: () -> Unit,
    onPartyClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(Dk.colors.background),
    ) {
        if (state is KhataHomeUiState.Ready) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(KHATA_LIST_TAG),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                item(key = "header", contentType = "header") { Header(state, onEyeClick) }
                if (!state.hasParties) {
                    item(key = "empty", contentType = "empty") {
                        DkEmptyState(
                            title = stringResource(R.string.khata_empty_title),
                            message = stringResource(R.string.khata_empty_message),
                            illustrationLabel = stringResource(R.string.khata_empty_art),
                            modifier = Modifier.padding(top = Spacing.l),
                        )
                    }
                } else {
                    item(key = "controls", contentType = "controls") {
                        Controls(state, query, onFilterChange, onSortChange)
                    }
                    if (state.rows.isEmpty()) {
                        item(key = "no_results", contentType = "no_results") {
                            Text(
                                stringResource(R.string.khata_no_results),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(Spacing.xl),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Dk.colors.muted,
                            )
                        }
                    }
                    itemsIndexed(state.rows, key = { _, row -> row.id }, contentType = { _, _ -> "party" }) { i, row ->
                        PartyRow(
                            row = row,
                            bangla = state.bangla,
                            hidden = state.amountsHidden,
                            first = i == 0,
                            last = i == state.rows.lastIndex,
                            onClick = { onPartyClick(row.id) },
                        )
                    }
                }
            }
            DkFab(
                text = stringResource(R.string.khata_add_party),
                onClick = onAddPartyClick,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(Spacing.l),
            )
        }
    }
}

@Composable
private fun Header(state: KhataHomeUiState.Ready, onEyeClick: () -> Unit) {
    DkHeroHeader(
        shopName = state.shopName,
        subtitle = stringResource(R.string.khata_today, BnFormat.dayMonth(state.today, state.bangla)),
        amountsHidden = state.amountsHidden,
        onEyeClick = onEyeClick,
        hideLabel = stringResource(R.string.khata_hide_amounts),
        showLabel = stringResource(R.string.khata_show_amounts),
    ) {
        DkTotalsCard(
            start = TotalItem(
                stringResource(R.string.khata_total_pabo),
                state.totalPabo,
                stringResource(R.string.khata_total_pabo_caption),
            ),
            end = TotalItem(
                stringResource(R.string.khata_total_debo),
                state.totalDebo,
                stringResource(R.string.khata_total_debo_caption),
            ),
            hidden = state.amountsHidden,
        )
    }
}

@Composable
private fun Controls(
    state: KhataHomeUiState.Ready,
    query: TextFieldState,
    onFilterChange: (PartyFilter) -> Unit,
    onSortChange: (PartySort) -> Unit,
) {
    Column(Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.l, bottom = Spacing.s)) {
        DkSearchField(query, placeholder = stringResource(R.string.khata_search))
        Row(
            modifier = Modifier.padding(top = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .semantics { selectableGroup() },
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                PartyFilter.entries.forEach { f ->
                    DkFilterChip(
                        label = stringResource(f.label),
                        selected = state.filter == f,
                        onClick = { onFilterChange(f) },
                    )
                }
            }
            SortMenu(state.sort, onSortChange)
        }
        Row(Modifier.fillMaxWidth()) {
            Text(
                stringResource(
                    R.string.khata_counts,
                    BnFormat.digits("${state.counts.customers}", state.bangla),
                    BnFormat.digits("${state.counts.suppliers}", state.bangla),
                ),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = Dk.colors.muted,
            )
            Text(stringResource(state.sort.label), style = MaterialTheme.typography.bodySmall, color = Dk.colors.muted)
        }
    }
}

@Composable
private fun SortMenu(sort: PartySort, onSortChange: (PartySort) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(DkIcons.Sort, contentDescription = stringResource(R.string.khata_sort), tint = Dk.colors.ink)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = Dk.colors.card) {
            PartySort.entries.forEach { s ->
                DropdownMenuItem(
                    text = { Text(stringResource(s.label), color = Dk.colors.ink) },
                    onClick = {
                        onSortChange(s)
                        open = false
                    },
                    trailingIcon = if (s == sort) {
                        { Icon(DkIcons.Check, contentDescription = null, tint = Dk.colors.primary) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun PartyRow(
    row: PartyRowUi,
    bangla: Boolean,
    hidden: Boolean,
    first: Boolean,
    last: Boolean,
    onClick: () -> Unit,
) {
    val radius = 16.dp
    val shape = RoundedCornerShape(
        topStart = if (first) radius else 0.dp,
        topEnd = if (first) radius else 0.dp,
        bottomStart = if (last) radius else 0.dp,
        bottomEnd = if (last) radius else 0.dp,
    )
    Column(
        Modifier
            .padding(horizontal = Spacing.l)
            .clip(shape)
            .background(Dk.colors.card)
            .border(1.dp, Dk.colors.line, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            DkAvatar(row.name)
            Column(Modifier.weight(1f)) {
                Text(
                    row.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Dk.colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(
                        R.string.khata_row_subtitle,
                        stringResource(
                            if (row.type ==
                                PartyType.CUSTOMER
                            ) {
                                R.string.khata_type_customer
                            } else {
                                R.string.khata_type_supplier
                            },
                        ),
                        relativeText(row.lastActivity, bangla),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = Dk.colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            when (row.side) {
                BalanceSide.PABO -> DkAmount(
                    row.amount,
                    stringResource(R.string.khata_pabo),
                    AmountTone.Gave,
                    hidden = hidden,
                )

                BalanceSide.DEBO -> DkAmount(
                    row.amount,
                    stringResource(R.string.khata_debo),
                    AmountTone.Got,
                    hidden = hidden,
                )

                BalanceSide.SETTLED -> DkAmount(
                    row.amount,
                    stringResource(R.string.khata_settled),
                    AmountTone.Neutral,
                    hidden = hidden,
                )
            }
        }
        if (!last) HorizontalDivider(color = Dk.colors.line)
    }
}

@Composable
internal fun relativeText(time: RelativeTime, bangla: Boolean): String {
    fun n(value: Long) = BnFormat.digits("$value", bangla)
    return when (time) {
        RelativeTime.JustNow -> stringResource(R.string.time_just_now)

        is RelativeTime.MinutesAgo -> pluralStringResource(
            R.plurals.time_minutes_ago,
            time.minutes.toInt(),
            n(time.minutes),
        )

        is RelativeTime.HoursAgo -> pluralStringResource(R.plurals.time_hours_ago, time.hours.toInt(), n(time.hours))

        RelativeTime.Yesterday -> stringResource(R.string.time_yesterday)

        is RelativeTime.DaysAgo -> pluralStringResource(R.plurals.time_days_ago, time.days, n(time.days.toLong()))

        is RelativeTime.On -> BnFormat.shortDate(time.date, bangla)
    }
}

private val PartyFilter.label: Int
    get() = when (this) {
        PartyFilter.ALL -> R.string.khata_filter_all
        PartyFilter.CUSTOMERS -> R.string.khata_filter_customers
        PartyFilter.SUPPLIERS -> R.string.khata_filter_suppliers
    }

private val PartySort.label: Int
    get() = when (this) {
        PartySort.RECENT -> R.string.khata_sort_recent
        PartySort.AMOUNT -> R.string.khata_sort_amount
        PartySort.NAME -> R.string.khata_sort_name
    }

private val previewRows = listOf(
    PartyRowUi("1", "প্রাণ", PartyType.SUPPLIER, "৳৩০০", BalanceSide.DEBO, RelativeTime.HoursAgo(2)),
    PartyRowUi("2", "রহিম", PartyType.CUSTOMER, "৳১,২০০", BalanceSide.PABO, RelativeTime.Yesterday),
    PartyRowUi("3", "সাদিক", PartyType.CUSTOMER, "৳৪৫০", BalanceSide.PABO, RelativeTime.DaysAgo(3)),
    PartyRowUi("4", "করিম", PartyType.CUSTOMER, "৳০", BalanceSide.SETTLED, RelativeTime.On(LocalDate(2026, 12, 1))),
)

private fun previewState(rows: List<PartyRowUi>) = KhataHomeUiState.Ready(
    shopName = "সজীব স্টোর",
    today = LocalDate(2026, 12, 15),
    bangla = true,
    totalPabo = if (rows.isEmpty()) "৳০" else "৳১,৬৫০",
    totalDebo = if (rows.isEmpty()) "৳০" else "৳৩০০",
    counts = PartyCounts(
        customers = rows.count { it.type == PartyType.CUSTOMER },
        suppliers = rows.count {
            it.type ==
                PartyType.SUPPLIER
        },
    ),
    hasParties = rows.isNotEmpty(),
    rows = rows,
    filter = PartyFilter.ALL,
    sort = PartySort.RECENT,
    amountsHidden = false,
)

@Composable
private fun Preview(rows: List<PartyRowUi>) {
    KhataHomeScreen(
        state = previewState(rows),
        query = remember { TextFieldState() },
        onEyeClick = {},
        onFilterChange = {},
        onSortChange = {},
        onAddPartyClick = {},
        onPartyClick = {},
    )
}

@Preview(name = "S04 light", showBackground = true, heightDp = 780)
@Composable
private fun KhataHomeLight() = DokandarTheme(darkTheme = false) { Preview(previewRows) }

@Preview(name = "S04 dark", showBackground = true, heightDp = 780)
@Composable
private fun KhataHomeDark() = DokandarTheme(darkTheme = true) { Preview(previewRows) }

@Preview(name = "S03 light", showBackground = true, heightDp = 780)
@Composable
private fun KhataEmptyLight() = DokandarTheme(darkTheme = false) { Preview(emptyList()) }

@Preview(name = "S03 dark", showBackground = true, heightDp = 780)
@Composable
private fun KhataEmptyDark() = DokandarTheme(darkTheme = true) { Preview(emptyList()) }
