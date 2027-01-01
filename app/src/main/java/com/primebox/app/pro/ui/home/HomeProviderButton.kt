package com.primebox.app.pro.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.primebox.app.pro.ui.components.LiquidFrame
import com.primebox.app.pro.ui.components.LiquidFrameShape
import com.primebox.app.pro.ui.components.RegisterInWindowGlassOverlay
import com.primebox.app.pro.ui.components.drawLiquidEdge
import com.primebox.app.pro.ui.components.liquidFrame
import com.primebox.app.pro.ui.components.rememberMorphGlass
import com.primebox.app.pro.ui.components.rememberWindowSafeGlassOverlayHost
import com.primebox.app.pro.ui.components.smoothStep
import com.primebox.app.pro.ui.theme.LocalAmoledMode
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.primebox.app.pro.core.model.StreamingProvider
import com.primebox.app.pro.ui.components.AnchoredInWindowGlassPopup
import com.primebox.app.pro.ui.components.tvFocusable
import com.primebox.app.pro.ui.theme.EuthopiarMotionTokens
import com.primebox.app.pro.ui.theme.EuthopiarRadii
import com.primebox.app.pro.ui.theme.GlassSurfaceRole
import com.primebox.app.pro.ui.theme.LocalReduceMotion
import com.primebox.app.pro.ui.theme.Motion
import com.primebox.app.pro.ui.theme.SurfaceHigh
import com.primebox.app.pro.ui.theme.TextPrimary
import com.primebox.app.pro.ui.theme.euthopiarGlassCard
import com.primebox.app.pro.ui.theme.glassElevationShadow
import com.primebox.app.pro.ui.theme.pressable

/**
 * Clean single-logo streaming provider selector anchored in the top-right corner of Home.
 *
 * - Shows ONLY the active selected provider logo (defaults to `All` frosted 2x2 grid icon).
 * - Zero text titles anywhere (keeps full TalkBack accessibility via `contentDescription`).
 * - Smooth GPU-only scale & horizontal shift into `TopHeaderBar` on scroll (zero recomposition
 *   per scroll pixel, full 48dp hit target never clipped).
 * - Tap opens a clean frosted logo-only picker grid (`3` or `4` columns with zero M3 background bleed).
 */
@Composable
fun HomeProviderButton(
    providers: List<StreamingProvider>,
    selectedProvider: StreamingProvider,
    isLoading: Boolean,
    scrollFraction: () -> Float,
    dockedEndShift: Dp = 0.dp,
    onSelectProvider: (StreamingProvider) -> Unit,
    modifier: Modifier = Modifier
) {
    if (providers.size <= 1) return

    val reduceMotion = LocalReduceMotion.current
    var menuExpanded by remember { mutableStateOf(false) }
    var triggerBounds by remember { mutableStateOf<Rect?>(null) }
    // 0 = the small icon, 1 = the open box. The box stays mounted until it has closed.
    val morph = remember { Animatable(0f) }
    var menuMounted by remember { mutableStateOf(false) }
    val overlayHost = rememberWindowSafeGlassOverlayHost()

    LaunchedEffect(menuExpanded) {
        if (menuExpanded) {
            menuMounted = true
            if (reduceMotion) {
                morph.snapTo(1f)
            } else {
                // let the box be measured before it starts to grow
                withFrameNanos { }
                withFrameNanos { }
                morph.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 260f, visibilityThreshold = 0.001f))
            }
        } else if (menuMounted) {
            if (reduceMotion) {
                morph.snapTo(0f)
            } else {
                morph.animateTo(0f, spring(dampingRatio = 1f, stiffness = 320f, visibilityThreshold = 0.001f))
            }
            menuMounted = false
        }
    }

    val isFiltered = selectedProvider != StreamingProvider.ALL

    val buttonShape = RoundedCornerShape(12.dp)
    val rimBrush = remember(isFiltered) {
        Brush.verticalGradient(
            colors = if (isFiltered) {
                listOf(Color.White.copy(alpha = 0.50f), Color.White.copy(alpha = 0.18f))
            } else {
                listOf(Color.White.copy(alpha = 0.36f), Color.White.copy(alpha = 0.12f))
            }
        )
    }

    // Single selected provider button (48dp a11y target wrapping crisp 36dp squircle).
    // No separate clear button — tap directly to switch providers or return to All.
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .padding(end = dockedEndShift)
            .size(48.dp)
            .tvFocusable(shape = buttonShape)
            .semantics(mergeDescendants = true) {
                contentDescription = selectedProvider.displayName
            }
            .pressable(
                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                role = Role.DropdownList,
                onClickLabel = selectedProvider.displayName,
                onClick = { menuExpanded = true }
            )
    ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .onGloballyPositioned { coords -> triggerBounds = coords.boundsInRoot() }
                    .graphicsLayer {
                        val t = scrollFraction().coerceIn(0f, 1f)
                        val s = 1.0f - 0.12f * t
                        transformOrigin = TransformOrigin(1f, 0.5f)
                        scaleX = s
                        scaleY = s
                        shadowElevation = 10f - 6f * t
                        // while the box is out, the icon has "become" it
                        alpha = if (overlayHost != null && morph.value > 0.001f) 0f else 1f
                    }
                    .clip(buttonShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xE01C202B), Color(0xE0101219))
                        )
                    )
                    .border(
                        width = if (isFiltered) 1.25.dp else 1.dp,
                        brush = rimBrush,
                        shape = buttonShape
                    )
            ) {
                AnimatedContent(
                    targetState = selectedProvider,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            (fadeIn(tween(Motion.DurationFast, easing = Motion.EaseOutQuint)) +
                                scaleIn(initialScale = 0.88f, animationSpec = EuthopiarMotionTokens.SpringMicro))
                                .togetherWith(
                                    fadeOut(tween(Motion.DurationSnap, easing = Motion.EaseOutQuint)) +
                                        scaleOut(targetScale = 0.88f, animationSpec = tween(Motion.DurationSnap))
                                )
                        }
                    },
                    label = "homeSelectedProviderLogo"
                ) { provider ->
                    val logoRes = streamingProviderLogoRes(provider)
                    if (logoRes != null) {
                        Image(
                            painter = painterResource(id = logoRes),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.GridView,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.94f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                if (isLoading) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.48f))
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            color = Color.White,
                            strokeWidth = 1.8.dp
                        )
                    }
                }
            }

            val pick: (StreamingProvider) -> Unit = { picked ->
                menuExpanded = false
                onSelectProvider(picked)
            }
            val bounds = triggerBounds
            if (overlayHost != null && bounds != null) {
                RegisterInWindowGlassOverlay(
                    host = overlayHost,
                    key = "home_provider_logo_picker",
                    visible = menuMounted
                ) { hostHaze ->
                    ProviderMorphMenu(
                        expanded = menuExpanded,
                        progress = { morph.value },
                        triggerBoundsInRoot = bounds,
                        providers = providers,
                        selectedProvider = selectedProvider,
                        hazeState = hostHaze,
                        onDismiss = { menuExpanded = false },
                        onPick = pick
                    )
                }
            } else {
                AnchoredInWindowGlassPopup(
                    overlayKey = "home_provider_logo_picker",
                    visible = menuExpanded,
                    triggerBoundsInRoot = triggerBounds,
                    alignment = Alignment.TopEnd,
                    onDismissRequest = { menuExpanded = false }
                ) { hostHaze ->
                    Box {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .providerMenuGlass(hostHaze)
                        )
                        ProviderLogoGrid(providers, selectedProvider, pick)
                    }
                }
            }
    }
}

@Composable
private fun Modifier.providerMenuGlass(hazeState: HazeState?): Modifier =
    euthopiarGlassCard(
        shape = RoundedCornerShape(EuthopiarRadii.l),
        cornerRadius = EuthopiarRadii.l,
        hazeState = hazeState,
        useSpecularBrush = true,
        surfaceRole = GlassSurfaceRole.MODAL_DIALOG,
        scrimBacked = false
    )

/**
 * The picker as one piece of glass that flows out of the trigger icon and back into it.
 * Logos are laid out full size from the start and only revealed, so nothing stretches.
 * [progress] is read in layer and draw blocks only, so motion does not recompose the grid.
 */
@Composable
private fun ProviderMorphMenu(
    expanded: Boolean,
    progress: () -> Float,
    triggerBoundsInRoot: Rect,
    providers: List<StreamingProvider>,
    selectedProvider: StreamingProvider,
    hazeState: HazeState?,
    onDismiss: () -> Unit,
    onPick: (StreamingProvider) -> Unit
) {
    BackHandler(enabled = expanded, onBack = onDismiss)
    val density = LocalDensity.current
    val edgeMarginPx = with(density) { 12.dp.roundToPx() }
    val iconRadiusPx = with(density) { 12.dp.toPx() }
    val boxRadiusPx = with(density) { EuthopiarRadii.l.toPx() }
    val shine = rememberMorphGlass(LocalAmoledMode.current).shine
    var menuSize by remember { mutableStateOf(IntSize.Zero) }

    // Top-right corner of the box sits on the top-right corner of the icon.
    val x = (triggerBoundsInRoot.right - menuSize.width).roundToInt().coerceAtLeast(edgeMarginPx)
    val y = triggerBoundsInRoot.top.roundToInt()

    // the current outline, in the box's own coordinates
    val frameNow: () -> LiquidFrame = {
        val to = Rect(0f, 0f, menuSize.width.toFloat(), menuSize.height.toFloat())
        val from = triggerBoundsInRoot.translate(-x.toFloat(), -y.toFloat())
        val p = progress().coerceIn(0f, 1f)
        liquidFrame(p, from, to, boxRadiusPx)
            .copy(radius = iconRadiusPx + (boxRadiusPx - iconRadiusPx) * p)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                // a tap anywhere else closes it; while closing, touches pass through
                if (expanded) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
                } else Modifier
            )
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(x, y) }
                .onSizeChanged { menuSize = it }
                .graphicsLayer {
                    val p = progress()
                    val swell = 1f + (p - 1f).coerceAtLeast(0f) * 0.6f
                    transformOrigin = TransformOrigin(1f, 0f)
                    scaleX = swell
                    scaleY = swell
                    alpha = if (menuSize == IntSize.Zero || p <= 0.001f) 0f else 1f
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { /* taps inside stay inside */ }
                )
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = smoothStep((progress() - 0.7f) / 0.3f) }
                    .glassElevationShadow(cornerRadius = EuthopiarRadii.l, elevationAlpha = 0.28f)
            )
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        clip = progress() < 0.999f
                        if (clip) shape = LiquidFrameShape(frameNow())
                    }
                    .drawWithContent {
                        drawContent()
                        val p = progress()
                        if (p < 0.999f) drawLiquidEdge(frameNow(), p, shine)
                    }
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .providerMenuGlass(hazeState)
                )
                // the icon rides in the middle of the growing glass and fades away
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .graphicsLayer {
                            val frame = frameNow()
                            translationX = frame.rect.center.x - size.width / 2f
                            translationY = frame.rect.center.y - size.height / 2f
                            alpha = 1f - smoothStep(progress() / 0.35f)
                        }
                ) {
                    val logoRes = streamingProviderLogoRes(selectedProvider)
                    if (logoRes != null) {
                        Image(
                            painter = painterResource(id = logoRes),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.GridView,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.94f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                ProviderLogoGrid(
                    providers = providers,
                    selectedProvider = selectedProvider,
                    onPick = onPick,
                    modifier = Modifier.graphicsLayer {
                        alpha = smoothStep((progress() - 0.25f) / 0.55f)
                    }
                )
            }
        }
    }
}

/**
 * Logo-only grid shown inside the picker glass.
 * Uses 3 columns for <= 9 items and 4 columns for 10+ to avoid lonely orphan slots.
 */
@Composable
private fun ProviderLogoGrid(
    providers: List<StreamingProvider>,
    selectedProvider: StreamingProvider,
    onPick: (StreamingProvider) -> Unit,
    modifier: Modifier = Modifier
) {
    val columns = if (providers.size >= 10) 4 else 3
    val rows = remember(providers, columns) { providers.chunked(columns) }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.padding(12.dp)
    ) {
        rows.forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowItems.forEach { option ->
                    val isCurrent = option == selectedProvider
                    val logoRes = streamingProviderLogoRes(option)
                    val shape = RoundedCornerShape(13.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(50.dp)
                            .tvFocusable(shape = shape)
                            .semantics {
                                selected = isCurrent
                                contentDescription = option.displayName
                            }
                            .clip(shape)
                            .background(if (logoRes == null) SurfaceHigh else Color(0xFF0E1016))
                            .border(
                                width = if (isCurrent) 1.75.dp else 1.dp,
                                color = if (isCurrent) Color.White.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.14f),
                                shape = shape
                            )
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                role = Role.Button,
                                onClickLabel = "Filter by ${option.displayName}",
                                onClick = { onPick(option) }
                            )
                    ) {
                        if (logoRes != null) {
                            Image(
                                painter = painterResource(id = logoRes),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.GridView,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        if (isCurrent) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0B0B0F))
                                    .padding(1.5.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color(0xFF0B0B0F),
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        }
                    }
                }
                repeat(columns - rowItems.size) {
                    Spacer(modifier = Modifier.width(50.dp))
                }
            }
        }
    }
}
