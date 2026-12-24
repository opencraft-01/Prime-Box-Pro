package com.primebox.app.pro.ui.icons

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import com.primebox.app.pro.core.gifts.SupporterVaultRegistry
import com.primebox.app.pro.data.icons.AppIconManager
import com.primebox.app.pro.data.icons.AppIconOption

/**
 * Unified artwork renderer for PrimeBox launcher icons across Appearance, Gift Box,
 * Reward Choice Picker, and Supporter Tease surfaces.
 *
 * Security model:
 * - Free icons render instantly from `app/src/main/assets/app_icons/`.
 * - Unlocked premium icons render from the SHA-256-verified app-private `supporter-vault` cache.
 * - Locked or uncached premium icons render the watermarked `supporter-previews` teaser via Coil
 *   (or a subtle tinted glass emblem while loading / in offline FOSS builds).
 */
@Composable
fun AppIconArtwork(
    icon: AppIconOption?,
    contentDescription: String,
    usePreviewTeaser: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val vaultRevision by SupporterVaultRegistry.bridge.vaultRevision.collectAsState()

    val localBitmap = remember(icon?.id, vaultRevision) {
        icon?.let { AppIconManager.loadLocalOrVaultBitmap(context, it) }
    }
    val teaserUrl = remember(icon?.id, usePreviewTeaser, localBitmap == null) {
        if (icon != null && localBitmap == null && !icon.isFree) {
            AppIconManager.resolvePreviewTeaserUrl(icon)
        } else {
            null
        }
    }
    val accent = icon?.accentColor ?: Color.White

    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.28f),
                        Color(0xFF0A0C12),
                    )
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            localBitmap != null -> {
                Image(
                    bitmap = localBitmap,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            teaserUrl != null -> {
                AsyncImage(
                    model = teaserUrl,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Outlined.PlayArrow,
                    contentDescription = contentDescription,
                    tint = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.fillMaxSize(0.46f),
                )
            }
        }
    }
}
