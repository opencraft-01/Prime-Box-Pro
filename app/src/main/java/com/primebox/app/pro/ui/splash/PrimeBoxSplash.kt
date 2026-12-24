package com.primebox.app.pro.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.imageResource
import androidx.compose.foundation.background
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.IntSize
import kotlin.math.cos
import kotlin.math.sin
import com.primebox.app.pro.R

private const val TOTAL_MS = 3000

// Sob coordinate original 1254x1254 image er pixel e
private const val IMAGE_SIZE = 1254
private val LogoCenter = Offset(590f, 590f)
private val ArtPivot = Offset(580f, 640f)
private val LiquidOrigin = Offset(330f, 950f)
private val DotStart = Offset(773f, 408f)
private val DotEnd = Offset(889f, 347f)
private const val RING_START = 311f          // bar er pasher gap

private val Pink = Color(0xFFFF6FF0)
private val Purple = Color(0xFF9B45E8)

// ArtPivot theke ring er duroto, proti 5 degree (comet er rasta)
private val RingRadius = floatArrayOf(
    488f, 482f, 462f, 428f, 397f, 372f, 352f, 337f, 325f, 316f, 311f, 307f,
    306f, 308f, 311f, 317f, 326f, 338f, 354f, 374f, 400f, 428f, 449f, 461f,
    465f, 460f, 446f, 423f, 392f, 367f, 347f, 331f, 319f, 311f, 305f, 301f,
    300f, 301f, 305f, 311f, 319f, 331f, 347f, 367f, 392f, 424f, 452f, 467f,
    471f, 466f, 453f, 429f, 400f, 374f, 354f, 338f, 326f, 317f, 311f, 309f,
    315f, 320f, 325f, 330f, 335f, 337f, 352f, 373f, 398f, 431f, 465f, 483f
)

private fun seg(t: Float, from: Int, to: Int) = ((t - from) / (to - from)).coerceIn(0f, 1f)
/** druto shuru, khub norom sesh */
private fun glide(p: Float): Float { val q = 1f - p; return 1f - q * q * q * q }
/** dui dikei norom (smootherstep) */
private fun silk(p: Float) = p * p * p * (p * (p * 6f - 15f) + 10f)
private fun settle(p: Float): Float { val q = p - 1f; return 1f + 2.1f * q * q * q + 1.1f * q * q }
private fun lerp(a: Float, b: Float, p: Float) = a + (b - a) * p

private class SplashArtwork(
    val ring: ImageBitmap,
    val art: ImageBitmap,
    val dot: ImageBitmap,
    val pro: ImageBitmap
)

@Composable
fun PrimeBoxSplash(
    darkTheme: Boolean = isSystemInDarkTheme(),
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val background = if (darkTheme) Color.Black else Color.White

    // Decode the four 1254x1254 bitmaps off the main thread. Decoding them inside composition
    // stalled the first frame, which is what made the splash start late on app open.
    val decoded by produceState<SplashArtwork?>(initialValue = null) {
        value = withContext(Dispatchers.IO) {
            fun load(id: Int) = android.graphics.BitmapFactory
                .decodeResource(context.resources, id)
                .asImageBitmap()
            SplashArtwork(
                ring = load(R.drawable.logo_ring),
                art = load(R.drawable.logo_art),
                dot = load(R.drawable.logo_dot),
                pro = load(R.drawable.logo_pro)
            )
        }
    }
    val artwork = decoded
    if (artwork == null) {
        Box(Modifier.fillMaxSize().background(background))
        return
    }
    val ring = artwork.ring
    val art = artwork.art
    val dot = artwork.dot
    val pro = artwork.pro
    // kalo background e "PRO" sada hobe, noile dekha jabe na
    val proTint = if (darkTheme) ColorFilter.tint(Color.White) else null
    val glowStrength = if (darkTheme) 0.26f else 0.13f

    val clock = remember { Animatable(0f) }
    val finished by rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        clock.animateTo(TOTAL_MS.toFloat(), tween(TOTAL_MS, easing = LinearEasing))
        finished()
    }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            }
            .graphicsLayer { alpha = 1f - silk(seg(clock.value, 2650, TOTAL_MS)) }
    ) {
        // Background + halka ambient aurora
        Canvas(Modifier.fillMaxSize()) {
            val t = clock.value
            drawRect(background)
            inImageSpace(1f) {
                val a = glowStrength * silk(seg(t, 0, 1400))
                val drift = silk(seg(t, 0, TOTAL_MS))
                glowBlob(Purple, a, Offset(lerp(360f, 500f, drift), lerp(480f, 420f, drift)), 800f)
                glowBlob(Pink, a * 0.8f, Offset(lerp(820f, 690f, drift), lerp(760f, 820f, drift)), 700f)
            }
        }

        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    // sesh e logo ta samner dike egiye miliye jay
                    val e = seg(clock.value, 2650, TOTAL_MS)
                    scaleX = 1f + 0.12f * e * e
                    scaleY = scaleX
                }
        ) {
            val t = clock.value
            // puro somoy dhore dhire cinematic push-in
            inImageSpace(lerp(0.93f, 1f, glide(seg(t, 0, 2600)))) {

                // 1) Ring ta nije nije aka hoy
                val r = silk(seg(t, 100, 1200))
                masked(if (r < 1f) sweepMask(r) else null) { picture(ring) }

                // 2) Bhitorer art liquid er moto bhore othe
                val l = seg(t, 450, 1550)
                if (l > 0f) {
                    val s = lerp(0.9f, 1f, glide(seg(t, 450, 1650)))
                    withTransform({ scale(s, s, ArtPivot) }) {
                        val radius = 1150f * silk(l)
                        masked(if (l < 1f) liquidMask(radius) else null) {
                            picture(art, alpha = seg(t, 450, 900))
                        }
                    }
                }

                // Ring er matha te alor bindu
                val head = seg(t, 100, 1200)
                if (head > 0f && head < 1f) {
                    val angle = (RING_START + 360f * r) % 360f
                    val i = (angle / 5f).toInt()
                    val radius = lerp(RingRadius[i % 72], RingRadius[(i + 1) % 72], angle / 5f - i)
                    val rad = Math.toRadians(angle.toDouble())
                    val pos = ArtPivot + Offset(cos(rad).toFloat() * radius, sin(rad).toFloat() * radius)
                    val a = sin(head * Math.PI.toFloat())
                    glowBlob(Pink, 0.8f * a, pos, 85f)
                    drawCircle(Color.White, radius = 13f, center = pos, alpha = a)
                }

                // 3) Dot bar er matha theke bhese ber hoy
                val d = seg(t, 1150, 1750)
                if (d > 0f) {
                    val k = settle(d)
                    val pos = Offset(lerp(DotStart.x, DotEnd.x, k), lerp(DotStart.y, DotEnd.y, k))
                    val s = lerp(0.3f, 1f, glide(d))
                    withTransform({
                        translate(pos.x - DotEnd.x, pos.y - DotEnd.y)
                        scale(s, s, DotEnd)
                    }) { picture(dot, alpha = seg(t, 1150, 1300)) }
                }
                val w = seg(t, 1500, 2150)
                if (w > 0f && w < 1f) {
                    drawCircle(
                        color = Pink,
                        radius = lerp(64f, 150f, glide(w)),
                        center = DotEnd,
                        alpha = 0.5f * (1f - w),
                        style = Stroke(width = lerp(9f, 1f, w))
                    )
                }

                // 4) PRO hate lekhar moto fute othe
                val q = seg(t, 1500, 2000)
                if (q > 0f) {
                    withTransform({ translate(0f, lerp(24f, 0f, glide(q))) }) {
                        masked(if (q < 1f) wipeMask(silk(q)) else null) {
                            picture(pro, filter = proTint)
                        }
                    }
                }

                // 5) Ekbar halka shine
                val h = seg(t, 1850, 2600)
                if (h > 0f && h < 1f) {
                    val x = lerp(-500f, 1750f, silk(h))
                    drawRect(
                        brush = Brush.linearGradient(
                            0f to Color.Transparent,
                            0.5f to Color.White.copy(alpha = 0.45f),
                            1f to Color.Transparent,
                            start = Offset(x - 200f, 0f),
                            end = Offset(x + 200f, 150f)
                        ),
                        topLeft = Offset.Zero,
                        size = Size(IMAGE_SIZE.toFloat(), IMAGE_SIZE.toFloat()),
                        blendMode = BlendMode.SrcAtop
                    )
                }
            }
        }
    }
}

/** logo ke screen er majhkhane boshay, bhitore image pixel coordinate */
private fun DrawScope.inImageSpace(zoom: Float, block: DrawScope.() -> Unit) {
    val k = size.minDimension * 0.64f / 1017f * zoom   // 1017 = logo er width
    withTransform({
        translate(center.x - LogoCenter.x * k, center.y - LogoCenter.y * k)
        scale(k, k, Offset.Zero)
    }, block)
}

private class Mask(val brush: Brush, val rotation: Float = 0f)

/** content ke alada layer e ekei mask diye kate */
private fun DrawScope.masked(mask: Mask?, content: DrawScope.() -> Unit) {
    if (mask == null) {
        content()
        return
    }
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(-200f, -200f, 1454f, 1454f), Paint())
        content()
        withTransform({ rotate(mask.rotation, ArtPivot) }) {
            drawRect(
                brush = mask.brush,
                topLeft = Offset(-1500f, -1500f),
                size = Size(4200f, 4200f),
                blendMode = BlendMode.DstIn
            )
        }
        canvas.restore()
    }
}

private fun sweepMask(p: Float): Mask {
    val soft = 0.05f
    val from = p * (1f + soft) - soft
    return Mask(
        Brush.sweepGradient(
            0f to Color.Black,
            from.coerceAtLeast(0f) to Color.Black,
            (from + soft).coerceIn(0.001f, 1f) to Color.Transparent,
            1f to Color.Transparent,
            center = ArtPivot
        ),
        rotation = RING_START
    )
}

private fun liquidMask(radius: Float): Mask {
    val r = radius.coerceAtLeast(1f)
    return Mask(
        Brush.radialGradient(
            0f to Color.Black,
            ((r - 140f) / r).coerceAtLeast(0f) to Color.Black,
            1f to Color.Transparent,
            center = LiquidOrigin,
            radius = r
        )
    )
}

private fun wipeMask(p: Float): Mask {
    val edge = p * 1.25f
    return Mask(
        Brush.linearGradient(
            0f to Color.Black,
            (edge - 0.25f).coerceIn(0f, 1f) to Color.Black,
            edge.coerceIn(0.001f, 1f) to Color.Transparent,
            1f to Color.Transparent,
            start = Offset(50f, 300f),
            end = Offset(320f, 160f)
        )
    )
}

private fun DrawScope.glowBlob(color: Color, alpha: Float, at: Offset, radius: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            0f to color.copy(alpha = alpha),
            0.5f to color.copy(alpha = alpha * 0.4f),
            1f to Color.Transparent,
            center = at,
            radius = radius
        ),
        radius = radius,
        center = at
    )
}

private fun DrawScope.picture(image: ImageBitmap, alpha: Float = 1f, filter: ColorFilter? = null) {
    drawImage(
        image = image,
        dstSize = IntSize(IMAGE_SIZE, IMAGE_SIZE),
        alpha = alpha,
        colorFilter = filter,
        filterQuality = FilterQuality.High
    )
}
