package com.primebox.app.pro.ui.longpress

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
                posterUrl = item.posterUrl ?: item.backdropUrl,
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
}

/** Full-screen scrim with a centred 16:9 muted trailer preview for the held card. */
@Composable
fun HoldPreviewOverlay(
    request: HoldPreviewRequest,
    onDismiss: () -> Unit
) {
    val item = request
    var trailerUrl by remember(item.id) { mutableStateOf<String?>(item.trailerUrl) }
    var isResolving by remember(item.id) { mutableStateOf(item.trailerUrl.isNullOrBlank()) }

    LaunchedEffect(item.id) {
        if (trailerUrl.isNullOrBlank()) {
            trailerUrl = runCatching {
                ProviderRepository.Default.getDetails(item.id, item.type).trailerUrl
            }.getOrNull()
        }
        isResolving = false
    }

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
        Column(
            modifier = Modifier.width(previewWidth),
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
                if (!url.isNullOrBlank()) {
                    TrailerPlayerSurface(
                        trailerUrl = url,
                        modifier = Modifier.fillMaxSize(),
                        startMuted = true,
                        autoPlay = true,
                        posterUrl = item.posterUrl ?: item.backdropUrl,
                        showBuiltInTopChrome = false
                    )
                } else {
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
