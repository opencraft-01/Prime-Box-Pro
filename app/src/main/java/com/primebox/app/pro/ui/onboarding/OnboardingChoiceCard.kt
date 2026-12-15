package com.primebox.app.pro.ui.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.primebox.app.pro.ui.theme.AppTypography
import com.primebox.app.pro.ui.theme.Dimens
import com.primebox.app.pro.ui.theme.EuthopiarColors
import com.primebox.app.pro.ui.theme.LocalReduceMotion
import com.primebox.app.pro.ui.theme.Motion
import com.primebox.app.pro.ui.theme.ShapeCard
import com.primebox.app.pro.ui.theme.TextPrimary
import com.primebox.app.pro.ui.theme.TextSecondary
import com.primebox.app.pro.ui.theme.pressable

/**
 * Restyled monochrome glass choice card (kept for backward compatibility).
 * Pure monochrome, concentric 4dp-grid spacing, and [LocalReduceMotion] compliance.
 */
@Composable
fun OnboardingChoiceCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current
    val shape = ShapeCard

    val animatedBgColor by animateColorAsState(
        targetValue = if (isSelected) EuthopiarColors.SurfacePressed else OnboardingTokens.GlassFill,
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationExit, easing = Motion.EaseOutQuint),
        label = "choiceCardBg",
    )

    val borderColor = if (isSelected) Color.White.copy(alpha = 0.40f) else EuthopiarColors.HairlineBorder

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.minTouchTarget)
            .clip(shape)
            .background(animatedBgColor)
            .border(width = Dimens.HairlineWidth, color = borderColor, shape = shape)
            .pressable(
                scaleDown = 0.98f,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                },
            )
            .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isSelected) TextPrimary else EuthopiarColors.TextWhite72,
            modifier = Modifier.size(Dimens.iconM),
        )

        Spacer(modifier = Modifier.width(Dimens.spacing12))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppTypography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = AppTypography.bodySmall.copy(
                    fontWeight = FontWeight.Normal,
                    color = TextSecondary,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (isSelected) {
            Spacer(modifier = Modifier.width(Dimens.spacing12))
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = EuthopiarColors.TextDark,
                    modifier = Modifier.size(Dimens.iconXS),
                )
            }
        }
    }
}
