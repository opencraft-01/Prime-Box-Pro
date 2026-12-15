package com.primebox.app.pro.ui.components

import android.os.Build
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import java.util.Locale

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import com.primebox.app.pro.ui.icons.LucideIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.primebox.app.pro.core.model.MediaType
import com.primebox.app.pro.core.model.ReleaseStatus
import com.primebox.app.pro.download.DownloadState
import com.primebox.app.pro.ui.theme.*

/**
 * Calm, token-driven badge for metadata tags across Euthopiar.
 * Follows the design system rule: ShapeS, SurfaceHigh background, and AppTypography.badge in TextSecondary.
 * No custom borders, no gold/4K glow.
 */
@Composable
fun FrostedBadge(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = TextSecondary,
    textColor: Color = TextSecondary,
    backgroundColor: Color = SurfaceHigh,
    borderColor: Color = Color.Transparent
) {
    Box(
        modifier = modifier
            .clip(ShapeS)
            .background(backgroundColor)
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(Dimens.HairlineWidth, borderColor, ShapeS)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = Dimens.spacing8, vertical = Dimens.spacing2),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null, // decorative - badge text conveys meaning
                    tint = iconTint,
                    modifier = Modifier.size(Dimens.iconXS)
                )
            }
            Text(
                text = text,
                style = AppTypography.badge,
                color = textColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Calm Media Type Badge (e.g. "Movie", "Series", "Anime").
 */
@Composable
fun MediaTypeBadge(
    type: MediaType,
    modifier: Modifier = Modifier,
    isTvSerial: Boolean = false
) {
    val activePreset = com.primebox.app.pro.core.util.TmdbBridge.activeRegionPreset
    val label = when (type) {
        MediaType.MOVIE -> "Movie"
        MediaType.TV_SERIES -> {
            if (activePreset.isIndianRegion) {
                if (isTvSerial) "TV Serial" else "Web Series"
            } else {
                "Series"
            }
        }
        MediaType.ANIME -> "Anime"
        MediaType.LIVE_TV -> "Live"
        else -> type.name.replace("_", " ").lowercase(Locale.ROOT)
            .replaceFirstChar { it.titlecase(Locale.ROOT) }
    }
    FrostedBadge(
        text = label,
        modifier = modifier
    )
}

/**
 * Calm Star Rating Badge using standard text and TextSecondary icon.
 */
@Composable
fun RatingBadge(
    rating: String,
    modifier: Modifier = Modifier
) {
    val cleanRating = rating.take(3)
    FrostedBadge(
        text = cleanRating,
        icon = LucideIcons.StarFilled,
        iconTint = TextSecondary,
        modifier = modifier
    )
}

/**
 * Quality Badge (e.g. "4K", "HD", "HDR").
 * Strictly text-only, ShapeS, SurfaceHigh, TextSecondary, no gold/glow.
 */
@Composable
fun QualityBadge(
    quality: String,
    modifier: Modifier = Modifier
) {
    FrostedBadge(
        text = quality,
        modifier = modifier
    )
}

/**
 * Status Badge for Downloads (Ready / Downloading / Queued / Paused / Failed).
 * Always presents an icon + text, never colour alone.
 */
@Composable
fun StatusBadge(
    state: DownloadState,
    modifier: Modifier = Modifier
) {
    val (label, icon) = when (state) {
        DownloadState.COMPLETED -> Pair("Ready", LucideIcons.Check)
        DownloadState.DOWNLOADING -> Pair("Downloading", LucideIcons.Download)
        DownloadState.QUEUED -> Pair("Queued", LucideIcons.Clock)
        DownloadState.PAUSED -> Pair("Paused", LucideIcons.Pause)
        DownloadState.FAILED -> Pair("Failed", LucideIcons.Close)
    }
    FrostedBadge(
        text = label,
        icon = icon,
        iconTint = TextSecondary,
        textColor = TextSecondary,
        modifier = modifier
    )
}

/**
 * Generic Status Badge with icon + text.
 */
@Composable
fun StatusBadge(
    label: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    FrostedBadge(
        text = label,
        icon = icon,
        iconTint = TextSecondary,
        textColor = TextSecondary,
        modifier = modifier
    )
}

/**
 * Content Rating Badge (e.g. "TV-MA", "PG-13", "18+").
 */
@Composable
fun ContentRatingBadge(
    contentRating: String,
    modifier: Modifier = Modifier
) {
    FrostedBadge(
        text = contentRating,
        modifier = modifier
    )
}

/**
 * Year Pill with token typography.
 */
@Composable
fun YearBadge(
    year: Int,
    modifier: Modifier = Modifier
) {
    Text(
        text = "$year",
        style = AppTypography.badge,
        color = TextSecondary,
        modifier = modifier
    )
}

/**
 * Below-card metadata line using tokens.
 */
@Composable
fun MediaCardMetadataLine(
    year: Int?,
    rating: String?,
    type: MediaType? = null,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4),
        modifier = modifier.padding(top = Dimens.spacing4)
    ) {
        year?.let { y ->
            YearBadge(year = y)
        }

        if (year != null && rating != null) {
            Dot(style = AppTypography.badge)
        }

        rating?.let { r ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing2)
            ) {
                Icon(
                    imageVector = LucideIcons.StarFilled,
                    contentDescription = "Rating",
                    tint = TextSecondary,
                    modifier = Modifier.size(Dimens.iconXS)
                )
                Text(
                    text = r.take(3),
                    style = AppTypography.badge,
                    color = TextSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        if (type != null) {
            if (year != null || rating != null) {
                Dot(style = AppTypography.badge)
            }
            Text(
                text = if (type == MediaType.TV_SERIES) "Series" else "Movie",
                style = AppTypography.badge,
                color = TextTertiary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * High-contrast, compact IMDb rating badge pill.
 */
@Composable
fun ImdbRatingPill(
    rating: String,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4),
        modifier = modifier
            .height(Dimens.spacing24)
            .clip(ShapeFull)
            .background(SurfaceLow)
            .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeFull)
            .padding(horizontal = Dimens.spacing8)
    ) {
        Box(
            modifier = Modifier
                .clip(ShapeXS)
                .background(ImdbGold)
                .padding(horizontal = Dimens.spacing4),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "IMDb",
                style = AppTypography.badge,
                fontWeight = FontWeight.Bold,
                color = Background,
                maxLines = 1,
                softWrap = false
            )
        }
        Text(
            text = rating.take(3),
            style = AppTypography.labelSmall.tabularNumbers(),
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Compact Rotten Tomatoes score badge pill with custom painted tomato icon.
 */
@Composable
fun RottenTomatoesRatingPill(
    rating: String,
    modifier: Modifier = Modifier
) {
    val cleanScore = rating.replace("%", "").trim()
    val scoreInt = cleanScore.toIntOrNull() ?: 0
    val isFresh = scoreInt >= 60

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4),
        modifier = modifier
            .height(Dimens.spacing24)
            .clip(ShapeFull)
            .background(SurfaceLow)
            .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeFull)
            .padding(horizontal = Dimens.spacing8)
    ) {
        androidx.compose.foundation.Canvas(
            modifier = Modifier.size(Dimens.iconXS)
        ) {
            val tomatoColor = if (isFresh) RottenTomatoesFresh else RottenTomatoesRotten
            drawCircle(
                color = tomatoColor,
                radius = size.width * 0.42f,
                center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.56f)
            )
            drawCircle(
                color = Success,
                radius = size.width * 0.16f,
                center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.18f)
            )
        }
        Text(
            text = "$cleanScore%",
            style = AppTypography.labelSmall.tabularNumbers(),
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            maxLines = 1,
            softWrap = false
        )
    }
}


/**
 * Helper to format release dates into short readable format (e.g. "Oct 31").
 */
fun formatShortReleaseDate(rawDate: String?): String {
    if (rawDate.isNullOrBlank()) return "Soon"
    val clean = rawDate.trim()
    return try {
        val parsed = java.time.LocalDate.parse(clean)
        val month = parsed.month.name.take(3).lowercase(Locale.ROOT)
            .replaceFirstChar { it.titlecase(Locale.ROOT) }
        val day = parsed.dayOfMonth
        "$month $day"
    } catch (_: Exception) {
        val parts = clean.split("-")
        if (parts.size >= 3) {
            val mNum = parts[1].toIntOrNull() ?: 1
            val day = parts[2].toIntOrNull() ?: 1
            val months = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
            val mStr = months.getOrElse(mNum - 1) { "Soon" }
            "$mStr $day"
        } else {
            clean
        }
    }
}

/**
 * Calm frosted-glass release status pill ("In Cinemas" or "Coming Soon" / date).
 * Static high-contrast chrome without continuous idle animation loops.
 */
@Composable
fun ReleaseStatusBadge(
    status: ReleaseStatus?,
    modifier: Modifier = Modifier,
    releaseDate: String? = null,
    posterUrl: String? = null,
    itemId: String? = null,
    hazeState: HazeState? = null
) {
    if (status != ReleaseStatus.IN_CINEMAS && status != ReleaseStatus.UPCOMING) return

    val context = LocalContext.current
    val isCinemas = status == ReleaseStatus.IN_CINEMAS
    val pillShape = CircleShape
    val isAmoled = LocalAmoledMode.current
    val uiBlurEnabled = LocalUiBlurEnabled.current
    val isLowEnd = remember(context) { context.isLowEndHardware() }
    val isLiquidGlass = com.primebox.app.pro.ui.theme.LocalGlassStyle.current == com.primebox.app.pro.data.preferences.GlassStyle.LIQUID
    val isUsingHaze = uiBlurEnabled && !isLowEnd && hazeState != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val fallbackScrim = EuthopiarGlassTokens.fallbackFill(isAmoled)
    val glassFill = EuthopiarGlassTokens.chromeFill(isAmoled)

    val formattedDate = remember(releaseDate) {
        formatShortReleaseDate(releaseDate)
    }

    val surfaceModifier = modifier
        .clip(pillShape)
        .then(
            if (isUsingHaze) {
                Modifier.hazeEffect(state = hazeState!!) {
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
                    noiseFactor = if (isLiquidGlass) 0f else EuthopiarGlassTokens.NoiseFactor
                    fallbackTint = HazeTint(fallbackScrim)
                }
            } else {
                Modifier.background(fallbackScrim)
            }
        )
        .then(
            if (isLiquidGlass) {
                Modifier.liquidGlassButtonEdgeOverlay(
                    shape = pillShape,
                    isAmoled = isAmoled
                )
            } else {
                Modifier.appleFrostedEdgeIllumination(
                    shape = pillShape,
                    isAmoled = isAmoled,
                    borderWidth = 0.85.dp,
                    showBodySheen = isUsingHaze,
                    showInnerTopGlow = isUsingHaze
                )
            }
        )
        .padding(horizontal = Dimens.spacing8, vertical = Dimens.spacing4)

    Box(
        modifier = surfaceModifier,
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
        ) {
            if (isCinemas) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(EuthopiarColors.Error)
                )
                Text(
                    text = "In Cinemas",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Icon(
                    imageVector = LucideIcons.Clock,
                    contentDescription = null,
                    tint = EuthopiarColors.TextWhite88,
                    modifier = Modifier.size(Dimens.iconXS)
                )
                Text(
                    text = if (formattedDate == "Soon") "Coming Soon" else formattedDate,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Formats a concise primary › subserver hierarchy title for source rows and player sheets.
 */
fun formatServerHierarchyTitle(
    primaryServer: String?,
    subServer: String?,
    fallbackName: String
): String {
    val primary = primaryServer?.trim()?.takeIf { it.isNotBlank() }
    val sub = subServer?.trim()?.takeIf { it.isNotBlank() && !it.equals(primary, ignoreCase = true) }
    return when {
        primary != null && sub != null -> "$primary › $sub"
        primary != null -> primary
        else -> fallbackName
    }
}

/**
 * Compact monochrome technical pill for stream metadata (container, codec, HDR, language).
 */
@Composable
fun StreamMetadataPill(
    text: String,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false
) {
    FrostedBadge(
        text = text,
        textColor = if (emphasized) TextPrimary else TextSecondary,
        backgroundColor = if (emphasized) EuthopiarColors.SurfaceSelected else SurfaceHigh,
        borderColor = if (emphasized) EuthopiarColors.HairlineBorderActive else EuthopiarColors.HairlineBorder,
        modifier = modifier
    )
}
