package com.dokandar.feature.stock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokandar.core.designsystem.component.DkBanner
import com.dokandar.core.designsystem.component.DkEmptyState
import com.dokandar.core.designsystem.component.DkFab
import com.dokandar.core.designsystem.component.DkSearchField
import com.dokandar.core.designsystem.component.DkSnackbarHost
import com.dokandar.core.designsystem.component.HIDDEN_AMOUNT
import com.dokandar.core.designsystem.component.showUndo
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.core.domain.model.BUILT_IN_UNITS
import com.dokandar.feature.stock.R
import com.dokandar.feature.stock.product.DeletedProduct
import kotlinx.coroutines.launch

const val STOCK_TOTAL_TAG = "stock_total"

/** Tag of a product row's quantity ("১০ বস্তা" or "স্টক শেষ"). */
fun stockQtyTag(productId: String) = "stock_qty_$productId"

/** Tag of a product row's value. */
fun stockValueTag(productId: String) = "stock_value_$productId"

/** A built-in unit in the app's language; a custom unit as the owner typed it. */
@Composable
fun unitLabel(name: String): String {
    val labels = stringArrayResource(R.array.stock_units)
    return BUILT_IN_UNITS.indexOf(name).takeIf { it in labels.indices }?.let { labels[it] } ?: name
}

@Composable
fun StockHomeRoute(
    onAddProduct: () -> Unit,
    onProductClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    deletedProduct: DeletedProduct? = null,
    onConsumeDeletedProduct: () -> Unit = {},
    viewModel: StockHomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val undo = stringResource(R.string.ledger_undo)
    val deletedText = deletedProduct?.let { stringResource(R.string.stock_product_deleted, it.name) }
    val consume by rememberUpdatedState(onConsumeDeletedProduct)
    LaunchedEffect(deletedProduct) {
        val deleted = deletedProduct ?: return@LaunchedEffect
        val message = deletedText ?: return@LaunchedEffect
        consume()
        // A scope that outlives this effect: clearing the key above would otherwise cancel the snackbar.
        scope.launch { if (snackbar.showUndo(message, undo)) viewModel.restoreProduct(deleted.id) }
    }
    Box(modifier.fillMaxSize()) {
        StockHomeScreen(
            state = state,
            query = viewModel.query,
            onEyeClick = viewModel::toggleAmounts,
            onAddProduct = onAddProduct,
            onProductClick = onProductClick,
        )
        DkSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 88.dp))
    }
}

/** S13: total stock value, search, product rows (quantity, unit, value) and the add button. */
@Composable
fun StockHomeScreen(
    state: StockUiState,
    query: TextFieldState,
    onEyeClick: () -> Unit,
    onAddProduct: () -> Unit,
    onProductClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(Dk.colors.background),
    ) {
        if (state is StockUiState.Ready) {
            Column(Modifier.fillMaxSize()) {
                TopBar(state.amountsHidden, onEyeClick)
                LazyColumn(Modifier.fillMaxSize()) {
                    item(key = "total") {
                        TotalCard(state, Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.l))
                    }
                    if (!state.hasProducts) {
                        item(key = "empty") {
                            DkEmptyState(
                                title = stringResource(R.string.stock_empty_title),
                                message = stringResource(R.string.stock_empty_message),
                            )
                        }
                    } else {
                        item(key = "search") {
                            DkSearchField(
                                query,
                                placeholder = stringResource(R.string.stock_search),
                                modifier = Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.m),
                            )
                        }
                        item(key = "rows") {
                            if (state.rows.isEmpty()) {
                                Text(
                                    stringResource(R.string.stock_no_match, state.query),
                                    modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.xl),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Dk.colors.muted,
                                )
                            } else {
                                ProductsCard(
                                    state.rows,
                                    hidden = state.amountsHidden,
                                    onProductClick = onProductClick,
                                    modifier = Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.m),
                                )
                            }
                        }
                    }
                    item(key = "tip") {
                        DkBanner(
                            stringResource(R.string.stock_tip),
                            modifier = Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.m),
                        )
                    }
                    item(key = "fab-space") { Spacer(Modifier.heightIn(min = 96.dp)) }
                }
            }
            DkFab(
                text = stringResource(R.string.stock_add),
                onClick = onAddProduct,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(Spacing.l),
            )
        }
    }
}

@Composable
private fun TopBar(hidden: Boolean, onEyeClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Dk.colors.card)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(start = Spacing.l, end = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.stock_title),
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                color = Dk.colors.ink,
            )
            IconButton(onClick = onEyeClick) {
                Icon(
                    imageVector = if (hidden) DkIcons.EyeOff else DkIcons.Eye,
                    contentDescription = stringResource(
                        if (hidden) R.string.stock_show_amounts else R.string.stock_hide_amounts,
                    ),
                    tint = Dk.colors.ink,
                )
            }
        }
        HorizontalDivider(color = Dk.colors.line)
    }
}

@Composable
private fun TotalCard(state: StockUiState.Ready, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .background(Dk.colors.greenCard, MaterialTheme.shapes.medium)
            .padding(Spacing.l),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.stock_total),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = Dk.colors.onGreenCard,
            )
            Text(
                if (state.amountsHidden) HIDDEN_AMOUNT else state.total,
                modifier = Modifier.testTag(STOCK_TOTAL_TAG),
                fontSize = 28.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.SemiBold,
                color = Dk.colors.onGreenCard,
            )
        }
        Text(
            stringResource(R.string.stock_count, state.count),
            modifier = Modifier.padding(start = Spacing.s, bottom = Spacing.xs),
            fontSize = 13.sp,
            color = Dk.colors.onGreenCard,
        )
    }
}

@Composable
private fun ProductsCard(
    rows: List<ProductRowUi>,
    hidden: Boolean,
    onProductClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val open = stringResource(R.string.stock_open_product)
    Column(
        modifier
            .fillMaxWidth()
            .background(Dk.colors.card, MaterialTheme.shapes.medium)
            .border(1.dp, Dk.colors.line, MaterialTheme.shapes.medium),
    ) {
        rows.forEachIndexed { i, row ->
            if (i > 0) HorizontalDivider(color = Dk.colors.line)
            ProductRow(row, hidden, open, onClick = { onProductClick(row.id) })
        }
    }
}

@Composable
private fun ProductRow(row: ProductRowUi, hidden: Boolean, openLabel: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clickable(onClickLabel = openLabel, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(Dk.colors.mintLight, MaterialTheme.shapes.small),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                DkIcons.Stock,
                contentDescription = null,
                tint = Dk.colors.primaryDark,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                row.name,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = Dk.colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                when {
                    row.lastMove == null -> stringResource(R.string.stock_no_moves)
                    row.lastMove.stockIn -> stringResource(R.string.stock_last_in, row.lastMove.date)
                    else -> stringResource(R.string.stock_last_out, row.lastMove.date)
                },
                fontSize = 12.sp,
                color = Dk.colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            if (row.outOfStock) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .background(Dk.colors.guestDot, CircleShape),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.stock_out),
                        modifier = Modifier.testTag(stockQtyTag(row.id)),
                        fontSize = 14.sp,
                        color = Dk.colors.muted,
                    )
                }
            } else {
                Text(
                    stringResource(R.string.stock_qty_unit, row.quantity, unitLabel(row.unit)),
                    modifier = Modifier.testTag(stockQtyTag(row.id)),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Dk.colors.ink,
                )
                Text(
                    if (hidden) HIDDEN_AMOUNT else row.value,
                    modifier = Modifier.testTag(stockValueTag(row.id)),
                    fontSize = 12.sp,
                    color = Dk.colors.muted,
                )
            }
        }
    }
}

private val previewState = StockUiState.Ready(
    total = "৳৪,২৯০",
    count = "৪",
    hasProducts = true,
    rows = listOf(
        ProductRowUi("1", "চাউল", "১০", "বস্তা", "৳৬০০", false, LastMoveUi(false, "১৫ ডিসে")),
        ProductRowUi("2", "ডাল", "১৫", "কেজি", "৳১,৬৫০", false, LastMoveUi(true, "১২ ডিসে")),
        ProductRowUi("3", "সয়াবিন তেল", "১২", "লিটার", "৳২,০৪০", false, LastMoveUi(true, "১০ ডিসে")),
        ProductRowUi("4", "চিনি", "০", "কেজি", "৳০", true, LastMoveUi(false, "৯ ডিসে")),
    ),
    query = "",
    amountsHidden = false,
)

@Preview(name = "Light", showBackground = true, heightDp = 800)
@Composable
private fun StockHomeScreenLight() = DokandarTheme(darkTheme = false) {
    StockHomeScreen(previewState, remember { TextFieldState() }, {}, {}, {})
}

@Preview(name = "Dark", showBackground = true, heightDp = 800)
@Composable
private fun StockHomeScreenDark() = DokandarTheme(darkTheme = true) {
    StockHomeScreen(previewState, remember { TextFieldState() }, {}, {}, {})
}

@Preview(name = "Empty", showBackground = true, heightDp = 800)
@Composable
private fun StockHomeScreenEmpty() = DokandarTheme(darkTheme = false) {
    StockHomeScreen(
        previewState.copy(total = "৳০", count = "০", hasProducts = false, rows = emptyList()),
        remember { TextFieldState() },
        {},
        {},
        {},
    )
}
