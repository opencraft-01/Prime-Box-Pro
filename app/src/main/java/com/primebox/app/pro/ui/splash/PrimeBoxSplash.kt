package com.primebox.app.pro.ui.splash

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.coroutineContext
import androidx.compose.ui.unit.IntSize
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

private const val TOTAL_MS = 3400
private const val PORTAL_START = 2650        // ekhan theke zoom-in shuru
private const val START_AT = 220f            // prothom faka frame gulo baad
private const val HOLD_AT = 2050f            // sob kichu eshe geche, ekhon home screen banano hobe
private const val MAX_FRAME_MS = 34f         // atke gele animation lafabe na
private const val MAX_DATA_WAIT_MS = 700L
private const val MAX_SETTLE_WAIT_MS = 600L

// Play triangle er outline (x, y, x, y ...)
private val PortalPoints = floatArrayOf(
    405f, 215f, 386f, 217f, 362f, 225f, 341f, 236f, 326f, 247f,
    311f, 261f, 298f, 280f, 288f, 302f, 283f, 319f, 281f, 332f,
    281f, 921f, 281f, 934f, 283f, 947f, 291f, 975f, 302f, 997f,
    316f, 1016f, 334f, 1032f, 346f, 1041f, 356f, 1046f, 384f, 1057f,
    397f, 1060f, 409f, 1061f, 435f, 1060f, 449f, 1058f, 475f, 1050f,
    490f, 1043f, 806f, 862f, 1006f, 742f, 1022f, 730f, 1033f, 721f,
    1043f, 709f, 1053f, 695f, 1059f, 682f, 1064f, 666f, 1067f, 652f,
    1068f, 635f, 1066f, 624f, 1062f, 603f, 1058f, 593f, 1053f, 582f,
    1045f, 570f, 1036f, 559f, 1027f, 550f, 1016f, 542f, 692f, 352f,
    494f, 238f, 466f, 225f, 448f, 219f, 433f, 216f
)
private val PortalCenter = Offset(581f, 640f)   // triangle er bhitorer centre
private const val PORTAL_INRADIUS = 300f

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
private fun seg(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)
/** druto shuru, khub norom sesh */
private fun glide(p: Float): Float { val q = 1f - p; return 1f - q * q * q * q }
/** dui dikei norom (smootherstep) */
private fun silk(p: Float) = p * p * p * (p * (p * 6f - 15f) + 10f)
private fun settle(p: Float): Float { val q = p - 1f; return 1f + 2.1f * q * q * q + 1.1f * q * q }
private fun lerp(a: Float, b: Float, p: Float) = a + (b - a) * p

@Composable
fun PrimeBoxSplash(
    darkTheme: Boolean = isSystemInDarkTheme(),
    onComposeContent: () -> Unit = {},
    awaitContentReady: suspend () -> Unit = {},
    onRevealProgress: (Float) -> Unit = {},
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val decoded by produceState(initialValue = SplashArtworkCache.peek()) {
        if (value == null) value = withContext(Dispatchers.IO) { SplashArtworkCache.load(context) }
    }
    val artwork = decoded
    if (artwork == null) {
        Box(Modifier.fillMaxSize().background(if (darkTheme) Color.Black else Color.White))
        return
    }
    val ring = artwork.ring
    val art = artwork.art
    val dot = artwork.dot
    val pro = artwork.pro

    val background = if (darkTheme) Color.Black else Color.White
    // kalo background e "PRO" sada hobe, noile dekha jabe na
    val proTint = if (darkTheme) ColorFilter.tint(Color.White) else null
    val glowStrength = if (darkTheme) 0.26f else 0.13f

    val portal = remember {
        Path().apply {
            moveTo(PortalPoints[0], PortalPoints[1])
            for (i in 2 until PortalPoints.size step 2) lineTo(PortalPoints[i], PortalPoints[i + 1])
            close()
        }
    }
    val clock = remember { mutableFloatStateOf(START_AT) }
    val finished by rememberUpdatedState(onFinished)
    val composeContent by rememberUpdatedState(onComposeContent)
    val contentReady by rememberUpdatedState(awaitContentReady)
    val reveal by rememberUpdatedState(onRevealProgress)

    LaunchedEffect(Unit) {
        // phone er "remove animations" setting on thakle sorasori sesh
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) {
            composeContent()
            reveal(1f)
            finished()
            return@LaunchedEffect
        }
        suspend fun playUntil(target: Float) {
            var last = withFrameNanos { it }
            while (clock.floatValue < target) {
                val now = withFrameNanos { it }
                val step = ((now - last) / 1_000_000f).coerceAtMost(MAX_FRAME_MS)
                last = now
                clock.floatValue = (clock.floatValue + step).coerceAtMost(target)
                reveal(seg(clock.floatValue, PORTAL_START, TOTAL_MS))
            }
        }
        playUntil(HOLD_AT)
        composeContent()                          // bhari kaj ta logo sthir thakar somoy
        repeat(2) { withFrameNanos { } }
        withTimeoutOrNull(MAX_DATA_WAIT_MS) { contentReady() }
        // open the portal only once home has stopped dropping frames (5 smooth ones in a row)
        withTimeoutOrNull(MAX_SETTLE_WAIT_MS) {
            var smooth = 0
            var last = withFrameNanos { it }
            while (smooth < 5) {
                val now = withFrameNanos { it }
                smooth = if (now - last < 25_000_000L) smooth + 1 else 0
                last = now
            }
        }
        playUntil(TOTAL_MS.toFloat())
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
    ) {
        // Background + halka ambient aurora
        // Offscreen dorkar, jate triangle er jayga ta kete app dekha jay
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // boro offscreen buffer shudhu zoom-in er somoy
                    compositingStrategy = if (clock.floatValue > PORTAL_START) {
                        CompositingStrategy.Offscreen
                    } else {
                        CompositingStrategy.Auto
                    }
                }
        ) {
            val t = clock.floatValue
            drawRect(background)
            inImageSpace(1f) {
                val a = glowStrength * silk(seg(t, 0, 1400))
                val drift = silk(seg(t, 0, 3000))
                glowBlob(Purple, a, Offset(lerp(360f, 500f, drift), lerp(480f, 420f, drift)), 800f)
                glowBlob(Pink, a * 0.8f, Offset(lerp(820f, 690f, drift), lerp(760f, 820f, drift)), 700f)
            }

            val p = seg(t, PORTAL_START, TOTAL_MS)
            if (p > 0f) {
                inPortalSpace(p) { _ ->
                    drawPath(portal, Color.Black, alpha = silk(seg(p, 0f, 0.3f)), blendMode = BlendMode.DstOut)
                }
            }
        }

        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // offscreen shudhu shine (SrcAtop) theke sesh porjonto
                    compositingStrategy = if (clock.floatValue > HOLD_AT) {
                        CompositingStrategy.Offscreen
                    } else {
                        CompositingStrategy.Auto
                    }
                    // zoom-in shuru hole logo samner dike egiye miliye jay
                    val p = seg(clock.floatValue, PORTAL_START, TOTAL_MS)
                    alpha = 1f - silk(seg(p, 0f, 0.35f))
                    scaleX = 1f + 1.2f * p * p
                    scaleY = scaleX
                }
        ) {
            val t = clock.floatValue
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
                val w = seg(t, 1450, 2050)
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
                val h = seg(t, 2050, 2650)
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

        // Portal er ujjwol kinara
        Canvas(Modifier.fillMaxSize()) {
            val p = seg(clock.floatValue, PORTAL_START, TOTAL_MS)
            if (p > 0f && p < 1f) {
                val strokePx = 18f * size.minDimension * 0.64f / 1017f
                val a = seg(p, 0f, 0.15f) * (1f - seg(p, 0.75f, 1f))
                inPortalSpace(p) { total ->
                    drawPath(
                        path = portal,
                        brush = Brush.linearGradient(
                            listOf(Pink, Purple),
                            start = Offset(280f, 230f),
                            end = Offset(1080f, 1070f)
                        ),
                        alpha = a,
                        style = Stroke(width = strokePx / total)
                    )
                }
            }
        }
    }
}

/** triangle outline boro hoye puro screen chhariye jay */
private fun DrawScope.inPortalSpace(p: Float, block: DrawScope.(scale: Float) -> Unit) {
    val k = size.minDimension * 0.64f / 1017f
    val from = center + (PortalCenter - LogoCenter) * k
    val move = silk(p)
    val at = Offset(lerp(from.x, center.x, move), lerp(from.y, center.y, move))
    // screen er kona porjonto dhakte joto boro howa lage
    val maxZoom = hypot(size.width, size.height) / 2f / (PORTAL_INRADIUS * k) * 1.15f
    val total = k * maxZoom.pow(p * p * (3f - 2f * p))   // ease in and out, no last-moment jump
    withTransform({
        translate(at.x - PortalCenter.x * total, at.y - PortalCenter.y * total)
        scale(total, total, Offset.Zero)
    }) { block(total) }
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
        filterQuality = FilterQuality.Medium
    )
}
