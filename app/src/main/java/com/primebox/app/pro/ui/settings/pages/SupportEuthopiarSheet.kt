package com.primebox.app.pro.ui.settings.pages

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primebox.app.pro.R
import com.primebox.app.pro.data.common.DonationConfig
import com.primebox.app.pro.data.sync.supabase.SupabaseSyncManager
import com.primebox.app.pro.ui.components.EuthopiarSlideUpSheet
import com.primebox.app.pro.ui.components.LocalSnackbarController
import com.primebox.app.pro.ui.components.tvFocusable
import com.primebox.app.pro.ui.gifts.SupportProviderChooserDialog
import com.primebox.app.pro.ui.settings.components.SettingsTokens
import com.primebox.app.pro.ui.settings.components.settingsPressable
import com.primebox.app.pro.ui.theme.Accent
import com.primebox.app.pro.ui.theme.AppFontFamily
import com.primebox.app.pro.ui.theme.AppGlassTypography
import com.primebox.app.pro.ui.theme.Dimens
import com.primebox.app.pro.ui.theme.EuthopiarColors
import com.primebox.app.pro.ui.theme.EuthopiarGlassTokens
import com.primebox.app.pro.ui.theme.EuthopiarSlideUpTokens
import com.primebox.app.pro.ui.theme.ShapeL
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay

/**
 * Settings "Support PrimeBox" Bottom Sheet.
 *
 * Implements fluid SeasonSheet-style drag-to-dismiss gesture physics:
 * - Direct drag on drag handle and header
 * - Nested scroll integration with content so dragging down from the top seamlessly drags the sheet down
 * - Velocity-aware flick to dismiss
 * - Dynamic scrim opacity responsive to drag offset
 * - Calibrated Emil Kowalski spring entrance and 160ms decelerating exit
 * - Tactile 0.96f button presses with Confirm haptic feedback
 */
@Composable
fun SupportEuthopiarSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    val focusRequester = remember { FocusRequester() }
    val snackbarController = LocalSnackbarController.current
    val syncManager = remember(context) { SupabaseSyncManager.getInstance(context) }
    val session by syncManager.sessionFlow.collectAsState()
    var showSupportChooser by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(80L)
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {}
    }

    val openDonationLink = {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        showSupportChooser = true
    }

    val copyDonationLink = {
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("Ko-fi Link", DonationConfig.KOFI_URL)
            clipboard.setPrimaryClip(clip)
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            snackbarController.show("Link copied to clipboard")
        } catch (_: Exception) {}
    }

    EuthopiarSlideUpSheet(
        onDismiss = onDismiss,
        modifier = modifier,
        heightRatio = 0.90f,
        hazeState = hazeState,
        paneTitleText = "Support PrimeBox"
    ) {
        SupportPrimeBoxSheetBody(
            scrollState = scrollState,
            focusRequester = focusRequester,
            onOpenDonationLink = openDonationLink,
            onCopyDonationLink = copyDonationLink,
        )
    }

    if (showSupportChooser) {
        SupportProviderChooserDialog(
            userEmail = session?.email,
            onDismiss = { showSupportChooser = false },
            onShowMessage = { snackbarController.show(it) },
        )
    }
}

@Composable
private fun SupportPrimeBoxSheetBody(
    scrollState: androidx.compose.foundation.ScrollState,
    focusRequester: FocusRequester,
    onOpenDonationLink: () -> Unit,
    onCopyDonationLink: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(horizontal = Dimens.spacing24)
            .padding(bottom = EuthopiarSlideUpTokens.BottomContentPadding)
    ) {
        Text(
            text = "Support PrimeBox",
            style = EuthopiarGlassTokens.HeaderTitle
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Free and open source. If it is part of your evenings, your support helps keep it going.",
            style = EuthopiarGlassTokens.HeaderSubtitle
        )

        Spacer(modifier = Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(EuthopiarGlassTokens.HairlineWidth)
                .background(EuthopiarGlassTokens.HairlineDivider)
        )

        Spacer(modifier = Modifier.height(18.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(CircleShape)
                .background(Color.White)
                .focusRequester(focusRequester)
                .settingsPressable(scaleDown = 0.96f, onClick = onOpenDonationLink)
                .tvFocusable(
                    shape = CircleShape,
                    focusedBorderColor = Accent,
                    onClick = onOpenDonationLink
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Support PrimeBox",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = SettingsTokens.TextDark
                    )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Outlined.OpenInNew,
                    contentDescription = null,
                    tint = SettingsTokens.TextDark,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .border(
                    width = 0.5.dp,
                    color = Color.White.copy(alpha = 0.18f),
                    shape = CircleShape
                )
                .settingsPressable(scaleDown = 0.96f, onClick = onCopyDonationLink)
                .tvFocusable(shape = CircleShape, onClick = onCopyDonationLink),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Link,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Copy link",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = Color.White
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Dimens.spacing4),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = Dimens.HairlineWidth,
                color = EuthopiarColors.HairlineDivider
            )
            Text(
                text = "Or scan from another device",
                style = AppGlassTypography.caption.copy(
                    color = EuthopiarColors.TextWhite45,
                    textAlign = TextAlign.Center
                ),
                modifier = Modifier.padding(horizontal = Dimens.spacing12)
            )
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = Dimens.HairlineWidth,
                color = EuthopiarColors.HairlineDivider
            )
        }

        Spacer(modifier = Modifier.height(Dimens.spacing16))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = Dimens.spacing8),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(180.dp)
                    .clip(ShapeL)
                    .background(Color.White)
                    .padding(Dimens.spacing12),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.qr_kofi),
                    contentDescription = "Ko-fi Support QR Code",
                    modifier = Modifier.size(156.dp)
                )
            }
        }
    }
}
