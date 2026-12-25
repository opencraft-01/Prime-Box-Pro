package com.primebox.app.pro.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.min
import kotlin.math.roundToInt

/** One frame of the pill <-> popup liquid morph, in window coordinates. */
internal data class LiquidFrame(val rect: Rect, val radius: Float)

/** Progress at which the free hanging droplet is fully formed. */
private const val DropPhase = 0.34f

/** The neck back to the pill has snapped by this progress. */
private const val NeckSnap = 0.6f

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

private fun smooth(t: Float): Float {
    val c = t.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}

/**
 * p = 0 is the pill, p = [DropPhase] a droplet hanging under it, p = 1 the popup.
 * p may overshoot 1 (spring), which gives the jelly wobble.
 * Run backwards, the top edge leads, so the popup is sucked back up into the pill.
 */
internal fun liquidFrame(p: Float, pill: Rect, rest: Rect, dialogRadius: Float, density: Float): LiquidFrame {
    val dropW = 72f * density
    val dropH = 90f * density
    val dropCx = mix(pill.center.x, rest.center.x, 0.35f)
    val dropTop = pill.bottom + 30f * density
    val drop = Rect(dropCx - dropW / 2f, dropTop, dropCx + dropW / 2f, dropTop + dropH)

    return if (p < DropPhase) {
        val t = (p / DropPhase).coerceIn(0f, 1f)
        val side = smooth(t)
        val lead = smooth(t / 0.7f)          // bottom edge falls first
        val trail = smooth((t - 0.3f) / 0.7f) // top edge lets go later
        val rect = Rect(
            mix(pill.left, drop.left, side),
            mix(pill.top, drop.top, trail),
            mix(pill.right, drop.right, side),
            mix(pill.bottom, drop.bottom, lead)
        )
        LiquidFrame(rect, min(rect.width, rect.height) / 2f)
    } else {
        val u = (p - DropPhase) / (1f - DropPhase)
        val b = if (u < 1f) u * u * (2f - u) else u
        val rect = Rect(
            mix(drop.left, rest.left, b),
            mix(drop.top, rest.top, b),
            mix(drop.right, rest.right, b),
            mix(drop.bottom, rest.bottom, b)
        )
        val round = u.coerceIn(0f, 1f)
        LiquidFrame(rect, mix(dropW / 2f, dialogRadius, round * round))
    }
}

internal fun roundPath(rect: Rect, radius: Float): Path =
    Path().apply { addRoundRect(RoundRect(rect, CornerRadius(radius, radius))) }

/** Measures and places the node at [rect] (local coords); null keeps the full parent size. */
internal fun Modifier.liquidBounds(rect: Rect?): Modifier = layout { measurable, constraints ->
    val w = rect?.width?.roundToInt()?.coerceAtLeast(1) ?: constraints.maxWidth
    val h = rect?.height?.roundToInt()?.coerceAtLeast(1) ?: constraints.maxHeight
    val placeable = measurable.measure(Constraints.fixed(w, h))
    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.place(rect?.left?.roundToInt() ?: 0, rect?.top?.roundToInt() ?: 0)
    }
}

/**
 * The glass left behind on the pill plus the stretching neck that joins it to the drop.
 * Only the part outside the popup body is painted, so the two never double up.
 */
@Composable
internal fun LiquidNeck(progress: Float, pill: Rect, body: LiquidFrame) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow() }
    ) {
        val s = 1f - smooth(progress / NeckSnap)
        if (s <= 0.02f) return@Canvas

        val src = pill.translate(-origin.x, -origin.y)
        val dst = body.rect.translate(-origin.x, -origin.y)

        val halfW = src.width / 2f * (0.3f + 0.7f * s)
        val halfH = src.height / 2f * (0.3f + 0.7f * s)
        val left = Rect(src.center.x - halfW, src.center.y - halfH, src.center.x + halfW, src.center.y + halfH)
        var liquid = roundPath(left, halfH)

        val y1 = src.center.y
        val r2 = min(dst.width, dst.height) / 2f
        val y2 = dst.top + r2
        if (y2 - y1 > 4f) {
            val half1 = min(halfH * 3.2f, halfW)
            val half2 = r2 * 0.85f
            val waist = min(half1, half2) * (0.15f + 0.65f * s)
            val x1 = src.center.x
            val x2 = dst.center.x
            val midX = (x1 + x2) / 2f
            val midY = (left.bottom + dst.top) / 2f
            val neck = Path().apply {
                moveTo(x1 - half1, y1)
                quadraticBezierTo(
                    2f * (midX - waist) - (x1 - half1 + x2 - half2) / 2f, 2f * midY - (y1 + y2) / 2f,
                    x2 - half2, y2
                )
                lineTo(x2 + half2, y2)
                quadraticBezierTo(
                    2f * (midX + waist) - (x1 + half1 + x2 + half2) / 2f, 2f * midY - (y1 + y2) / 2f,
                    x1 + half1, y1
                )
                close()
            }
            liquid = Path.combine(PathOperation.Union, liquid, neck)
        }
        val outside = Path.combine(PathOperation.Difference, liquid, roundPath(dst, body.radius))

        drawPath(outside, Color(0xFF15171C).copy(alpha = 0.55f * s))
        drawPath(
            outside,
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.22f * s), Color.White.copy(alpha = 0.07f * s)),
                startY = left.top,
                endY = maxOf(y2, left.bottom)
            )
        )
        drawPath(outside, Color.White.copy(alpha = 0.45f * s), style = Stroke(width = 1.dp.toPx()))
    }
}
