package com.primebox.app.pro.ui.components

import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.derivedStateOf
import androidx.compose.animation.core.CubicBezierEasing
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import com.primebox.app.pro.data.update.ApkDownloadState
import com.primebox.app.pro.data.update.AppUpdateManager
import com.primebox.app.pro.data.update.ReleaseInfo
import com.primebox.app.pro.data.update.isRemoteVersionNewer
import com.primebox.app.pro.data.preferences.GlassStyle
import com.primebox.app.pro.ui.navigation.LocalNavbarVisible
import com.primebox.app.pro.ui.theme.Accent
import com.primebox.app.pro.ui.theme.AppGlassTypography
import com.primebox.app.pro.ui.theme.AppTypography
import com.primebox.app.pro.ui.theme.Dimens
import com.primebox.app.pro.ui.theme.EuthopiarColors
import com.primebox.app.pro.ui.theme.EuthopiarGlassTokens
import com.primebox.app.pro.ui.theme.EuthopiarLiquidGlassTokens
import com.primebox.app.pro.ui.theme.EuthopiarMotionTokens
import com.primebox.app.pro.ui.theme.HudExitEasing
import com.primebox.app.pro.ui.theme.LocalAmoledMode
import com.primebox.app.pro.ui.theme.LocalGlassStyle
import com.primebox.app.pro.ui.theme.LocalReduceMotion
import com.primebox.app.pro.ui.theme.Motion
import com.primebox.app.pro.ui.theme.ShapeCard
import com.primebox.app.pro.ui.theme.ShapeDialog
import com.primebox.app.pro.ui.theme.ShapeFull
import com.primebox.app.pro.ui.theme.ShapeS
import com.primebox.app.pro.ui.theme.adaptiveGlassPressable
import com.primebox.app.pro.ui.theme.adaptiveHorizontalSafePadding
import com.primebox.app.pro.ui.theme.euthopiarGlassCard
import com.primebox.app.pro.ui.theme.glassElevationShadow
import com.primebox.app.pro.ui.theme.pressable
import com.primebox.app.pro.ui.theme.rememberWindowDimensions
import com.primebox.app.pro.ui.theme.tabularNumbers
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

/**
 * Parsed node representation of a release changelog entry.
 */
sealed interface ChangelogNode {
    data class Header(val title: String) : ChangelogNode
    data class FeatureBullet(val title: String?, val description: String) : ChangelogNode
    data class Paragraph(val text: String) : ChangelogNode
}

/**
 * Parsed changelog containing extracted release photos (1-2 images) and structured text nodes.
 */
data class ParsedChangelog(
    val photos: List<String>,
    val nodes: List<ChangelogNode>
)

/**
 * Intelligently parses raw GitHub release markdown:
 * 1. Extracts photos (markdown images, HTML img tags, standalone image URLs).
 * 2. Structures headers (## Top Features, ## What's New).
 * 3. Highlights bullet headlines (**Title:** Description) in bold with clean spacing.
 */
fun parseReleaseChangelog(rawText: String): ParsedChangelog {
    if (rawText.isBlank()) {
        return ParsedChangelog(
            photos = emptyList(),
            nodes = listOf(
                ChangelogNode.FeatureBullet(
                    title = "Bug Fixes & Improvements",
                    description = "General stability enhancements, playback optimization and performance updates."
                )
            )
        )
    }

    val imgMdRegex = Regex("""!\[.*?\]\((https?://[^\s\)]+)\)""")
    val imgHtmlRegex = Regex("""<img[^>]*src=["'](https?://[^"']+)["'][^>]*>""", RegexOption.IGNORE_CASE)
    val standaloneImgRegex = Regex("""^https?://[^\s]+\.(?:png|jpg|jpeg|webp|gif)(?:\?[^\s]*)?$""", RegexOption.IGNORE_CASE)

    val extractedPhotos = mutableListOf<String>()

    imgMdRegex.findAll(rawText).forEach { m ->
        extractedPhotos.add(m.groupValues[1])
    }
    imgHtmlRegex.findAll(rawText).forEach { m ->
        extractedPhotos.add(m.groupValues[1])
    }

    var cleanText = rawText
    cleanText = imgMdRegex.replace(cleanText, "")
    cleanText = imgHtmlRegex.replace(cleanText, "")

    val nodes = mutableListOf<ChangelogNode>()
    val lines = cleanText.lines()

    for (line in lines) {
        val trimmed = line.trim()
        if (trimmed.isBlank()) continue

        // Check if standalone image line
        if (standaloneImgRegex.matches(trimmed)) {
            extractedPhotos.add(trimmed)
            continue
        }

        // Section header (## Top Features, ### What's New)
        if (trimmed.startsWith("#")) {
            val headerText = trimmed.trimStart('#').trim().removePrefix("**").removeSuffix("**").trim()
            if (headerText.isNotBlank()) {
                nodes.add(ChangelogNode.Header(headerText))
            }
            continue
        }

        // Bullet item
        var content = trimmed
        var isBullet = false
        val bulletPrefixes = listOf("* ", "- ", "• ", "+ ")
        for (prefix in bulletPrefixes) {
            if (content.startsWith(prefix)) {
                content = content.removePrefix(prefix).trim()
                isBullet = true
                break
            }
        }

        // Pattern 1: **Title:** Description
        val boldMatch = Regex("""^\*\*(.*?)\*\*(.*)$""").find(content)
        if (boldMatch != null) {
            val title = boldMatch.groupValues[1].trim().removeSuffix(":").trim()
            val desc = boldMatch.groupValues[2].trim().removePrefix(":").removePrefix("-").trim()
            nodes.add(ChangelogNode.FeatureBullet(title.ifBlank { null }, desc.ifBlank { content }))
            continue
        }

        // Pattern 2: Title: Description
        val colonIdx = content.indexOf(':')
        if (colonIdx in 2..45) {
            val potentialTitle = content.substring(0, colonIdx).trim().removePrefix("**").removeSuffix("**").trim()
            val potentialDesc = content.substring(colonIdx + 1).trim()
            if (!potentialTitle.startsWith("http", ignoreCase = true) && potentialDesc.isNotBlank()) {
                nodes.add(ChangelogNode.FeatureBullet(potentialTitle, potentialDesc))
                continue
            }
        }

        // Pattern 3: Title - Description
        val dashIdx = content.indexOf(" - ")
        if (dashIdx in 2..45) {
            val potentialTitle = content.substring(0, dashIdx).trim().removePrefix("**").removeSuffix("**").trim()
            val potentialDesc = content.substring(dashIdx + 3).trim()
            if (potentialDesc.isNotBlank()) {
                nodes.add(ChangelogNode.FeatureBullet(potentialTitle, potentialDesc))
                continue
            }
        }

        // Fallback: bullet or paragraph
        if (isBullet) {
            nodes.add(ChangelogNode.FeatureBullet(null, content))
        } else {
            nodes.add(ChangelogNode.Paragraph(content))
        }
    }

    if (nodes.isEmpty()) {
        nodes.add(
            ChangelogNode.FeatureBullet(
                title = "Bug Fixes & Improvements",
                description = "General stability enhancements, playback optimization and performance updates."
            )
        )
    }

    return ParsedChangelog(
        photos = extractedPhotos.distinct().take(2),
        nodes = nodes
    )
}

/**
 * Release Media Showcase for 1 or 2 photos:
 * - 1 Photo: Premium 16:9 hero preview card with frosted glass hairline border.
 * - 2 Photos: Emil Kowalski swipeable pager with fluid animated pill dot indicators.
 */
@Composable
private fun ReleasePhotoShowcase(
    photos: List<String>,
    modifier: Modifier = Modifier
) {
    if (photos.isEmpty()) return

    if (photos.size == 1) {
        // Single Hero Image Card
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(ShapeCard)
                .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeCard)
        ) {
            AppAsyncImage(
                model = photos.first(),
                contentDescription = "Release Preview",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    } else {
        // 2-Photo Horizontal Pager Carousel
        val pagerState = rememberPagerState(pageCount = { photos.size })
        val density = LocalDensity.current
        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) { page ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = Dimens.spacing2)
                        .clip(ShapeCard)
                        .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeCard)
                ) {
                    AppAsyncImage(
                        model = photos[page],
                        contentDescription = "Release Preview ${page + 1}",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            Spacer(modifier = Modifier.height(Dimens.spacing12))

            // GPU Canvas pager dot indicator pills (zero per-frame relayout)
            val gapPx = with(density) { Dimens.spacing8.toPx() }
            val dotHeightPx = with(density) { 4.dp.toPx() }
            val activeWidthPx = with(density) { Dimens.spacing20.toPx() }
            val inactiveWidthPx = with(density) { 4.dp.toPx() }
            val cornerRadius = CornerRadius(dotHeightPx / 2f, dotHeightPx / 2f)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
            ) {
                val count = photos.size
                val continuousPage = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                    .coerceIn(0f, (count - 1).toFloat())
                var totalWidthPx = (count - 1) * gapPx
                val widths = FloatArray(count)
                val alphas = FloatArray(count)
                for (i in 0 until count) {
                    val sel = (1f - abs(i - continuousPage)).coerceIn(0f, 1f)
                    widths[i] = inactiveWidthPx + (activeWidthPx - inactiveWidthPx) * sel
                    alphas[i] = 0.28f + (1f - 0.28f) * sel
                    totalWidthPx += widths[i]
                }
                var startX = (size.width - totalWidthPx) / 2f
                for (i in 0 until count) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = alphas[i]),
                        topLeft = Offset(startX, 0f),
                        size = Size(widths[i], dotHeightPx),
                        cornerRadius = cornerRadius
                    )
                    startX += widths[i] + gapPx
                }
            }
        }
    }
}

/**
 * Modern Software Update Popup Dialog.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpdateInfoDialog(
    release: ReleaseInfo,
    currentVersion: String,
    downloadState: ApkDownloadState,
    onDismiss: () -> Unit,
    onDownloadAndInstall: (ReleaseInfo) -> Unit,
    onTriggerInstall: (File, String) -> Unit,
    onSkipVersion: (String) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    originBounds: androidx.compose.ui.geometry.Rect? = null
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val primaryFocusRequester = remember { FocusRequester() }
    val isNewerUpdate = remember(currentVersion, release.tagName) {
        isRemoteVersionNewer(currentVersion, release.tagName)
    }

    val formattedSize = remember(release.apkSizeBytes) {
        if (release.apkSizeBytes > 0L) {
            String.format(Locale.US, "%.1f MB", release.apkSizeBytes / (1024.0 * 1024.0))
        } else null
    }

    val parsedChangelog = remember(release.changelog) {
        parseReleaseChangelog(release.changelog)
    }

    val coroutineScope = rememberCoroutineScope()
    val reduceMotion = LocalReduceMotion.current
    val isAmoled = LocalAmoledMode.current
    val windowDimensions = rememberWindowDimensions()
    val navbarVisible = LocalNavbarVisible.current

    DisposableEffect(Unit) {
        navbarVisible.value = false
        onDispose {
            navbarVisible.value = true
        }
    }

    // Read through state: the gesture handlers keep the first lambda they were given.
    val latestOrigin by rememberUpdatedState(originBounds)
    // No pill yet when opening (launch auto-popup) -> open normally, but still collapse into it.
    val openedFromPill = remember { originBounds != null && !originBounds.isEmpty }
    val dialogProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    var isDismissing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            dialogProgress.snapTo(1f)
        } else {
            // let the dialog compose and measure first, so that cost does not eat the motion
            withFrameNanos { }
            withFrameNanos { }
            dialogProgress.animateTo(
                targetValue = 1f,
                animationSpec = if (openedFromPill) {
                    // crisp, immersive spring without awkward overshoot
                    spring(dampingRatio = 0.88f, stiffness = 320f, visibilityThreshold = 0.001f)
                } else {
                    EuthopiarMotionTokens.SpringDialogScale
                }
            )
        }
        delay(60L)
        try {
            primaryFocusRequester.requestFocus()
        } catch (_: Exception) {}
    }

    val swipeOffsetAnim = remember { Animatable(0f) }

    val dismissWithAnim: () -> Unit = {
        if (!isDismissing) {
            isDismissing = true
            coroutineScope.launch {
                if (reduceMotion) {
                    onDismiss()
                } else {
                    val hasOrigin = latestOrigin?.isEmpty == false
                    launch {
                        swipeOffsetAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.92f, stiffness = 400f, visibilityThreshold = 0.5f)
                        )
                    }
                    dialogProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = if (hasOrigin) {
                            spring(dampingRatio = 0.92f, stiffness = 380f, visibilityThreshold = 0.001f)
                        } else {
                            tween(durationMillis = Motion.DurationExit, easing = HudExitEasing)
                        }
                    )
                    onDismiss()
                }
            }
        }
    }

    BackHandler { dismissWithAnim() }

    val isLiquidGlass = LocalGlassStyle.current == GlassStyle.LIQUID
    val targetScrim = if (isLiquidGlass) EuthopiarLiquidGlassTokens.DialogScrimAlpha else EuthopiarGlassTokens.ScrimAlpha
    val scrimTint = if (isLiquidGlass) EuthopiarLiquidGlassTokens.DialogScrimTint else Color.Black
    val initialScale = if (isLiquidGlass) EuthopiarMotionTokens.LiquidDialogInitialScale else EuthopiarMotionTokens.DialogInitialScale
    val cardFill = EuthopiarGlassTokens.cardFill(isAmoled)
    val isDownloading = downloadState is ApkDownloadState.Downloading
    val isReadyToInstall = downloadState is ApkDownloadState.ReadyToInstall

    // The pill the dialog drips out of, and the popup's own resting bounds (window coords).
    var cardSize by remember { mutableStateOf(IntSize.Zero) }
    var restTopLeft by remember { mutableStateOf<Offset?>(null) }
    var dockHeight by remember { mutableStateOf(0) }
    val pill = originBounds?.takeIf {
        !it.isEmpty && !reduceMotion && (openedFromPill || isDismissing)
    }
    val growFromPill = pill != null

    // Swipe the bottom of the card upward -> the card flows back into the small pill.
    val density = LocalDensity.current
    val swipeUpThreshold = with(density) { 44.dp.toPx() }
    val maxSwipeUpPx = with(density) { 120.dp.toPx() }
    val dialogRadius = with(density) { EuthopiarGlassTokens.RadiusDialog.toPx() }

    val restRect = restTopLeft?.let { Rect(it, cardSize.toSize()) }
    // Progress is only read in layout / draw, so a frame of motion never recomposes the dialog.
    val frameNow: () -> LiquidFrame? = {
        if (pill != null && restRect != null) {
            liquidFrame(dialogProgress.value, pill, restRect, dialogRadius)
        } else null
    }
    // the same frame in the card's own coordinates
    val localRectNow: () -> Rect? = {
        val rest = restRect
        if (rest != null) frameNow()?.rect?.translate(-rest.left, -rest.top) else null
    }
    val latestFrame by rememberUpdatedState(frameNow)
    val morphShape = remember(dialogRadius) { MorphShape { latestFrame()?.radius ?: dialogRadius } }
    val surfaceShape = if (growFromPill) morphShape else ShapeDialog
    // the soft shadow is costly to redraw at a new size, so it joins once the glass is at rest
    val moving by remember { derivedStateOf { abs(dialogProgress.value - 1f) > 0.02f } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(100f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = dismissWithAnim
            ),
        contentAlignment = Alignment.Center
    ) {
        // Scrim backdrop
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val a = if (reduceMotion) 1f else dialogProgress.value.coerceIn(0f, 1f)
                    drawRect(scrimTint.copy(alpha = targetScrim * a))
                }
        )

        if (pill != null) {
            LiquidNeck(
                progress = { dialogProgress.value },
                pill = pill,
                body = {
                    val p = dialogProgress.value.coerceIn(0f, 1f)
                    frameNow()?.let { it.copy(rect = it.rect.translate(0f, swipeOffsetAnim.value * p)) }
                }
            )
        }

        // Modal Dialog Card wrapped with full safeDrawing insets & outer margin
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = Dimens.spacing20, vertical = Dimens.spacing20),
            contentAlignment = Alignment.Center
        ) {
            val maxCardHeight = (windowDimensions.heightDp * if (windowDimensions.isCompactHeight) 0.88f else 0.78f)
                .coerceAtLeast(260.dp)
            Box(
                modifier = Modifier
                    .onSizeChanged { cardSize = it }
                    // Both of these sit outside graphicsLayer, so the drag offset never moves them.
                    .onGloballyPositioned { restTopLeft = it.positionInWindow() }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            // only a drag that starts on the bottom dock of the popup
                            if (down.position.y < size.height - dockHeight) return@awaitEachGesture
                            var dragging = false
                            while (true) {
                                // Initial pass: the buttons under the finger cannot steal the swipe
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                val delta = change.position - down.position
                                if (!dragging && change.pressed) {
                                    if (delta.y < -viewConfiguration.touchSlop && -delta.y > abs(delta.x)) {
                                        dragging = true
                                    } else if (delta.getDistance() > viewConfiguration.touchSlop) {
                                        break
                                    }
                                }
                                if (dragging) {
                                    change.consume()
                                    // Gentle rubber-band resistance so card never flies above the pill
                                    val raw = delta.y.coerceAtMost(0f)
                                    val damped = -maxSwipeUpPx * (1f - kotlin.math.exp(raw / maxSwipeUpPx))
                                    coroutineScope.launch { swipeOffsetAnim.snapTo(damped) }
                                }
                                if (!change.pressed) break
                            }
                            if (dragging && swipeOffsetAnim.value < -swipeUpThreshold) {
                                dismissWithAnim()
                            } else if (!isDismissing) {
                                coroutineScope.launch {
                                    swipeOffsetAnim.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 380f)
                                    )
                                }
                            }
                        }
                    }
                    .graphicsLayer {
                        val p = dialogProgress.value
                        if (growFromPill) {
                            // the shape itself morphs, so nothing is scaled or squashed
                            translationY = swipeOffsetAnim.value * p.coerceIn(0f, 1f)
                            alpha = if (restRect == null) 0f else 1f
                        } else {
                            val scale = if (reduceMotion) 1f else initialScale + (1f - initialScale) * p
                            scaleX = scale
                            scaleY = scale
                            translationY = swipeOffsetAnim.value +
                                if (reduceMotion) 0f else (1f - p) * (if (isLiquidGlass) 28f else 24f)
                            alpha = if (reduceMotion) 1f else p.coerceIn(0f, 1f)
                        }
                    }
                    .widthIn(max = if (windowDimensions.isWideViewport) 520.dp else 400.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxCardHeight)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { /* prevent modal dismiss on card click */ }
                    )
            ) {
                // The glass body: really resized every frame so blur and rim follow the droplet.
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .liquidBounds(localRectNow)
                        .then(
                            if (growFromPill && moving) Modifier else Modifier.glassElevationShadow(
                                cornerRadius = EuthopiarGlassTokens.RadiusDialog,
                                elevationAlpha = if (isLiquidGlass) 0.36f else 0.22f,
                                ambientBlur = 20.dp,
                                ambientDrop = 10.dp
                            )
                        )
                        .euthopiarGlassCard(
                            shape = surfaceShape,
                            hazeState = hazeState,
                            isAmoled = isAmoled,
                            useSpecularBrush = true
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawWithContent {
                            val scope = this
                            val frame = frameNow()
                            val rect = localRectNow() ?: Rect(Offset.Zero, size)
                            val path = roundPath(rect, frame?.radius ?: dialogRadius)
                            clipPath(path) { scope.drawContent() }
                            // bright liquid rim + top glint, strongest while the glass is moving
                            val wet = if (frame != null) (1f - dialogProgress.value).coerceIn(0f, 1f) else 0f
                            if (wet > 0.01f) {
                                drawPath(
                                    path,
                                    Brush.linearGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.75f * wet),
                                            Color.White.copy(alpha = 0.08f * wet),
                                            Color.White.copy(alpha = 0.40f * wet)
                                        ),
                                        start = rect.topLeft,
                                        end = rect.bottomRight
                                    ),
                                    style = Stroke(width = 1.5.dp.toPx())
                                )
                                val glint = min(rect.width, rect.height) * 0.22f
                                val centre = Offset(rect.left + rect.width * 0.32f, rect.top + glint)
                                drawCircle(
                                    Brush.radialGradient(
                                        listOf(Color.White.copy(alpha = 0.38f * wet), Color.Transparent),
                                        center = centre,
                                        radius = glint
                                    ),
                                    radius = glint,
                                    center = centre
                                )
                            }
                        }
                        .graphicsLayer {
                            alpha = if (growFromPill) {
                                ((dialogProgress.value - 0.22f) / 0.63f).coerceIn(0f, 1f)
                            } else 1f
                        }
                ) {
                    // Header Block
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.spacing20, vertical = Dimens.spacing16),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Software Update",
                            style = AppGlassTypography.sheetTitle,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(Dimens.spacing4))

                        val subtitleText = buildString {
                            if (isNewerUpdate) {
                                append("PrimeBox Pro ${release.versionName} is available to download.")
                            } else {
                                append("PrimeBox Pro ${release.tagName}")
                            }
                            if (formattedSize != null) {
                                append(" · $formattedSize")
                            }
                        }

                        Text(
                            text = subtitleText,
                            style = AppGlassTypography.sheetSubtitle.tabularNumbers(),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Subtle Hairline Divider
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(Dimens.HairlineWidth)
                            .background(EuthopiarColors.HairlineDivider)
                    )

                    // Scrollable Changelog Body (properly bounded above the action dock)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(scrollState)
                            .padding(horizontal = Dimens.spacing20, vertical = Dimens.spacing16)
                    ) {
                        if (parsedChangelog.photos.isNotEmpty()) {
                            ReleasePhotoShowcase(
                                photos = parsedChangelog.photos,
                                modifier = Modifier.padding(bottom = Dimens.spacing12)
                            )
                        }

                        parsedChangelog.nodes.forEach { node ->
                            when (node) {
                                is ChangelogNode.Header -> {
                                    Text(
                                        text = node.title,
                                        style = AppGlassTypography.sectionTitle,
                                        modifier = Modifier.padding(top = Dimens.spacing12, bottom = Dimens.spacing8)
                                    )
                                }
                                is ChangelogNode.FeatureBullet -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = Dimens.spacing4),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = "•",
                                            style = AppTypography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = EuthopiarColors.TextWhite72,
                                            modifier = Modifier.padding(end = Dimens.spacing8)
                                        )
                                        val annotated = buildAnnotatedString {
                                            if (!node.title.isNullOrBlank()) {
                                                withStyle(
                                                    SpanStyle(
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = EuthopiarColors.TextWhite96
                                                    )
                                                ) {
                                                    append(node.title)
                                                    append(": ")
                                                }
                                            }
                                            withStyle(
                                                SpanStyle(
                                                    fontWeight = FontWeight.Normal,
                                                    color = EuthopiarColors.TextWhite72
                                                )
                                            ) {
                                                append(node.description)
                                            }
                                        }
                                        Text(
                                            text = annotated,
                                            style = AppGlassTypography.body
                                        )
                                    }
                                }
                                is ChangelogNode.Paragraph -> {
                                    Text(
                                        text = node.text,
                                        style = AppGlassTypography.body,
                                        modifier = Modifier.padding(vertical = Dimens.spacing4)
                                    )
                                }
                            }
                        }
                    }

                    // Hairline Divider separating changelog from action dock
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(Dimens.HairlineWidth)
                            .background(EuthopiarColors.HairlineDivider)
                    )

                    // Non-overlapping Bottom Action Dock
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { dockHeight = it.height }
                            .background(
                                if (isLiquidGlass) Color.Black.copy(alpha = 0.16f)
                                else cardFill.copy(alpha = 0.36f)
                            )
                            .padding(horizontal = Dimens.spacing20, vertical = Dimens.spacing16),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (downloadState is ApkDownloadState.Downloading) {
                            val percent = (downloadState.progressFraction * 100).toInt()
                            val curMb = downloadState.downloadedBytes / (1024.0 * 1024.0)
                            val totMb = downloadState.totalBytes / (1024.0 * 1024.0)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = Dimens.spacing8),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Downloading update: $percent%",
                                    style = AppTypography.labelMedium.tabularNumbers(),
                                    color = EuthopiarColors.TextWhite82,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (downloadState.totalBytes > 0L) {
                                    Spacer(modifier = Modifier.width(Dimens.spacing8))
                                    Text(
                                        text = String.format(Locale.US, "%.1f / %.1f MB", curMb, totMb),
                                        style = AppTypography.labelSmall.tabularNumbers(),
                                        color = EuthopiarColors.TextWhite54,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            LinearProgressIndicator(
                                progress = { downloadState.progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(Dimens.spacing4)
                                    .clip(ShapeFull),
                                color = Color.White,
                                trackColor = EuthopiarColors.SurfaceSelected
                            )

                            Spacer(modifier = Modifier.height(Dimens.spacing12))
                        }

                        if (downloadState is ApkDownloadState.Error) {
                            Text(
                                text = "Download issue: ${downloadState.message}",
                                style = AppGlassTypography.caption,
                                color = EuthopiarColors.DestructiveText,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = Dimens.spacing8)
                            )
                        }

                        // Primary Action Button: 48dp Solid White Pill
                        // A normal user never gets a link that leaves the app for GitHub.
                        val isAdminUser = com.primebox.app.pro.data.AdminGate.isAdmin(
                            androidx.compose.ui.platform.LocalContext.current
                        )
                        val primaryText = when {
                            isDownloading -> "Downloading update"
                            isReadyToInstall -> "Install Update"
                            release.apkDownloadUrl != null && isNewerUpdate -> "Download Now"
                            release.apkDownloadUrl != null -> "Download APK"
                            isAdminUser -> "Open release page"
                            else -> "Close"
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(Dimens.buttonHeight)
                                .focusRequester(primaryFocusRequester)
                                .adaptiveGlassPressable(
                                    enabled = !isDownloading,
                                    liquidSwellScale = 1.03f,
                                    frostedScaleDown = 0.98f,
                                    onClickLabel = primaryText,
                                    onClick = {
                                        if (isReadyToInstall) {
                                            onTriggerInstall((downloadState as ApkDownloadState.ReadyToInstall).apkFile, release.htmlUrl)
                                        } else {
                                            onDownloadAndInstall(release)
                                            dismissWithAnim()
                                        }
                                    }
                                )
                                .clip(ShapeFull)
                                .background(
                                    when {
                                        isDownloading -> Color.White.copy(alpha = 0.50f)
                                        isLiquidGlass -> Color.White.copy(alpha = 0.95f)
                                        else -> Color.White
                                    }
                                )
                                .tvFocusable(
                                    shape = ShapeFull,
                                    focusedScale = 1.02f,
                                    focusedBorderColor = Accent,
                                    enabled = !isDownloading
                                )
                                .padding(horizontal = Dimens.spacing16),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (isDownloading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(Dimens.iconS),
                                        color = EuthopiarColors.TextDark,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(Dimens.spacing8))
                                }
                                Text(
                                    text = primaryText,
                                    style = AppGlassTypography.primaryButton,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(Dimens.spacing4))

                        // Secondary Quiet Text Actions (wrapping FlowRow prevents narrow/large-font overflow)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalArrangement = Arrangement.Center,
                            itemVerticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .sizeIn(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
                                    .clip(ShapeS)
                                    .pressable(
                                        scaleDown = 0.98f,
                                        onClickLabel = if (isNewerUpdate) "Remind Me Later" else "Close",
                                        onClick = dismissWithAnim
                                    )
                                    .tvFocusable(shape = ShapeS, focusedScale = 1.02f)
                                    .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing8),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isNewerUpdate) "Remind Me Later" else "Close",
                                    style = AppGlassTypography.secondaryButton,
                                    color = EuthopiarColors.TextWhite72,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (isNewerUpdate) {
                                Text(
                                    text = "·",
                                    style = AppGlassTypography.caption,
                                    color = EuthopiarColors.TextWhite42,
                                    modifier = Modifier.padding(horizontal = Dimens.spacing2)
                                )

                                Box(
                                    modifier = Modifier
                                        .sizeIn(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
                                        .clip(ShapeS)
                                        .pressable(
                                            scaleDown = 0.98f,
                                            onClickLabel = "Skip Version",
                                            onClick = {
                                                onSkipVersion(release.versionName)
                                                dismissWithAnim()
                                            }
                                        )
                                        .tvFocusable(shape = ShapeS, focusedScale = 1.02f)
                                        .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing8),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Skip Version",
                                        style = AppGlassTypography.caption,
                                        color = EuthopiarColors.TextWhite54,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
