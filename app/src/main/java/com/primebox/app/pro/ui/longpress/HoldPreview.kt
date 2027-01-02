package com.primebox.app.pro.ui.longpress

import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primebox.app.pro.core.model.MediaItem
import com.primebox.app.pro.core.repository.ProviderRepository
import com.primebox.app.pro.ui.components.TrailerPlayerSurface
import com.primebox.app.pro.ui.theme.AppFontFamily
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** How long a card must be held before the trailer preview opens (was 380 ms - opened on a scroll). */
const val HOLD_PREVIEW_DELAY_MS = 2500L

/**
 * Hold-to-preview: while a thumbnail is held, a muted trailer loop plays over the page.
 * Releasing the finger clears the preview.
 */
/** What the hold-preview overlay needs: works for both a Home card and the details hero. */
data class HoldPreviewRequest(
    val id: String,
    val type: com.primebox.app.pro.core.model.MediaType,
    val title: String,
    val posterUrl: String?,
    val trailerUrl: String?
)

object HoldPreviewController {
    private val _activeItem = MutableStateFlow<HoldPreviewRequest?>(null)
    val activeItem: StateFlow<HoldPreviewRequest?> = _activeItem.asStateFlow()

    fun show(item: MediaItem) {
        show(
            HoldPreviewRequest(
                id = item.id,
                type = item.type,
                title = item.title,
                posterUrl = item.posterUrl,
                trailerUrl = null
            )
        )
    }

    fun show(request: HoldPreviewRequest) {
        if (_activeItem.value?.id != request.id) _activeItem.value = request
    }

    fun clear() {
        if (_activeItem.value != null) _activeItem.value = null
    }
}

/**
 * Card bounds in root coordinates, so that dragging while holding a card can switch the preview
 * to the card now under the finger.
 */
object HoldPreviewRegistry {
    private val entries = java.util.concurrent.ConcurrentHashMap<String, Pair<androidx.compose.ui.geometry.Rect, MediaItem>>()

    fun update(id: String, rect: androidx.compose.ui.geometry.Rect, item: MediaItem) {
        entries[id] = rect to item
    }

    fun remove(id: String) {
        entries.remove(id)
    }

    fun itemAt(point: androidx.compose.ui.geometry.Offset): MediaItem? {
        for (entry in entries.values) {
            if (entry.first.contains(point)) return entry.second
        }
        return null
    }

    /** Root-coordinate bounds of the held card, so the preview opens over the card itself. */
    fun rectFor(id: String): androidx.compose.ui.geometry.Rect? = entries[id]?.first
}

/**
 * Scrim with a 16:9 muted trailer preview for the held card.
 * Opens over the held card (not the screen centre) and warns about mobile-data usage first;
 * on Wi-Fi the preview starts automatically.
 */
@Composable
fun HoldPreviewOverlay(
    request: HoldPreviewRequest,
    onDismiss: () -> Unit
) {
    val item = request
    val context = LocalContext.current

    var trailerUrl by remember(item.id) { mutableStateOf<String?>(item.trailerUrl) }
    var isResolving by remember(item.id) { mutableStateOf(item.trailerUrl.isNullOrBlank()) }

    val connectivityManager = remember {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }
    // Wi-Fi / unmetered -> auto-play. Mobile data -> ask first with the data estimate.
    val isMetered = remember { connectivityManager?.isActiveNetworkMetered == true }
    var dataWarningAccepted by remember(item.id) { mutableStateOf(!isMetered) }
    var estimatedMb by remember(item.id) { mutableStateOf<Int?>(null) }

    LaunchedEffect(item.id) {
        if (trailerUrl.isNullOrBlank()) {
            trailerUrl = runCatching {
                ProviderRepository.Default.getDetails(item.id, item.type).trailerUrl
            }.getOrNull()
        }
        isResolving = false
    }

    // Data estimate from the trailer file size (HEAD Content-Length); fallback ~2 min at 2.2 Mbps.
    LaunchedEffect(trailerUrl, isMetered) {
        if (isMetered && estimatedMb == null) {
            val url = trailerUrl
            if (!url.isNullOrBlank()) {
                estimatedMb = withContext(Dispatchers.IO) { probeTrailerSizeMb(url) }
            }
        }
    }

    val cardRect = remember(item.id) { HoldPreviewRegistry.rectFor(item.id) }
    val density = LocalDensity.current
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val previewWidth = (screenWidth * 0.72f).coerceAtMost(360.dp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        val contentModifier: Modifier = if (cardRect != null) {
            Modifier
                .offset { IntOffset(cardRect.left.toInt(), cardRect.top.toInt()) }
                .width(with(density) { cardRect.width.toDp() })
        } else {
            Modifier.width(previewWidth)
        }

        Column(
            modifier = contentModifier,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black)
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(18.dp))
            ) {
                val url = trailerUrl
                when {
                    !url.isNullOrBlank() && dataWarningAccepted -> {
                        TrailerPlayerSurface(
                            trailerUrl = url,
                            modifier = Modifier.fillMaxSize(),
                            startMuted = true,
                            autoPlay = true,
                            posterUrl = item.posterUrl,
                            showBuiltInTopChrome = false
                        )
                    }

                    !url.isNullOrBlank() && !dataWarningAccepted -> {
                        // Mobile data: tell the user how much data the trailer will use.
                        val mb = estimatedMb ?: DEFAULT_TRAILER_MB
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Trailer uses about $mb MB of mobile data",
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Play",
                                    color = Color.Black,
                                    fontSize = 12.5.sp,
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(Color.White)
                                        .clickable { dataWarningAccepted = true }
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                                Text(
                                    text = "Cancel",
                                    color = Color.White,
                                    fontSize = 12.5.sp,
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(Color.White.copy(alpha = 0.16f))
                                        .clickable { onDismiss() }
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    else -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isResolving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    color = Color.White,
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Text(
                                    text = "No preview available",
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 13.sp,
                                    fontFamily = AppFontFamily
                                )
                            }
                        }
                    }
                }
            }
            Text(
                text = item.title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = AppFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Fallback estimate when the trailer size cannot be probed: ~2 min at 2.2 Mbps. */
private const val DEFAULT_TRAILER_MB = 33

/** Reads the trailer's Content-Length (HEAD) and returns it rounded up to MB. */
private fun probeTrailerSizeMb(url: String): Int? = runCatching {
    val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()
    client.newCall(Request.Builder().url(url).head().build()).execute().use { resp ->
        val len = resp.header("Content-Length")?.toLongOrNull() ?: return@use null
        if (len <= 0L) null else ((len + 1024 * 1024 - 1) / (1024 * 1024)).toInt()
    }
}.getOrNull()
