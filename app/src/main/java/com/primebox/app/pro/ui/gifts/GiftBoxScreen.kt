package com.primebox.app.pro.ui.gifts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapHoriz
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.primebox.app.pro.R
import com.primebox.app.pro.core.BuildConfig as CoreBuildConfig
import com.primebox.app.pro.core.gifts.CosmeticSanitizer
import com.primebox.app.pro.core.gifts.CosmeticSlot
import com.primebox.app.pro.core.gifts.EntitlementSnapshot
import com.primebox.app.pro.core.gifts.GiftApiException
import com.primebox.app.pro.core.gifts.GiftEntitlement
import com.primebox.app.pro.core.gifts.GiftGrantRecord
import com.primebox.app.pro.core.gifts.GiftStatus
import com.primebox.app.pro.core.gifts.UnlockedCosmeticItem
import com.primebox.app.pro.data.gifts.GiftManager
import com.primebox.app.pro.data.gifts.GiftRedeemOutcome
import com.primebox.app.pro.data.gifts.LocalEntitlements
import com.primebox.app.pro.data.gifts.PixelArtCatalog
import com.primebox.app.pro.data.preferences.GlassStyle
import com.primebox.app.pro.data.profile.ProfileManager
import com.primebox.app.pro.data.profile.ProfileRepository
import com.primebox.app.pro.data.sync.supabase.SupabaseSyncManager
import com.primebox.app.pro.ui.components.EuthopiarGlassDialog
import com.primebox.app.pro.ui.components.IsolateSeparateWindowOverlayLocals
import com.primebox.app.pro.ui.profile.AvatarWithThinRing
import com.primebox.app.pro.ui.profile.GiftedAvatarThumbnail
import com.primebox.app.pro.ui.profile.HairlineDivider
import com.primebox.app.pro.ui.settings.components.OpenSettingsSectionHeader
import com.primebox.app.pro.ui.settings.components.SettingsScaffold
import com.primebox.app.pro.ui.settings.components.SettingsTokens
import com.primebox.app.pro.ui.settings.components.settingsGlass
import com.primebox.app.pro.ui.theme.AppFontFamily
import com.primebox.app.pro.ui.theme.AppGlassTypography
import com.primebox.app.pro.ui.theme.ApplyWindowBlurEffect
import com.primebox.app.pro.ui.theme.Dimens
import com.primebox.app.pro.ui.theme.EuthopiarColors
import com.primebox.app.pro.ui.theme.EuthopiarGlassTokens
import com.primebox.app.pro.ui.theme.EuthopiarLiquidGlassTokens
import com.primebox.app.pro.ui.theme.EuthopiarMotionTokens
import com.primebox.app.pro.ui.theme.GoldAccent
import com.primebox.app.pro.ui.theme.LocalAmoledMode
import com.primebox.app.pro.ui.theme.LocalGlassStyle
import com.primebox.app.pro.ui.theme.ShapeCard
import com.primebox.app.pro.ui.theme.ShapeDialog
import com.primebox.app.pro.ui.theme.ShapeFull
import com.primebox.app.pro.ui.theme.ShapeL
import com.primebox.app.pro.ui.theme.ShapeM
import com.primebox.app.pro.ui.theme.adaptiveGlassPressable
import com.primebox.app.pro.ui.theme.euthopiarGlassCard
import com.primebox.app.pro.ui.theme.glassElevationShadow
import com.primebox.app.pro.ui.theme.pressable
import com.primebox.app.pro.ui.theme.tabularNumbers
import com.primebox.app.pro.ui.util.findActivity
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GiftBoxScreen(
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit = {},
    onOpenSupportersWall: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val coroutineScope = rememberCoroutineScope()
    val syncManager = remember(context) { SupabaseSyncManager.getInstance(context) }
    val giftManager = remember(context) { GiftManager.getInstance(context) }
    val profileManager = remember(context) { ProfileManager.getInstance(context) }

    val session by syncManager.sessionFlow.collectAsState()
    val entitlements = LocalEntitlements.current
    val grants by giftManager.grants.collectAsState()
    val pendingCode by giftManager.pendingGiftCode.collectAsState()
    val isSyncing by giftManager.isSyncing.collectAsState()
    val clockTampered by giftManager.clockTamperDetected.collectAsState()
    val supportersWall by giftManager.supportersWall.collectAsState()
    val activeProfile by profileManager.activeProfile.collectAsState()
    val profiles by ProfileRepository.profiles.collectAsState()

    var codeInput by remember { mutableStateOf("") }
    var codeStatusMessage by remember { mutableStateOf<String?>(null) }
    var codeIsError by remember { mutableStateOf(false) }
    var isRedeeming by remember { mutableStateOf(false) }
    var redeemCodeExpanded by remember { mutableStateOf(false) }
    var hadPendingCode by remember { mutableStateOf(!pendingCode.isNullOrBlank()) }

    var bmacEmailInput by remember { mutableStateOf("") }
    var bmacIdInput by remember { mutableStateOf("") }
    var bmacStatusMessage by remember { mutableStateOf<String?>(null) }
    var bmacIsError by remember { mutableStateOf(false) }
    var isClaimingBmac by remember { mutableStateOf(false) }

    var equipDialogGrant by remember { mutableStateOf<GiftGrantRecord?>(null) }
    var choicePickerGrant by remember { mutableStateOf<GiftGrantRecord?>(null) }
    var quickEquipCosmetic by remember { mutableStateOf<UnlockedCosmeticItem?>(null) }
    var showBmacClaimDialog by remember { mutableStateOf(false) }
    var showSupportChooser by remember { mutableStateOf(false) }
    var pendingTransferConfirm by remember { mutableStateOf<Pair<String, String>?>(null) }
    var unwrappingGrantId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (CoreBuildConfig.IS_SIDELOAD_BUILD && supportersWall == null) {
            giftManager.refreshSupportersWall(syncManager.giftClient)
        }
    }

    LaunchedEffect(pendingCode) {
        val saved = pendingCode
        if (!saved.isNullOrBlank()) {
            hadPendingCode = true
            if (codeInput.isBlank()) {
                codeInput = saved
            }
            redeemCodeExpanded = true
        } else if (hadPendingCode) {
            hadPendingCode = false
            codeInput = ""
        }
    }

    LaunchedEffect(session?.userId) {
        val uid = session?.userId
        if (!uid.isNullOrBlank()) {
            giftManager.syncWithServer(syncManager.giftClient, uid, forceRefresh = false)
        }
    }

    fun startGoogleSignIn() {
        val hostActivity = activity
        if (hostActivity != null) {
            coroutineScope.launch {
                val signRes = syncManager.signInWithGoogle(hostActivity)
                if (signRes.isFailure) {
                    onShowMessage(signRes.exceptionOrNull()?.message ?: "Google sign-in failed")
                }
            }
        } else {
            onShowMessage("Sign in from Settings -> Google Account")
        }
    }

    fun refreshGifts() {
        val uid = session?.userId ?: return
        coroutineScope.launch {
            val res = giftManager.syncWithServer(syncManager.giftClient, uid, forceRefresh = true)
            res.exceptionOrNull()?.let { err ->
                val code = (err as? GiftApiException)?.code ?: ""
                onShowMessage(GiftManager.humanizeGiftError(code, err.message))
            }
        }
    }

    fun submitCodeRedemption() {
        if (codeInput.isBlank() || isRedeeming) return
        val normalized = CosmeticSanitizer.normalizeGiftCode(codeInput)
        isRedeeming = true
        coroutineScope.launch {
            val outcome = giftManager.redeemCodeOrStash(
                giftClient = if (session != null) syncManager.giftClient else null,
                rawCode = normalized,
                currentUserId = session?.userId,
                offerGlobalEquipPrompt = false,
            )
            isRedeeming = false
            when (outcome) {
                is GiftRedeemOutcome.Redeemed -> {
                    codeInput = ""
                    codeIsError = false
                    codeStatusMessage = "Unlocked ${outcome.grant.title}!"
                    if (outcome.grant.hasPendingChoices) {
                        choicePickerGrant = outcome.grant
                    } else if (outcome.grant.hasEquippableCosmetics()) {
                        equipDialogGrant = outcome.grant
                    }
                }
                is GiftRedeemOutcome.StashedPendingSignIn -> {
                    codeIsError = false
                    codeStatusMessage = "Saved code ${outcome.normalizedCode}. Sign in with Google to claim it."
                }
                is GiftRedeemOutcome.Failed -> {
                    codeIsError = true
                    codeStatusMessage = outcome.message
                }
            }
        }
    }

    val unopenedGrants = remember(grants) {
        grants.filter { it.statusEnum == GiftStatus.UNOPENED }
    }
    val nowMs = remember(grants, entitlements) {
        maxOf(System.currentTimeMillis(), entitlements.verifiedAtMs)
    }
    val activeGrants = remember(grants, nowMs) {
        grants.filter { it.isCurrentlyEffective(nowMs) }
    }
    val pastGrants = remember(grants, nowMs) {
        grants.filter { it.statusEnum == GiftStatus.REVOKED || (it.statusEnum == GiftStatus.ACTIVE && !it.isCurrentlyEffective(nowMs)) }
    }

    val unlockedBanners = remember(entitlements) {
        entitlements.unlockedPixelBanners().distinctBy {
            CosmeticSanitizer.sanitizeCosmeticKey(it.key) ?: it.key.trim().lowercase()
        }
    }
    val unlockedAvatars = remember(entitlements) {
        entitlements.unlockedAvatars().distinctBy {
            CosmeticSanitizer.sanitizeCosmeticKey(it.key) ?: it.key.trim().lowercase()
        }
    }
    val isSupporterOrCollector = entitlements.hasAnyCosmetics || activeGrants.isNotEmpty()

    val supportersTotal = (supportersWall?.membersCount ?: 0) + (supportersWall?.donatorsCount ?: 0)
    val supportersSummary = remember(supportersTotal) {
        if (supportersTotal > 0) "Join $supportersTotal supporters on the wall" else null
    }
    val currentSession = session

    SettingsScaffold(
        title = "Creator Gift Box",
        onBack = onBack,
        modifier = modifier,
    ) { hazeState ->
        // Unopened Direct Drops (Always First When Available)
        if (unopenedGrants.isNotEmpty()) {
            OpenSettingsSectionHeader(title = "Waiting to unwrap (${unopenedGrants.size})")
            Spacer(modifier = Modifier.height(Dimens.spacing8))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                unopenedGrants.forEach { grant ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ShapeCard)
                            .settingsGlass(shape = ShapeCard, hazeState = hazeState)
                            .border(EuthopiarGlassTokens.HairlineWidth, GoldAccent.copy(alpha = 0.50f), ShapeCard)
                            .padding(Dimens.spacing16),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = categoryDisplayBadge(grant.categoryEnum, grant.presentation.badgeText).uppercase(),
                                style = AppGlassTypography.caption.copy(
                                    color = GoldAccent,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.6.sp,
                                ),
                            )
                            Spacer(modifier = Modifier.height(Dimens.spacing4))
                            Text(
                                text = grant.title,
                                style = AppGlassTypography.sheetTitle.copy(fontSize = 17.sp),
                            )
                            if (!grant.creatorNote.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(Dimens.spacing8))
                                Text(
                                    text = "\"${grant.creatorNote}\"",
                                    style = AppGlassTypography.caption.copy(
                                        color = EuthopiarColors.TextWhite88,
                                        fontSize = 12.sp,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(ShapeM)
                                        .background(Color.White.copy(alpha = 0.05f))
                                        .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, ShapeM)
                                        .padding(horizontal = Dimens.spacing12, vertical = 10.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(Dimens.spacing12))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                    .clip(ShapeFull)
                                    .background(Color.White)
                                    .pressable(
                                        scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                        role = Role.Button,
                                        onClick = {
                                            if (grant.hasPendingChoices) {
                                                choicePickerGrant = grant
                                                return@pressable
                                            }
                                            val uid = currentSession?.userId ?: return@pressable
                                            if (unwrappingGrantId != null) return@pressable
                                            unwrappingGrantId = grant.id
                                            coroutineScope.launch {
                                                val res = giftManager.unboxGift(
                                                    giftClient = syncManager.giftClient,
                                                    grantId = grant.id,
                                                    currentUserId = uid,
                                                    offerGlobalEquipPrompt = false,
                                                )
                                                unwrappingGrantId = null
                                                res.fold(
                                                    onSuccess = { opened ->
                                                        if (opened.hasPendingChoices) {
                                                            choicePickerGrant = opened
                                                        } else if (opened.hasEquippableCosmetics()) {
                                                            equipDialogGrant = opened
                                                        } else {
                                                            onShowMessage("Unwrapped ${opened.title}")
                                                        }
                                                    },
                                                    onFailure = { err ->
                                                        val c = (err as? GiftApiException)?.code ?: ""
                                                        if (c == "CHOICES_REQUIRED") {
                                                            choicePickerGrant = grant
                                                        } else {
                                                            onShowMessage(GiftManager.humanizeGiftError(c, err.message))
                                                        }
                                                    },
                                                )
                                            }
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = when {
                                        grant.hasPendingChoices -> "Choose Rewards"
                                        unwrappingGrantId == grant.id -> "Unwrapping..."
                                        else -> "Unwrap Gift"
                                    },
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = EuthopiarColors.TextDark,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(Dimens.spacing20))
        }

        if (isSupporterOrCollector) {
            // STATE A — Supporter / Collector Mode
            SupporterShowcaseHeroCard(
                activeProfileName = activeProfile.name,
                activeProfileAvatarId = activeProfile.avatarId,
                equippedBannerKey = activeProfile.equippedPixelBannerKey()
                    ?.takeIf { entitlements.hasCosmetic(CosmeticSlot.PIXEL_BANNER, it) },
                unlockedBanners = unlockedBanners,
                unlockedAvatarsCount = unlockedAvatars.size,
                entitlements = entitlements,
                userEmail = currentSession?.email,
                isSignedIn = currentSession != null,
                isSyncing = isSyncing,
                clockTampered = clockTampered,
                hazeState = hazeState,
                onRefreshClick = {
                    if (currentSession != null) refreshGifts() else startGoogleSignIn()
                },
                onEquipHeroBanner = { bannerKey ->
                    val currentOwner = ProfileRepository.findProfileWearingCosmetic(
                        slot = CosmeticSlot.PIXEL_BANNER.wireName,
                        key = bannerKey,
                        excludeProfileId = activeProfile.id,
                    )
                    val matchingItem = unlockedBanners.firstOrNull { it.key == bannerKey }
                    if (currentOwner != null && matchingItem != null) {
                        quickEquipCosmetic = matchingItem
                    } else {
                        ProfileRepository.equipCosmeticExclusive(
                            activeProfile.id,
                            CosmeticSlot.PIXEL_BANNER.wireName,
                            bannerKey,
                        )
                        val title = matchingItem?.label ?: PixelArtCatalog.resolveBanner(bannerKey).title
                        onShowMessage("Equipped $title on ${activeProfile.name}")
                    }
                },
            )

            // A2. Interactive Unlocked Wardrobe
            if (unlockedBanners.isNotEmpty() || unlockedAvatars.isNotEmpty()) {
                Spacer(modifier = Modifier.height(Dimens.spacing20))
                OpenSettingsSectionHeader(title = "Your collection")
                Spacer(modifier = Modifier.height(Dimens.spacing8))

                if (unlockedBanners.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(GoldAccent),
                            )
                            Text(
                                text = "Pixel scenes",
                                style = AppGlassTypography.sectionLabel,
                            )
                            Text(
                                text = "${unlockedBanners.size}",
                                style = AppGlassTypography.caption.tabularNumbers().copy(
                                    fontSize = 11.sp,
                                    color = GoldAccent.copy(alpha = 0.85f),
                                ),
                            )
                        }
                        Text(
                            text = "Tap to equip",
                            style = AppGlassTypography.caption.copy(
                                fontSize = 11.sp,
                                color = EuthopiarColors.TextWhite45,
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        itemsIndexed(
                            items = unlockedBanners,
                            key = { idx, item -> "vault_banner_${item.key}_$idx" },
                        ) { _, item ->
                            val wornBy = profiles.firstOrNull { it.equippedPixelBannerKey() == item.key }
                            val isOnActive = wornBy?.id == activeProfile.id
                            val resolvedMeta = remember(item.key, item.label) {
                                PixelArtCatalog.resolveBanner(item.key, item.label)
                            }
                            Column(
                                modifier = Modifier
                                    .width(216.dp)
                                    .clip(ShapeL)
                                    .background(Color(0xFF101117))
                                    .border(
                                        width = if (isOnActive) 1.5.dp else EuthopiarGlassTokens.HairlineWidth,
                                        color = if (isOnActive) Color.White else EuthopiarGlassTokens.HairlineBorder,
                                        shape = ShapeL,
                                    )
                                    .pressable(
                                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                        role = Role.Button,
                                        onClick = { quickEquipCosmetic = item },
                                    ),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(70.dp),
                                ) {
                                    PixelArtBannerBackdrop(
                                        bannerKey = item.key,
                                        animate = false,
                                        topScrimAlpha = 0.08f,
                                        bottomScrimAlpha = 0.24f,
                                        horizontalLeftScrimAlpha = 0.14f,
                                        showBottomAccentHairline = isOnActive,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    if (isOnActive) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(8.dp)
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(Color.White),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = "Equipped",
                                                tint = EuthopiarColors.TextDark,
                                                modifier = Modifier.size(12.dp),
                                            )
                                        }
                                    } else if (wornBy != null) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(8.dp)
                                                .clip(ShapeFull)
                                                .background(Color.Black.copy(alpha = 0.68f))
                                                .border(
                                                    EuthopiarGlassTokens.HairlineWidth,
                                                    GoldAccent.copy(alpha = 0.50f),
                                                    ShapeFull,
                                                )
                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                        ) {
                                            Text(
                                                text = "On ${wornBy.name}",
                                                style = AppGlassTypography.caption.copy(
                                                    fontSize = 10.sp,
                                                    color = GoldAccent,
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                ) {
                                    Text(
                                        text = resolvedMeta.title,
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            color = if (isOnActive) Color.White else EuthopiarColors.TextWhite88,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = when {
                                            isOnActive -> "On ${activeProfile.name}"
                                            wornBy != null -> "On ${wornBy.name} · Tap to move"
                                            else -> "Tap to equip"
                                        },
                                        style = AppGlassTypography.caption.copy(
                                            fontSize = 11.sp,
                                            color = if (isOnActive) GoldAccent else EuthopiarColors.TextWhite54,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                if (unlockedAvatars.isNotEmpty()) {
                    if (unlockedBanners.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(GoldAccent),
                            )
                            Text(
                                text = "Collector avatars",
                                style = AppGlassTypography.sectionLabel,
                            )
                            Text(
                                text = "${unlockedAvatars.size}",
                                style = AppGlassTypography.caption.tabularNumbers().copy(
                                    fontSize = 11.sp,
                                    color = GoldAccent.copy(alpha = 0.85f),
                                ),
                            )
                        }
                        Text(
                            text = "1 per profile",
                            style = AppGlassTypography.caption.copy(
                                fontSize = 11.sp,
                                color = EuthopiarColors.TextWhite45,
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        itemsIndexed(
                            items = unlockedAvatars,
                            key = { idx, item -> "vault_avatar_${item.key}_$idx" },
                        ) { _, item ->
                            val wornBy = profiles.firstOrNull {
                                it.avatarId == item.key || it.avatarPresetId == item.key
                            }
                            val isOnActive = wornBy?.id == activeProfile.id
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(72.dp)
                                    .pressable(
                                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                        role = Role.Button,
                                        onClick = { quickEquipCosmetic = item },
                                    ),
                            ) {
                                Box(
                                    modifier = Modifier.size(62.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(60.dp)
                                            .clip(CircleShape)
                                            .border(
                                                width = if (isOnActive) 2.dp else 0.75.dp,
                                                color = when {
                                                    isOnActive -> Color.White
                                                    wornBy != null -> EuthopiarGlassTokens.HairlineBorder
                                                    else -> GoldAccent.copy(alpha = 0.45f)
                                                },
                                                shape = CircleShape,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        GiftedAvatarThumbnail(
                                            avatarKey = item.key,
                                            label = item.label,
                                            artUrl = item.artUrl,
                                            contentDescription = item.label,
                                            modifier = Modifier
                                                .size(54.dp)
                                                .clip(CircleShape),
                                        )
                                    }
                                    if (isOnActive) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(Color.White)
                                                .border(Dimens.StrokeWidth, EuthopiarColors.TextDark, CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = "Equipped",
                                                tint = EuthopiarColors.TextDark,
                                                modifier = Modifier.size(11.dp),
                                            )
                                        }
                                    } else if (wornBy != null) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(EuthopiarColors.Background)
                                                .border(0.75.dp, GoldAccent.copy(alpha = 0.55f), CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.SwapHoriz,
                                                contentDescription = "On ${wornBy.name}",
                                                tint = GoldAccent,
                                                modifier = Modifier.size(11.dp),
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = if (wornBy != null) {
                                        "On ${wornBy.name}"
                                    } else {
                                        item.label.replace("Premium Avatar ", "Edition ")
                                    },
                                    style = AppGlassTypography.caption.copy(
                                        fontSize = 10.sp,
                                        color = when {
                                            wornBy != null -> GoldAccent
                                            isOnActive -> Color.White
                                            else -> EuthopiarColors.TextWhite54
                                        },
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // A3. Quiet Upgrade Card
            if (CoreBuildConfig.IS_SIDELOAD_BUILD && !entitlements.hasAllCosmeticsAccess) {
                val totalBundledAvatars = remember {
                    PixelArtCatalog.allBundledCosmeticDescriptors()[CosmeticSlot.AVATAR_PRESET].orEmpty().size
                }
                Spacer(modifier = Modifier.height(Dimens.spacing20))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ShapeCard)
                        .settingsGlass(shape = ShapeCard, hazeState = hazeState)
                        .border(EuthopiarGlassTokens.HairlineWidth, GoldAccent.copy(alpha = 0.26f), ShapeCard)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Unlock the full vault",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = Color.White,
                            ),
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "All ${formatCountNoun(PixelArtCatalog.bundledBannerKeys.size, "scene", "scenes")}, ${formatCountNoun(totalBundledAvatars, "avatar", "avatars")} & future drops from \$5.",
                            style = AppGlassTypography.caption.tabularNumbers().copy(
                                fontSize = 11.sp,
                                color = EuthopiarColors.TextWhite54,
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .clip(ShapeFull)
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(EuthopiarGlassTokens.HairlineWidth, GoldAccent.copy(alpha = 0.42f), ShapeFull)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                role = Role.Button,
                                onClick = { showSupportChooser = true },
                            )
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Upgrade",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = Color.White,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }

            // A4. Active Passes
            if (activeGrants.isNotEmpty()) {
                Spacer(modifier = Modifier.height(Dimens.spacing20))
                OpenSettingsSectionHeader(title = "Active passes (${activeGrants.size})")
                Spacer(modifier = Modifier.height(Dimens.spacing8))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    activeGrants.forEach { grant ->
                        val accent = categoryAccentColor(grant.categoryEnum, grant.presentation.accentHex)
                        val hasAllAccessFeature = grant.entitlements.any {
                            it is GiftEntitlement.FeatureUnlock &&
                                (it.key == EntitlementSnapshot.ALL_COSMETICS_ACCESS_FEATURE ||
                                    it.key == EntitlementSnapshot.CREATOR_ALL_ACCESS_FEATURE)
                        }
                        val explicitCount = grant.entitlements.count { it is GiftEntitlement.CosmeticUnlock }
                        val nonCosmeticSummary = remember(grant) {
                            grant.entitlements.mapNotNull { ent ->
                                when (ent) {
                                    is GiftEntitlement.BadgeGrant -> ent.label.ifBlank { ent.key }
                                    is GiftEntitlement.FeatureUnlock -> ent.label.ifBlank { ent.key }
                                    is GiftEntitlement.QuotaOverride -> ent.label.ifBlank { "${ent.key}: ${ent.limit}" }
                                    is GiftEntitlement.CustomFlag -> ent.label.ifBlank { ent.key }
                                    else -> null
                                }
                            }.joinToString(" · ")
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ShapeCard)
                                .settingsGlass(shape = ShapeCard, hazeState = hazeState)
                                .border(EuthopiarGlassTokens.HairlineWidth, accent.copy(alpha = 0.30f), ShapeCard)
                                .padding(Dimens.spacing16),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = categoryDisplayBadge(grant.categoryEnum, grant.presentation.badgeText),
                                    style = AppGlassTypography.caption.copy(
                                        color = accent,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                                Text(
                                    text = formatGiftExpirySummary(grant.expiresAtMs),
                                    style = AppGlassTypography.caption,
                                )
                            }
                            Spacer(modifier = Modifier.height(Dimens.spacing4))
                            Text(
                                text = grant.title,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    color = Color.White,
                                ),
                            )
                            if (hasAllAccessFeature || grant.hasEquippableCosmetics()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = if (hasAllAccessFeature) {
                                            buildString {
                                                append("All ")
                                                append(formatCountNoun(unlockedBanners.size, "scene", "scenes"))
                                                append(", ")
                                                append(formatCountNoun(unlockedAvatars.size, "avatar", "avatars"))
                                                append(" & future drops")
                                            }
                                        } else if (explicitCount == 1) {
                                            "1 cosmetic unlocked"
                                        } else {
                                            "$explicitCount cosmetics unlocked"
                                        },
                                        style = AppGlassTypography.caption.tabularNumbers().copy(
                                            fontSize = 12.sp,
                                            color = if (hasAllAccessFeature) GoldAccent.copy(alpha = 0.88f) else EuthopiarColors.TextWhite72,
                                        ),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(ShapeFull)
                                            .background(EuthopiarColors.SurfaceElevated)
                                            .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, ShapeFull)
                                            .pressable(
                                                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                                role = Role.Button,
                                                onClick = { equipDialogGrant = grant },
                                            )
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Equip",
                                            style = TextStyle(
                                                fontFamily = AppFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                color = Color.White,
                                            ),
                                        )
                                    }
                                }
                            } else if (nonCosmeticSummary.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = nonCosmeticSummary,
                                    style = AppGlassTypography.caption.copy(color = EuthopiarColors.TextWhite72),
                                )
                            }
                        }
                    }
                }
            }

            // A5. Unified Utilities & Community Card
            Spacer(modifier = Modifier.height(Dimens.spacing20))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ShapeCard)
                    .settingsGlass(shape = ShapeCard, hazeState = hazeState)
                    .padding(Dimens.spacing16),
            ) {
                RedeemCodeExpanderBlock(
                    rowTitle = "Redeem a gift code",
                    expanded = redeemCodeExpanded,
                    onToggleExpanded = { redeemCodeExpanded = !redeemCodeExpanded },
                    codeInput = codeInput,
                    onCodeInputChange = {
                        codeInput = it.uppercase()
                        codeStatusMessage = null
                    },
                    codeStatusMessage = codeStatusMessage,
                    codeIsError = codeIsError,
                    isRedeeming = isRedeeming,
                    onRedeemClick = ::submitCodeRedemption,
                )

                if (CoreBuildConfig.IS_SIDELOAD_BUILD) {
                    Spacer(modifier = Modifier.height(4.dp))
                    HairlineDivider()
                    UtilityActionRow(
                        title = "Link or shift a supporter receipt",
                        trailing = {
                            Icon(
                                imageVector = Icons.Outlined.ChevronRight,
                                contentDescription = null,
                                tint = EuthopiarColors.TextWhite54,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = { showBmacClaimDialog = true },
                    )
                    if (onOpenSupportersWall != null) {
                        HairlineDivider()
                        UtilityActionRow(
                            title = "Supporters Wall",
                            trailing = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (supportersTotal > 0) {
                                        Box(
                                            modifier = Modifier
                                                .clip(ShapeFull)
                                                .background(GoldAccent.copy(alpha = 0.14f))
                                                .border(
                                                    EuthopiarGlassTokens.HairlineWidth,
                                                    GoldAccent.copy(alpha = 0.40f),
                                                    ShapeFull,
                                                )
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = "$supportersTotal",
                                                style = AppGlassTypography.caption.tabularNumbers().copy(
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = GoldAccent,
                                                ),
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Outlined.ChevronRight,
                                        contentDescription = null,
                                        tint = EuthopiarColors.TextWhite54,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            },
                            onClick = onOpenSupportersWall,
                        )
                    }
                    HairlineDivider()
                    UtilityActionRow(
                        title = "Support PrimeBox Pro",
                        trailing = {
                            Icon(
                                imageVector = Icons.Outlined.OpenInNew,
                                contentDescription = null,
                                tint = EuthopiarColors.TextWhite54,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        onClick = { showSupportChooser = true },
                    )
                }
            }
        } else {
            // STATE B — Non-Supporter Mode

            // B1. Pending Code Callout
            if (currentSession == null && !pendingCode.isNullOrBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ShapeCard)
                        .settingsGlass(shape = ShapeCard, hazeState = hazeState)
                        .border(EuthopiarGlassTokens.HairlineWidth, GoldAccent.copy(alpha = 0.45f), ShapeCard)
                        .padding(Dimens.spacing16),
                ) {
                    Text(
                        text = "Gift code $pendingCode is saved",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = Color.White,
                        ),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Sign in with Google to claim it automatically.",
                        style = AppGlassTypography.caption.copy(
                            fontSize = 12.sp,
                            color = EuthopiarColors.TextWhite72,
                        ),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                            .clip(ShapeFull)
                            .background(Color.White)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                role = Role.Button,
                                onClick = ::startGoogleSignIn,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Sign in with Google",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = EuthopiarColors.TextDark,
                            ),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(Dimens.spacing16))
            }

            // B2. Flagship Interactive Try-On & Persuasion Stage
            if (CoreBuildConfig.IS_SIDELOAD_BUILD) {
                SupporterCosmeticsPreviewCard(
                    previewProfileName = activeProfile.name,
                    supportersSummary = supportersSummary,
                    onSupportClick = { showSupportChooser = true },
                    userEmail = currentSession?.email,
                    onViewSupportersClick = onOpenSupportersWall,
                    onClaimOrTransferClick = { showBmacClaimDialog = true },
                    hazeState = hazeState,
                )
                Spacer(modifier = Modifier.height(Dimens.spacing16))
            }

            // B3. Single Unified Account & Claim Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ShapeCard)
                    .settingsGlass(shape = ShapeCard, hazeState = hazeState)
                    .padding(Dimens.spacing16),
            ) {
                if (currentSession == null) {
                    Text(
                        text = "Google account",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = Color.White,
                        ),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Sign in so unlocked cosmetics stay synced across reinstalls and devices.",
                        style = AppGlassTypography.caption.copy(
                            fontSize = 12.sp,
                            color = EuthopiarColors.TextWhite72,
                        ),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                            .clip(ShapeFull)
                            .background(Color.White)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                role = Role.Button,
                                onClick = ::startGoogleSignIn,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Sign in with Google",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = EuthopiarColors.TextDark,
                            ),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentSession.email ?: "Signed in with Google",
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
                                text = if (clockTampered) {
                                    "Device clock out of sync — tap Refresh to verify"
                                } else {
                                    "Ready for gifts & automatic supporter delivery"
                                },
                                style = AppGlassTypography.caption.copy(
                                    color = if (clockTampered) EuthopiarColors.Warning else EuthopiarColors.TextWhite54,
                                ),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(Dimens.minTouchTarget)
                                .clip(CircleShape)
                                .pressable(
                                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                    role = Role.Button,
                                    onClickLabel = "Refresh Gift Box",
                                    onClick = ::refreshGifts,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Refresh",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HairlineDivider()

                RedeemCodeExpanderBlock(
                    rowTitle = "Have a gift code?",
                    expanded = redeemCodeExpanded,
                    onToggleExpanded = { redeemCodeExpanded = !redeemCodeExpanded },
                    codeInput = codeInput,
                    onCodeInputChange = {
                        codeInput = it.uppercase()
                        codeStatusMessage = null
                    },
                    codeStatusMessage = codeStatusMessage,
                    codeIsError = codeIsError,
                    isRedeeming = isRedeeming,
                    onRedeemClick = ::submitCodeRedemption,
                )

                if (CoreBuildConfig.IS_SIDELOAD_BUILD) {
                    HairlineDivider()
                    UtilityActionRow(
                        title = "Already supported? Link or shift receipt",
                        trailing = {
                            Icon(
                                imageVector = Icons.Outlined.ChevronRight,
                                contentDescription = null,
                                tint = EuthopiarColors.TextWhite54,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = { showBmacClaimDialog = true },
                    )
                }
            }
        }

        // Past & Ended (Both States)
        if (pastGrants.isNotEmpty()) {
            Spacer(modifier = Modifier.height(Dimens.spacing20))
            OpenSettingsSectionHeader(title = "Past & ended (${pastGrants.size})")
            Spacer(modifier = Modifier.height(Dimens.spacing8))
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)) {
                pastGrants.forEach { grant ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ShapeM)
                            .background(Color.White.copy(alpha = 0.04f))
                            .border(EuthopiarGlassTokens.HairlineWidth, SettingsTokens.HairlineDivider, ShapeM)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = EuthopiarColors.TextWhite42,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = grant.title,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = EuthopiarColors.TextWhite54,
                                ),
                            )
                            Text(
                                text = grant.revokeReason ?: if (grant.statusEnum == GiftStatus.REVOKED) "Revoked" else "Expired",
                                style = AppGlassTypography.caption,
                            )
                        }
                    }
                }
            }
        }
    }

    equipDialogGrant?.let { grant ->
        PostUnboxEquipDialog(
            grant = grant,
            onDismiss = { equipDialogGrant = null },
            onEquippedFeedback = onShowMessage,
        )
    }

    val activeUid = session?.userId
    choicePickerGrant?.let { grant ->
        if (!activeUid.isNullOrBlank()) {
            TierChoicePickerDialog(
                grant = grant,
                userId = activeUid,
                onDismiss = { choicePickerGrant = null },
                onFinalized = { unlockedGrant ->
                    choicePickerGrant = null
                    equipDialogGrant = unlockedGrant
                },
            )
        }
    }

    quickEquipCosmetic?.let { item ->
        QuickCosmeticEquipDialog(
            cosmetic = item,
            onDismiss = { quickEquipCosmetic = null },
            onEquippedFeedback = onShowMessage,
        )
    }

    if (showSupportChooser) {
        SupportProviderChooserDialog(
            userEmail = session?.email,
            onDismiss = { showSupportChooser = false },
            onShowMessage = onShowMessage,
        )
    }

    if (showBmacClaimDialog) {
        BmacReceiptClaimDialog(
            isSignedIn = currentSession != null,
            userEmail = currentSession?.email,
            emailInput = bmacEmailInput,
            idInput = bmacIdInput,
            statusMessage = bmacStatusMessage,
            isError = bmacIsError,
            isClaiming = isClaimingBmac,
            onEmailChange = {
                bmacEmailInput = it
                bmacStatusMessage = null
            },
            onIdChange = {
                bmacIdInput = it
                bmacStatusMessage = null
            },
            onSignInClick = ::startGoogleSignIn,
            onSubmitClaim = {
                val uid = currentSession?.userId ?: return@BmacReceiptClaimDialog
                if (bmacEmailInput.isBlank() || bmacIdInput.isBlank() || isClaimingBmac) return@BmacReceiptClaimDialog
                val emailToSubmit = bmacEmailInput
                val idToSubmit = bmacIdInput
                isClaimingBmac = true
                bmacStatusMessage = null
                coroutineScope.launch {
                    val res = giftManager.claimBmacSupport(
                        giftClient = syncManager.giftClient,
                        bmacEmail = emailToSubmit,
                        supportId = idToSubmit,
                        currentUserId = uid,
                        offerGlobalEquipPrompt = false,
                    )
                    isClaimingBmac = false
                    res.fold(
                        onSuccess = { grant ->
                            bmacEmailInput = ""
                            bmacIdInput = ""
                            bmacIsError = false
                            bmacStatusMessage = null
                            showBmacClaimDialog = false
                            onShowMessage("Linked ${grant.title}!")
                            if (grant.hasPendingChoices) {
                                choicePickerGrant = grant
                            } else if (grant.hasEquippableCosmetics()) {
                                equipDialogGrant = grant
                            }
                        },
                        onFailure = { err ->
                            val c = (err as? GiftApiException)?.code ?: ""
                            if (c == "CLAIM_OWNED_BY_OTHER_ACCOUNT") {
                                bmacStatusMessage = null
                                showBmacClaimDialog = false
                                pendingTransferConfirm = emailToSubmit to idToSubmit
                            } else {
                                bmacIsError = true
                                bmacStatusMessage = GiftManager.humanizeGiftError(c, err.message)
                            }
                        },
                    )
                }
            },
            onDismiss = {
                if (!isClaimingBmac) {
                    showBmacClaimDialog = false
                }
            },
        )
    }

    pendingTransferConfirm?.let { (transferEmail, transferId) ->
        EuthopiarGlassDialog(
            title = "Shift Supporter Perks Here?",
            message = "This supporter membership or donation is currently active on another Google account. Shifting it to this account will immediately move those perks and supporter cosmetics here (7-day transfer cooldown applies).",
            confirmText = if (isClaimingBmac) "Transferring..." else "Move Perks Here",
            dismissText = "Cancel",
            isDestructive = false,
            onConfirm = {
                val uid = session?.userId ?: return@EuthopiarGlassDialog
                pendingTransferConfirm = null
                isClaimingBmac = true
                coroutineScope.launch {
                    val res = giftManager.claimBmacSupport(
                        giftClient = syncManager.giftClient,
                        bmacEmail = transferEmail,
                        supportId = transferId,
                        currentUserId = uid,
                        confirmTransfer = true,
                        offerGlobalEquipPrompt = false,
                    )
                    isClaimingBmac = false
                    res.fold(
                        onSuccess = { shiftedGrant ->
                            bmacEmailInput = ""
                            bmacIdInput = ""
                            bmacIsError = false
                            bmacStatusMessage = null
                            onShowMessage("Moved ${shiftedGrant.title} to this account!")
                            if (shiftedGrant.hasPendingChoices) {
                                choicePickerGrant = shiftedGrant
                            } else if (shiftedGrant.hasEquippableCosmetics()) {
                                equipDialogGrant = shiftedGrant
                            }
                        },
                        onFailure = { err ->
                            val c = (err as? GiftApiException)?.code ?: ""
                            onShowMessage(GiftManager.humanizeGiftError(c, err.message))
                        },
                    )
                }
            },
            onDismiss = { pendingTransferConfirm = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SupporterShowcaseHeroCard(
    activeProfileName: String,
    activeProfileAvatarId: String,
    equippedBannerKey: String?,
    unlockedBanners: List<UnlockedCosmeticItem>,
    unlockedAvatarsCount: Int,
    entitlements: EntitlementSnapshot,
    userEmail: String?,
    isSignedIn: Boolean,
    isSyncing: Boolean,
    clockTampered: Boolean,
    hazeState: HazeState,
    onRefreshClick: () -> Unit,
    onEquipHeroBanner: (String) -> Unit,
) {
    val heroBannerKey = equippedBannerKey ?: unlockedBanners.firstOrNull()?.key
    val activeSceneTitle = remember(equippedBannerKey) {
        equippedBannerKey?.let { PixelArtCatalog.resolveBanner(it).title }
    }
    val statusTitle = remember(entitlements) {
        when {
            entitlements.hasCreatorAllAccess -> "Creator Studio"
            entitlements.hasAllCosmeticsAccess -> "Full Vault Pass"
            entitlements.unlockedBadges.isNotEmpty() -> entitlements.unlockedBadges.first().label.ifBlank { "Supporter Vault" }
            else -> "Supporter Vault"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeCard)
            .settingsGlass(shape = ShapeCard, hazeState = hazeState)
            .border(EuthopiarGlassTokens.HairlineWidth, GoldAccent.copy(alpha = 0.34f), ShapeCard),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(116.dp)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
        ) {
            if (heroBannerKey != null) {
                PixelArtBannerBackdrop(
                    bannerKey = heroBannerKey,
                    animate = true,
                    topScrimAlpha = 0.22f,
                    bottomScrimAlpha = 0.78f,
                    horizontalLeftScrimAlpha = 0.68f,
                    showBottomAccentHairline = true,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(EuthopiarColors.SurfaceLow),
                )
            }

            if (equippedBannerKey == null && heroBannerKey != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(ShapeFull)
                        .background(Color.Black.copy(alpha = 0.56f))
                        .border(EuthopiarGlassTokens.HairlineWidth, GoldAccent.copy(alpha = 0.45f), ShapeFull)
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            role = Role.Button,
                            onClick = { onEquipHeroBanner(heroBannerKey) },
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "Equip on $activeProfileName",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = GoldAccent,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.52f))
                    .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, CircleShape)
                    .pressable(
                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                        role = Role.Button,
                        onClickLabel = "Refresh Gift Box",
                        onClick = onRefreshClick,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Refresh",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AvatarWithThinRing(
                    avatarId = activeProfileAvatarId,
                    avatarSize = 50.dp,
                    ringGap = 2.dp,
                    ringBorderWidth = 1.dp,
                    ringColor = GoldAccent.copy(alpha = 0.65f),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeProfileName,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 17.sp,
                            color = Color.White,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = activeSceneTitle ?: "No scene equipped yet",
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

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.spacing16),
        ) {
            Text(
                text = statusTitle,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = Color.White,
                ),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = buildString {
                    append(formatCountNoun(unlockedBanners.size, "scene", "scenes"))
                    append(" · ")
                    append(formatCountNoun(unlockedAvatarsCount, "avatar", "avatars"))
                    append(" unlocked")
                },
                style = AppGlassTypography.caption.tabularNumbers().copy(
                    fontSize = 12.sp,
                    color = GoldAccent.copy(alpha = 0.90f),
                ),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = when {
                    clockTampered -> "Device clock out of sync — tap Refresh to verify"
                    isSignedIn -> userEmail ?: "Signed in with Google"
                    else -> "Sign in with Google to keep gifts synced"
                },
                style = AppGlassTypography.caption.copy(
                    fontSize = 11.sp,
                    color = if (clockTampered) EuthopiarColors.Warning else EuthopiarColors.TextWhite54,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (entitlements.unlockedBadges.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    entitlements.unlockedBadges.forEach { badge ->
                        Row(
                            modifier = Modifier
                                .clip(ShapeFull)
                                .background(GoldAccent.copy(alpha = 0.14f))
                                .border(
                                    EuthopiarGlassTokens.HairlineWidth,
                                    GoldAccent.copy(alpha = 0.42f),
                                    ShapeFull,
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = GoldAccent,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = badge.label.ifBlank { badge.key },
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    color = Color.White,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RedeemCodeExpanderBlock(
    rowTitle: String,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    codeInput: String,
    onCodeInputChange: (String) -> Unit,
    codeStatusMessage: String?,
    codeIsError: Boolean,
    isRedeeming: Boolean,
    onRedeemClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Dimens.minTouchTarget)
                .pressable(
                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                    role = Role.Button,
                    onClick = onToggleExpanded,
                )
                .padding(vertical = Dimens.spacing8),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Outlined.ConfirmationNumber,
                    contentDescription = null,
                    tint = EuthopiarColors.TextWhite72,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = rowTitle,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = Color.White,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = EuthopiarColors.TextWhite54,
                modifier = Modifier.size(18.dp),
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Dimens.spacing8),
            ) {
                Text(
                    text = "Enter a gift or drop code (e.g. EUTH-7K9P-M2XQ-4VTR).",
                    style = AppGlassTypography.caption,
                )
                Spacer(modifier = Modifier.height(10.dp))
                GiftMonochromeInputBox(
                    value = codeInput,
                    onValueChange = onCodeInputChange,
                    placeholder = "EUTH-XXXX-XXXX-XXXX",
                    monospace = true,
                )
                AnimatedVisibility(visible = !codeStatusMessage.isNullOrBlank()) {
                    Column {
                        Spacer(modifier = Modifier.height(Dimens.spacing8))
                        Text(
                            text = codeStatusMessage.orEmpty(),
                            style = AppGlassTypography.caption.copy(
                                color = if (codeIsError) Color(0xFFFF7A7A) else GoldAccent.copy(alpha = 0.92f),
                            ),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = Dimens.minTouchTarget)
                        .clip(ShapeFull)
                        .background(if (codeInput.isBlank()) Color.White.copy(alpha = 0.25f) else Color.White)
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                            role = Role.Button,
                            onClick = onRedeemClick,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (isRedeeming) "Redeeming..." else "Redeem Code",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = EuthopiarColors.TextDark,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun UtilityActionRow(
    title: String,
    trailing: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.minTouchTarget)
            .pressable(
                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(vertical = Dimens.spacing8),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                color = EuthopiarColors.TextWhite88,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
        )
        trailing()
    }
}

@Composable
private fun BmacReceiptClaimDialog(
    isSignedIn: Boolean,
    userEmail: String?,
    emailInput: String,
    idInput: String,
    statusMessage: String?,
    isError: Boolean,
    isClaiming: Boolean,
    onEmailChange: (String) -> Unit,
    onIdChange: (String) -> Unit,
    onSignInClick: () -> Unit,
    onSubmitClaim: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isAmoled = LocalAmoledMode.current
    val isLiquidGlass = LocalGlassStyle.current == GlassStyle.LIQUID
    val scrimTint = if (isLiquidGlass) EuthopiarLiquidGlassTokens.DialogScrimTint else Color.Black
    val scrimAlpha = if (isLiquidGlass) EuthopiarLiquidGlassTokens.DialogScrimAlpha else EuthopiarGlassTokens.ScrimAlpha

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        IsolateSeparateWindowOverlayLocals {
            ApplyWindowBlurEffect(dismissing = isClaiming)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimTint.copy(alpha = scrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    )
                    .padding(Dimens.spacing20),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .heightIn(max = 600.dp)
                        .glassElevationShadow(
                            cornerRadius = EuthopiarGlassTokens.RadiusDialog,
                            elevationAlpha = if (isLiquidGlass) 0.36f else 0.24f,
                            ambientBlur = 20.dp,
                            ambientDrop = 10.dp,
                        )
                        .euthopiarGlassCard(
                            shape = ShapeDialog,
                            isAmoled = isAmoled,
                            useSpecularBrush = true,
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .verticalScroll(rememberScrollState())
                        .padding(Dimens.spacing20),
                ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SUPPORTER PERKS",
                            style = AppGlassTypography.caption.copy(
                                color = GoldAccent,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                letterSpacing = 0.6.sp,
                            ),
                        )
                        Text(
                            text = "Link Supporter Receipt",
                            style = AppGlassTypography.sheetTitle.copy(fontSize = 18.sp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(Dimens.minTouchTarget)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                role = Role.Button,
                                onClickLabel = "Close",
                                onClick = onDismiss,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close",
                            tint = EuthopiarColors.TextWhite54,
                            modifier = Modifier.size(Dimens.iconM),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HairlineDivider()
                Spacer(modifier = Modifier.height(14.dp))

                if (!isSignedIn) {
                    Text(
                        text = "Sign in with Google first to link your supporter receipt (Buy Me a Coffee or Razorpay) and keep supporter perks tied safely to your account.",
                        style = AppGlassTypography.body.copy(
                            color = EuthopiarColors.TextWhite88,
                            fontSize = 13.sp,
                        ),
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                            .clip(ShapeFull)
                            .background(Color.White)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                role = Role.Button,
                                onClick = onSignInClick,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Sign in with Google",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = EuthopiarColors.TextDark,
                            ),
                        )
                    }
                } else {
                    Text(
                        text = buildString {
                            append("Enter the email and ID from your receipt")
                            if (!userEmail.isNullOrBlank()) {
                                append(" to link or move perks onto $userEmail")
                            }
                            append(". Transfers are available once every 7 days.")
                        },
                        style = AppGlassTypography.caption.copy(
                            fontSize = 12.sp,
                            color = EuthopiarColors.TextWhite72,
                        ),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    GiftMonochromeInputBox(
                        value = emailInput,
                        onValueChange = onEmailChange,
                        placeholder = "Receipt email",
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing8))
                    GiftMonochromeInputBox(
                        value = idInput,
                        onValueChange = onIdChange,
                        placeholder = stringResource(R.string.support_claim_id_hint),
                    )
                    if (!statusMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(Dimens.spacing8))
                        Text(
                            text = statusMessage,
                            style = AppGlassTypography.caption.copy(
                                color = if (isError) Color(0xFFFF7A7A) else GoldAccent.copy(alpha = 0.92f),
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    val canSubmit = emailInput.isNotBlank() && idInput.isNotBlank() && !isClaiming
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                            .adaptiveGlassPressable(
                                enabled = canSubmit,
                                liquidSwellScale = 1.03f,
                                frostedScaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                role = Role.Button,
                                onClick = onSubmitClaim,
                            )
                            .clip(ShapeFull)
                            .background(if (canSubmit) Color.White else Color.White.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (isClaiming) "Verifying..." else "Link Supporter Receipt",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = EuthopiarColors.TextDark,
                            ),
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun GiftMonochromeInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    monospace: Boolean = false,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.buttonHeight)
            .clip(ShapeM)
            .background(EuthopiarColors.SurfaceSubtle)
            .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, ShapeM)
            .padding(horizontal = 14.dp, vertical = Dimens.spacing12),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = TextStyle(
                    fontFamily = if (monospace) FontFamily.Monospace else AppFontFamily,
                    fontSize = 14.sp,
                    color = EuthopiarColors.TextWhite42,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            cursorBrush = SolidColor(Color.White),
            textStyle = TextStyle(
                fontFamily = if (monospace) FontFamily.Monospace else AppFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = Color.White,
                letterSpacing = if (monospace) 0.8.sp else 0.sp,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun formatCountNoun(count: Int, singular: String, plural: String): String =
    if (count == 1) "$count $singular" else "$count $plural"
