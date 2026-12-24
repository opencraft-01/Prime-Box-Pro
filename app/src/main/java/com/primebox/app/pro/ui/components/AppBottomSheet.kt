package com.primebox.app.pro.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.primebox.app.pro.data.preferences.GlassStyle
import com.primebox.app.pro.ui.theme.ApplyWindowBlurEffect
import com.primebox.app.pro.ui.theme.Dimens
import com.primebox.app.pro.ui.theme.EuthopiarColors
import com.primebox.app.pro.ui.theme.EuthopiarGlassTokens
import com.primebox.app.pro.ui.theme.LocalAmoledMode
import com.primebox.app.pro.ui.theme.LocalGlassStyle
import com.primebox.app.pro.ui.theme.LocalLiquidLightState
import com.primebox.app.pro.ui.theme.LocalUiBlurEnabled
import com.primebox.app.pro.ui.theme.OverlayScrim
import com.primebox.app.pro.ui.theme.ShapeL
import com.primebox.app.pro.ui.theme.ShapeXS
import com.primebox.app.pro.ui.theme.TextSecondary
import com.primebox.app.pro.ui.theme.isLowEndHardware
import com.primebox.app.pro.ui.theme.liquidGlassSheetTopRim
import com.primebox.app.pro.ui.theme.rememberIsSheetDismissing

/**
 * Shared drag handle header for modal sheets: renders a luminous specular meniscus lip in
 * Liquid Glass mode and a calm hairline divider in Frosted Glass mode.
 */
@Composable
fun EuthopiarSheetDragHandle(
    modifier: Modifier = Modifier,
    isLiquidGlass: Boolean = LocalGlassStyle.current == GlassStyle.LIQUID,
    isAmoled: Boolean = LocalAmoledMode.current,
    // When the glass card already draws the sheet's top rim, skip it here.
    drawTopRim: Boolean = true
) {
    val lightState = LocalLiquidLightState.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                when {
                    !drawTopRim -> Modifier
                    isLiquidGlass ->
                        Modifier.liquidGlassSheetTopRim(isAmoled = isAmoled, lightState = lightState)
                    else -> Modifier.drawBehind {
                        val strokePx = EuthopiarGlassTokens.HairlineWidth.toPx()
                        drawLine(
                            color = EuthopiarGlassTokens.HairlineBorder,
                            start = Offset(0f, strokePx * 0.5f),
                            end = Offset(size.width, strokePx * 0.5f),
                            strokeWidth = strokePx
                        )
                    }
                }
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .padding(vertical = Dimens.spacing12)
                .width(Dimens.dragHandleWidth)
                .height(Dimens.dragHandleHeight)
                .clip(ShapeXS)
                .background(
                    if (isLiquidGlass) EuthopiarColors.TextWhite72
                    else TextSecondary.copy(alpha = 0.42f)
                )
        )
    }
}

/**
 * Standard Modal Bottom Sheet wrapping Material3 ModalBottomSheet with frosted/liquid glass window blur.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit
) {
    BackHandler(onBack = onDismissRequest)
    val context = LocalContext.current
    val isAmoled = LocalAmoledMode.current
    val uiBlurEnabled = LocalUiBlurEnabled.current
    val glassStyle = LocalGlassStyle.current
    val isDefaultSolid = glassStyle == GlassStyle.DEFAULT
    val isLiquidGlass = glassStyle == GlassStyle.LIQUID
    val isLowEnd = remember(context) { context.isLowEndHardware() }
    val effectiveBlur = uiBlurEnabled && !isLowEnd && !isDefaultSolid
    val containerColor = if (isDefaultSolid) {
        if (isAmoled) Color.Black else com.primebox.app.pro.ui.theme.EuthopiarColors.SurfaceLow
    } else {
        EuthopiarGlassTokens.resolveSheetContainerColor(
            isLiquidGlass = isLiquidGlass,
            isAmoled = isAmoled,
            blurEnabled = effectiveBlur
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        sheetMaxWidth = Dimens.maxSheetWidth,
        shape = ShapeL,
        containerColor = containerColor,
        tonalElevation = 0.dp,
        scrimColor = when {
            isDefaultSolid -> Color.Black.copy(alpha = 0.65f)
            isLiquidGlass -> Color.Black.copy(alpha = 0.42f)
            else -> OverlayScrim
        },
        dragHandle = {
            EuthopiarSheetDragHandle(
                isLiquidGlass = isLiquidGlass,
                isAmoled = isAmoled
            )
        },
        content = {
            IsolateSeparateWindowOverlayLocals {
                val isDismissingSheet = rememberIsSheetDismissing(sheetState)
                ApplyWindowBlurEffect(enabled = effectiveBlur, dismissing = isDismissingSheet)
                content()
            }
        }
    )
}
