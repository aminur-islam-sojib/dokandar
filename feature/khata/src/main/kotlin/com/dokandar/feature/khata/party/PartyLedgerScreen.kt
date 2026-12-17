package com.dokandar.feature.khata.party

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokandar.core.designsystem.component.AmountTone
import com.dokandar.core.designsystem.component.DkAvatar
import com.dokandar.core.designsystem.component.DkEntryButtons
import com.dokandar.core.designsystem.component.DkSnackbarHost
import com.dokandar.core.designsystem.component.DkTag
import com.dokandar.core.designsystem.component.HIDDEN_AMOUNT
import com.dokandar.core.designsystem.component.color
import com.dokandar.core.designsystem.component.showUndo
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.core.domain.format.RelativeTime
import com.dokandar.core.domain.model.BalanceSide
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.rules.smsNumber
import com.dokandar.core.domain.rules.whatsAppNumber
import com.dokandar.feature.khata.R
import com.dokandar.feature.khata.share.ShareIntents
import com.dokandar.feature.khata.share.reminderMessage
import com.dokandar.feature.khata.ui.relativeText
import kotlinx.coroutines.launch

/** Width of the দিলাম and পেলাম columns, as in the design. */
private val AmountColumn = 76.dp

/** What S06 can ask for besides going back. Each null action shows the "next update" note. */
data class PartyLedgerActions(
    val onBack: () -> Unit = {},
    val onEdit: () -> Unit = {},
    val onCall: (String) -> Unit = {},
    val onGave: (() -> Unit)? = null,
    val onGot: (() -> Unit)? = null,
    val onWhatsApp: (() -> Unit)? = null,
    val onTagada: (() -> Unit)? = null,
    val onStatement: (() -> Unit)? = null,
    val onDelete: (() -> Unit)? = null,
    /** Opens an entry in S07 to edit or delete it (US-08). */
    val onOpenEntry: (String) -> Unit = {},
    /** The "এডিট করা" tag: shows the entry's earlier values (R-D3). */
    val onHistory: (String) -> Unit = {},
    val onNotReady: () -> Unit = {},
)

/**
 * S06 route. দিলাম / পেলাম open S07, and so does tapping an entry (to edit or delete it). The
 * statement shows a "next update" note until M6.1. [deletedTxn] is an entry S07 just deleted:
 * S06 offers আনডু for it for 5 seconds, then calls [onConsumeDeletedTxn].
 */
@Composable
fun PartyLedgerRoute(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onAddEntry: (partyId: String, focusGot: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onOpenEntry: (partyId: String, txnId: String) -> Unit = { _, _ -> },
    onPartyDelete: (partyId: String, name: String) -> Unit = { _, _ -> },
    deletedTxn: String? = null,
    deletedOwnerIn: String? = null,
    onConsumeDeletedTxn: () -> Unit = {},
    viewModel: PartyLedgerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val back by rememberUpdatedState(onBack)
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val nextStep = stringResource(R.string.khata_next_step)
    val noWhatsApp = stringResource(R.string.share_no_whatsapp)
    val noApp = stringResource(R.string.share_no_app)
    val shareTitle = stringResource(R.string.tagada_title)
    val entryDeleted = stringResource(R.string.entry_deleted)
    val undo = stringResource(R.string.undo)
    var tagada by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val history by viewModel.history.collectAsStateWithLifecycle()
    val ready = state as? PartyLedgerUiState.Ready
    val deleted by rememberUpdatedState(onPartyDelete)
    fun say(text: String) {
        scope.launch { snackbar.showSnackbar(text) }
    }
    LaunchedEffect(state) { if (state is PartyLedgerUiState.Gone && !viewModel.deletedHere) back() }
    LaunchedEffect(viewModel) { viewModel.partyDeleted.collect { deleted(viewModel.partyId, it) } }
    val consumeDeleted by rememberUpdatedState(onConsumeDeletedTxn)
    LaunchedEffect(deletedTxn) {
        val id = deletedTxn ?: return@LaunchedEffect
        val ownerIn = deletedOwnerIn
        consumeDeleted()
        // A scope that outlives this effect: clearing the key above would otherwise cancel the snackbar.
        scope.launch { if (snackbar.showUndo(entryDeleted, undo)) viewModel.restoreTxn(id, ownerIn) }
    }
    Box(modifier.fillMaxSize()) {
        PartyLedgerScreen(
            state = state,
            actions = PartyLedgerActions(
                onBack = onBack,
                onEdit = { onEdit(viewModel.partyId) },
                onGave = { onAddEntry(viewModel.partyId, false) },
                onGot = { onAddEntry(viewModel.partyId, true) },
                // ACTION_DIAL opens the dialler with the number filled in; it needs no permission.
                onCall = { number ->
                    try {
                        context.startActivity(Intent(Intent.ACTION_DIAL, "tel:$number".toUri()))
                    } catch (_: ActivityNotFoundException) {
                        scope.launch { snackbar.showSnackbar(nextStep) }
                    }
                },
                // WhatsApp opens a chat with the party; with no phone it asks for one first.
                onWhatsApp = {
                    val number = whatsAppNumber(ready?.dialNumber)
                    when {
                        number == null -> onEdit(viewModel.partyId)
                        !ShareIntents.whatsApp(context, number, null) -> say(noWhatsApp)
                    }
                },
                onTagada = { tagada = true },
                onDelete = { confirmDelete = true },
                onOpenEntry = { onOpenEntry(viewModel.partyId, it) },
                onHistory = viewModel::showHistory,
                onNotReady = { say(nextStep) },
            ),
        )
        val amount = ready?.reminderAmount
        if (tagada && ready != null && amount != null) {
            TagadaDialog(
                message = reminderMessage(
                    LocalResources.current,
                    name = ready.name,
                    shop = ready.shopName,
                    amount = amount,
                    paymentNumber = ready.paymentNumber,
                    bangla = ready.bangla,
                ),
                onWhatsApp = { text ->
                    tagada = false
                    val sent = ShareIntents.whatsApp(context, whatsAppNumber(ready.dialNumber), text) ||
                        ShareIntents.shareText(context, text, shareTitle)
                    if (!sent) say(noApp)
                },
                onSms = { text ->
                    tagada = false
                    if (!ShareIntents.sms(context, smsNumber(ready.dialNumber), text)) say(noApp)
                },
                onDismiss = { tagada = false },
            )
        }
        if (confirmDelete && ready != null) {
            PartyDeleteDialog(
                state = ready,
                onConfirm = {
                    confirmDelete = false
                    viewModel.deleteParty()
                },
                onDismiss = { confirmDelete = false },
            )
        }
        history?.let { EntryHistoryDialog(it, onDismiss = viewModel::closeHistory) }
        DkSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp))
    }
}

@Composable
fun PartyLedgerScreen(state: PartyLedgerUiState, actions: PartyLedgerActions, modifier: Modifier = Modifier) {
    val ready = state as? PartyLedgerUiState.Ready
    Column(
        modifier
            .fillMaxSize()
            .background(Dk.colors.background),
    ) {
        LedgerTopBar(ready, actions)
        if (ready == null) return@Column
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = Spacing.l, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item(key = "header", contentType = "header") { BalanceCard(ready, actions) }
            if (ready.lines.isEmpty()) {
                item(key = "empty", contentType = "empty") {
                    Text(
                        stringResource(R.string.ledger_no_entries),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = Spacing.xl),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Dk.colors.muted,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                item(key = "columns", contentType = "columns") { ColumnHeads() }
                itemsIndexed(ready.lines, key = { _, l -> l.key }, contentType = { _, _ -> "line" }) { i, line ->
                    LedgerLine(line, ready.amountsHidden, first = i == 0, actions = actions)
                }
                item(key = "totals", contentType = "totals") { TotalsRow(ready) }
            }
        }
        DkEntryButtons(
            gaveText = stringResource(R.string.ledger_gave),
            gotText = stringResource(R.string.ledger_got),
            onGaveClick = actions.onGave ?: actions.onNotReady,
            onGotClick = actions.onGot ?: actions.onNotReady,
            modifier = Modifier
                .fillMaxWidth()
                .background(Dk.colors.card)
                .navigationBarsPadding()
                .padding(start = Spacing.l, end = Spacing.l, top = Spacing.m, bottom = Spacing.l),
        )
    }
}

@Composable
private fun LedgerTopBar(state: PartyLedgerUiState.Ready?, actions: PartyLedgerActions) {
    Column(Modifier.background(Dk.colors.card)) {
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .heightIn(min = 64.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IconButton(onClick = actions.onBack) {
                Icon(DkIcons.Back, contentDescription = stringResource(R.string.ledger_back), tint = Dk.colors.ink)
            }
            if (state == null) return@Row
            DkAvatar(state.name)
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 4.dp),
            ) {
                Text(
                    state.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Dk.colors.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val type = stringResource(
                    if (state.type ==
                        PartyType.CUSTOMER
                    ) {
                        R.string.khata_type_customer
                    } else {
                        R.string.khata_type_supplier
                    },
                )
                Text(
                    if (state.phone == null) type else stringResource(R.string.khata_row_subtitle, type, state.phone),
                    style = MaterialTheme.typography.bodySmall,
                    color = Dk.colors.muted,
                )
            }
            OverflowMenu(actions)
        }
        HorizontalDivider(color = Dk.colors.line)
    }
}

@Composable
private fun OverflowMenu(actions: PartyLedgerActions) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(DkIcons.More, contentDescription = stringResource(R.string.ledger_more), tint = Dk.colors.ink)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = Dk.colors.card) {
            MenuItem(DkIcons.Document, stringResource(R.string.ledger_menu_statement), Dk.colors.ink) {
                open = false
                (actions.onStatement ?: actions.onNotReady)()
            }
            MenuItem(DkIcons.Edit, stringResource(R.string.ledger_edit), Dk.colors.ink) {
                open = false
                actions.onEdit()
            }
            MenuItem(DkIcons.Delete, stringResource(R.string.ledger_menu_delete), Dk.colors.gave) {
                open = false
                (actions.onDelete ?: actions.onNotReady)()
            }
        }
    }
}

@Composable
private fun MenuItem(icon: ImageVector, label: String, color: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, color = color, style = MaterialTheme.typography.bodyLarge) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp)) },
        onClick = onClick,
    )
}

@Composable
private fun BalanceCard(state: PartyLedgerUiState.Ready, actions: PartyLedgerActions) {
    val tone = state.side.tone
    Column(
        Modifier
            .fillMaxWidth()
            .background(Dk.colors.card, MaterialTheme.shapes.medium)
            .border(1.dp, Dk.colors.line, MaterialTheme.shapes.medium)
            .padding(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(
                Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {},
            ) {
                Text(
                    stringResource(state.side.headerWord),
                    style = MaterialTheme.typography.labelLarge,
                    color = tone.color(),
                )
                Text(
                    if (state.amountsHidden) HIDDEN_AMOUNT else state.balance,
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp, lineHeight = 34.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = tone.color(),
                )
            }
            state.lastEntry?.let {
                Text(
                    stringResource(R.string.ledger_last_entry, relativeText(it, state.bangla)),
                    style = MaterialTheme.typography.bodySmall,
                    color = Dk.colors.muted,
                    textAlign = TextAlign.End,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            state.dialNumber?.let { number ->
                ActionButton(DkIcons.Phone, stringResource(R.string.ledger_call), enabled = true) {
                    actions.onCall(number)
                }
            }
            ActionButton(DkIcons.Chat, stringResource(R.string.ledger_whatsapp), enabled = true) {
                (actions.onWhatsApp ?: actions.onNotReady)()
            }
            // F09: a reminder only makes sense when they owe us.
            ActionButton(
                DkIcons.Bell,
                stringResource(R.string.ledger_tagada),
                enabled = state.side == BalanceSide.PABO,
            ) {
                (actions.onTagada ?: actions.onNotReady)()
            }
        }
        if (state.side != BalanceSide.PABO) {
            Text(
                stringResource(R.string.ledger_tagada_hint),
                style = MaterialTheme.typography.bodySmall,
                color = Dk.colors.muted,
            )
        }
    }
}

@Composable
private fun RowScope.ActionButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 56.dp),
        shape = MaterialTheme.shapes.small,
        color = if (enabled) Dk.colors.mintPale else Dk.colors.off,
        contentColor = if (enabled) Dk.colors.primary else Dk.colors.muted,
    ) {
        Column(
            Modifier.padding(vertical = Spacing.s),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ColumnHeads() {
    Row(
        Modifier.padding(start = Spacing.m, end = Spacing.m, top = Spacing.m, bottom = Spacing.s),
    ) {
        val style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
        Text(stringResource(R.string.ledger_col_details), Modifier.weight(1f), style = style, color = Dk.colors.muted)
        Text(
            stringResource(R.string.ledger_gave),
            Modifier.width(AmountColumn),
            style = style,
            color = Dk.colors.muted,
            textAlign = TextAlign.End,
        )
        Text(
            stringResource(R.string.ledger_got),
            Modifier.width(AmountColumn),
            style = style,
            color = Dk.colors.muted,
            textAlign = TextAlign.End,
        )
    }
}

/**
 * The card is drawn per line so the list stays lazy: the first line gets the top corners,
 * the totals row the bottom ones.
 */
private val CardRadius = 16.dp

@Composable
private fun LedgerLine(line: LedgerLineUi, hidden: Boolean, first: Boolean, actions: PartyLedgerActions) {
    val shape = RoundedCornerShape(topStart = if (first) CardRadius else 0.dp, topEnd = if (first) CardRadius else 0.dp)
    fun shown(s: String) = if (hidden) HIDDEN_AMOUNT else s
    Column(
        Modifier
            .clip(shape)
            .background(if (line.opening) Dk.colors.mintPale else Dk.colors.card)
            .border(1.dp, Dk.colors.line, shape)
            // The শুরু line is the party's opening due, edited in S05, not an entry.
            .then(if (line.opening) Modifier else Modifier.clickable { actions.onOpenEntry(line.key) }),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.m, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    if (line.time ==
                        null
                    ) {
                        line.date
                    } else {
                        stringResource(R.string.ledger_date_time, line.date, line.time)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Dk.colors.muted,
                )
                val description = if (line.opening) stringResource(R.string.ledger_opening) else line.note
                if (description != null || line.edited || line.hasPhoto) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        description?.let {
                            Text(
                                it,
                                modifier = Modifier.weight(1f, fill = false),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (line.opening) FontWeight.Medium else FontWeight.Normal,
                                color = Dk.colors.ink,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (line.hasPhoto) {
                            val photo = stringResource(R.string.ledger_photo)
                            Icon(
                                DkIcons.Camera,
                                contentDescription = photo,
                                tint = Dk.colors.muted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        if (line.edited) {
                            val open = stringResource(R.string.history_open)
                            DkTag(
                                stringResource(R.string.ledger_edited),
                                gold = true,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(role = Role.Button, onClickLabel = open) { actions.onHistory(line.key) },
                            )
                        }
                    }
                }
                DkTag(
                    stringResource(R.string.ledger_tag, stringResource(line.sideAfter.word), shown(line.balanceAfter)),
                    color = line.sideAfter.tone.color(),
                    modifier = if (line.opening) {
                        Modifier.background(
                            Dk.colors.card,
                            RoundedCornerShape(10.dp),
                        )
                    } else {
                        Modifier
                    },
                )
            }
            AmountCell(line.gave?.let(::shown), AmountTone.Gave)
            AmountCell(line.got?.let(::shown), AmountTone.Got)
        }
    }
}

@Composable
private fun AmountCell(amount: String?, tone: AmountTone) {
    Text(
        amount ?: stringResource(R.string.ledger_none),
        modifier = Modifier.width(AmountColumn),
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
        fontWeight = if (amount != null) FontWeight.SemiBold else FontWeight.Normal,
        color = if (amount != null) tone.color() else Dk.colors.muted,
        textAlign = TextAlign.End,
    )
}

@Composable
private fun TotalsRow(state: PartyLedgerUiState.Ready) {
    val shape = RoundedCornerShape(bottomStart = CardRadius, bottomEnd = CardRadius)
    val label = stringResource(R.string.ledger_total)
    Row(
        Modifier
            .clip(shape)
            .background(Dk.colors.card)
            .border(1.dp, Dk.colors.line, shape)
            .fillMaxWidth()
            .padding(Spacing.m)
            .semantics(mergeDescendants = true) { contentDescription = label },
    ) {
        Text(
            label,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = Dk.colors.ink,
        )
        AmountCell(if (state.amountsHidden) HIDDEN_AMOUNT else state.totalGave, AmountTone.Gave)
        AmountCell(if (state.amountsHidden) HIDDEN_AMOUNT else state.totalGot, AmountTone.Got)
    }
}

private val BalanceSide.tone: AmountTone
    get() = when (this) {
        BalanceSide.PABO -> AmountTone.Gave
        BalanceSide.DEBO -> AmountTone.Got
        BalanceSide.SETTLED -> AmountTone.Neutral
    }

/** Short word for a running-balance tag: পাবো / দেবো / হিসাব মিটে গেছে. */
private val BalanceSide.word: Int
    get() = when (this) {
        BalanceSide.PABO -> R.string.khata_pabo
        BalanceSide.DEBO -> R.string.khata_debo
        BalanceSide.SETTLED -> R.string.khata_settled
    }

/** Header word above the big amount: আমি পাবো / আমি দেবো / হিসাব মিটে গেছে. */
private val BalanceSide.headerWord: Int
    get() = when (this) {
        BalanceSide.PABO -> R.string.ledger_balance_pabo
        BalanceSide.DEBO -> R.string.ledger_balance_debo
        BalanceSide.SETTLED -> R.string.khata_settled
    }

private val pranPreview = PartyLedgerUiState.Ready(
    name = "প্রাণ",
    type = PartyType.SUPPLIER,
    phone = "০১৭১১-০০০০০০",
    dialNumber = "01711000000",
    balance = "৳৩০০",
    side = BalanceSide.DEBO,
    lastEntry = RelativeTime.Yesterday,
    lines = listOf(
        LedgerLineUi(
            key = "t1",
            date = "১৫ ডিসে",
            time = "বিকাল ৪:১০",
            opening = false,
            note = "মাল পেলাম, টাকা দিলাম",
            gave = "৳১,০০০",
            got = "৳১,২০০",
            balanceAfter = "৳৩০০",
            sideAfter = BalanceSide.DEBO,
            edited = true,
        ),
        LedgerLineUi("opening", "১৪ ডিসে", null, true, null, null, "৳১০০", "৳১০০", BalanceSide.DEBO),
    ),
    totalGave = "৳১,০০০",
    totalGot = "৳১,৩০০",
    bangla = true,
    amountsHidden = false,
)

@Preview(name = "S06 light", showBackground = true, heightDp = 800)
@Composable
private fun LedgerLight() = DokandarTheme(darkTheme = false) { PartyLedgerScreen(pranPreview, PartyLedgerActions()) }

@Preview(name = "S06 dark", showBackground = true, heightDp = 800)
@Composable
private fun LedgerDark() = DokandarTheme(darkTheme = true) { PartyLedgerScreen(pranPreview, PartyLedgerActions()) }

@Preview(name = "S06 empty", showBackground = true, heightDp = 600)
@Composable
private fun LedgerEmpty() = DokandarTheme(darkTheme = false) {
    PartyLedgerScreen(
        pranPreview.copy(
            lines = emptyList(),
            balance = "৳০",
            side = BalanceSide.SETTLED,
            lastEntry = null,
            phone = null,
            dialNumber = null,
        ),
        PartyLedgerActions(),
    )
}
