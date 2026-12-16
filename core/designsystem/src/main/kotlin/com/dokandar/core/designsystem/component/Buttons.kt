package com.dokandar.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dokandar.core.designsystem.icon.DkIcons
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.Spacing

private val ButtonLabel @Composable get() = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
private val SmallButtonLabel @Composable get() = MaterialTheme.typography.bodyLarge.copy(
    fontSize = 15.sp,
    fontWeight = FontWeight.SemiBold,
)

/** Main action, such as সেভ করুন. 52 dp high, fully rounded. Disabled uses `off`. */
@Composable
fun DkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    containerColor: Color = Dk.colors.primary,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = Dk.colors.onPrimary,
            disabledContainerColor = Dk.colors.off,
            disabledContentColor = Dk.colors.muted,
        ),
        contentPadding = PaddingValues(horizontal = Spacing.xl, vertical = Spacing.s),
    ) {
        ButtonContent(text, icon, ButtonLabel, 20.dp)
    }
}

/** Secondary action with a primary outline, 48 dp. */
@Composable
fun DkOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = CircleShape,
        border = BorderStroke(1.dp, if (enabled) Dk.colors.primary else Dk.colors.off),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = Dk.colors.primary,
            disabledContentColor = Dk.colors.muted,
        ),
        contentPadding = PaddingValues(horizontal = Spacing.l, vertical = Spacing.xs),
    ) {
        ButtonContent(text, icon, SmallButtonLabel, 18.dp)
    }
}

/** Low-emphasis action, 48 dp. */
@Composable
fun DkTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Dk.colors.primary,
    icon: ImageVector? = null,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.textButtonColors(contentColor = color, disabledContentColor = Dk.colors.muted),
    ) {
        ButtonContent(text, icon, SmallButtonLabel, 20.dp)
    }
}

/**
 * The দিলাম / পেলাম pair. Gave (negative) is always on the left, got (primary)
 * on the right, and each carries its word and arrow, never colour alone.
 */
@Composable
fun DkEntryButtons(
    gaveText: String,
    gotText: String,
    onGaveClick: () -> Unit,
    onGotClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        DkButton(
            text = gaveText,
            onClick = onGaveClick,
            modifier = Modifier.weight(1f),
            icon = DkIcons.ArrowUp,
            containerColor = Dk.colors.gave,
        )
        DkButton(
            text = gotText,
            onClick = onGotClick,
            modifier = Modifier.weight(1f),
            icon = DkIcons.ArrowDown,
            containerColor = Dk.colors.got,
        )
    }
}

/** Extended FAB, 56 dp, for "নতুন কাস্টমার/সাপ্লায়ার" and similar. */
@Composable
fun DkFab(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector = DkIcons.Plus) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 56.dp),
        shape = CircleShape,
        containerColor = Dk.colors.primary,
        contentColor = Dk.colors.onPrimary,
        icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp)) },
        text = { Text(text, style = SmallButtonLabel) },
    )
}

@Composable
private fun RowScope.ButtonContent(
    text: String,
    icon: ImageVector?,
    style: androidx.compose.ui.text.TextStyle,
    iconSize: androidx.compose.ui.unit.Dp,
) {
    if (icon != null) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(iconSize))
        Spacer(Modifier.width(6.dp))
    }
    Text(text, style = style, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 2.dp))
}
