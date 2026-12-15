package com.primebox.app.pro.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.primebox.app.pro.ui.icons.LucideIcons
import com.primebox.app.pro.ui.theme.*

/**
 * Standard grouped card container for settings items.
 * Optional category header title and leading icon.
 */
@Composable
fun SettingsGroup(
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing4, vertical = Dimens.spacing8)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null, // decorative - section title conveys category
                        tint = TextTertiary,
                        modifier = Modifier.size(Dimens.iconS)
                    )
                }
                Text(
                    text = title,
                    style = AppTypography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ShapeM)
                .background(SurfaceLow)
                .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeM),
            content = content
        )
    }
}

/**
 * Standard 56dp settings row with title, optional subtitle,
 * and trailing switch, chevron, value label, or custom trailing content.
 */
@Composable
fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    checked: Boolean? = null,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    showChevron: Boolean = false,
    trailingContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true
) {
    val effectiveOnClick = onClick ?: if (checked != null && onCheckedChange != null) {
        { onCheckedChange(!checked) }
    } else null
    val isClickable = effectiveOnClick != null && enabled

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.spacing56)
            .then(
                if (isClickable) {
                    Modifier
                        .tvFocusable(shape = ShapeM, focusedScale = 1.0f)
                        .pressable(
                            enabled = enabled,
                            role = if (checked != null) Role.Switch else Role.Button,
                            onClickLabel = title,
                            onClick = effectiveOnClick!!
                        )
                } else Modifier
            )
            .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppTypography.bodyLarge,
                color = if (enabled) TextPrimary else TextTertiary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = AppTypography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(Dimens.spacing8))
            trailingContent()
        }

        if (value != null) {
            Spacer(modifier = Modifier.width(Dimens.spacing8))
            Text(
                text = value,
                style = AppTypography.labelMedium.tabularNumbers(),
                color = TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 160.dp)
            )
        }

        if (checked != null) {
            Spacer(modifier = Modifier.width(Dimens.spacing8))
            AppSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled
            )
        } else if (showChevron || (onClick != null && trailingContent == null && value == null)) {
            Spacer(modifier = Modifier.width(Dimens.spacing8))
            Icon(
                imageVector = LucideIcons.ChevronRight,
                contentDescription = null, // decorative - chevron navigation indicator
                tint = TextTertiary,
                modifier = Modifier.size(Dimens.iconS)
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0B0F)
@Composable
private fun SettingsComponentsPreview() {
    SettingsGroup(title = "General Settings") {
        SettingsRow(
            title = "Display Language",
            subtitle = "Select system audio and subtitle preferences",
            value = "English",
            onClick = {}
        )
        SettingsRow(
            title = "Auto-Play Next Episode",
            subtitle = "Automatically queue next chapter when credits roll",
            checked = true,
            onCheckedChange = {}
        )
    }
}
