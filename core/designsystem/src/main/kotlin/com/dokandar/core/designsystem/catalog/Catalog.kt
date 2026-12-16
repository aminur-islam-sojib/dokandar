package com.dokandar.core.designsystem.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dokandar.core.designsystem.component.AmountTone
import com.dokandar.core.designsystem.component.BannerKind
import com.dokandar.core.designsystem.component.DkAmount
import com.dokandar.core.designsystem.component.DkAmountInline
import com.dokandar.core.designsystem.component.DkAvatar
import com.dokandar.core.designsystem.component.DkBanner
import com.dokandar.core.designsystem.component.DkButton
import com.dokandar.core.designsystem.component.DkEmptyState
import com.dokandar.core.designsystem.component.DkEntryButtons
import com.dokandar.core.designsystem.component.DkFab
import com.dokandar.core.designsystem.component.DkFilterChip
import com.dokandar.core.designsystem.component.DkHeroHeader
import com.dokandar.core.designsystem.component.DkNavBar
import com.dokandar.core.designsystem.component.DkNavItem
import com.dokandar.core.designsystem.component.DkOutlineButton
import com.dokandar.core.designsystem.component.DkSearchField
import com.dokandar.core.designsystem.component.DkSegmented
import com.dokandar.core.designsystem.component.DkTag
import com.dokandar.core.designsystem.component.DkTextButton
import com.dokandar.core.designsystem.component.DkTotalsCard
import com.dokandar.core.designsystem.component.TotalItem
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.designsystem.theme.Spacing

// Sample text for previews and screenshot tests only. Screens take their text from string resources.

@Composable
internal fun CatalogHeader() {
    var hidden by remember { mutableStateOf(false) }
    DkHeroHeader(
        shopName = "সজীব স্টোর",
        subtitle = "আজ, ১৫ ডিসেম্বর",
        amountsHidden = hidden,
        onEyeClick = { hidden = !hidden },
        hideLabel = "টাকার অংক লুকান",
        showLabel = "টাকার অংক দেখান",
    ) {
        DkTotalsCard(
            start = TotalItem("মোট পাবো", "৳১,৬৫০", "কাস্টমারের কাছে"),
            end = TotalItem("মোট দেবো", "৳৩০০", "সাপ্লায়ারকে"),
            hidden = hidden,
        )
    }
}

@Composable
internal fun CatalogPartyRows() {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Dk.colors.card, MaterialTheme.shapes.medium)
            .border(1.dp, Dk.colors.line, MaterialTheme.shapes.medium),
    ) {
        SampleRow("সাদিক", "কাস্টমার · ১৪ ডিসে", "৳৪৫০", "পাবো", AmountTone.Gave)
        HorizontalDivider(color = Dk.colors.line)
        SampleRow("প্রাণ", "সাপ্লায়ার · ১৫ ডিসে", "৳৩০০", "দেবো", AmountTone.Got)
        HorizontalDivider(color = Dk.colors.line)
        SampleRow("করিম", "কাস্টমার · ১০ ডিসে", "৳০", "হিসাব মিটে গেছে", AmountTone.Neutral)
    }
}

/** A party row at its fixed 68 dp design height, to catch clipping. */
@Composable
internal fun SampleRow(name: String, detail: String, amount: String, word: String, tone: AmountTone) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(68.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        DkAvatar(name)
        Column(Modifier.weight(1f)) {
            Text(
                name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = Dk.colors.ink,
            )
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Dk.colors.muted)
        }
        DkAmount(amount, word, tone)
    }
}

@Composable
internal fun CatalogControls() {
    var filter by remember { mutableIntStateOf(0) }
    var type by remember { mutableIntStateOf(0) }
    val query = rememberTextFieldState()
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        DkSearchField(query, "নাম বা ফোন নম্বর দিয়ে খুঁজুন")
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            listOf("সব", "কাস্টমার", "সাপ্লায়ার").forEachIndexed { i, label ->
                DkFilterChip(label, selected = filter == i, onClick = { filter = i })
            }
        }
        DkSegmented(listOf("কাস্টমার", "সাপ্লায়ার"), type, { type = it })
        DkButton("সেভ করুন", onClick = {}, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            DkButton("সেভ করুন", onClick = {}, enabled = false, modifier = Modifier.weight(1f))
            DkOutlineButton("ফোনবুক থেকে", onClick = {}, modifier = Modifier.weight(1f))
        }
        DkEntryButtons("দিলাম", "পেলাম", onGaveClick = {}, onGotClick = {}, modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            DkFab("নতুন কাস্টমার/সাপ্লায়ার", onClick = {})
            DkTextButton("খাতায় ফিরে যান", onClick = {})
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
            DkTag("পাবো ৳৯০০", color = Dk.colors.gave)
            DkTag("দেবো ৳৩০০", color = Dk.colors.got)
            DkTag("এডিট করা", gold = true)
            DkAmountInline("৳৩০০", "দেবো", AmountTone.Got)
        }
        DkBanner("টিপ: এন্ট্রির উপর চাপ দিয়ে এডিট বা ডিলিট করুন।")
        DkBanner("সব তথ্য আপনার ফোনেই থাকে।", kind = BannerKind.Info)
    }
}

@Composable
internal fun CatalogNavBar() {
    var tab by remember { mutableIntStateOf(0) }
    DkNavBar(
        listOf(
            "খাতা" to DkIcons.Khata,
            "ক্যাশবক্স" to DkIcons.Cashbox,
            "স্টক" to DkIcons.Stock,
            "মেন্যু" to DkIcons.Menu,
        ).mapIndexed { i, (label, icon) -> DkNavItem(label, icon, tab == i) { tab = i } },
    )
}

/** Every component on one screen, for previews and the screenshot test. */
@Composable
fun DesignSystemCatalog(modifier: Modifier = Modifier) {
    Column(modifier.background(Dk.colors.background)) {
        CatalogHeader()
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
            CatalogPartyRows()
            CatalogControls()
            Column(
                Modifier
                    .background(Dk.colors.card, MaterialTheme.shapes.medium)
                    .border(1.dp, Dk.colors.line, MaterialTheme.shapes.medium),
            ) {
                DkEmptyState("খাতা এখনো খালি", "প্রথম কাস্টমার বা সাপ্লায়ার যোগ করুন।")
            }
        }
        CatalogNavBar()
    }
}

/**
 * Bangla type specimen: every text style with tall and deep conjuncts
 * (কৃ, দ্রু, শ্রী, ক্ষ্ম), each in a box exactly one line high.
 */
@Composable
fun BanglaSpecimen(modifier: Modifier = Modifier) {
    val t = MaterialTheme.typography
    val styles: List<Pair<String, TextStyle>> = listOf(
        "display" to t.displaySmall,
        "headline" to t.headlineSmall,
        "title" to t.titleLarge,
        "bodyLarge" to t.bodyLarge,
        "body" to t.bodyMedium,
        "label" to t.labelLarge,
        "caption" to t.bodySmall,
    )
    Column(
        modifier
            .background(Dk.colors.background)
            .padding(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        styles.forEach { (name, style) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = t.bodySmall, color = Dk.colors.muted, modifier = Modifier.width(72.dp))
                Text(
                    "কৃ দ্রু শ্রী ক্ষ্মা ৳১২৩",
                    style = style,
                    color = Dk.colors.ink,
                    maxLines = 1,
                    modifier = Modifier
                        .background(Dk.colors.mintPale)
                        .border(0.5.dp, Dk.colors.mint),
                )
            }
        }
        CatalogPartyRows()
        DkEntryButtons("দিলাম", "পেলাম", onGaveClick = {}, onGotClick = {}, modifier = Modifier.fillMaxWidth())
        CatalogNavBar()
    }
}

@Preview(name = "Catalog light", widthDp = 360, heightDp = 1400)
@Composable
private fun CatalogLight() = DokandarTheme(darkTheme = false) { DesignSystemCatalog() }

@Preview(name = "Catalog dark", widthDp = 360, heightDp = 1400)
@Composable
private fun CatalogDark() = DokandarTheme(darkTheme = true) { DesignSystemCatalog() }

@Preview(name = "Specimen 130%", widthDp = 360, fontScale = 1.3f)
@Composable
private fun SpecimenLarge() = DokandarTheme(darkTheme = false) { BanglaSpecimen() }
