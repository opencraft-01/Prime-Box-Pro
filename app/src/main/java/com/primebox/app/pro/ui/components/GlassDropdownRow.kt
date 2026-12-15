package com.primebox.app.pro.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.primebox.app.pro.ui.icons.LucideIcons
import com.primebox.app.pro.ui.theme.AppTypography
import com.primebox.app.pro.ui.theme.Dimens
import com.primebox.app.pro.ui.theme.EuthopiarColors
import com.primebox.app.pro.ui.theme.EuthopiarGlassTokens
import com.primebox.app.pro.ui.theme.EuthopiarRadii
import com.primebox.app.pro.ui.theme.LocalAmoledMode
import com.primebox.app.pro.ui.theme.LocalReduceMotion
import com.primebox.app.pro.ui.theme.Motion
import com.primebox.app.pro.ui.theme.ShapeCard
import com.primebox.app.pro.ui.theme.ShapeFull
import com.primebox.app.pro.ui.theme.ShapeM
import com.primebox.app.pro.ui.theme.ShapeS
import com.primebox.app.pro.ui.theme.ShapeXS
import com.primebox.app.pro.ui.theme.originPopoverReveal

/**
 * Data model for an option in [GlassDropdownRow].
 */
data class DropdownOption<T>(
    val value: T,
    val title: String,
    val subtitle: String? = null,
    val dividerBefore: Boolean = false,
    val colorBadge: Color? = null,
)

/**
 * Shared reusable frosted glass dropdown row.
 * Displays a label + optional description on the start, and a glass pill trigger
 * that opens an origin-aware aligned DropdownMenu on the end.
 */
@Composable
fun <T> GlassDropdownRow(
    label: String,
    description: String? = null,
    options: List<DropdownOption<T>>,
    selected: T,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    showTopDivider: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    var triggerWidthDp by remember { mutableStateOf(0.dp) }

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current
    val isAmoled = LocalAmoledMode.current

    val selectedOption = remember(options, selected) {
        options.firstOrNull { it.value == selected }
    }
    val selectedTitle = selectedOption?.title.orEmpty()

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = Motion.DurationPopoverEnter, easing = Motion.EaseOutQuint),
        label = "chevronRotation",
    )

    val triggerBorderBrush = remember { SolidColor(EuthopiarColors.HairlineBorder) }
    val triggerFillColor = EuthopiarColors.SurfaceSubtle
    val menuBorderStroke = remember { BorderStroke(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder) }
    val menuContainerColor = EuthopiarGlassTokens.fallbackFill(isAmoled)
    val itemShape = remember { EuthopiarRadii.concentricShape(EuthopiarRadii.card, Dimens.spacing4) }

    Column(
        modifier = modifier.fillMaxWidth(),
    ) {
        if (showTopDivider) {
            HorizontalDivider(
                thickness = Dimens.HairlineWidth,
                color = EuthopiarColors.HairlineDivider,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Dimens.spacing12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Start: Label & optional description
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = Dimens.spacing12),
            ) {
                Text(
                    text = label,
                    style = AppTypography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = EuthopiarColors.TextWhite96,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (!description.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(Dimens.spacing2))
                    Text(
                        text = description,
                        style = AppTypography.bodySmall,
                        fontWeight = FontWeight.Normal,
                        color = EuthopiarColors.TextWhite54,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // End: Trigger and DropdownMenu anchor (48dp minimum touch target)
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
                    .wrapContentHeight(Alignment.CenterVertically)
                    .onGloballyPositioned { coordinates ->
                        triggerWidthDp = with(density) { coordinates.size.width.toDp() }
                    },
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
                        .clip(ShapeFull)
                        .tvFocusable(shape = ShapeFull, focusedScale = 1.02f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.DropdownList,
                            onClickLabel = if (expanded) "Collapse $label menu" else "Expand $label menu",
                            onClick = { expanded = !expanded },
                        )
                        .semantics {
                            role = Role.DropdownList
                            contentDescription = if (description != null) {
                                "$label, $description, $selectedTitle"
                            } else {
                                "$label, $selectedTitle"
                            }
                            stateDescription = if (expanded) "Expanded" else "Collapsed"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .clip(ShapeFull)
                            .background(triggerFillColor)
                            .border(Dimens.HairlineWidth, triggerBorderBrush, ShapeFull)
                            .padding(start = Dimens.spacing12, end = Dimens.spacing8, top = Dimens.spacing8, bottom = Dimens.spacing8),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        if (selectedOption?.colorBadge != null) {
                            Box(
                                modifier = Modifier
                                    .size(Dimens.iconXS)
                                    .clip(ShapeXS)
                                    .background(selectedOption.colorBadge)
                                    .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorderActive, ShapeXS)
                            )
                            Spacer(modifier = Modifier.width(Dimens.spacing8))
                        }

                        Text(
                            text = selectedTitle,
                            style = AppTypography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = EuthopiarColors.TextWhite96,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        Spacer(modifier = Modifier.width(Dimens.spacing4))

                        Icon(
                            imageVector = LucideIcons.ChevronDown,
                            contentDescription = null,
                            tint = EuthopiarColors.TextWhite96,
                            modifier = Modifier
                                .size(Dimens.iconS)
                                .graphicsLayer {
                                    rotationZ = chevronRotation
                                },
                        )
                    }
                }

                // DropdownMenu aligned to trigger's end edge, opening below it
                val menuWidth = 240.dp
                val xOffset = if (triggerWidthDp > 0.dp) triggerWidthDp - menuWidth else 0.dp

                MaterialTheme(
                    colorScheme = MaterialTheme.colorScheme.copy(
                        surface = menuContainerColor,
                    ),
                ) {
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        offset = DpOffset(x = xOffset, y = Dimens.spacing4),
                        shape = ShapeCard,
                        containerColor = menuContainerColor,
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                        border = menuBorderStroke,
                        modifier = Modifier.width(menuWidth),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .originPopoverReveal(visible = expanded, pivotFractionX = 1f, pivotFractionY = 0f)
                                .padding(Dimens.spacing4),
                        ) {
                            options.forEach { option ->
                                if (option.dividerBefore) {
                                    HorizontalDivider(
                                        thickness = Dimens.HairlineWidth,
                                        color = EuthopiarColors.HairlineDivider,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = Dimens.spacing8, vertical = Dimens.spacing4),
                                    )
                                }

                                val isSelected = option.value == selected
                                val itemInteractionSource = remember { MutableInteractionSource() }
                                val isPressed by itemInteractionSource.collectIsPressedAsState()

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                        .clip(itemShape)
                                        .background(
                                            if (isPressed) EuthopiarColors.SurfaceSubtle else Color.Transparent,
                                        )
                                        .tvFocusable(shape = itemShape, focusedScale = 1.0f)
                                        .selectable(
                                            selected = isSelected,
                                            interactionSource = itemInteractionSource,
                                            indication = null,
                                            role = Role.RadioButton,
                                            onClick = {
                                                try {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                } catch (_: Exception) {
                                                    try {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    } catch (_: Exception) {}
                                                }
                                                onSelected(option.value)
                                                expanded = false
                                            },
                                        )
                                        .padding(horizontal = Dimens.spacing8, vertical = Dimens.spacing8),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    // Fixed 16dp leading slot
                                    Box(
                                        modifier = Modifier.size(Dimens.iconS),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = LucideIcons.Check,
                                                contentDescription = "Selected",
                                                tint = EuthopiarColors.TextWhite96,
                                                modifier = Modifier.size(Dimens.iconS),
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(Dimens.spacing8))

                                    if (option.colorBadge != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(Dimens.iconXS)
                                                .clip(ShapeXS)
                                                .background(option.colorBadge)
                                                .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorderActive, ShapeXS)
                                        )
                                        Spacer(modifier = Modifier.width(Dimens.spacing8))
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(
                                            text = option.title,
                                            style = AppTypography.labelLarge,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = EuthopiarColors.TextWhite96,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )

                                        if (!option.subtitle.isNullOrBlank()) {
                                            Spacer(modifier = Modifier.height(Dimens.spacing2))
                                            Text(
                                                text = option.subtitle,
                                                style = AppTypography.bodySmall,
                                                fontWeight = FontWeight.Normal,
                                                color = EuthopiarColors.TextWhite54,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0B0F)
@Composable
private fun GlassDropdownRowPreview() {
    var selectedNav by remember { mutableStateOf("floating") }
    var selectedPosters by remember { mutableStateOf("flagship") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0B0B0F))
            .padding(16.dp),
    ) {
        GlassDropdownRow(
            label = "Navigation",
            description = "How the bar sits",
            options = listOf(
                DropdownOption("floating", "Floating Glass Pill", "Frosted acrylic dock suspended above bottom with fluid motion"),
                DropdownOption("docked", "Docked Edge Bar", "Classic edge-to-edge docked navigation bar"),
            ),
            selected = selectedNav,
            onSelected = { selectedNav = it },
            showTopDivider = false,
        )

        GlassDropdownRow(
            label = "Posters",
            description = "Size and density",
            options = listOf(
                DropdownOption("flagship", "Flagship Cinema", "Cinematic 2.0x poster scale with rich breathing room"),
                DropdownOption("compact", "Compact Grid", "Balanced 1.0x layout for maximum catalog density"),
            ),
            selected = selectedPosters,
            onSelected = { selectedPosters = it },
            showTopDivider = true,
        )
    }
}
