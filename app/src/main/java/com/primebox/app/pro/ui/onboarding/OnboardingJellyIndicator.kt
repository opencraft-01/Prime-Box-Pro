package com.primebox.app.pro.ui.onboarding

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.primebox.app.pro.ui.theme.Dimens
import com.primebox.app.pro.ui.theme.EuthopiarColors
import com.primebox.app.pro.ui.theme.EuthopiarMotionTokens
import com.primebox.app.pro.ui.theme.LocalReduceMotion
import kotlin.math.abs

/**
 * GPU-drawn page indicator for onboarding flow (zero layout thrashing during pager swipes).
 * Honors [LocalReduceMotion] and RTL mirroring.
 */
@Composable
fun OnboardingJellyIndicator(
    pagerState: PagerState,
    pageCount: Int,
    modifier: Modifier = Modifier,
) {
    if (pageCount <= 0) return

    val reduceMotion = LocalReduceMotion.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val activeProgress = animateFloatAsState(
        targetValue = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(
            0f,
            (pageCount - 1).coerceAtLeast(0).toFloat()
        ),
        animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringSnappy,
        label = "jellyIndicatorProgress"
    )

    val inactiveDotWidth = 6.dp
    val activeDotWidth = Dimens.spacing24
    val dotGap = Dimens.spacing8
    val dotHeight = Dimens.spacing4
    val totalWidth = activeDotWidth + inactiveDotWidth * (pageCount - 1).coerceAtLeast(0) + dotGap * (pageCount - 1).coerceAtLeast(0)

    Canvas(
        modifier = modifier
            .width(totalWidth)
            .height(dotHeight)
    ) {
        val inactiveW = inactiveDotWidth.toPx()
        val activeW = activeDotWidth.toPx()
        val gap = dotGap.toPx()
        val h = size.height
        val corner = CornerRadius(h / 2f, h / 2f)

        val currentPos = if (reduceMotion) {
            pagerState.currentPage.toFloat()
        } else {
            activeProgress.value
        }

        // Compute dynamic widths purely in draw phase (sum always equals totalWidth)
        val weights = FloatArray(pageCount) { idx ->
            val dist = abs(currentPos - idx).coerceIn(0f, 1f)
            1f - dist
        }
        val extraW = activeW - inactiveW
        var cursorX = if (isRtl) size.width else 0f

        for (i in 0 until pageCount) {
            val w = inactiveW + extraW * weights[i]
            val left = if (isRtl) cursorX - w else cursorX
            val alpha = 0.22f + (0.68f * weights[i])
            drawRoundRect(
                color = if (weights[i] > 0.5f) EuthopiarColors.TextWhite88.copy(alpha = alpha) else Color.White.copy(alpha = alpha),
                topLeft = Offset(left, 0f),
                size = Size(w, h),
                cornerRadius = corner
            )
            cursorX = if (isRtl) left - gap else left + w + gap
        }
    }
}
