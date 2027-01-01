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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
 * p = 0 is [from], p = 1 is [to]. The height leads a little at the bottom and lags at the top,
 * so the shape flows instead of just zooming. Overshoot is handled by the caller as a small
 * scale, so the shape itself never leaves the resting bounds of the glass.
 */
internal fun liquidFrame(p: Float, from: Rect, to: Rect, toRadius: Float): LiquidFrame {
    val q = p.coerceIn(0f, 1f)
    val stretch = q * (1f - q)
    val width = mix(from.width, to.width, q)
    val centerX = mix(from.center.x, to.center.x, q)
    val rect = Rect(
        centerX - width / 2f,
        mix(from.top, to.top, q - stretch * 0.20f),
        centerX + width / 2f,
        mix(from.bottom, to.bottom, q + stretch * 0.35f)
    )
    val capsule = min(rect.width, rect.height) / 2f
    return LiquidFrame(rect, mix(capsule, toRadius, smoothStep(q)).coerceAtMost(capsule))
}

/** Rounded-rect outline used to clip one glass surface to the current morph frame. */
internal data class LiquidFrameShape(val frame: LiquidFrame) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(RoundRect(frame.rect, CornerRadius(frame.radius, frame.radius)))
}

/** Rim light on the moving edge plus a soft flash that peaks halfway, both gone at rest. */
internal fun DrawScope.drawLiquidEdge(frame: LiquidFrame, p: Float, shine: Float) {
    val q = p.coerceIn(0f, 1f)
    val fade = 1f - smoothStep((q - 0.6f) / 0.4f)
    if (fade <= 0.01f || shine <= 0f) return
    drawLiquidGlass(frame, Color.Transparent, shine * fade)
    val flash = 4f * q * (1f - q)
    drawPath(roundPath(frame.rect, frame.radius), Color.White.copy(alpha = 0.07f * flash * shine))
}

internal fun roundPath(rect: Rect, radius: Float): Path =
    Path().apply { addRoundRect(RoundRect(rect, CornerRadius(radius, radius))) }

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
