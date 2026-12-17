package com.dokandar.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.Spacing

/**
 * Filter chip (সব / কাস্টমার / সাপ্লায়ার). It draws 32 dp high but takes a
 * 48 dp touch target. Selected = mintLight with primaryDark text.
 */
@Composable
fun DkFilterChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 32.dp)
                .clip(shape)
                .background(if (selected) Dk.colors.mintLight else Dk.colors.card)
                .border(1.dp, if (selected) Dk.colors.mintLight else Dk.colors.line, shape)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) Dk.colors.primaryDark else Dk.colors.ink,
            )
        }
    }
}

/**
 * Two-way toggle, 48 dp (কাস্টমার / সাপ্লায়ার, আমি পাবো / আমি দেবো). Selected shows a check.
 * With [accent], the selected option is filled with its own colour (S16: কেনা primary, বেচা gave).
 */
@Composable
fun DkSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accent: ((Int) -> Color)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(Dk.colors.background)
            .border(1.dp, Dk.colors.line, CircleShape)
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEachIndexed { i, label ->
            val selected = i == selectedIndex
            val fill = accent?.invoke(i) ?: Dk.colors.mintLight
            val content = if (accent != null) Dk.colors.onPrimary else Dk.colors.primaryDark
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .clip(CircleShape)
                    .background(if (selected) fill else Color.Transparent)
                    .selectable(selected = selected, onClick = { onSelect(i) }, role = Role.RadioButton),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selected) {
                    Icon(DkIcons.Check, null, tint = content, modifier = Modifier.size(18.dp))
                    Box(Modifier.size(6.dp))
                }
                Text(
                    label,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) content else Dk.colors.muted,
                )
            }
        }
    }
}

/** Small pill: "পাবো ৳৯০০" on mintPale, or a gold note such as "এডিট করা". */
@Composable
fun DkTag(text: String, modifier: Modifier = Modifier, color: Color = Dk.colors.primary, gold: Boolean = false) {
    Text(
        text = text,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (gold) Dk.colors.gold else Dk.colors.mintPale)
            .padding(horizontal = Spacing.s),
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.SemiBold,
        color = if (gold) Dk.colors.onGold else color,
    )
}
