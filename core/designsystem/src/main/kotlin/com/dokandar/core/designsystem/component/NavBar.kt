package com.dokandar.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dokandar.core.designsystem.theme.Dk

data class DkNavItem(val label: String, val icon: ImageVector, val selected: Boolean, val onClick: () -> Unit)

/**
 * The four-tab bottom bar, 64 dp plus the system navigation inset.
 * Selected tab: primary icon and label on a mintLight pill.
 */
@Composable
fun DkNavBar(items: List<DkNavItem>, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Dk.colors.card)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        HorizontalDivider(thickness = 1.dp, color = Dk.colors.line)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .selectableGroup(),
        ) {
            items.forEach { item -> NavTab(item, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun NavTab(item: DkNavItem, modifier: Modifier = Modifier) {
    val color = if (item.selected) Dk.colors.primary else Dk.colors.muted
    Column(
        modifier = modifier
            .heightIn(min = 64.dp)
            .selectable(selected = item.selected, onClick = item.onClick, role = Role.Tab),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Box(
            modifier = Modifier
                .size(width = 52.dp, height = 28.dp)
                .background(if (item.selected) Dk.colors.mintLight else Color.Transparent, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(item.icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        }
        Text(
            item.label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, lineHeight = 18.sp),
            fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Medium,
            color = color,
        )
    }
}
