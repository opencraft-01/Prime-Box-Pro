package com.primebox.app.pro.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.primebox.app.pro.R
import com.primebox.app.pro.core.model.MediaItem
import com.primebox.app.pro.core.model.MediaType
import com.primebox.app.pro.data.preferences.CardScaleMode
import com.primebox.app.pro.ui.library.sanitizeTitle
import com.primebox.app.pro.ui.navigation.detailTransformSource
import com.primebox.app.pro.ui.theme.AppFontFamily
import com.primebox.app.pro.ui.theme.AppHeadingFontFamily
import com.primebox.app.pro.ui.theme.AppSmallFontFamily
import com.primebox.app.pro.ui.theme.Dimens
import com.primebox.app.pro.ui.theme.EuthopiarColors
import com.primebox.app.pro.ui.theme.SurfaceLow
import com.primebox.app.pro.ui.theme.TextPrimary
import com.primebox.app.pro.ui.theme.pressable
import java.util.Locale

/**
 * Formats a raw rating string (e.g. "8.4", "8.37", "7.9/10") into a normalized
 * single-decimal score out of 10 (e.g. "8.4"), or null if absent/zero.
 */
fun formatImdbScoreValue(rawRating: String?): String? {
    if (rawRating.isNullOrBlank()) return null
    val cleaned = rawRating.trim()
        .removeSuffix("/10")
        .removePrefix("★")
        .trim()
    val numeric = cleaned.toDoubleOrNull() ?: return null
    if (numeric <= 0.0 || numeric > 10.0) return null
    return String.format(Locale.US, "%.1f", numeric)
}

/**
 * Split Ledger caption: title on the left (up to 2 lines), IMDb badge stacked above the
 * tabular score on the right, split by a hairline divider. Long titles no longer get
 * squeezed into fragments like "The Hun...".
 */
@Composable
fun MediaCardTitleAndRatingRow(
    title: String,
    rawRating: String?,
    scaleMode: CardScaleMode,
    modifier: Modifier = Modifier
) {
    val scoreValue = remember(rawRating) { formatImdbScoreValue(rawRating) }
    val titleFontSize = CardDimensions.titleFontSize(scaleMode)
    val titleLineHeight = CardDimensions.titleLineHeight(scaleMode)
    val ratingFontSize = CardDimensions.ratingFontSize(scaleMode)
    val imdbLogoHeight = CardDimensions.imdbLogoHeight(scaleMode)
    val dividerGap = when (scaleMode) {
        CardScaleMode.COMPACT -> 6.dp
        CardScaleMode.BALANCED -> 7.dp
        CardScaleMode.FLAGSHIP -> 8.dp
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = title,
            style = TextStyle(
                fontFamily = AppHeadingFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = titleFontSize,
                lineHeight = titleLineHeight,
                letterSpacing = (-0.015).em,
                color = TextPrimary,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (scoreValue != null) {
            Spacer(modifier = Modifier.width(dividerGap))
            Box(
                modifier = Modifier
                    .width(Dimens.HairlineWidth)
                    .fillMaxHeight()
                    .padding(vertical = 1.dp)
                    .background(EuthopiarColors.HairlineDivider)
            )
            Spacer(modifier = Modifier.width(dividerGap))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxHeight()
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_imdb_logo_badge),
                    contentDescription = "IMDb",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .height(imdbLogoHeight)
                        .aspectRatio(256f / 129f)
                        .clip(RoundedCornerShape(2.dp))
                )
                Spacer(modifier = Modifier.height(2.5.dp))
                Text(
                    text = scoreValue,
                    style = TextStyle(
                        fontFamily = AppSmallFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = ratingFontSize,
                        lineHeight = ratingFontSize,
                        letterSpacing = 0.01.em,
                        color = Color.White.copy(alpha = 0.96f),
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Modern artwork-first Media Card for streaming catalogs.
 * Scales corner radius, typography, and inline IMDb badge across COMPACT, BALANCED, and FLAGSHIP modes.
 */
@Composable
fun MediaCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    enableHoldPreview: Boolean = false
) {
    val scaleMode = LocalCardScaleMode.current
    var holdCardRootOffset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    if (enableHoldPreview) {
        androidx.compose.runtime.DisposableEffect(item.id) {
            onDispose { com.primebox.app.pro.ui.longpress.HoldPreviewRegistry.remove(item.id) }
        }
    }
    val cardWidth = CardDimensions.verticalWidth(scaleMode)
    val cardShape = RoundedCornerShape(CardDimensions.posterCornerRadius(scaleMode))
    val titleTopGap = CardDimensions.titleTopSpacing(scaleMode)

    val typeLabel = when (item.type) {
        MediaType.MOVIE -> "Movie"
        MediaType.TV_SERIES -> "Series"
        MediaType.ANIME -> "Anime"
        MediaType.LIVE_TV -> "Live TV"
    }
    val cleanTitle = remember(item.title) { sanitizeTitle(item.title) }
    val formattedScore = remember(item.rating) { formatImdbScoreValue(item.rating) }
    val a11yDescription = buildList {
        add(cleanTitle)
        formattedScore?.let { add("IMDb $it out of 10") }
        item.year?.let { add(it.toString()) }
        add(typeLabel)
    }.joinToString(", ")

    val cardTransform = com.primebox.app.pro.ui.navigation.rememberCardTransform(item.id)
    val transformKey = cardTransform.key

    Column(
        modifier = modifier
            .then(cardTransform.tracker)
            .width(cardWidth)
            .semantics(mergeDescendants = true) {
                contentDescription = a11yDescription
            }
            .then(
                if (enableHoldPreview) {
                    Modifier.onGloballyPositioned { coords ->
                        val offset = coords.positionInRoot()
                        holdCardRootOffset = offset
                        com.primebox.app.pro.ui.longpress.HoldPreviewRegistry.update(
                            id = item.id,
                            rect = androidx.compose.ui.geometry.Rect(
                                offset = offset,
                                size = androidx.compose.ui.geometry.Size(
                                    coords.size.width.toFloat(),
                                    coords.size.height.toFloat()
                                )
                            ),
                            item = item
                        )
                    }
                } else Modifier
            )
            .then(
                if (enableHoldPreview) {
                    Modifier.pointerInput(item.id) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val slop = viewConfiguration.touchSlop
                            val deadline = System.currentTimeMillis() + com.primebox.app.pro.ui.longpress.HOLD_PREVIEW_DELAY_MS
                            var cancelledOrMoved = false
                            var lifted = false
                            while (System.currentTimeMillis() < deadline) {
                                val remaining = (deadline - System.currentTimeMillis()).coerceAtLeast(1L)
                                val event = withTimeoutOrNull(remaining) { awaitPointerEvent() }
                                if (event == null) break // Held still for the full delay
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) {
                                    lifted = true
                                    break
                                }
                                if (change.isConsumed || (change.position - down.position).getDistance() > slop) {
                                    cancelledOrMoved = true
                                    break
                                }
                            }
                            if (!lifted && !cancelledOrMoved) {
                                com.primebox.app.pro.ui.longpress.HoldPreviewController.show(item)
                                // Keep tracking the finger: dragging over another card switches the preview.
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) break
                                    val rootPoint = holdCardRootOffset + change.position
                                    com.primebox.app.pro.ui.longpress.HoldPreviewRegistry
                                        .itemAt(rootPoint)
                                        ?.let { com.primebox.app.pro.ui.longpress.HoldPreviewController.show(it) }
                                }
                                com.primebox.app.pro.ui.longpress.HoldPreviewController.clear()
                            }
                        }
                    }
                } else Modifier
            )
            .pressable(
                onClick = {
                    cardTransform.tap()
                    onClick()
                },
                onLongClick = onLongClick
            )
            .tvFocusable(shape = cardShape)
    ) {
        // 2:3 Poster — source of the container transform into the details page.
        val sharedCtx = com.primebox.app.pro.ui.navigation.LocalSharedCtx.current
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(Dimens.posterAspectRatio)
                .clip(cardShape)
                .background(SurfaceLow)
                .border(Dimens.HairlineWidth, EuthopiarColors.HairlineDividerSubtle, cardShape)
                .let { base ->
                    base.detailTransformSource(
                        ctx = sharedCtx,
                        key = transformKey,
                        cornerRadius = CardDimensions.posterCornerRadius(scaleMode)
                    )
                }
        ) {
            AppAsyncImage(
                model = item.posterUrl ?: item.backdropUrl,
                contentDescription = null, // decorative - merged in parent semantics
                contentScale = ContentScale.Crop,
                titleForFallback = cleanTitle,
                modifier = Modifier.fillMaxSize()
            )

            ReleaseStatusBadge(
                status = item.releaseStatus,
                releaseDate = item.releaseDate,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(Dimens.spacing8)
            )
        }

        Spacer(modifier = Modifier.height(titleTopGap))

        // Dynamic Title · [IMDb] x.x/10 row below poster
        MediaCardTitleAndRatingRow(
            title = cleanTitle,
            rawRating = item.rating,
            scaleMode = scaleMode
        )
    }
}
