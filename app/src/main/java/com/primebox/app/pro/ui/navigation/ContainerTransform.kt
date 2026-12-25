@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

// The "tap a thumbnail, the details page grows out of it" container transform.
// Port of Mochy Music's ContainerTransform (commit c534cb8) with its exact timings, easings,
// fade delays and corner-clip maths. Mochy's registry/owner bookkeeping is trimmed: our keys are
// already unique per row.

package com.primebox.app.pro.ui.navigation

import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.AnimatedVisibilityScope
import android.os.Build
import android.view.RoundedCorner
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import java.util.UUID
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

/** the soft spring the page grows out of its card on (~0.6 s), interruptible like iOS opening an app */
const val ContainerOpenDamping = 0.86f
const val ContainerOpenStiffness = 190f

/** the way back: the iOS sheet curve, quick to answer the finger and long soft landing */
const val ContainerCloseMillis = 520
val ContainerCloseEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

/** how far the list behind shrinks and fades while the page is open */
const val ContainerRecedeScale = 1.12f
const val ContainerRecedeAlpha = 0.4f

/** Which card was tapped last, so only that one (not its twin in another row) morphs into the page. */
object ContainerTaps {
    private var mediaId: String? = null
    private var sourceKey: String? = null

    /** Where the tapped card sits on screen (0..1): the list zooms around this point. */
    var origin = TransformOrigin.Center
        private set

    /** True while the list is zooming behind (or back from behind) a card's page. */
    var depthActive = false

    fun tapped(id: String, key: String, at: TransformOrigin) {
        origin = at
        mediaId = id
        sourceKey = key
    }

    fun clear() {
        mediaId = null
        sourceKey = null
    }

    fun isFromCard(id: String?): Boolean = id != null && id == mediaId

    fun keyFor(id: String): String = sourceKey?.takeIf { id == mediaId } ?: "detail|$id"
}

/** Per card instance, survives the trip to the details page and back. */
@Composable
fun rememberCardTransform(mediaId: String): CardTransform {
    val token = rememberSaveable(mediaId) { UUID.randomUUID().toString() }
    val view = LocalView.current
    return remember(mediaId, token, view) { CardTransform(mediaId, "detail|$mediaId|$token", view) }
}

class CardTransform(private val mediaId: String, val key: String, private val view: View) {
    private var bounds = Rect.Zero

    val tracker: Modifier = Modifier.onGloballyPositioned { bounds = it.boundsInWindow() }

    fun tap() {
        val w = view.rootView.width.toFloat()
        val h = view.rootView.height.toFloat()
        val at = if (w > 0f && h > 0f) {
            TransformOrigin((bounds.center.x / w).coerceIn(0f, 1f), (bounds.center.y / h).coerceIn(0f, 1f))
        } else {
            TransformOrigin.Center
        }
        ContainerTaps.tapped(mediaId, key, at)
    }
}

/** Soft-focus on everything around the card while it opens or closes, like iOS. Android 12+. */
@Composable
fun AnimatedVisibilityScope.cardDepthBlur(): Modifier {
    val radius = transition.animateFloat(
        transitionSpec = { tween(ContainerCloseMillis, easing = ContainerCloseEasing) },
        label = "cardDepthBlur"
    ) { if (it == EnterExitState.Visible) 0f else 1f }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return Modifier
    return Modifier.graphicsLayer {
        val px = radius.value * 16.dp.toPx()
        renderEffect = if (ContainerTaps.depthActive && px > 0.5f) BlurEffect(px, px, TileMode.Clamp) else null
    }
}

private object ContainerRegistry {
    val sourceWidths = HashMap<String, Float>()
    val sourceRadii = HashMap<String, Dp>()
    /** the width the opened page settles at, so both sides clip to the same outline */
    var targetWidth = 0f
}

private class MorphingCornerClip(
    private val key: String,
    private val startRadius: Dp,
    private val endRadiusPx: () -> Float,
) : SharedTransitionScope.OverlayClip {
    private val path = Path()

    override fun getClipPath(
        state: SharedTransitionScope.SharedContentState,
        bounds: Rect,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Path {
        val from = ContainerRegistry.sourceWidths[key]
        val to = ContainerRegistry.targetWidth
        // how far along the open animation we are, measured by the bounds themselves
        val t = if (from != null && to > from + 1f) {
            ((bounds.width - from) / (to - from)).coerceIn(0f, 1f)
        } else {
            1f
        }
        val start = ContainerRegistry.sourceRadii[key] ?: startRadius
        val radius = lerp(with(density) { start.toPx() }, endRadiusPx(), t)
        path.rewind()
        path.addRoundRect(RoundRect(bounds, CornerRadius(radius)))
        return path
    }
}

@Composable
private fun rememberMorphingCornerClip(key: String, startRadius: Dp): MorphingCornerClip {
    val view = LocalView.current
    return remember(key, startRadius, view) {
        MorphingCornerClip(key, startRadius) { screenCornerRadiusPx(view) }
    }
}

private fun screenCornerRadiusPx(view: View): Float =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) roundedCornerRadiusPx(view) else 0f

@RequiresApi(Build.VERSION_CODES.S)
private fun roundedCornerRadiusPx(view: View): Float =
    view.rootWindowInsets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius?.toFloat() ?: 0f

/** both sides must pick the same spec, and shrinking means closing */
private val ContainerBoundsTransform = BoundsTransform { initial, target ->
    if (target.width * target.height < initial.width * initial.height) {
        tween(ContainerCloseMillis, easing = ContainerCloseEasing)
    } else {
        spring(
            dampingRatio = ContainerOpenDamping,
            stiffness = ContainerOpenStiffness,
            visibilityThreshold = Rect.VisibilityThreshold,
        )
    }
}

/** On the card / thumbnail. [key] must be identical on the card and on the page. */
@Composable
fun Modifier.detailTransformSource(ctx: SharedCtx?, key: String?, cornerRadius: Dp = 14.dp): Modifier {
    if (ctx == null || key == null) return this
    val clip = rememberMorphingCornerClip(key, cornerRadius)
    return with(ctx.st) {
        this@detailTransformSource
            .onPlaced {
                ContainerRegistry.sourceWidths[key] = it.size.width.toFloat()
                ContainerRegistry.sourceRadii[key] = cornerRadius
            }
            .sharedBounds(
                sharedContentState = rememberSharedContentState(key),
                animatedVisibilityScope = ctx.av,
                // the opened page is drawn above the card, so the card only has to be gone underneath it
                // the card stays solid until the page on top of it is opaque, so nothing dips to black
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(90, delayMillis = 200)),
                boundsTransform = ContainerBoundsTransform,
                resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(
                    ContentScale.FillWidth,
                    Alignment.TopCenter,
                ),
                clipInOverlayDuringTransition = clip,
            )
    }
}

/** On the root of the details page. Same [key] as the card. */
@Composable
fun Modifier.detailTransformTarget(ctx: SharedCtx?, key: String?, sourceCornerRadius: Dp = 14.dp): Modifier {
    if (ctx == null || key == null) return this
    val clip = rememberMorphingCornerClip(key, sourceCornerRadius)
    return with(ctx.st) {
        this@detailTransformTarget
            .onSizeChanged { ContainerRegistry.targetWidth = it.width.toFloat() }
            .sharedBounds(
                sharedContentState = rememberSharedContentState(key),
                animatedVisibilityScope = ctx.av,
                enter = fadeIn(tween(160)),
                // on the way back it stays solid for the first stretch of the shrink so it doesn't ghost
                // over the list while nearly full screen
                exit = fadeOut(tween(260, delayMillis = 140)),
                boundsTransform = ContainerBoundsTransform,
                resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(
                    ContentScale.FillWidth,
                    Alignment.TopCenter,
                ),
                zIndexInOverlay = 1f,
                clipInOverlayDuringTransition = clip,
            )
    }
}
