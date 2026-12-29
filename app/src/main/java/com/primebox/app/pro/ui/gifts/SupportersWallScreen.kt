package com.primebox.app.pro.ui.gifts

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.primebox.app.pro.core.BuildConfig as CoreBuildConfig
import com.primebox.app.pro.core.gifts.BmacSupporterEntry
import com.primebox.app.pro.data.gifts.GiftManager
import com.primebox.app.pro.data.preferences.GlassStyle
import com.primebox.app.pro.data.sync.supabase.SupabaseSyncManager
import com.primebox.app.pro.ui.settings.components.OpenSettingsSectionHeader
import com.primebox.app.pro.ui.settings.components.SettingsScaffold
import com.primebox.app.pro.ui.settings.components.SettingsTokens
import com.primebox.app.pro.ui.theme.AppFontFamily
import com.primebox.app.pro.ui.theme.AppGlassTypography
import com.primebox.app.pro.ui.theme.AppTypography
import com.primebox.app.pro.ui.theme.EuthopiarColors
import com.primebox.app.pro.ui.theme.EuthopiarGlassTokens
import com.primebox.app.pro.ui.theme.EuthopiarMotionTokens
import com.primebox.app.pro.ui.theme.GoldAccent
import com.primebox.app.pro.ui.theme.LocalAmoledMode
import com.primebox.app.pro.ui.theme.LocalGlassStyle
import com.primebox.app.pro.ui.theme.LocalLiquidLightState
import com.primebox.app.pro.ui.theme.LocalReduceMotion
import com.primebox.app.pro.ui.theme.Motion
import com.primebox.app.pro.ui.theme.ShapeCard
import com.primebox.app.pro.ui.theme.ShapeFull
import com.primebox.app.pro.ui.theme.adaptiveGlassPressable
import com.primebox.app.pro.ui.theme.animateLiquidPressProgress
import com.primebox.app.pro.ui.theme.liquidGlassButtonEdgeOverlay
import com.primebox.app.pro.ui.theme.pressable
import com.primebox.app.pro.ui.theme.rememberLiquidPressState
import com.primebox.app.pro.ui.theme.tabularNumbers
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch

private enum class SupporterFilterTab(val label: String) {
    ALL("All"),
    MEMBERS("Members"),
    SUPPORTERS("Supporters"),
}

private data class SupporterCardTheme(
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val borderColor: Color,
    val borderWidth: Dp,
    val chipFill: Color,
    val chipBorder: Color,
    val chipInk: Color,
    val chipSymbol: String,
    val ringColors: List<Color>,
    val quoteStripe: Color,
    val crestIcon: ImageVector?,
    val avatarSize: Dp,
)

private val AuroraRose = Color(0xFFFF6B9D)
private val AuroraViolet = Color(0xFFB388FF)
private val AuroraCyan = Color(0xFF46D2FF)
private val AuroraMint = Color(0xFF5CE1C0)
private val AuroraCardShape = RoundedCornerShape(18.dp)
private val HeroAuroraShape = RoundedCornerShape(20.dp)
private val QuoteBubbleShape = RoundedCornerShape(11.dp)

private val MonogramPalettes: List<Pair<Color, Color>> = listOf(
    Color(0xFFFFB84D) to Color(0xFFFF5E7E),
    Color(0xFF8E54E9) to Color(0xFFFF6B9D),
    Color(0xFF00B4DB) to Color(0xFF4776E6),
    Color(0xFF11998E) to Color(0xFF38EF7D),
    Color(0xFFFF758C) to Color(0xFFFF7EB3),
    Color(0xFF46D2FF) to Color(0xFFB388FF),
)

@Composable
fun SupportersWallScreen(
    onBack: () -> Unit,
    onOpenGiftBox: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val syncManager = remember(context) { SupabaseSyncManager.getInstance(context) }
    val giftManager = remember(context) { GiftManager.getInstance(context) }
    val reduceMotion = LocalReduceMotion.current
    val isAmoled = LocalAmoledMode.current
    val isLiquidGlass = LocalGlassStyle.current == GlassStyle.LIQUID
    val lightState = LocalLiquidLightState.current

    val session by syncManager.sessionFlow.collectAsState()
    val wall by giftManager.supportersWall.collectAsState()
    var isLoading by remember { mutableStateOf(wall == null) }
    var isRefreshing by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var activeFilter by remember { mutableStateOf(SupporterFilterTab.ALL) }
    var showSupportChooser by remember { mutableStateOf(false) }

    fun loadWall(isManual: Boolean) {
        coroutineScope.launch {
            if (isManual) isRefreshing = true else if (wall == null) isLoading = true
            loadError = null
            val res = giftManager.refreshSupportersWall(syncManager.giftClient)
            isLoading = false
            isRefreshing = false
            res.exceptionOrNull()?.let {
                if (wall == null) {
                    loadError = "Unable to load the supporters wall right now."
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        loadWall(isManual = false)
    }

    val members = remember(wall) { wall?.members.orEmpty() }
    val donators = remember(wall) { wall?.donators.orEmpty() }
    val membersCount = wall?.membersCount ?: members.size
    val supportersCount = wall?.donatorsCount ?: donators.size
    val totalCount = members.size + donators.size

    val cardBaseFill = if (isAmoled) Color(0xFF0A0B10) else Color(0xFF10131C)

    SettingsScaffold(
        title = "Supporters",
        onBack = onBack,
        modifier = modifier,
    ) { _ ->
        // 1. Aurora Hero Honor Card (Gold + Violet soft corner glows over obsidian glass)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(HeroAuroraShape)
                .background(cardBaseFill)
                .drawWithCache {
                    val goldBrush = Brush.radialGradient(
                        colors = listOf(GoldAccent.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(size.width * 0.90f, size.height * 0.12f),
                        radius = size.width * 0.65f,
                    )
                    val violetBrush = Brush.radialGradient(
                        colors = listOf(AuroraViolet.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(size.width * 0.10f, size.height * 0.92f),
                        radius = size.width * 0.60f,
                    )
                    onDrawBehind {
                        drawRect(brush = goldBrush)
                        drawRect(brush = violetBrush)
                    }
                }
                .border(0.65.dp, GoldAccent.copy(alpha = 0.30f), HeroAuroraShape)
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Independent, ad-free, and powered directly by our community.",
                    style = AppGlassTypography.body.copy(
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                        color = Color.White.copy(alpha = 0.86f),
                    ),
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(SettingsTokens.HairlineWidth, Color.White.copy(alpha = 0.14f), CircleShape)
                        .adaptiveGlassPressable(
                            liquidSwellScale = 1.08f,
                            frostedScaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            role = Role.Button,
                            onClickLabel = "Refresh supporters wall",
                            onClick = { if (!isRefreshing) loadWall(isManual = true) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            color = GoldAccent,
                            strokeWidth = 1.75.dp,
                            modifier = Modifier.size(15.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh",
                            tint = SettingsTokens.TextWhite72,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Vibrant Tier Stat Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AuroraStatPill(
                    icon = Icons.Outlined.StarOutline,
                    label = "$membersCount ${if (membersCount == 1) "Member" else "Members"}",
                    fill = GoldAccent.copy(alpha = 0.14f),
                    border = GoldAccent.copy(alpha = 0.40f),
                    ink = Color(0xFFFFD58A),
                )
                AuroraStatPill(
                    icon = Icons.Outlined.FavoriteBorder,
                    label = "$supportersCount ${if (supportersCount == 1) "Supporter" else "Supporters"}",
                    fill = AuroraCyan.copy(alpha = 0.12f),
                    border = AuroraCyan.copy(alpha = 0.34f),
                    ink = Color(0xFF9BE6FF),
                )
            }

            // Primary Support + Gift Box Actions
            if (CoreBuildConfig.IS_SIDELOAD_BUILD || onOpenGiftBox != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (CoreBuildConfig.IS_SIDELOAD_BUILD) {
                        Box(
                            modifier = Modifier
                                .weight(1.15f)
                                .height(44.dp)
                                .adaptiveGlassPressable(
                                    liquidSwellScale = 1.03f,
                                    frostedScaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                    role = Role.Button,
                                    onClickLabel = "Support PrimeBox Pro",
                                    onClick = { showSupportChooser = true },
                                )
                                .clip(ShapeFull)
                                .background(if (isLiquidGlass) Color.White.copy(alpha = 0.96f) else Color.White)
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Coffee,
                                    contentDescription = null,
                                    tint = EuthopiarColors.TextDark,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "Support",
                                    style = AppGlassTypography.primaryButton.copy(fontSize = 13.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(
                                    imageVector = Icons.Outlined.OpenInNew,
                                    contentDescription = null,
                                    tint = EuthopiarColors.TextDark.copy(alpha = 0.70f),
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }
                    }

                    if (onOpenGiftBox != null) {
                        val giftPressState = rememberLiquidPressState()
                        val giftPressProgress = animateLiquidPressProgress(
                            isPressed = giftPressState.isPressed,
                            enabled = isLiquidGlass,
                        )
                        Box(
                            modifier = Modifier
                                .then(if (CoreBuildConfig.IS_SIDELOAD_BUILD) Modifier.weight(0.95f) else Modifier.fillMaxWidth())
                                .height(44.dp)
                                .adaptiveGlassPressable(
                                    pressState = giftPressState,
                                    liquidSwellScale = 1.03f,
                                    frostedScaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                    role = Role.Button,
                                    onClickLabel = "Open Gift Box",
                                    onClick = onOpenGiftBox,
                                )
                                .clip(ShapeFull)
                                .background(
                                    if (isLiquidGlass) Color.White.copy(alpha = 0.09f)
                                    else Color.White.copy(alpha = 0.07f),
                                )
                                .then(
                                    if (isLiquidGlass) {
                                        Modifier.liquidGlassButtonEdgeOverlay(
                                            shape = ShapeFull,
                                            isAmoled = isAmoled,
                                            pressProgress = giftPressProgress,
                                            touchNormalized = giftPressState.touchNormalized,
                                            lightState = lightState,
                                        )
                                    } else {
                                        Modifier.border(
                                            EuthopiarGlassTokens.HairlineWidth,
                                            EuthopiarGlassTokens.HairlineBorder,
                                            ShapeFull,
                                        )
                                    },
                                )
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CardGiftcard,
                                    contentDescription = null,
                                    tint = GoldAccent,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "Gift Box",
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.sp,
                                        color = Color.White,
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Crisp Monochrome Segmented Filter Bar
        Spacer(modifier = Modifier.height(18.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ShapeFull)
                .background(EuthopiarColors.SurfaceSubtle)
                .border(SettingsTokens.HairlineWidth, SettingsTokens.HairlineDivider, ShapeFull)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            SupporterFilterTab.entries.forEach { tab ->
                val count = when (tab) {
                    SupporterFilterTab.ALL -> totalCount
                    SupporterFilterTab.MEMBERS -> members.size
                    SupporterFilterTab.SUPPORTERS -> donators.size
                }
                val selected = activeFilter == tab
                val pillBg by animateColorAsState(
                    targetValue = if (selected) Color.White else Color.Transparent,
                    animationSpec = if (reduceMotion) snap() else tween(Motion.DurationMicro, easing = Motion.EaseOutQuint),
                    label = "supporterTabBg_${tab.name}",
                )
                val pillInk by animateColorAsState(
                    targetValue = if (selected) EuthopiarColors.TextDark else SettingsTokens.TextWhite72,
                    animationSpec = if (reduceMotion) snap() else tween(Motion.DurationMicro, easing = Motion.EaseOutQuint),
                    label = "supporterTabInk_${tab.name}",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(ShapeFull)
                        .background(pillBg)
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            role = Role.Tab,
                            onClick = {
                                if (!selected) {
                                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                                    activeFilter = tab
                                }
                            },
                        )
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (totalCount > 0) "${tab.label} · $count" else tab.label,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 12.sp,
                            color = pillInk,
                        ).tabularNumbers(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // 3. Aurora Honor Cards Body
        when {
            isLoading -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(
                        color = GoldAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Loading verified supporters...",
                        style = AppGlassTypography.caption.copy(color = SettingsTokens.TextWhite54),
                    )
                }
            }

            loadError != null && totalCount == 0 -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.Start,
                ) {
                    Text(
                        text = loadError.orEmpty(),
                        style = AppGlassTypography.body.copy(color = SettingsTokens.TextWhite72),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .adaptiveGlassPressable(
                                liquidSwellScale = 1.03f,
                                frostedScaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                role = Role.Button,
                                onClick = { loadWall(isManual = true) },
                            )
                            .clip(ShapeFull)
                            .background(Color.White)
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Try again",
                            style = AppGlassTypography.primaryButton.copy(fontSize = 13.sp),
                        )
                    }
                }
            }

            totalCount == 0 -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp)
                        .clip(ShapeCard)
                        .background(cardBaseFill)
                        .drawWithCache {
                            val glow = Brush.radialGradient(
                                colors = listOf(GoldAccent.copy(alpha = 0.14f), Color.Transparent),
                                center = Offset(size.width * 0.15f, 0f),
                                radius = size.width * 0.70f,
                            )
                            onDrawBehind { drawRect(brush = glow) }
                        }
                        .border(SettingsTokens.HairlineWidth, GoldAccent.copy(alpha = 0.28f), ShapeCard)
                        .padding(20.dp),
                ) {
                    Text(
                        text = "The honor roll is open",
                        style = AppTypography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        ),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Verified Buy Me a Coffee and Razorpay members and one-time supporters appear here automatically with their tier badge. Email addresses are never displayed.",
                        style = AppGlassTypography.body.copy(
                            fontSize = 13.sp,
                            color = SettingsTokens.TextWhite72,
                        ),
                    )
                }
            }

            else -> {
                if (activeFilter != SupporterFilterTab.SUPPORTERS && members.isNotEmpty()) {
                    OpenSettingsSectionHeader(title = "Monthly members (${members.size})")
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        members.forEach { supporter ->
                            AuroraSupporterCard(
                                supporter = supporter,
                                baseFill = cardBaseFill,
                            )
                        }
                    }
                }

                if (activeFilter != SupporterFilterTab.MEMBERS && donators.isNotEmpty()) {
                    OpenSettingsSectionHeader(title = "Community supporters (${donators.size})")
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        donators.forEach { supporter ->
                            AuroraSupporterCard(
                                supporter = supporter,
                                baseFill = cardBaseFill,
                            )
                        }
                    }
                }

                val filteredEmpty = (activeFilter == SupporterFilterTab.MEMBERS && members.isEmpty()) ||
                    (activeFilter == SupporterFilterTab.SUPPORTERS && donators.isEmpty())
                if (filteredEmpty) {
                    Text(
                        text = if (activeFilter == SupporterFilterTab.MEMBERS) {
                            "No active monthly members listed yet."
                        } else {
                            "No one-time supporters listed yet."
                        },
                        style = AppGlassTypography.body.copy(
                            fontSize = 13.sp,
                            color = SettingsTokens.TextWhite54,
                        ),
                        modifier = Modifier.padding(vertical = 28.dp),
                    )
                }
            }
        }

        // Quiet privacy footer
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = "Names, avatars, and public notes come from verified supporter contributions. Emails remain strictly private.",
            style = AppGlassTypography.caption.copy(
                fontSize = 11.sp,
                color = SettingsTokens.TextWhite42,
            ),
        )
    }

    if (showSupportChooser) {
        SupportProviderChooserDialog(
            userEmail = session?.email,
            onDismiss = { showSupportChooser = false },
        )
    }
}

@Composable
private fun AuroraStatPill(
    icon: ImageVector,
    label: String,
    fill: Color,
    border: Color,
    ink: Color,
) {
    Row(
        modifier = Modifier
            .clip(ShapeFull)
            .background(fill)
            .border(0.5.dp, border, ShapeFull)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = label,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp,
                color = ink,
            ).tabularNumbers(),
            maxLines = 1,
        )
    }
}

@Composable
private fun AuroraSupporterCard(
    supporter: BmacSupporterEntry,
    baseFill: Color,
) {
    val theme = remember(supporter.supporterKind, supporter.tierLabel, supporter.badgeKey, supporter.isFeatured, supporter.accentHex) {
        resolveSupporterTheme(supporter)
    }
    val dateText = remember(supporter.supportedAtMs) { formatSupporterDate(supporter.supportedAtMs) }
    val providerTag = remember(supporter.provider) { formatProviderChip(supporter.provider) }
    val displayTier = remember(supporter.tierLabel, supporter.isMembership) {
        supporter.tierLabel.trim().ifEmpty { if (supporter.isMembership) "Monthly Member" else "Supporter" }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AuroraCardShape)
            .background(baseFill)
            .drawWithCache {
                val topLeftGlow = Brush.radialGradient(
                    colors = listOf(theme.primaryGlow, Color.Transparent),
                    center = Offset(0f, 0f),
                    radius = size.width * 0.62f,
                )
                val bottomRightGlow = Brush.radialGradient(
                    colors = listOf(theme.secondaryGlow, Color.Transparent),
                    center = Offset(size.width, size.height),
                    radius = size.width * 0.56f,
                )
                onDrawBehind {
                    drawRect(brush = topLeftGlow)
                    drawRect(brush = bottomRightGlow)
                }
            }
            .border(theme.borderWidth, theme.borderColor, AuroraCardShape)
            .padding(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SupporterAvatarMedallion(
                displayName = supporter.displayName,
                avatarUrl = supporter.avatarUrl,
                ringColors = theme.ringColors,
                crestIcon = theme.crestIcon,
                crestBorderColor = theme.chipBorder,
                crestTint = theme.chipInk,
                size = theme.avatarSize,
                gapColor = baseFill,
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = supporter.displayName,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color.White,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (dateText != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = dateText,
                            style = AppGlassTypography.caption.copy(
                                fontSize = 11.sp,
                                color = SettingsTokens.TextWhite42,
                            ).tabularNumbers(),
                            maxLines = 1,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(5.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(ShapeFull)
                            .background(theme.chipFill)
                            .border(0.5.dp, theme.chipBorder, ShapeFull)
                            .padding(horizontal = 8.dp, vertical = 2.5.dp),
                    ) {
                        Text(
                            text = "${theme.chipSymbol} $displayTier",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp,
                                color = theme.chipInk,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (providerTag != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .border(0.5.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = providerTag,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 9.5.sp,
                                    letterSpacing = 0.4.sp,
                                    color = SettingsTokens.TextWhite54,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        val cleanNote = supporter.publicNote?.trim().orEmpty()
        if (cleanNote.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(QuoteBubbleShape)
                    .background(Color.Black.copy(alpha = 0.32f))
                    .drawWithCache {
                        val stripeW = 2.5.dp.toPx()
                        val stripeColor = theme.quoteStripe
                        onDrawBehind {
                            drawRoundRect(
                                color = stripeColor,
                                topLeft = Offset.Zero,
                                size = Size(stripeW, size.height),
                                cornerRadius = CornerRadius(stripeW, stripeW),
                            )
                        }
                    }
                    .padding(start = 12.dp, end = 11.dp, top = 8.dp, bottom = 8.dp),
            ) {
                Text(
                    text = "\"$cleanNote\"",
                    style = AppGlassTypography.body.copy(
                        fontSize = 12.5.sp,
                        lineHeight = 17.5.sp,
                        color = Color.White.copy(alpha = 0.86f),
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SupporterAvatarMedallion(
    displayName: String,
    avatarUrl: String?,
    ringColors: List<Color>,
    crestIcon: ImageVector?,
    crestBorderColor: Color,
    crestTint: Color,
    size: Dp,
    gapColor: Color,
) {
    val context = LocalContext.current
    val initials = remember(displayName) { computeMonogram(displayName) }
    val monogramGrad = remember(displayName) {
        val idx = abs(displayName.lowercase(Locale.US).hashCode()) % MonogramPalettes.size
        MonogramPalettes[idx]
    }
    val validUrl = remember(avatarUrl) {
        avatarUrl?.trim()?.takeIf { it.startsWith(com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQ="), ignoreCase = true) }
    }
    var photoFailed by remember(validUrl) { mutableStateOf(false) }

    Box(modifier = Modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Brush.linearGradient(ringColors))
                .padding(2.dp)
                .clip(CircleShape)
                .background(gapColor)
                .padding(1.5.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(monogramGrad.first, monogramGrad.second))),
            contentAlignment = Alignment.Center,
        ) {
            if (validUrl != null && !photoFailed) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(validUrl)
                        .size(160)
                        .crossfade(true)
                        .build(),
                    contentDescription = "$displayName avatar",
                    contentScale = ContentScale.Crop,
                    onError = { photoFailed = true },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = initials,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (size >= 44.dp) 14.sp else 13.sp,
                        letterSpacing = 0.4.sp,
                        color = Color.White,
                    ),
                    maxLines = 1,
                )
            }
        }

        if (crestIcon != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(17.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF12131B))
                    .border(0.85.dp, crestBorderColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = crestIcon,
                    contentDescription = null,
                    tint = crestTint,
                    modifier = Modifier.size(10.5.dp),
                )
            }
        }
    }
}

private fun resolveSupporterTheme(supporter: BmacSupporterEntry): SupporterCardTheme {
    val tierLower = supporter.tierLabel.lowercase(Locale.US)
    val badgeLower = supporter.badgeKey.orEmpty().lowercase(Locale.US)

    // 1. Monthly Member — Gold & Rose Aurora
    if (supporter.isMembership || badgeLower == "bmac_member") {
        return SupporterCardTheme(
            primaryGlow = GoldAccent.copy(alpha = 0.20f),
            secondaryGlow = AuroraRose.copy(alpha = 0.13f),
            borderColor = GoldAccent.copy(alpha = 0.40f),
            borderWidth = 0.75.dp,
            chipFill = GoldAccent.copy(alpha = 0.16f),
            chipBorder = GoldAccent.copy(alpha = 0.46f),
            chipInk = Color(0xFFFFD07A),
            chipSymbol = "✦",
            ringColors = listOf(Color(0xFFFFE29F), GoldAccent, AuroraRose),
            quoteStripe = GoldAccent.copy(alpha = 0.72f),
            crestIcon = Icons.Outlined.WorkspacePremium,
            avatarSize = 46.dp,
        )
    }

    // 2. Tier 3 Legend / Featured — Violet & Gold Aurora
    if (supporter.isFeatured || badgeLower == "supporter_tier3" || tierLower.contains("tier 3") || tierLower.contains("legend") || tierLower.contains("full vault")) {
        return SupporterCardTheme(
            primaryGlow = AuroraViolet.copy(alpha = 0.20f),
            secondaryGlow = GoldAccent.copy(alpha = 0.13f),
            borderColor = AuroraViolet.copy(alpha = 0.38f),
            borderWidth = 0.75.dp,
            chipFill = AuroraViolet.copy(alpha = 0.16f),
            chipBorder = AuroraViolet.copy(alpha = 0.46f),
            chipInk = Color(0xFFD4BFFF),
            chipSymbol = "★",
            ringColors = listOf(AuroraCyan, AuroraViolet, GoldAccent),
            quoteStripe = AuroraViolet.copy(alpha = 0.78f),
            crestIcon = Icons.Outlined.AutoAwesome,
            avatarSize = 44.dp,
        )
    }

    // 3. Tier 2 Curator — Electric Cyan Aurora
    if (tierLower.contains("tier 2") || tierLower.contains("curator")) {
        return SupporterCardTheme(
            primaryGlow = AuroraCyan.copy(alpha = 0.16f),
            secondaryGlow = AuroraViolet.copy(alpha = 0.10f),
            borderColor = AuroraCyan.copy(alpha = 0.30f),
            borderWidth = 0.6.dp,
            chipFill = AuroraCyan.copy(alpha = 0.14f),
            chipBorder = AuroraCyan.copy(alpha = 0.38f),
            chipInk = Color(0xFF9CE7FF),
            chipSymbol = "◆",
            ringColors = listOf(AuroraCyan, AuroraViolet),
            quoteStripe = AuroraCyan.copy(alpha = 0.70f),
            crestIcon = null,
            avatarSize = 40.dp,
        )
    }

    // 4. Tier 1 / Community Supporter — Fresh Mint & Cyan Aurora
    return SupporterCardTheme(
        primaryGlow = AuroraMint.copy(alpha = 0.15f),
        secondaryGlow = AuroraCyan.copy(alpha = 0.09f),
        borderColor = AuroraMint.copy(alpha = 0.26f),
        borderWidth = 0.6.dp,
        chipFill = AuroraMint.copy(alpha = 0.14f),
        chipBorder = AuroraMint.copy(alpha = 0.36f),
        chipInk = Color(0xFF96F5DC),
        chipSymbol = "●",
        ringColors = listOf(AuroraMint, AuroraCyan),
        quoteStripe = AuroraMint.copy(alpha = 0.68f),
        crestIcon = null,
        avatarSize = 40.dp,
    )
}

private fun computeMonogram(displayName: String): String {
    val clean = displayName.trim()
    if (clean.isEmpty()) return "EU"
    val tokens = clean.split(Regex("[\\s_\\-.]+")).filter { it.isNotEmpty() }
    return when {
        tokens.size >= 2 -> "${tokens[0].first().uppercaseChar()}${tokens[1].first().uppercaseChar()}"
        clean.length >= 2 -> clean.substring(0, 2).uppercase(Locale.US)
        else -> clean.uppercase(Locale.US)
    }
}

private fun formatProviderChip(provider: String?): String? = when (provider?.trim()?.lowercase(Locale.US)) {
    "bmac" -> "BMAC"
    "razorpay" -> "UPI"
    "kofi" -> "KO-FI"
    "patreon" -> "PATREON"
    else -> null
}

private fun formatSupporterDate(supportedAtMs: Long): String? {
    if (supportedAtMs <= 0L) return null
    return SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(supportedAtMs))
}
