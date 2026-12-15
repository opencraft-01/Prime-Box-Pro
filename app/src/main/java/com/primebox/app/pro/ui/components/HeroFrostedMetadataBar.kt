package com.primebox.app.pro.ui.components

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.primebox.app.pro.R
import com.primebox.app.pro.ui.theme.appleFrostedEdgeIllumination
import com.primebox.app.pro.ui.theme.liquidGlassButtonEdgeOverlay
import com.primebox.app.pro.core.model.MediaType
import com.primebox.app.pro.ui.theme.AppFontFamily
import com.primebox.app.pro.ui.theme.Dimens
import com.primebox.app.pro.ui.theme.EuthopiarGlassTokens
import com.primebox.app.pro.ui.theme.LocalAmoledMode
import com.primebox.app.pro.ui.theme.LocalUiBlurEnabled
import com.primebox.app.pro.ui.theme.RottenTomatoesFresh
import com.primebox.app.pro.ui.theme.RottenTomatoesRotten
import com.primebox.app.pro.ui.theme.ShapeS
import com.primebox.app.pro.ui.theme.isLowEndHardware
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

private data class HeroChipData(
    val iconRes: Int,
    val text: String,
    val contentDescription: String?,
    val iconTint: Color = Color.White.copy(alpha = 0.90f),
    val textWeight: FontWeight = FontWeight.Medium,
    val isFullColorBadge: Boolean = false
)

/**
 * Hero Metadata Chips matching Part 3 item 3:
 *
 * Directly under the logo (about 12 px gap), a wrapping row of small glass chips:
 * - 26 px tall, 7 px radius, 12 sp, 6 px gaps, outline icons at 13 px.
 * - Fill: white at 7% over dark background.
 * - Specular border: 0.5 px gradient, white at 30% -> 6%.
 * - Low-end fallback: 0xFF14151F at 94% opacity.
 * - Chips only appear when real data is present (missing fields are hidden, no blanks or fake defaults).
 * - Background layer shares a unified Haze blur pass to eliminate multi-node sampling overhead.
 */
@Composable
fun HeroMetadataChips(
    year: Int?,
    type: MediaType?,
    quality: String?,
    contentRating: String?,
    imdbRating: String?,
    rottenTomatoesRating: String?,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null
) {
    val items = mutableListOf<HeroChipData>()

    // 1. Release Year
    year?.let { y ->
        items.add(
            HeroChipData(
                iconRes = R.drawable.ic_year_calendar,
                text = "$y",
                contentDescription = "Release year $y"
            )
        )
    }

    // 2. Content Type
    type?.let { t ->
        val (iconRes, label) = when (t) {
            MediaType.MOVIE -> Pair(R.drawable.ic_type_movie_clapperboard, "Movie")
            MediaType.TV_SERIES -> Pair(R.drawable.ic_type_tv_monitor, "Series")
            MediaType.ANIME -> Pair(R.drawable.ic_type_tv_monitor, "Anime")
            else -> Pair(R.drawable.ic_type_movie_clapperboard, t.name.replace("_", " "))
        }
        items.add(
            HeroChipData(
                iconRes = iconRes,
                text = label,
                contentDescription = label
            )
        )
    }

    // 3. Age / Content Rating (e.g. TV-14, PG-13, R) - only show when real data is present
    if (!contentRating.isNullOrBlank()) {
        items.add(
            HeroChipData(
                iconRes = R.drawable.ic_age_rating_shield,
                text = contentRating.trim(),
                contentDescription = "Content rating $contentRating",
                textWeight = FontWeight.SemiBold
            )
        )
    }

    // 4. IMDb Rating Score ("x.x/10" with official IMDb badge) - only show when real data is present
    val formattedImdbScore = formatImdbScoreValue(imdbRating)
    if (formattedImdbScore != null) {
        items.add(
            HeroChipData(
                iconRes = R.drawable.ic_imdb_logo_badge,
                text = "$formattedImdbScore/10",
                contentDescription = "IMDb rating $formattedImdbScore out of 10",
                textWeight = FontWeight.SemiBold,
                isFullColorBadge = true
            )
        )
    }

    // 5. Critic Score (Rotten Tomatoes) - only show when real data is present
    if (!rottenTomatoesRating.isNullOrBlank()) {
        val trimmedRt = rottenTomatoesRating.trim()
        val cleanRt = if (trimmedRt.endsWith("%")) trimmedRt else "$trimmedRt%"
        val scoreInt = trimmedRt.replace("%", "").toIntOrNull() ?: 0
        val rtColor = if (scoreInt >= 60) RottenTomatoesFresh else RottenTomatoesRotten
        items.add(
            HeroChipData(
                iconRes = R.drawable.ic_rating_tomato,
                text = cleanRt,
                contentDescription = "Rotten Tomatoes score $cleanRt",
                iconTint = rtColor,
                textWeight = FontWeight.SemiBold
            )
        )
    }

    if (items.isEmpty()) return

    HeroMetadataChipsLayout(
        chips = items,
        hazeState = hazeState,
        modifier = modifier
    )
}

@Composable
private fun HeroMetadataChipsLayout(
    chips: List<HeroChipData>,
    hazeState: HazeState?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isAmoled = LocalAmoledMode.current
    val uiBlurEnabled = LocalUiBlurEnabled.current
    val isLowEnd = remember(context) { context.isLowEndHardware() }
    val chromeFill = EuthopiarGlassTokens.chromeFill(isAmoled)
    val fallbackColor = EuthopiarGlassTokens.fallbackFill(isAmoled)

    var chipRects by remember { mutableStateOf<List<Rect>>(emptyList()) }
    val density = LocalDensity.current
    val cornerRadiusPx = with(density) { Dimens.spacing8.toPx() }

    val chipMaskShape = remember(chipRects, cornerRadiusPx) {
        if (chipRects.isEmpty()) {
            RectangleShape
        } else {
            object : Shape {
                override fun createOutline(
                    size: Size,
                    layoutDirection: LayoutDirection,
                    density: Density
                ): Outline {
                    val path = Path()
                    for (r in chipRects) {
                        path.addRoundRect(
                            RoundRect(
                                left = r.left,
                                top = r.top,
                                right = r.right,
                                bottom = r.bottom,
                                cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx)
                            )
                        )
                    }
                    return Outline.Generic(path)
                }
            }
        }
    }

    val isLiquidGlass = com.primebox.app.pro.ui.theme.LocalGlassStyle.current == com.primebox.app.pro.data.preferences.GlassStyle.LIQUID
    val isUsingHaze = uiBlurEnabled && !isLowEnd && hazeState != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Box(modifier = modifier) {
        // Unified Liquid / Frosted Glass Backdrop Layer
        if (isUsingHaze && chipRects.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(chipMaskShape)
                    .hazeEffect(state = hazeState!!) {
                        backgroundColor = EuthopiarGlassTokens.backdropBaseColor(isAmoled)
                        blurRadius = if (isLiquidGlass) {
                            com.primebox.app.pro.ui.theme.EuthopiarLiquidGlassTokens.CrystalBlurRadius
                        } else {
                            EuthopiarGlassTokens.AppleFrostBlurRadius
                        }
                        tints = if (isLiquidGlass) {
                            com.primebox.app.pro.ui.theme.EuthopiarLiquidGlassTokens.crystalHazeTints(
                                isAmoled = isAmoled,
                                variant = com.primebox.app.pro.ui.theme.LiquidGlassVariant.DARK_CRYSTAL
                            )
                        } else {
                            EuthopiarGlassTokens.appleDarkTints(
                                material = EuthopiarGlassTokens.AppleHazeMaterial.ULTRA_THIN,
                                isAmoled = isAmoled
                            )
                        }
                        noiseFactor = if (isLiquidGlass) {
                            com.primebox.app.pro.ui.theme.EuthopiarLiquidGlassTokens.CrystalNoiseFactor
                        } else {
                            EuthopiarGlassTokens.AppleFrostNoiseFactor
                        }
                        fallbackTint = HazeTint(fallbackColor)
                    }
                    .then(
                        if (isLiquidGlass) {
                            // Individual HeroGlassChip applies exact per-chip Liquid specular rim
                            // so wrapped multi-row chip groups never stretch one bounding diagonal rim.
                            Modifier
                        } else {
                            Modifier.appleFrostedEdgeIllumination(
                                shape = chipMaskShape,
                                isAmoled = isAmoled,
                                borderWidth = 0.dp,
                                showBodySheen = false,
                                showInnerTopGlow = true
                            )
                        }
                    )
            )
        }

        // Chip Items Layout (Flow-style wrapping)
        Layout(
            content = {
                chips.forEach { chip ->
                    HeroGlassChip(
                        icon = painterResource(chip.iconRes),
                        text = chip.text,
                        contentDescription = chip.contentDescription,
                        iconTint = chip.iconTint,
                        textWeight = chip.textWeight,
                        isFullColorBadge = chip.isFullColorBadge,
                        isUsingHaze = isUsingHaze,
                        isLiquidGlass = isLiquidGlass,
                        isAmoled = isAmoled,
                        fallbackColor = fallbackColor
                    )
                }
            }
        ) { measurables, constraints ->
            val spacingPx = with(density) { Dimens.spacing8.roundToPx() }
            val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }

            val rects = ArrayList<Rect>(placeables.size)
            var currentX = 0
            var currentY = 0
            var rowHeight = 0
            var maxWidth = 0

            val placements = ArrayList<Triple<Placeable, Int, Int>>(placeables.size)

            for (placeable in placeables) {
                if (currentX + placeable.width > constraints.maxWidth && currentX > 0) {
                    maxWidth = maxOf(maxWidth, currentX - spacingPx)
                    currentX = 0
                    currentY += rowHeight + spacingPx
                    rowHeight = 0
                }
                placements.add(Triple(placeable, currentX, currentY))
                rects.add(
                    Rect(
                        currentX.toFloat(),
                        currentY.toFloat(),
                        (currentX + placeable.width).toFloat(),
                        (currentY + placeable.height).toFloat()
                    )
                )
                rowHeight = maxOf(rowHeight, placeable.height)
                currentX += placeable.width + spacingPx
            }
            maxWidth = maxOf(maxWidth, if (currentX > 0) currentX - spacingPx else 0)
            val totalHeight = if (placeables.isNotEmpty()) currentY + rowHeight else 0

            if (rects != chipRects) {
                chipRects = rects
            }

            layout(maxWidth, totalHeight) {
                placements.forEach { (placeable, x, y) ->
                    placeable.placeRelative(x, y)
                }
            }
        }
    }
}

@Composable
private fun HeroGlassChip(
    icon: Painter,
    text: String,
    contentDescription: String? = null,
    iconTint: Color = Color.White.copy(alpha = 0.90f),
    textWeight: FontWeight = FontWeight.Medium,
    isFullColorBadge: Boolean = false,
    isUsingHaze: Boolean = false,
    isLiquidGlass: Boolean = false,
    isAmoled: Boolean = false,
    fallbackColor: Color = EuthopiarGlassTokens.fallbackFill(false),
    modifier: Modifier = Modifier
) {
    val chipShape = ShapeS

    // Keep transparent on frame-0 while Haze chipRects measure to avoid an opaque flash
    val chipBgModifier = if (isUsingHaze) {
        Modifier
    } else {
        Modifier.background(fallbackColor, chipShape)
    }
    val edgeModifier = if (isLiquidGlass) {
        Modifier.liquidGlassButtonEdgeOverlay(
            shape = chipShape,
            isAmoled = isAmoled
        )
    } else {
        Modifier.border(
            width = Dimens.HairlineWidth,
            brush = EuthopiarGlassTokens.SpecularBorderBrush,
            shape = chipShape
        )
    }

    Box(
        modifier = modifier
            .heightIn(min = 26.dp)
            .clip(chipShape)
            .then(chipBgModifier)
            .then(edgeModifier)
            .semantics(mergeDescendants = true) {
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
            }
            .padding(horizontal = Dimens.spacing8, vertical = Dimens.spacing4),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
        ) {
            if (isFullColorBadge) {
                Image(
                    painter = icon,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .height(Dimens.iconXS)
                        .aspectRatio(256f / 129f)
                        .clip(RoundedCornerShape(2.dp))
                )
            } else {
                Icon(
                    painter = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(Dimens.iconXS)
                )
            }
            Text(
                text = text,
                style = com.primebox.app.pro.ui.theme.AppTypography.badge.copy(
                    fontSize = 12.sp,
                    fontWeight = textWeight,
                    letterSpacing = (-0.01).em,
                    color = Color.White
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Backward-compatible entrypoint for HeroFrostedMetadataBar.
 * Renders the wrapping row of small glass chips.
 */
@Composable
fun HeroFrostedMetadataBar(
    year: Int?,
    type: MediaType?,
    quality: String?,
    contentRating: String?,
    imdbRating: String?,
    rottenTomatoesRating: String?,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null
) {
    HeroMetadataChips(
        year = year,
        type = type,
        quality = quality,
        contentRating = contentRating,
        imdbRating = imdbRating,
        rottenTomatoesRating = rottenTomatoesRating,
        modifier = modifier,
        hazeState = hazeState
    )
}
