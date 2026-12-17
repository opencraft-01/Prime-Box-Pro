package com.primebox.app.pro.ui.gifts

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primebox.app.pro.core.BuildConfig as CoreBuildConfig
import com.primebox.app.pro.core.gifts.CosmeticSlot
import com.primebox.app.pro.data.gifts.LocalEntitlements
import com.primebox.app.pro.data.gifts.PixelArtCatalog
import com.primebox.app.pro.ui.profile.GiftedAvatarThumbnail
import com.primebox.app.pro.ui.profile.HairlineDivider
import com.primebox.app.pro.ui.settings.components.settingsGlass
import com.primebox.app.pro.ui.theme.AppFontFamily
import com.primebox.app.pro.ui.theme.AppGlassTypography
import com.primebox.app.pro.ui.theme.AppTypography
import com.primebox.app.pro.ui.theme.Dimens
import com.primebox.app.pro.ui.theme.EuthopiarColors
import com.primebox.app.pro.ui.theme.EuthopiarGlassTokens
import com.primebox.app.pro.ui.theme.EuthopiarMotionTokens
import com.primebox.app.pro.ui.theme.GoldAccent
import com.primebox.app.pro.ui.theme.LocalReduceMotion
import com.primebox.app.pro.ui.theme.Motion
import com.primebox.app.pro.ui.theme.ShapeCard
import com.primebox.app.pro.ui.theme.ShapeFull
import com.primebox.app.pro.ui.theme.ShapeL
import com.primebox.app.pro.ui.theme.ShapeM
import com.primebox.app.pro.ui.theme.pressable
import com.primebox.app.pro.ui.theme.tabularNumbers
import dev.chrisbanes.haze.HazeState

private data class SupporterTierPreviewOption(
    val id: String,
    val priceTag: String,
    val title: String,
    val summary: String,
    val badgeLabel: String,
    val highlightTag: String?,
    val ctaText: String,
)

/**
 * Obsidian Liquid Glass supporter preview shown ONLY when the user holds
 * zero unlocked cosmetics (`!entitlements.hasAnyCosmetics`) on sideload builds.
 */
@Composable
fun SupporterCosmeticsPreviewCard(
    onClaimOrTransferClick: (() -> Unit)? = null,
    claimButtonLabel: String = "Already supported? Link or shift receipt",
    onViewSupportersClick: (() -> Unit)? = null,
    onSupportClick: (() -> Unit)? = null,
    userEmail: String? = null,
    supportersSummary: String? = null,
    previewProfileName: String = "Your Profile",
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier,
) {
    if (!CoreBuildConfig.IS_SIDELOAD_BUILD) return
    val entitlements = LocalEntitlements.current
    if (entitlements.hasAnyCosmetics) return

    val reduceMotion = LocalReduceMotion.current
    var showSupportChooser by remember { mutableStateOf(false) }
    val allDescriptors = remember { PixelArtCatalog.allBundledCosmeticDescriptors() }
    val previewAvatars = remember(allDescriptors) {
        allDescriptors[CosmeticSlot.AVATAR_PRESET].orEmpty()
    }
    val previewBannerKeys = remember { PixelArtCatalog.bundledBannerKeys }

    val tierOptions = remember(previewBannerKeys.size, previewAvatars.size) {
        listOf(
            SupporterTierPreviewOption(
                id = "tier3",
                priceTag = "\$5+ or Member",
                title = "Full Vault",
                summary = "All ${previewBannerKeys.size} animated scenes, ${previewAvatars.size} collector avatars, and every future drop.",
                badgeLabel = "Full Vault",
                highlightTag = "Best Value",
                ctaText = "Unlock Full Vault",
            ),
            SupporterTierPreviewOption(
                id = "tier2",
                priceTag = "\$1.01 – \$4.99",
                title = "Curator Pick",
                summary = "Hand-pick any 5 collector avatars and 5 animated pixel scenes.",
                badgeLabel = "Curator Pick",
                highlightTag = null,
                ctaText = "Pick Your 10 Rewards",
            ),
            SupporterTierPreviewOption(
                id = "tier1",
                priceTag = "Up to \$1",
                title = "Starter Drop",
                summary = "2 random collector avatars and 2 random animated pixel scenes.",
                badgeLabel = "Starter",
                highlightTag = null,
                ctaText = "Get Starter Drop",
            ),
        )
    }

    var selectedBannerIndex by remember(previewBannerKeys) { mutableIntStateOf(0) }
    val selectedBannerKey = previewBannerKeys.getOrElse(selectedBannerIndex) { "pixel.neon_skyline" }
    var selectedAvatarKey by remember(previewAvatars) {
        mutableStateOf(previewAvatars.firstOrNull()?.key)
    }
    var selectedTierId by remember { mutableStateOf("tier3") }

    val bannerMeta = remember(selectedBannerKey) {
        PixelArtCatalog.resolveBanner(selectedBannerKey)
    }
    val selectedAvatarMeta = remember(selectedAvatarKey, previewAvatars) {
        previewAvatars.firstOrNull { it.key == selectedAvatarKey }
    }
    val selectedTier = remember(selectedTierId, tierOptions) {
        tierOptions.firstOrNull { it.id == selectedTierId } ?: tierOptions.first()
    }
    val cleanProfileName = remember(previewProfileName) {
        previewProfileName.trim().ifEmpty { "Your Profile" }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .settingsGlass(shape = ShapeCard, hazeState = hazeState)
            .padding(Dimens.spacing16),
    ) {
        // 1. Live Interactive Try-On Stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2.1f)
                .clip(ShapeCard)
                .background(EuthopiarColors.LcdBackground)
                .border(EuthopiarGlassTokens.HairlineWidth, GoldAccent.copy(alpha = 0.34f), ShapeCard)
                .pressable(
                    scaleDown = EuthopiarMotionTokens.PressScaleCard,
                    role = Role.Button,
                    onClickLabel = "Next Pixel Scene",
                    onClick = {
                        if (previewBannerKeys.isNotEmpty()) {
                            selectedBannerIndex = (selectedBannerIndex + 1) % previewBannerKeys.size
                        }
                    },
                ),
        ) {
            Crossfade(
                targetState = selectedBannerKey,
                animationSpec = if (reduceMotion) snap() else tween(220, easing = Motion.EaseOutQuint),
                label = "previewHeroBanner",
            ) { sceneKey ->
                PixelArtBannerBackdrop(
                    bannerKey = sceneKey,
                    requireEntitlementCheck = false,
                    animate = true,
                    usePreviewTeaser = true,
                    topScrimAlpha = 0.22f,
                    bottomScrimAlpha = 0.80f,
                    horizontalLeftScrimAlpha = 0.56f,
                    showBottomAccentHairline = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Quiet "Live preview" indicator pill (top-start)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(ShapeFull)
                    .background(Color.Black.copy(alpha = 0.54f))
                    .border(EuthopiarGlassTokens.HairlineWidth, Color.White.copy(alpha = 0.16f), ShapeFull)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Live preview",
                    style = AppTypography.captionCompat(10).copy(
                        color = EuthopiarColors.TextWhite82,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }

            // Quiet tabular scene index readout (top-end)
            if (previewBannerKeys.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(ShapeFull)
                        .background(Color.Black.copy(alpha = 0.54f))
                        .border(EuthopiarGlassTokens.HairlineWidth, Color.White.copy(alpha = 0.18f), ShapeFull)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "${selectedBannerIndex + 1}/${previewBannerKeys.size}",
                        style = AppTypography.captionCompat(10).tabularNumbers().copy(
                            color = EuthopiarColors.TextWhite88,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = EuthopiarColors.TextWhite72,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }

            // Live composited identity lockup
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, Color.White, CircleShape)
                        .padding(2.dp)
                        .clip(CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    val activeAvatar = selectedAvatarMeta
                    if (activeAvatar != null) {
                        Crossfade(
                            targetState = activeAvatar.key,
                            animationSpec = if (reduceMotion) snap() else tween(180, easing = Motion.EaseOutQuint),
                            label = "previewHeroAvatar",
                        ) { avatarKey ->
                            val item = previewAvatars.firstOrNull { it.key == avatarKey } ?: activeAvatar
                            GiftedAvatarThumbnail(
                                avatarKey = item.key,
                                label = item.label,
                                artUrl = item.artUrl,
                                usePreviewTeaser = true,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = cleanProfileName,
                            style = AppTypography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        val isTier3Badge = selectedTier.id == "tier3"
                        Box(
                            modifier = Modifier
                                .clip(ShapeFull)
                                .background(
                                    if (isTier3Badge) GoldAccent.copy(alpha = 0.18f)
                                    else Color.Black.copy(alpha = 0.50f),
                                )
                                .border(
                                    EuthopiarGlassTokens.HairlineWidth,
                                    if (isTier3Badge) GoldAccent.copy(alpha = 0.50f) else Color.White.copy(alpha = 0.24f),
                                    ShapeFull,
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = selectedTier.badgeLabel,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 10.sp,
                                    color = if (isTier3Badge) GoldAccent else EuthopiarColors.TextWhite88,
                                ),
                                maxLines = 1,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = buildString {
                            append(bannerMeta.title)
                            if (selectedAvatarMeta != null) {
                                append(" · ")
                                append(selectedAvatarMeta.label.replace("Premium Avatar ", "Edition "))
                            }
                        },
                        style = AppGlassTypography.caption.copy(
                            fontSize = 12.sp,
                            color = EuthopiarColors.TextWhite72,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(Dimens.spacing16))

        // 2. Pixel Scenes Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Pixel scenes (${previewBannerKeys.size})",
                style = AppGlassTypography.sectionLabel.tabularNumbers(),
            )
            Text(
                text = bannerMeta.title,
                style = AppGlassTypography.caption.copy(
                    fontSize = 11.sp,
                    color = EuthopiarColors.TextWhite82,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(Dimens.spacing8))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(
                items = previewBannerKeys,
                key = { idx, key -> "preview_banner_${key}_$idx" },
            ) { idx, key ->
                val resolved = remember(key) { PixelArtCatalog.resolveBanner(key) }
                val active = idx == selectedBannerIndex
                Column(
                    modifier = Modifier
                        .width(122.dp)
                        .clip(ShapeM)
                        .background(
                            if (active) Color.White.copy(alpha = 0.12f)
                            else EuthopiarColors.SurfaceSubtle,
                        )
                        .border(
                            width = if (active) 1.5.dp else EuthopiarGlassTokens.HairlineWidth,
                            color = if (active) Color.White else EuthopiarGlassTokens.HairlineBorder,
                            shape = ShapeM,
                        )
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            role = Role.Button,
                            onClick = { selectedBannerIndex = idx },
                        ),
                ) {
                    PixelBannerBitmapImage(
                        bundled = resolved,
                        animate = false,
                        usePreviewTeaser = true,
                        contentDescription = resolved.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)),
                    )
                    Text(
                        text = resolved.title,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 11.sp,
                            color = if (active) Color.White else EuthopiarColors.TextWhite72,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // 3. Collector Avatar Rail
        if (previewAvatars.isNotEmpty()) {
            Spacer(modifier = Modifier.height(Dimens.spacing16))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Collector avatars (${previewAvatars.size})",
                    style = AppGlassTypography.sectionLabel.tabularNumbers(),
                )
                if (selectedAvatarMeta != null) {
                    Text(
                        text = selectedAvatarMeta.label.replace("Premium Avatar ", "Edition "),
                        style = AppGlassTypography.caption.copy(
                            fontSize = 11.sp,
                            color = EuthopiarColors.TextWhite82,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(Dimens.spacing8))

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(
                    items = previewAvatars,
                    key = { idx, avatar -> "preview_avatar_${avatar.key}_$idx" },
                ) { _, avatar ->
                    val active = avatar.key == selectedAvatarKey
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .border(
                                width = if (active) 1.5.dp else 0.75.dp,
                                color = if (active) Color.White else GoldAccent.copy(alpha = 0.35f),
                                shape = CircleShape,
                            )
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                role = Role.Button,
                                onClick = { selectedAvatarKey = avatar.key },
                            )
                            .padding(3.dp),
                    ) {
                        GiftedAvatarThumbnail(
                            avatarKey = avatar.key,
                            label = avatar.label,
                            artUrl = avatar.artUrl,
                            usePreviewTeaser = true,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(Dimens.spacing16))

        // 4. Honest Solo-Developer Funding Note
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ShapeM)
                .background(EuthopiarColors.SurfaceSubtle)
                .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, ShapeM)
                .padding(14.dp),
        ) {
            Text(
                text = "Keep PrimeBox Pro free and ad-free",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = Color.White,
                ),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Built by one independent developer with no ads, trackers, or locked streaming features. Community support helps cover server costs and unlocks these profile cosmetics as a thank-you.",
                style = AppGlassTypography.caption.copy(
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = EuthopiarColors.TextWhite72,
                ),
            )
            if (onViewSupportersClick != null) {
                Spacer(modifier = Modifier.height(10.dp))
                HairlineDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 40.dp)
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            role = Role.Button,
                            onClick = onViewSupportersClick,
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = supportersSummary ?: "View the Supporters Wall",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = GoldAccent.copy(alpha = 0.90f),
                        ).tabularNumbers(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = GoldAccent.copy(alpha = 0.90f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(Dimens.spacing16))

        // 5. Scannable Tier Comparison Selector
        Text(
            text = "Supporter tiers",
            style = AppGlassTypography.sectionLabel,
        )
        Spacer(modifier = Modifier.height(Dimens.spacing8))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            tierOptions.forEach { option ->
                val isSelected = option.id == selectedTierId
                val isTier3 = option.id == "tier3"
                val selectedBorderColor = if (isTier3) {
                    GoldAccent.copy(alpha = 0.72f)
                } else {
                    Color.White.copy(alpha = 0.72f)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ShapeM)
                        .background(
                            if (isSelected) {
                                if (isTier3) GoldAccent.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.11f)
                            } else {
                                EuthopiarColors.SurfaceSubtle
                            },
                        )
                        .border(
                            width = if (isSelected) 1.dp else EuthopiarGlassTokens.HairlineWidth,
                            color = if (isSelected) selectedBorderColor else EuthopiarGlassTokens.HairlineBorder,
                            shape = ShapeM,
                        )
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            role = Role.Button,
                            onClick = { selectedTierId = option.id },
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(ShapeFull)
                                    .background(
                                        if (isSelected) Color.White
                                        else EuthopiarColors.SurfaceElevated,
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = option.priceTag,
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        color = if (isSelected) EuthopiarColors.TextDark else EuthopiarColors.TextWhite88,
                                    ).tabularNumbers(),
                                )
                            }
                            Text(
                                text = option.title,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = Color.White,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (option.highlightTag != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(ShapeFull)
                                        .background(GoldAccent.copy(alpha = 0.16f))
                                        .border(
                                            EuthopiarGlassTokens.HairlineWidth,
                                            GoldAccent.copy(alpha = 0.50f),
                                            ShapeFull,
                                        )
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = option.highlightTag,
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 9.sp,
                                            color = GoldAccent,
                                        ),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = option.summary,
                            style = AppGlassTypography.caption.copy(
                                fontSize = 11.sp,
                                color = if (isSelected) EuthopiarColors.TextWhite72 else EuthopiarColors.TextWhite54,
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) Color.White else Color.Transparent)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) Color.White else EuthopiarColors.HairlineBorderActive,
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = EuthopiarColors.TextDark,
                                modifier = Modifier.size(11.dp),
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(Dimens.spacing16))

        // 6. Primary Pure-White Pill CTA + Single Clean Secondary Pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 50.dp)
                .clip(ShapeFull)
                .background(Color.White)
                .pressable(
                    scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                    role = Role.Button,
                    onClick = {
                        if (onSupportClick != null) {
                            onSupportClick()
                        } else {
                            showSupportChooser = true
                        }
                    },
                )
                .padding(horizontal = Dimens.spacing16),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Coffee,
                    contentDescription = null,
                    tint = EuthopiarColors.TextDark,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = selectedTier.ctaText,
                    style = AppGlassTypography.primaryButton.copy(fontSize = 13.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = Icons.Outlined.OpenInNew,
                    contentDescription = null,
                    tint = EuthopiarColors.TextDark,
                    modifier = Modifier.size(13.dp),
                )
            }
        }

        if (onClaimOrTransferClick != null) {
            Spacer(modifier = Modifier.height(Dimens.spacing8))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 44.dp)
                    .clip(ShapeFull)
                    .background(EuthopiarColors.SurfaceSubtle)
                    .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, ShapeFull)
                    .pressable(
                        scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                        role = Role.Button,
                        onClick = onClaimOrTransferClick,
                    )
                    .padding(horizontal = Dimens.spacing12),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LockOpen,
                        contentDescription = null,
                        tint = EuthopiarColors.TextWhite88,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = claimButtonLabel,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = Color.White,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(Dimens.spacing12))
        Text(
            text = "Use your Google email when supporting for automatic delivery, or link your receipt or Razorpay Payment ID. Active on 1 Google account at a time (transferable once every 7 days).",
            style = AppGlassTypography.caption.copy(
                fontSize = 11.sp,
                color = EuthopiarColors.TextWhite54,
            ),
        )
    }

    if (showSupportChooser) {
        SupportProviderChooserDialog(
            userEmail = userEmail,
            onDismiss = { showSupportChooser = false },
        )
    }
}

private fun AppTypography.captionCompat(sizeSp: Int): TextStyle = TextStyle(
    fontFamily = AppFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = sizeSp.sp,
    lineHeight = (sizeSp + 4).sp,
)

@Composable
fun ProfileCosmeticsTeaseBanner(
    previewProfileName: String,
    onExploreGiftBox: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!CoreBuildConfig.IS_SIDELOAD_BUILD || LocalEntitlements.current.hasAnyCosmetics) return

    val reduceMotion = LocalReduceMotion.current
    val previewBannerKeys = remember { PixelArtCatalog.bundledBannerKeys }
    var selectedBannerIndex by remember(previewBannerKeys) { mutableIntStateOf(0) }
    val selectedBannerKey = previewBannerKeys.getOrElse(selectedBannerIndex) { "pixel.neon_skyline" }
    val bannerMeta = remember(selectedBannerKey) {
        PixelArtCatalog.resolveBanner(selectedBannerKey)
    }
    val collectorAvatar = remember {
        PixelArtCatalog.allBundledCosmeticDescriptors()[CosmeticSlot.AVATAR_PRESET].orEmpty().firstOrNull()
    }
    val cleanProfileName = remember(previewProfileName) {
        previewProfileName.trim().ifEmpty { "Your Profile" }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ShapeCard)
            .background(EuthopiarColors.SurfaceLow)
            .border(EuthopiarGlassTokens.HairlineWidth, GoldAccent.copy(alpha = 0.28f), ShapeCard),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .pressable(
                    scaleDown = EuthopiarMotionTokens.PressScaleCard,
                    role = Role.Button,
                    onClickLabel = "Next Pixel Scene",
                    onClick = {
                        if (previewBannerKeys.isNotEmpty()) {
                            selectedBannerIndex = (selectedBannerIndex + 1) % previewBannerKeys.size
                        }
                    },
                ),
        ) {
            Crossfade(
                targetState = selectedBannerKey,
                animationSpec = if (reduceMotion) snap() else tween(200, easing = Motion.EaseOutQuint),
                label = "profileTeaseBanner",
            ) { sceneKey ->
                PixelArtBannerBackdrop(
                    bannerKey = sceneKey,
                    requireEntitlementCheck = false,
                    animate = true,
                    usePreviewTeaser = true,
                    topScrimAlpha = 0.20f,
                    bottomScrimAlpha = 0.78f,
                    horizontalLeftScrimAlpha = 0.62f,
                    showBottomAccentHairline = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (previewBannerKeys.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(ShapeFull)
                        .background(Color.Black.copy(alpha = 0.56f))
                        .border(EuthopiarGlassTokens.HairlineWidth, Color.White.copy(alpha = 0.18f), ShapeFull)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${selectedBannerIndex + 1}/${previewBannerKeys.size}",
                        style = AppTypography.captionCompat(10).tabularNumbers().copy(
                            color = EuthopiarColors.TextWhite88,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (collectorAvatar != null) {
                        GiftedAvatarThumbnail(
                            avatarKey = collectorAvatar.key,
                            label = collectorAvatar.label,
                            artUrl = collectorAvatar.artUrl,
                            usePreviewTeaser = true,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = cleanProfileName,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = Color.White,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = bannerMeta.title,
                        style = AppGlassTypography.caption.copy(
                            fontSize = 11.sp,
                            color = EuthopiarColors.TextWhite72,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Animated scenes & collector avatars",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = Color.White,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Included when you support PrimeBox Pro.",
                    style = AppGlassTypography.caption.copy(
                        fontSize = 11.sp,
                        color = EuthopiarColors.TextWhite54,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .height(36.dp)
                    .clip(ShapeFull)
                    .background(Color.White)
                    .pressable(
                        scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                        role = Role.Button,
                        onClick = onExploreGiftBox,
                    )
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Explore",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = EuthopiarColors.TextDark,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}
