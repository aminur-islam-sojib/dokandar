package com.dokandar.feature.khata.receipt

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokandar.core.designsystem.component.DkButton
import com.dokandar.core.designsystem.component.DkOutlineButton
import com.dokandar.core.designsystem.component.DkSnackbarHost
import com.dokandar.core.designsystem.component.DkTextButton
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing
import com.dokandar.core.domain.format.BnFormat
import com.dokandar.core.domain.model.PartyType
import com.dokandar.core.domain.repository.ReceiptCard
import com.dokandar.core.domain.repository.ReceiptRow
import com.dokandar.core.domain.repository.ReceiptTone
import com.dokandar.core.domain.rules.smsNumber
import com.dokandar.core.domain.rules.whatsAppNumber
import com.dokandar.feature.khata.R
import com.dokandar.feature.khata.share.ReceiptFacts
import com.dokandar.feature.khata.share.ShareIntents
import com.dokandar.feature.khata.share.receiptMessage
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** What S08 can be told to do. [onWhatsApp] and [onSms] get the receipt text. */
data class EntrySavedActions(
    val onClose: () -> Unit = {},
    val onWhatsApp: (String) -> Unit = {},
    val onSms: (String) -> Unit = {},
    val onOthers: (ReceiptCard, String) -> Unit = { _, _ -> },
    val onAddPhone: () -> Unit = {},
)

/**
 * S08 route. [onAddPhone] opens the party form for a party with no phone (US-06); the receipt
 * picks the new number up when the form closes.
 */
@Composable
fun EntrySavedRoute(
    onClose: () -> Unit,
    onAddPhone: (partyId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EntrySavedViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val close by rememberUpdatedState(onClose)
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val shareTitle = stringResource(R.string.saved_share_title)
    val noApp = stringResource(R.string.share_no_app)
    val imageFailed = stringResource(R.string.saved_image_failed)
    LaunchedEffect(state) { if (state is EntrySavedUiState.Gone) close() }
    val ready = state as? EntrySavedUiState.Ready
    fun say(text: String) {
        scope.launch { snackbar.showSnackbar(text) }
    }

    Box(modifier.fillMaxSize()) {
        EntrySavedScreen(
            state = state,
            actions = EntrySavedActions(
                onClose = onClose,
                onWhatsApp = { text ->
                    // US-06: with WhatsApp missing, the share sheet takes the text instead.
                    val sent = ShareIntents.whatsApp(context, whatsAppNumber(ready?.phone), text) ||
                        ShareIntents.shareText(context, text, shareTitle)
                    if (!sent) say(noApp)
                },
                onSms = { text -> if (!ShareIntents.sms(context, smsNumber(ready?.phone), text)) say(noApp) },
                onOthers = { card, text ->
                    scope.launch {
                        val uri = viewModel.receiptImage(card)
                        when {
                            uri == null -> say(imageFailed)
                            !ShareIntents.shareImage(context, uri, text, shareTitle) -> say(noApp)
                        }
                    }
                },
                onAddPhone = { ready?.let { onAddPhone(it.partyId) } },
            ),
        )
        DkSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp))
    }
}

/** The receipt card's text, shared by the screen, the PNG (অন্যান্য) and nothing else. */
@Composable
private fun receiptCard(s: EntrySavedUiState.Ready): ReceiptCard {
    val bangla = s.bangla
    val time = BnFormat.time(s.hour, s.minute, bangla)

    @Composable
    fun balanceRow(balance: Long): Pair<String, ReceiptTone> = when {
        balance > 0 -> stringResource(
            R.string.ledger_tag,
            stringResource(R.string.khata_debo),
            BnFormat.money(balance, bangla),
        ) to
            ReceiptTone.GOT

        balance < 0 -> stringResource(
            R.string.ledger_tag,
            stringResource(R.string.khata_pabo),
            BnFormat.money(balance, bangla),
        ) to
            ReceiptTone.GAVE

        else -> stringResource(R.string.khata_settled) to ReceiptTone.MUTED
    }
    val (previousText, previousTone) = balanceRow(s.previous)
    val (totalText, totalTone) = balanceRow(s.balance)
    return ReceiptCard(
        shopName = s.shopName,
        shopPhone = s.shopPhone?.let { BnFormat.phone(it, bangla) },
        tag = stringResource(R.string.saved_tag),
        subtitle = stringResource(R.string.saved_subtitle, s.partyName, BnFormat.dayMonth(s.entryDate, bangla), time),
        rows = listOfNotNull(
            ReceiptRow(stringResource(R.string.saved_previous), previousText, previousTone),
            ReceiptRow(
                stringResource(R.string.saved_gave),
                BnFormat.money(s.gave, bangla),
                if (s.gave > 0) ReceiptTone.GAVE else ReceiptTone.PLAIN,
            ),
            ReceiptRow(
                stringResource(R.string.saved_got),
                BnFormat.money(s.got, bangla),
                if (s.got > 0) ReceiptTone.GOT else ReceiptTone.PLAIN,
            ),
            s.note?.let { ReceiptRow(stringResource(R.string.saved_note), it, strong = false) },
        ),
        totalLabel = stringResource(R.string.saved_current),
        totalValue = totalText,
        totalTone = totalTone,
        footer = stringResource(R.string.saved_footer),
    )
}

@Composable
private fun ReceiptTone.color(): Color = when (this) {
    ReceiptTone.GAVE -> Dk.colors.gave
    ReceiptTone.GOT -> Dk.colors.got
    ReceiptTone.MUTED -> Dk.colors.muted
    ReceiptTone.PLAIN -> Dk.colors.ink
}

@Composable
fun EntrySavedScreen(state: EntrySavedUiState, actions: EntrySavedActions, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .background(Dk.colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            Modifier
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = actions.onClose) {
                Icon(DkIcons.Close, contentDescription = stringResource(R.string.saved_close), tint = Dk.colors.ink)
            }
        }
        val s = state as? EntrySavedUiState.Ready ?: return@Column
        val card = receiptCard(s)
        val message = receiptMessage(
            LocalResources.current,
            ReceiptFacts(
                shop = s.shopName,
                date = BnFormat.date(s.entryDate, s.bangla),
                time = BnFormat.time(s.hour, s.minute, s.bangla),
                name = s.partyName,
                type = s.partyType,
                previous = s.previous,
                gave = s.gave,
                got = s.got,
                balance = s.balance,
                bangla = s.bangla,
            ),
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            SavedHeader(card.subtitle)
            ReceiptCardView(card)
        }
        Column(
            Modifier.padding(start = 20.dp, end = 20.dp, bottom = Spacing.m),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                stringResource(R.string.saved_send),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = Dk.colors.muted,
            )
            if (s.phone != null) {
                DkButton(
                    text = stringResource(R.string.saved_whatsapp),
                    onClick = { actions.onWhatsApp(message) },
                    icon = DkIcons.Chat,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                // US-06: with no phone saved, WhatsApp and SMS lead to the party form.
                DkButton(
                    text = stringResource(R.string.saved_add_phone),
                    onClick = actions.onAddPhone,
                    icon = DkIcons.Phone,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (s.phone != null) {
                    DkOutlineButton(
                        text = stringResource(R.string.saved_sms),
                        onClick = { actions.onSms(message) },
                        icon = DkIcons.Sms,
                        modifier = Modifier.weight(1f),
                    )
                }
                DkOutlineButton(
                    text = stringResource(R.string.saved_others),
                    onClick = { actions.onOthers(card, message) },
                    icon = DkIcons.Share,
                    modifier = Modifier.weight(1f),
                )
            }
            DkTextButton(
                text = stringResource(R.string.saved_back_to_khata),
                onClick = actions.onClose,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SavedHeader(subtitle: String) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(56.dp)
                .background(Dk.colors.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(DkIcons.Check, contentDescription = null, tint = Dk.colors.onPrimary, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.saved_title),
            modifier = Modifier.semantics { heading() },
            fontSize = 22.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.SemiBold,
            color = Dk.colors.ink,
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = Dk.colors.muted,
            textAlign = TextAlign.Center,
        )
    }
}

/** The receipt's dashed rule, as on the shared image. */
@Composable
private fun DashedRule() {
    val color = Dk.colors.line
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(1.5.dp),
    ) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2),
            end = Offset(size.width, size.height / 2),
            strokeWidth = size.height,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
        )
    }
}

@Composable
private fun ReceiptCardView(card: ReceiptCard) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .background(Dk.colors.card, shape)
            .border(1.dp, Dk.colors.line, shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    card.shopName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Dk.colors.ink,
                )
                card.shopPhone?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Dk.colors.muted) }
            }
            Text(
                card.tag,
                modifier = Modifier
                    .background(Dk.colors.mintPale, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = Dk.colors.primary,
            )
        }
        DashedRule()
        card.rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Text(row.label, style = MaterialTheme.typography.bodyMedium, color = Dk.colors.muted)
                Text(
                    row.value,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (row.strong) FontWeight.SemiBold else FontWeight.Normal,
                    color = row.tone.color(),
                    textAlign = TextAlign.End,
                )
            }
        }
        DashedRule()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                card.totalLabel,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Dk.colors.ink,
            )
            Text(
                card.totalValue,
                fontSize = 22.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Bold,
                color = card.totalTone.color(),
            )
        }
        Text(
            card.footer,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodySmall,
            color = Dk.colors.muted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SavedPreview(dark: Boolean, phone: String?) = DokandarTheme(darkTheme = dark) {
    EntrySavedScreen(
        state = EntrySavedUiState.Ready(
            partyId = "pran",
            partyName = "প্রাণ",
            partyType = PartyType.SUPPLIER,
            phone = phone,
            shopName = "সজীব স্টোর",
            shopPhone = "01000000000",
            entryDate = LocalDate(2026, 12, 15),
            hour = 16,
            minute = 10,
            note = "মাল কেনা, জুস ও বিস্কুট",
            previous = -90_000,
            gave = 0,
            got = 120_000,
            balance = 30_000,
            bangla = true,
        ),
        actions = EntrySavedActions(),
    )
}

@Preview(name = "S08 light", showBackground = true, heightDp = 800)
@Composable
private fun EntrySavedLight() = SavedPreview(dark = false, phone = "01000000000")

@Preview(name = "S08 dark", showBackground = true, heightDp = 800)
@Composable
private fun EntrySavedDark() = SavedPreview(dark = true, phone = null)
