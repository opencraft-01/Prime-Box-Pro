package com.primebox.app.pro.ui.components

import androidx.compose.ui.layout.layout
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import android.os.Build
import androidx.compose.animation.*
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.abs
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.primebox.app.pro.data.preferences.GlassStyle
import com.primebox.app.pro.data.preferences.PreferencesRepository
import com.primebox.app.pro.data.update.ApkDownloadState
import com.primebox.app.pro.data.update.AppUpdateManager
import com.primebox.app.pro.data.update.ReleaseInfo
import com.primebox.app.pro.data.update.UpdateCheckState
import com.primebox.app.pro.ui.icons.LucideIcons
import com.primebox.app.pro.ui.theme.*
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

private var lastSkippedVersion: String = ""

/**
 * Obsidian frosted glass banner notifying the user that a new version of Euthopiar is available.
 * Designed identically to [OfflineBanner] to preserve visual cohesion.
 */
@Composable
fun HomeUpdateBanner(
    onOpenUpdatePopup: (ReleaseInfo, String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    onBoundsChanged: (androidx.compose.ui.geometry.Rect) -> Unit = {},
    hidden: Boolean = false,
    liquidBackdropController: LiquidBackdropController? = null
) {
    val context = LocalContext.current
    val updateManager = remember(context) { AppUpdateManager.getInstance(context) }
    val updateState by updateManager.updateState.collectAsState()
    val bannerDismissed by updateManager.bannerDismissedForSession.collectAsState()
    val preferencesRepository = remember(context) { PreferencesRepository.getInstance(context) }
    // Remembered across visits so the pill is right from the first frame after coming back.
    val skippedVersion by preferencesRepository.skippedUpdateVersion.collectAsState(initial = lastSkippedVersion)
    SideEffect { lastSkippedVersion = skippedVersion }
    val isAmoled = LocalAmoledMode.current
    val isLiquidGlass = LocalGlassStyle.current == GlassStyle.LIQUID
    val uiBlurEnabled = LocalUiBlurEnabled.current
    val reduceMotion = LocalReduceMotion.current
    val isLowEnd = remember(context) { context.isLowEndHardware() }
    val canBlur = uiBlurEnabled && !isLowEnd && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hazeState != null
    // Refraction belongs to Liquid Glass only; Frosted blurs and Default stays solid.
    val refracts = isLiquidGlass && liquidBackdropController != null && uiBlurEnabled && !isLowEnd &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val bannerFill = EuthopiarGlassTokens.chromeFill(isAmoled)
    val fallbackFill = EuthopiarGlassTokens.fallbackFill(isAmoled)

    val morphGlass = rememberMorphGlass(isAmoled)
    val downloadState by updateManager.downloadState.collectAsState()
    val downloading = downloadState as? ApkDownloadState.Downloading
    val readyToInstall = downloadState as? ApkDownloadState.ReadyToInstall

    val availableRelease = (updateState as? UpdateCheckState.UpdateAvailable)?.release
    val currentVersion = (updateState as? UpdateCheckState.UpdateAvailable)?.currentVersion.orEmpty()
    // A running download keeps the pill on screen even if the banner was dismissed earlier.
    val isVisible = availableRelease != null && (
        downloading != null || readyToInstall != null ||
            (!bannerDismissed && availableRelease.versionName != skippedVersion)
        )

    // 0 = a bead of glass in the middle of the pill's own place, 1 = the full pill.
    var emerged by rememberSaveable { mutableStateOf(false) }
    val drop = remember { Animatable(if (emerged && isVisible) 1f else 0f) }
    var shown by remember { mutableStateOf(emerged && isVisible) }
    var lastRelease by remember { mutableStateOf(availableRelease) }
    if (availableRelease != null) lastRelease = availableRelease
    val latestBounds by rememberUpdatedState(onBoundsChanged)

    LaunchedEffect(isVisible) {
        if (isVisible) {
            shown = true
            emerged = true
            if (reduceMotion) {
                drop.snapTo(1f)
            } else {
                withFrameNanos { }
                drop.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 170f, visibilityThreshold = 0.001f))
            }
        } else if (shown) {
            emerged = false
            if (reduceMotion) {
                drop.snapTo(0f)
            } else {
                drop.animateTo(0f, spring(dampingRatio = 1f, stiffness = 260f, visibilityThreshold = 0.001f))
            }
            shown = false
            latestBounds(androidx.compose.ui.geometry.Rect.Zero)
        }
    }

    var restBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val release = lastRelease

    if (shown && release != null) {
        // Pill gone (dismissed / skipped / left the screen): forget its position.
        DisposableEffect(Unit) {
            onDispose { latestBounds(androidx.compose.ui.geometry.Rect.Zero) }
        }
        val pillFrame: () -> LiquidFrame? = {
            if (restBounds.isEmpty) null else {
                val full = androidx.compose.ui.geometry.Rect(androidx.compose.ui.geometry.Offset.Zero, restBounds.size)
                val bead = androidx.compose.ui.geometry.Rect(full.center, full.height * 0.3f)
                liquidFrame(drop.value, bead, full, full.height / 2f)
            }
        }
        Box(
            modifier = modifier
                .fillMaxWidth()
                // the rows below slide down smoothly to make room
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val height = (placeable.height * drop.value.coerceIn(0f, 1f)).toInt()
                    layout(placeable.width, height) { placeable.place(0, 0) }
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(align = Alignment.Top, unbounded = true)
                    .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing4),
                contentAlignment = Alignment.Center
            ) {
                val progressFraction = downloading?.progressFraction ?: 0f
                val animatedProgress by animateFloatAsState(
                    targetValue = progressFraction,
                    animationSpec = if (reduceMotion) snap() else tween(180),
                    label = "updatePillProgress"
                )
                val percent = (progressFraction * 100).toInt()
                val pillText = when {
                    downloading != null && downloading.isPaused -> "Paused · $percent%"
                    downloading != null -> "Downloading · $percent%"
                    readyToInstall != null -> "Install v${release.versionName}"
                    else -> "Update v${release.versionName} available"
                }
                val pillIcon = when {
                    downloading != null && downloading.isPaused -> LucideIcons.Play
                    downloading != null -> LucideIcons.Pause
                    else -> LucideIcons.Download
                }
                val pillClick: () -> Unit = {
                    when {
                        downloading != null -> updateManager.toggleDownloadPause()
                        readyToInstall != null ->
                            updateManager.triggerInstallApk(readyToInstall.apkFile, release.htmlUrl)
                        else -> onOpenUpdatePopup(release, currentVersion)
                    }
                }
                // Hold the pill 3 seconds, or pull it down, and the full popup opens out of it.
                val expandFromPill: () -> Unit = {
                    onOpenUpdatePopup(release, currentVersion)
                }
                val currentExpand by rememberUpdatedState(expandFromPill)
                val haptics = LocalHapticFeedback.current
                val swipeDownThreshold = with(androidx.compose.ui.platform.LocalDensity.current) { 36.dp.toPx() }

                Box(
                    modifier = Modifier
                        // measured outside the moving layer, so this is always the resting place
                        .onGloballyPositioned { coords ->
                            restBounds = coords.boundsInWindow()
                            if (isVisible) latestBounds(restBounds)
                        }
                        // the liquid drop that swells into the pill, right where the pill lives
                        .drawBehind {
                            val p = drop.value
                            val frame = pillFrame()
                            if (!hidden && frame != null && p < 0.995f) {
                                val body = smoothStep(p / 0.2f) * (1f - smoothStep((p - 0.55f) / 0.45f))
                                val shine = smoothStep(p / 0.2f) * (1f - smoothStep((p - 0.8f) / 0.195f))
                                drawLiquidGlass(
                                    frame,
                                    morphGlass.pill.copy(alpha = morphGlass.pill.alpha * body),
                                    shine * morphGlass.shine
                                )
                            }
                        }
                        // the pill's glass and words travel with the drop
                        .graphicsLayer {
                            val p = drop.value
                            val frame = pillFrame()
                            if (frame != null && size.width > 0f && size.height > 0f) {
                                scaleX = frame.rect.width / size.width
                                scaleY = frame.rect.height / size.height
                                translationX = frame.rect.center.x - size.width / 2f
                                translationY = frame.rect.center.y - size.height / 2f
                            }
                            alpha = if (hidden) 0f else smoothStep((p - 0.55f) / 0.4f)
                        }
                        .widthIn(max = 460.dp)
                        .clip(ShapeFull)
                        .then(
                            if (refracts) {
                                Modifier.liquidGlassBackdrop(
                                    shape = ShapeFull,
                                    cornerRadius = 24.dp,
                                    preset = LiquidGlassPreset.COMPACT_PILL,
                                    backdropControllerOverride = liquidBackdropController
                                )
                            } else if (canBlur) {
                                Modifier.hazeEffect(state = hazeState!!) {
                                    backgroundColor = EuthopiarGlassTokens.backdropBaseColor(isAmoled)
                                    blurRadius = if (isLiquidGlass) {
                                        EuthopiarLiquidGlassTokens.CrystalBlurRadius
                                    } else {
                                        EuthopiarGlassTokens.AppleFrostBlurRadius
                                    }
                                    tints = if (isLiquidGlass) {
                                        EuthopiarLiquidGlassTokens.crystalHazeTints(
                                            isAmoled = isAmoled,
                                            variant = LiquidGlassVariant.DARK_CRYSTAL
                                        )
                                    } else {
                                        EuthopiarGlassTokens.appleDarkTints(
                                            material = EuthopiarGlassTokens.AppleHazeMaterial.THIN,
                                            isAmoled = isAmoled
                                        )
                                    }
                                    noiseFactor = if (isLiquidGlass) 0f else EuthopiarGlassTokens.NoiseFactor
                                    fallbackTint = HazeTint(fallbackFill)
                                }
                            } else {
                                Modifier.background(fallbackFill)
                            }
                        )
                        .then(
                            if (refracts) {
                                Modifier
                            } else if (isLiquidGlass) {
                                Modifier.liquidGlassButtonEdgeOverlay(shape = ShapeFull, isAmoled = isAmoled)
                            } else {
                                Modifier.appleFrostedEdgeIllumination(
                                    shape = ShapeFull,
                                    isAmoled = isAmoled,
                                    showBodySheen = canBlur,
                                    showInnerTopGlow = canBlur
                                )
                            }
                        )
                        .pointerInput(release.versionName) {
                            awaitEachGesture {
                                // Initial pass: this runs before the pill's own tap handler.
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                // true = swiped down, false = let go / moved away, null = held 3 seconds
                                val result: Boolean? = withTimeoutOrNull(3000L) {
                                    var swiped = false
                                    var movedAway = false
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) break
                                        val delta = change.position - down.position
                                        if (delta.y > swipeDownThreshold && delta.y > abs(delta.x)) {
                                            change.consume()
                                            swiped = true
                                            break
                                        }
                                        // a drag sideways or up is not a hold
                                        if (abs(delta.x) > viewConfiguration.touchSlop * 3 ||
                                            delta.y < -viewConfiguration.touchSlop * 3
                                        ) {
                                            movedAway = true
                                            break
                                        }
                                    }
                                    swiped && !movedAway
                                }
                                if (result != false) {
                                    // open right now, while the finger is still down
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    currentExpand()
                                    // swallow the rest so the tap (pause / resume) does not also fire
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        event.changes.forEach { it.consume() }
                                        if (event.changes.none { it.pressed }) break
                                    }
                                }
                            }
                        }
                        .pressable(
                            scaleDown = 0.93f,
                            onClickLabel = pillText,
                            onClick = pillClick
                        )
                        .tvFocusable(shape = ShapeFull, focusedScale = 1.02f)
                ) {
                    // App Store style: the pill fills up left to right with the download.
                    if (downloading != null) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .drawBehind {
                                    if (animatedProgress > 0f) {
                                        drawRect(
                                            color = Color.White.copy(
                                                alpha = if (downloading.isPaused) 0.10f else 0.18f
                                            ),
                                            size = androidx.compose.ui.geometry.Size(
                                                width = size.width * animatedProgress,
                                                height = size.height
                                            )
                                        )
                                    }
                                }
                        )
                    }
                    Row(
                        modifier = Modifier.padding(
                            start = Dimens.spacing16,
                            end = Dimens.spacing4,
                            top = Dimens.spacing4,
                            bottom = Dimens.spacing4
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                    ) {
                        Icon(
                            imageVector = pillIcon,
                            contentDescription = null,
                            tint = EuthopiarColors.TextWhite88,
                            modifier = Modifier.size(Dimens.iconS)
                        )
                        Text(
                            text = pillText,
                            style = AppTypography.labelMedium.tabularNumbers(),
                            color = EuthopiarColors.TextWhite96,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (downloading == null && readyToInstall == null) {
                            Box(
                                modifier = Modifier
                                    .size(Dimens.minTouchTarget)
                                    .clip(ShapeFull)
                                    .pressable(
                                        role = Role.Button,
                                        onClickLabel = "Dismiss update banner",
                                        onClick = onDismiss
                                    )
                                    .tvFocusable(shape = ShapeFull)
                                    .semantics { contentDescription = "Dismiss update banner" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = LucideIcons.Close,
                                    contentDescription = null,
                                    tint = EuthopiarColors.TextWhite54,
                                    modifier = Modifier.size(Dimens.iconS)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
