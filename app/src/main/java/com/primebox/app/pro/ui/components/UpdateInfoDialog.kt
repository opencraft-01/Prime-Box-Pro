package com.primebox.app.pro.ui.components

import com.primebox.app.pro.ui.icons.LucideIcons
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateFloatAsState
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
    originBounds: androidx.compose.ui.geometry.Rect? = null,
    onOriginCovered: (Boolean) -> Unit = {}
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
    val dialogProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    var isDismissing by remember { mutableStateOf(false) }
    var noPillAtOpen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            dialogProgress.snapTo(1f)
        } else {
            // measure first, and give the pill a moment to report where it sits
            var frames = 0
            do {
                withFrameNanos { }
                frames++
            } while (frames < 6 && (latestOrigin == null || latestOrigin?.isEmpty == true))
            noPillAtOpen = latestOrigin == null || latestOrigin?.isEmpty == true
            dialogProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.66f, stiffness = 380f, visibilityThreshold = 0.001f)
            )
        }
        delay(60L)
        try {
            primaryFocusRequester.requestFocus()
        } catch (_: Exception) {}
    }

    val swipeOffsetAnim = remember { Animatable(0f) }

    // While the popup stands in for the pill, the real pill is hidden.
    val latestCovered by rememberUpdatedState(onOriginCovered)
    val hasPill = originBounds != null && !originBounds.isEmpty
    LaunchedEffect(hasPill) { if (hasPill && !isDismissing) latestCovered(true) }
    DisposableEffect(Unit) { onDispose { latestCovered(false) } }

    val dismissWithAnim: () -> Unit = {
        if (!isDismissing) {
            isDismissing = true
            coroutineScope.launch {
                if (reduceMotion) {
                    onDismiss()
                } else {
                    launch {
                        swipeOffsetAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f, visibilityThreshold = 0.5f)
                        )
                    }
                    dialogProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.66f, stiffness = 420f, visibilityThreshold = 0.002f)
                    )
                    latestCovered(false)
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
    val morphGlass = rememberMorphGlass(isAmoled)
    val isDownloading = downloadState is ApkDownloadState.Downloading
    val isReadyToInstall = downloadState is ApkDownloadState.ReadyToInstall

    // The pill the dialog drips out of, and the popup's own resting bounds (window coords).
    var cardSize by remember { mutableStateOf(IntSize.Zero) }
    var restTopLeft by remember { mutableStateOf<Offset?>(null) }
    var dockHeight by remember { mutableStateOf(0) }
    // The popup grows out of the pill's own place and goes back into it. With no pill on
    // screen (Settings page) it simply springs up.
    val pillRect = originBounds?.takeIf { !it.isEmpty }
    val origin = if (reduceMotion || (noPillAtOpen && !isDismissing)) null else pillRect
    val growFromPill = origin != null

    val pillPercent = ((downloadState as? ApkDownloadState.Downloading)?.progressFraction ?: 0f) * 100
    val ghostText = when {
        downloadState is ApkDownloadState.Downloading && downloadState.isPaused -> "Paused · ${pillPercent.toInt()}%"
        downloadState is ApkDownloadState.Downloading -> "Downloading · ${pillPercent.toInt()}%"
        downloadState is ApkDownloadState.ReadyToInstall -> "Install v${release.versionName}"
        else -> "Update v${release.versionName} available"
    }

    // Swipe the bottom of the card upward -> the card flows back into the small pill.
    val density = LocalDensity.current
    val swipeUpThreshold = with(density) { 44.dp.toPx() }
    val maxSwipeUpPx = with(density) { 120.dp.toPx() }
    val dialogRadius = with(density) { EuthopiarGlassTokens.RadiusDialog.toPx() }

    val restRect = restTopLeft?.let { Rect(it, cardSize.toSize()) }
    // Progress is only read in layout / draw, so a frame of motion never recomposes the dialog.
    val frameNow: () -> LiquidFrame? = {
        if (origin != null && restRect != null) {
            liquidFrame(dialogProgress.value, origin, restRect, dialogRadius)
        } else null
    }
    // the same frame in the card's own coordinates
    val localFrameNow: () -> LiquidFrame? = {
        val rest = restRect
        val frame = frameNow()
        if (rest != null && frame != null) {
            frame.copy(rect = frame.rect.translate(-rest.left, -rest.top))
        } else null
    }
    // Live blur is only switched on once the glass rests; redrawing it at a new size every frame lags.
    val settled by remember {
        derivedStateOf { reduceMotion || (abs(dialogProgress.value - 1f) < 0.006f && !dialogProgress.isRunning) }
    }
    val liquidShell = animateFloatAsState(
        targetValue = if (settled) 0f else 1f,
        animationSpec = if (settled) tween(180) else snap(),
        label = "liquidShell"
    )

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

        if (origin != null) {
            // The bridge of liquid left between the pill and the falling glass
            var canvasOrigin by remember { mutableStateOf(Offset.Zero) }
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { canvasOrigin = it.positionInWindow() }
            ) {
                val p = dialogProgress.value
                val strength = 1f - smoothStep(p / 0.55f)
                if (strength <= 0.02f) return@Canvas
                val frame = frameNow() ?: return@Canvas
                val path = liquidNeckPath(
                    origin.translate(-canvasOrigin.x, -canvasOrigin.y),
                    frame.rect.translate(-canvasOrigin.x, -canvasOrigin.y),
                    strength
                )
                drawPath(path, morphGlass.body(p))
                drawPath(
                    path,
                    Color.White.copy(alpha = 0.30f * strength * morphGlass.shine),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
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
                // Moving: a drawn liquid shape. At rest: the real frosted glass.
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .then(
                            // With no pill to grow from (skipped, or opened from the header)
                            // nothing else draws the card while it moves, so keep it on.
                            if (settled || !growFromPill) {
                                Modifier
                                    .glassElevationShadow(
                                        cornerRadius = EuthopiarGlassTokens.RadiusDialog,
                                        elevationAlpha = if (isLiquidGlass) 0.36f else 0.22f,
                                        ambientBlur = 20.dp,
                                        ambientDrop = 10.dp
                                    )
                                    .euthopiarGlassCard(
                                        shape = ShapeDialog,
                                        hazeState = hazeState,
                                        isAmoled = isAmoled,
                                        useSpecularBrush = true
                                    )
                            } else Modifier
                        )
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .drawBehind {
                            val alpha = liquidShell.value
                            val frame = localFrameNow()
                            if (alpha > 0.01f && frame != null) {
                                val p = dialogProgress.value
                                drawLiquidGlass(
                                    frame,
                                    body = morphGlass.body(p).let { it.copy(alpha = it.alpha * alpha) },
                                    shine = (0.55f + (1f - p.coerceIn(0f, 1f)) * 0.45f) * morphGlass.shine * alpha
                                )
                            }
                        }
                )
                // The pill's own label rides inside the drop and hands over to the popup's text.
                if (growFromPill) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .graphicsLayer {
                                val frame = localFrameNow()
                                val p = dialogProgress.value.coerceIn(0f, 1f)
                                if (frame != null) {
                                    translationX = frame.rect.center.x - size.width / 2f
                                    translationY = frame.rect.center.y - size.height / 2f
                                    scaleX = 1f + p * 0.7f
                                    scaleY = 1f + p * 0.7f
                                    alpha = 1f - smoothStep(p / 0.32f)
                                } else {
                                    alpha = 0f
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                    ) {
                        Icon(
                            imageVector = LucideIcons.Download,
                            contentDescription = null,
                            tint = EuthopiarColors.TextWhite88,
                            modifier = Modifier.size(Dimens.iconS)
                        )
                        Text(
                            text = ghostText,
                            style = AppTypography.labelMedium.tabularNumbers(),
                            color = EuthopiarColors.TextWhite96,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (!isDownloading && !isReadyToInstall) {
                            Icon(
                                imageVector = LucideIcons.Close,
                                contentDescription = null,
                                tint = EuthopiarColors.TextWhite54,
                                modifier = Modifier
                                    .padding(horizontal = Dimens.spacing12)
                                    .size(Dimens.iconS)
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawWithContent {
                            val scope = this
                            val frame = localFrameNow()
                            if (frame == null) {
                                scope.drawContent()
                            } else {
                                clipPath(roundPath(frame.rect, frame.radius)) { scope.drawContent() }
                            }
                        }
                        // text and buttons grow out of the drop together with the glass
                        .graphicsLayer {
                            val frame = localFrameNow()
                            if (frame != null && size.width > 0f) {
                                val s = (frame.rect.width / size.width).coerceAtLeast(0.2f)
                                transformOrigin = TransformOrigin(0f, 0f)
                                scaleX = s
                                scaleY = s
                                translationX = frame.rect.left
                                translationY = frame.rect.top + (frame.rect.height - size.height * s) / 2f
                                alpha = smoothStep((dialogProgress.value - 0.14f) / 0.5f)
                            }
                        }
                ) {
                    // Header Block
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                if (growFromPill) translationY = (1f - dialogProgress.value) * 10.dp.toPx()
                            }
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
                            .graphicsLayer {
                                if (growFromPill) translationY = (1f - dialogProgress.value) * 34.dp.toPx()
                            }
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
                            .graphicsLayer {
                                if (growFromPill) translationY = (1f - dialogProgress.value) * 56.dp.toPx()
                            }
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
