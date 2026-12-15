package com.primebox.app.pro.ui.gifts

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primebox.app.pro.core.BuildConfig as CoreBuildConfig
import com.primebox.app.pro.core.gifts.BmacSupporterEntry
import com.primebox.app.pro.data.common.DonationConfig
import com.primebox.app.pro.data.gifts.GiftManager
import com.primebox.app.pro.data.preferences.GlassStyle
import com.primebox.app.pro.data.sync.supabase.SupabaseSyncManager
import com.primebox.app.pro.ui.settings.components.OpenSettingsSectionHeader
import com.primebox.app.pro.ui.settings.components.SettingsScaffold
import com.primebox.app.pro.ui.settings.components.SettingsTokens
import com.primebox.app.pro.ui.theme.AppFontFamily
import com.primebox.app.pro.ui.theme.AppGlassTypography
import com.primebox.app.pro.ui.theme.AppTypography
import com.primebox.app.pro.ui.theme.Dimens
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
import com.primebox.app.pro.ui.theme.ShapeM
import com.primebox.app.pro.ui.theme.adaptiveGlassPressable
import com.primebox.app.pro.ui.theme.animateLiquidPressProgress
import com.primebox.app.pro.ui.theme.liquidGlassButtonEdgeOverlay
import com.primebox.app.pro.ui.theme.pressable
import com.primebox.app.pro.ui.theme.rememberLiquidPressState
import com.primebox.app.pro.ui.theme.tabularNumbers
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

private enum class SupporterFilterTab(val label: String) {
    ALL("All"),
    MEMBERS("Members"),
    SUPPORTERS("Supporters"),
}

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

    val wall by giftManager.supportersWall.collectAsState()
    var isLoading by remember { mutableStateOf(wall == null) }
    var isRefreshing by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var activeFilter by remember { mutableStateOf(SupporterFilterTab.ALL) }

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

    fun openSupportLink() {
        val opened = runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(DonationConfig.BUY_ME_A_COFFEE_URL)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.isSuccess
        if (!opened) {
            runCatching {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Buy Me a Coffee", DonationConfig.BUY_ME_A_COFFEE_URL))
                Toast.makeText(context, "Support link copied to clipboard", Toast.LENGTH_SHORT).show()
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

    SettingsScaffold(
        title = "Supporters",
        onBack = onBack,
        modifier = modifier,
    ) { _ ->
        // 1. Quiet Editorial Opening + Inline Honor Ledger
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Independent, ad-free, and kept running directly by the community.",
                style = AppGlassTypography.body.copy(
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = SettingsTokens.TextWhite72,
                ),
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Inline typographic honor summary + subtle refresh trigger
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(GoldAccent),
                    )
                    Text(
                        text = buildString {
                            append("$membersCount ")
                            append(if (membersCount == 1) "member" else "members")
                            append("  ·  ")
                            append("$supportersCount ")
                            append(if (supportersCount == 1) "supporter" else "supporters")
                        },
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = SettingsTokens.TextWhite96,
                        ).tabularNumbers(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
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
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh",
                            tint = SettingsTokens.TextWhite72,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Warm subtle gold accent divider
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SettingsTokens.HairlineWidth)
                    .background(
                        Brush.horizontalGradient(
                            0.0f to GoldAccent.copy(alpha = 0.45f),
                            0.45f to SettingsTokens.HairlineDivider,
                            1.0f to Color.Transparent,
                        ),
                    ),
            )

            // Action row (Support + Gift Box)
            if (CoreBuildConfig.IS_SIDELOAD_BUILD || onOpenGiftBox != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (CoreBuildConfig.IS_SIDELOAD_BUILD) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .adaptiveGlassPressable(
                                    liquidSwellScale = 1.03f,
                                    frostedScaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                    role = Role.Button,
                                    onClickLabel = "Support on Buy Me a Coffee",
                                    onClick = ::openSupportLink,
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
                                    text = "Buy Me a Coffee",
                                    style = AppGlassTypography.primaryButton.copy(fontSize = 13.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(
                                    imageVector = Icons.Outlined.OpenInNew,
                                    contentDescription = null,
                                    tint = EuthopiarColors.TextDark.copy(alpha = 0.72f),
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
                                .then(if (CoreBuildConfig.IS_SIDELOAD_BUILD) Modifier.weight(0.82f) else Modifier.fillMaxWidth())
                                .height(46.dp)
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
                                    else EuthopiarColors.SurfaceSubtle,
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

        // 2. Clean Monochrome Segmented Filter Bar
        Spacer(modifier = Modifier.height(20.dp))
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

        // 3. Honor Roll Body (Loading / Error / Empty / Members & Supporters)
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
                        .padding(top = 24.dp)
                        .clip(ShapeCard)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    GoldAccent.copy(alpha = 0.06f),
                                    EuthopiarColors.SurfaceSubtle,
                                ),
                            ),
                        )
                        .border(SettingsTokens.HairlineWidth, GoldAccent.copy(alpha = 0.24f), ShapeCard)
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
                        text = "Verified Buy Me a Coffee members and one-time supporters appear here automatically with their tier badge. Email addresses are never displayed.",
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
                    Spacer(modifier = Modifier.height(4.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        members.forEach { supporter ->
                            PatronSpotlightCard(supporter = supporter)
                        }
                    }
                }

                if (activeFilter != SupporterFilterTab.MEMBERS && donators.isNotEmpty()) {
                    OpenSettingsSectionHeader(title = "Community supporters (${donators.size})")
                    Column(modifier = Modifier.fillMaxWidth()) {
                        donators.forEach { supporter ->
                            SupporterLedgerRow(supporter = supporter)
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
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Names and public notes come directly from Buy Me a Coffee. Emails remain strictly private.",
            style = AppGlassTypography.caption.copy(
                fontSize = 11.sp,
                color = SettingsTokens.TextWhite42,
            ),
        )
    }
}

@Composable
private fun PatronSpotlightCard(
    supporter: BmacSupporterEntry,
) {
    val accent = remember(supporter.accentHex) { parseSupporterAccent(supporter.accentHex, defaultColor = GoldAccent) }
    val initial = remember(supporter.displayName) {
        supporter.displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "E"
    }
    val dateText = remember(supporter.supportedAtMs) { formatSupporterDate(supporter.supportedAtMs) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeM)
            .background(
                Brush.horizontalGradient(
                    0.0f to accent.copy(alpha = 0.08f),
                    0.55f to EuthopiarColors.SurfaceSubtle,
                    1.0f to EuthopiarColors.SurfaceSubtle,
                ),
            )
            .border(0.75.dp, accent.copy(alpha = 0.34f), ShapeM)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.12f))
                .border(1.dp, accent.copy(alpha = 0.62f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = Color.White,
                ),
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = supporter.displayName,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = Color.White,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Box(
                        modifier = Modifier
                            .clip(ShapeFull)
                            .background(accent.copy(alpha = 0.14f))
                            .border(SettingsTokens.HairlineWidth, accent.copy(alpha = 0.42f), ShapeFull)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = supporter.tierLabel,
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 10.sp,
                                color = accent,
                            ),
                            maxLines = 1,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Icon(
                    imageVector = Icons.Outlined.WorkspacePremium,
                    contentDescription = "Monthly Member",
                    tint = accent.copy(alpha = 0.88f),
                    modifier = Modifier.size(16.dp),
                )
            }

            if (!supporter.publicNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "\"${supporter.publicNote.orEmpty().trim()}\"",
                    style = AppGlassTypography.body.copy(
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = SettingsTokens.TextWhite72,
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (dateText != null) {
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "Member since $dateText",
                    style = AppGlassTypography.caption.copy(
                        fontSize = 11.sp,
                        color = SettingsTokens.TextWhite42,
                    ).tabularNumbers(),
                )
            }
        }
    }
}

@Composable
private fun SupporterLedgerRow(
    supporter: BmacSupporterEntry,
) {
    val accent = remember(supporter.accentHex, supporter.isFeatured) {
        parseSupporterAccent(
            supporter.accentHex,
            defaultColor = if (supporter.isFeatured) GoldAccent else Color.White,
        )
    }
    val initial = remember(supporter.displayName) {
        supporter.displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "E"
    }
    val dateText = remember(supporter.supportedAtMs) { formatSupporterDate(supporter.supportedAtMs) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                drawLine(
                    color = SettingsTokens.HairlineDivider,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = SettingsTokens.HairlineWidth.toPx(),
                )
            }
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(
                    if (supporter.isFeatured) accent.copy(alpha = 0.12f)
                    else EuthopiarColors.SurfaceSubtle,
                )
                .border(
                    width = if (supporter.isFeatured) 0.85.dp else SettingsTokens.HairlineWidth,
                    color = if (supporter.isFeatured) accent.copy(alpha = 0.48f) else SettingsTokens.HairlineBorder,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = Color.White,
                ),
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = supporter.displayName,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = SettingsTokens.TextWhite96,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (supporter.isFeatured) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = "Featured Supporter",
                            tint = GoldAccent.copy(alpha = 0.85f),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }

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

            if (supporter.tierLabel.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = supporter.tierLabel,
                    style = AppGlassTypography.caption.copy(
                        fontSize = 11.sp,
                        color = if (supporter.isFeatured) GoldAccent.copy(alpha = 0.86f) else SettingsTokens.TextWhite54,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (!supporter.publicNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "\"${supporter.publicNote.orEmpty().trim()}\"",
                    style = AppGlassTypography.caption.copy(
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = SettingsTokens.TextWhite72,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun formatSupporterDate(supportedAtMs: Long): String? {
    if (supportedAtMs <= 0L) return null
    return SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(supportedAtMs))
}

private fun parseSupporterAccent(hex: String?, defaultColor: Color = GoldAccent): Color {
    val clean = hex?.trim().orEmpty()
    if (clean.isEmpty()) return defaultColor
    return runCatching {
        Color(android.graphics.Color.parseColor(clean))
    }.getOrDefault(defaultColor)
}
