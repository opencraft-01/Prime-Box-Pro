package com.primebox.app.pro.ui.library.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.primebox.app.pro.ui.details.sheets.MediaDetailsActionSheet
import com.primebox.app.pro.ui.details.sheets.MediaDetailsActionSheetState
import com.primebox.app.pro.ui.details.sheets.MediaDetailsActionSheetCallbacks
import com.primebox.app.pro.ui.details.sheets.SheetScreen
import dev.chrisbanes.haze.HazeState

/**
 * Bottom sheet allowing users to add movies and shows to their custom playlists,
 * or create a new playlist on the fly.
 * Delegates to the unified frosted glass MediaDetailsActionSheet.
 */
data class AddToPlaylistSheetState(
    val mediaId: String,
    val title: String,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val isTvSeries: Boolean = false,
    val year: Int? = null,
    val durationMinutes: Int? = null,
    val provider: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val episodeTitle: String? = null,
    val episodeData: String? = null,
    val hazeState: HazeState? = null
)

data class AddToPlaylistSheetCallbacks(
    val onDismiss: () -> Unit,
    val onPlaylistAction: ((message: String) -> Unit)? = null
)

@Composable
fun AddToPlaylistSheet(
    state: AddToPlaylistSheetState,
    callbacks: AddToPlaylistSheetCallbacks,
    modifier: Modifier = Modifier
) {
    val mediaId = state.mediaId
    val title = state.title
    val posterUrl = state.posterUrl
    val backdropUrl = state.backdropUrl
    val isTvSeries = state.isTvSeries
    val year = state.year
    val provider = state.provider
    val seasonNumber = state.seasonNumber
    val episodeNumber = state.episodeNumber
    val episodeTitle = state.episodeTitle
    val episodeData = state.episodeData
    val hazeState = state.hazeState
    val onDismiss = callbacks.onDismiss
    val onPlaylistAction = callbacks.onPlaylistAction
    MediaDetailsActionSheet(
        state = MediaDetailsActionSheetState(
            mediaId = mediaId,
            title = title,
            posterUrl = posterUrl,
            backdropUrl = backdropUrl,
            isTvSeries = isTvSeries,
            year = year,
            provider = provider,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            episodeTitle = episodeTitle,
            episodeData = episodeData,
            initialScreen = SheetScreen.ADD_TO_PLAYLIST,
            hazeState = hazeState,
        ),
        callbacks = MediaDetailsActionSheetCallbacks(
            onPlaylistAction = onPlaylistAction,
            onDismiss = onDismiss,
        ),
        modifier = modifier
    )
}
