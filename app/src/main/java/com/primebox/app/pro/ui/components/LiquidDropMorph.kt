package com.primebox.app.pro.ui.components

import com.primebox.app.pro.ui.theme.LocalUiBlurEnabled
import com.primebox.app.pro.ui.theme.LocalGlassStyle
import com.primebox.app.pro.ui.theme.EuthopiarGlassTokens
import com.primebox.app.pro.data.preferences.GlassStyle
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.min

/** One frame of a liquid morph. */
internal data class LiquidFrame(val rect: Rect, val radius: Float)

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

internal fun smoothStep(t: Float): Float {
    val c = t.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}

/**
 * p = 0 is [from], p = 1 is [to]. p comes from a bouncy spring, so it may go past both ends:
 * past 1 the glass swells and settles back, below 0 the small shape squashes like jelly.
 * The bottom edge runs ahead and the top lags, which stretches it like a drop.
 */
internal fun liquidFrame(p: Float, from: Rect, to: Rect, toRadius: Float): LiquidFrame {
    val q = p.coerceIn(0f, 1f)
    if (p < 0f) {
        val k = (-p).coerceAtMost(0.12f)
        val w = from.width * (1f + k * 1.6f)
        val h = from.height * (1f - k * 2.2f)
        val c = from.center
        val rect = Rect(c.x - w / 2f, c.y - h / 2f, c.x + w / 2f, c.y + h / 2f)
        return LiquidFrame(rect, min(w, h) / 2f)
    }
    val over = (p - q).coerceAtMost(0.12f) * 0.75f
    val stretch = q * (1f - q)
    val bottom = q + stretch * 0.55f + over
    val top = q - stretch * 0.30f + over * 0.35f
    val side = q - stretch * 0.20f + over * 0.55f
    val rect = Rect(
        mix(from.left, to.left, side),
        mix(from.top, to.top, top),
        mix(from.right, to.right, side),
        mix(from.bottom, to.bottom, bottom)
    )
    val capsule = min(rect.width, rect.height) / 2f
    return LiquidFrame(rect, mix(capsule, toRadius, smoothStep(q)).coerceAtMost(capsule))
}

internal fun roundPath(rect: Rect, radius: Float): Path =
    Path().apply { addRoundRect(RoundRect(rect, CornerRadius(radius, radius))) }

/**
 * The gooey bridge between a round source (the pill) and the moving drop.
 * [strength] 1 = thick liquid neck, 0 = snapped.
 */
internal fun liquidNeckPath(source: Rect, drop: Rect, strength: Float): Path {
    val s = strength.coerceIn(0f, 1f)
    val halfW = source.width / 2f * (0.45f + 0.55f * s)
    val halfH = source.height / 2f * (0.45f + 0.55f * s)
    val c = source.center
    val blob = Rect(c.x - halfW, c.y - halfH, c.x + halfW, c.y + halfH)
    val liquid = roundPath(blob, min(halfW, halfH))

    val r2 = min(drop.width, drop.height) / 2f
    val y1 = c.y
    val y2 = drop.top + r2
    if (y2 - y1 <= 2f) return liquid

    val half1 = min(halfW, halfH * 1.6f)
    val half2 = r2 * 0.9f
    // the waist pinches inwards as the neck gets weaker
    val waist = min(half1, half2) * (0.12f + 0.75f * s)
    val x2 = drop.center.x
    val midX = (c.x + x2) / 2f
    val midY = (y1 + y2) / 2f
    val neck = Path().apply {
        moveTo(c.x - half1, y1)
        cubicTo(midX - waist, midY, midX - waist, midY, x2 - half2, y2)
        lineTo(x2 + half2, y2)
        cubicTo(midX + waist, midY, midX + waist, midY, c.x + half1, y1)
        close()
    }
    return Path.combine(PathOperation.Union, liquid, neck)
}

/** Dark liquid glass: body, inner light, bright rim and a moving glint. Cheap enough for 120 Hz. */
internal fun DrawScope.drawLiquidGlass(frame: LiquidFrame, body: Color, shine: Float) {
    val rect = frame.rect
    if (rect.width <= 1f || rect.height <= 1f) return
    val path = roundPath(rect, frame.radius)
    drawPath(path, body)
    drawPath(
        path,
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.14f * shine), Color.Transparent, Color.White.copy(alpha = 0.05f * shine)),
            startY = rect.top,
            endY = rect.bottom
        )
    )
    drawPath(
        path,
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.70f * shine),
                Color.White.copy(alpha = 0.08f * shine),
                Color.White.copy(alpha = 0.40f * shine)
            ),
            start = rect.topLeft,
            end = rect.bottomRight
        ),
        style = Stroke(width = 1.25.dp.toPx())
    )
    val glint = min(rect.width, rect.height) * 0.30f
    if (glint > 2f) {
        val centre = Offset(rect.left + rect.width * 0.28f, rect.top + glint * 0.7f)
        drawCircle(
            Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.22f * shine), Color.Transparent),
                center = centre,
                radius = glint
            ),
            radius = glint,
            center = centre
        )
    }
}

/** Colours of the moving drop for the current glass style, matching what it turns into at rest. */
internal data class MorphGlass(val pill: Color, val card: Color, val shine: Float) {
    /** p = 0 is the pill, p = 1 is the popup card. */
    fun body(p: Float): Color = lerp(pill, card, p.coerceIn(0f, 1f))
}

@Composable
internal fun rememberMorphGlass(isAmoled: Boolean): MorphGlass {
    val style = LocalGlassStyle.current
    val blur = LocalUiBlurEnabled.current
    val solid = EuthopiarGlassTokens.fallbackFill(isAmoled)
    // what a blurred dark surface looks like once it rests
    val frostedCard = if (isAmoled) Color(0xFF16171B) else Color(0xFF212329)
    return remember(style, blur, solid, frostedCard) {
        when {
            // Default, or blur switched off: solid surfaces, no rim light or glint
            style == GlassStyle.DEFAULT || !blur -> MorphGlass(solid, solid, 0f)
            style == GlassStyle.FROSTED -> MorphGlass(
                pill = frostedCard.copy(alpha = 0.62f),
                card = frostedCard.copy(alpha = 0.94f),
                shine = 0.25f
            )
            else -> MorphGlass(
                pill = Color(0xFF121419).copy(alpha = 0.30f),
                card = frostedCard.copy(alpha = 0.90f),
                shine = 0.75f
            )
        }
    }
}
