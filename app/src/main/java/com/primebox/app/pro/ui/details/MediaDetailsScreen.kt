package com.primebox.app.pro.ui.details

import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.async
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.flow.first
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import android.net.ConnectivityManager
import android.os.PowerManager
import androidx.compose.material.icons.Icons
import com.primebox.app.pro.ui.icons.LucideIcons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeMute
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.CastConnected
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.MoreVert
import com.primebox.app.pro.download.DownloadItem
import com.primebox.app.pro.download.DownloadRepository
import com.primebox.app.pro.download.DownloadState
import com.primebox.app.pro.ui.details.downloads.BatchDownloadState
import com.primebox.app.pro.ui.details.downloads.MultiEpisodeDownloadSheet
import com.primebox.app.pro.data.recommender.PendingRecommenderLaunch
import com.primebox.app.pro.data.recommender.RecommenderLaunchIntent
import com.primebox.app.pro.data.recommender.SeedMediaItem
import com.primebox.app.pro.ui.theme.LocalReduceMotion
import com.primebox.app.pro.ui.details.sheets.MediaDetailsActionSheet
import com.primebox.app.pro.ui.details.sheets.MediaDetailsActionSheetState
import com.primebox.app.pro.ui.details.sheets.MediaDetailsActionSheetCallbacks
import com.primebox.app.pro.ui.details.sheets.SheetScreen
import com.primebox.app.pro.ui.library.components.AddToPlaylistSheet
import com.primebox.app.pro.ui.library.components.AddToPlaylistSheetState
import com.primebox.app.pro.ui.library.components.AddToPlaylistSheetCallbacks
import com.primebox.app.pro.ui.library.sanitizeTitle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primebox.app.pro.ui.components.VelvetAlertDialog
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import com.primebox.app.pro.R
import com.primebox.app.pro.core.model.CastMember
import com.primebox.app.pro.core.model.EpisodeItem
import com.primebox.app.pro.core.model.MediaDetail
import com.primebox.app.pro.core.model.MediaItem
import com.primebox.app.pro.core.model.MediaTrailer
import com.primebox.app.pro.core.model.MediaType
import com.primebox.app.pro.data.local.PlaybackHistoryEntity
import com.primebox.app.pro.data.preferences.EpisodeLayoutStyle
import com.primebox.app.pro.data.preferences.PreferencesRepository
import com.primebox.app.pro.data.preferences.MediaDetailsLayoutStyle
import com.primebox.app.pro.data.preferences.GlassStyle
import com.primebox.app.pro.ui.components.AnchoredInWindowGlassPopup
import com.primebox.app.pro.ui.components.AppAsyncImage
import com.primebox.app.pro.ui.components.AppTabRow
import com.primebox.app.pro.ui.navigation.detailTransformTarget
import com.primebox.app.pro.ui.components.EuthopiarHeaderBackdrop
import com.primebox.app.pro.ui.components.EuthopiarStickyHeaderBar
import com.primebox.app.pro.ui.components.HeaderGlassActionButton
import com.primebox.app.pro.ui.components.LocalSnackbarController
import com.primebox.app.pro.ui.components.ContentRatingBadge
import com.primebox.app.pro.ui.components.ErrorState
import com.primebox.app.pro.ui.components.MetaLine
import com.primebox.app.pro.ui.components.PosterCard
import com.primebox.app.pro.ui.components.PrimaryButton
import com.primebox.app.pro.ui.components.ProgressBarThin
import com.primebox.app.pro.ui.components.QualityBadge
import com.primebox.app.pro.ui.components.rememberPosterTint
import com.primebox.app.pro.ui.components.tvFocusable
import com.primebox.app.pro.ui.components.TrailerPlayerSurface
import com.primebox.app.pro.ui.theme.adaptiveGlassPressable
import com.primebox.app.pro.ui.theme.adaptiveGlassSurface
import com.primebox.app.pro.ui.theme.animateLiquidPressProgress
import com.primebox.app.pro.ui.theme.appleFrostedEdgeIllumination
import com.primebox.app.pro.ui.theme.glassElevationShadow
import com.primebox.app.pro.ui.theme.rememberLiquidPressState
import com.primebox.app.pro.ui.theme.Accent
import com.primebox.app.pro.ui.theme.AppFontFamily
import com.primebox.app.pro.ui.theme.AppTypography
import com.primebox.app.pro.ui.theme.Background
import com.primebox.app.pro.ui.theme.Dimens
import com.primebox.app.pro.ui.theme.Error
import com.primebox.app.pro.ui.theme.EuthopiarColors
import com.primebox.app.pro.ui.theme.EuthopiarGlassTokens
import com.primebox.app.pro.ui.theme.EuthopiarHeaderTokens
import com.primebox.app.pro.ui.theme.EuthopiarLiquidGlassTokens
import com.primebox.app.pro.ui.theme.EuthopiarMotionTokens
import com.primebox.app.pro.ui.theme.GlassDefaults
import com.primebox.app.pro.ui.theme.HairlineWidth
import com.primebox.app.pro.ui.theme.LiquidGlassVariant
import com.primebox.app.pro.ui.theme.LocalGlassStyle
import com.primebox.app.pro.ui.theme.LocalLiquidLightState
import com.primebox.app.pro.ui.theme.LocalUiBlurEnabled
import com.primebox.app.pro.ui.theme.euthopiarGlassCard
import com.primebox.app.pro.ui.theme.liquidBackdropSource
import com.primebox.app.pro.ui.theme.liquidButtonIconMotion
import com.primebox.app.pro.ui.theme.liquidGlassButtonEdgeOverlay
import com.primebox.app.pro.ui.theme.rememberActiveScreenLiquidBackdropController
import com.primebox.app.pro.ui.theme.Motion
import com.primebox.app.pro.ui.theme.Outline
import com.primebox.app.pro.ui.theme.ShapeCard
import com.primebox.app.pro.ui.theme.ShapeFull
import com.primebox.app.pro.ui.theme.ShapeL
import com.primebox.app.pro.ui.theme.ShapeM
import com.primebox.app.pro.ui.theme.ShapeS
import com.primebox.app.pro.ui.theme.Success
import com.primebox.app.pro.ui.theme.SurfaceHigh
import com.primebox.app.pro.ui.theme.SurfaceLow
import com.primebox.app.pro.ui.theme.SurfaceMid
import com.primebox.app.pro.ui.theme.TextPrimary
import com.primebox.app.pro.ui.theme.TextSecondary
import com.primebox.app.pro.ui.theme.TextWhite54
import com.primebox.app.pro.ui.theme.TextWhite72
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.FastOutSlowInEasing
import com.primebox.app.pro.ui.theme.LocalAmoledMode
import com.primebox.app.pro.ui.theme.LocalWindowDimensions
import com.primebox.app.pro.ui.theme.TextTertiary
import com.primebox.app.pro.ui.theme.adaptiveHorizontalSafePadding
import com.primebox.app.pro.ui.theme.isLowEndHardware
import com.primebox.app.pro.ui.theme.pressable
import com.primebox.app.pro.ui.theme.rememberWindowDimensions
import com.primebox.app.pro.ui.theme.tabularNumbers
import com.primebox.app.pro.ui.util.TrimTransparentTransformation
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import com.primebox.app.pro.ui.longpress.LocalLongPressHazeState
import android.os.Build
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import com.primebox.app.pro.ui.components.formatImdbScoreValue
import com.primebox.app.pro.ui.theme.AppSmallFontFamily

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.animation.ExperimentalAnimationApi::class)
@Composable
fun MediaDetailsScreen(
    mediaId: String,
    provider: String? = null,
    type: String? = null,
    initialTitle: String? = null,
    initialPosterUrl: String? = null,
    initialLogoUrl: String? = null,
    depth: Int = 1,
    onBack: () -> Unit,
    onCloseToRoot: (() -> Unit)? = null,
    onPlayMedia: (detail: MediaDetail, episode: EpisodeItem?) -> Unit = { _, _ -> },
    onNavigateToMedia: ((MediaItem) -> Unit)? = null,
    onNavigateToSearch: ((String) -> Unit)? = null,
    onNavigateToPluginManager: (() -> Unit)? = null,
    onOpenRecommender: (() -> Unit)? = null,
    viewModel: MediaDetailsViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val pluginService = remember { com.primebox.app.pro.app.plugin.PluginRepositoryService.getInstance(context) }
    val installedPlugins by pluginService.installedPluginsFlow.collectAsState()
    val addonRepo = remember { com.primebox.app.pro.core.addons.AddonRepository.getInstance(context) }
    val addonState by addonRepo.uiState.collectAsState()
    var showNoPluginsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        // Prewarm touches SharedPreferences and starts the engine: keep it off the frame thread.
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.primebox.app.pro.core.p2p.P2pStreamingEngine.prewarmEngine(context)
        }
    }

    val hasAnyStreamProviders = remember(installedPlugins, addonState.addons) {
        installedPlugins.any { it.isEnabled } || addonState.addons.any { addon ->
            addon.enabled &&
                addon.manifestUrl != com.primebox.app.pro.core.addons.AddonRepository.DEFAULT_CATALOG_MANIFEST_URL &&
                addon.manifestUrl != com.primebox.app.pro.core.addons.AddonRepository.DEFAULT_OPENSUBTITLES_MANIFEST_URL
        }
    }

    var isNavigatingAway by remember { mutableStateOf(false) }
    val lastNavTime = remember { longArrayOf(0L) }
    val safeNavigate: (() -> Unit) -> Unit = remember {
        { action ->
            val now = android.os.SystemClock.elapsedRealtime()
            if (now - lastNavTime[0] >= 500L) {
                lastNavTime[0] = now
                isNavigatingAway = true
                action()
            }
        }
    }

    var showPlaySheet by remember { mutableStateOf(false) }
    var playSheetEpisode by remember { mutableStateOf<EpisodeItem?>(null) }
    // Administrators pick a source first; everyone else goes straight to the player.
    val handlePlayRequest: (detail: MediaDetail, episode: EpisodeItem?) -> Unit = { d, ep ->
        if (com.primebox.app.pro.data.AdminGate.isAdmin(context)) {
            playSheetEpisode = ep
            showPlaySheet = true
        } else {
            safeNavigate { onPlayMedia(d, ep) }
        }
    }
    BackHandler(onBack = { safeNavigate(onBack) })
    val windowDims = rememberWindowDimensions()
    val parsedType = remember(type) {
        when (type?.uppercase()) {
            "TV_SERIES" -> MediaType.TV_SERIES
            "ANIME" -> MediaType.ANIME
            "LIVE_TV", "CHANNEL", "TV_CHANNEL", "LIVE" -> MediaType.LIVE_TV
            else -> MediaType.MOVIE
        }
    }

    LaunchedEffect(mediaId, provider, parsedType, initialTitle, initialPosterUrl, initialLogoUrl) {
        viewModel.loadDetails(
            mediaId = mediaId,
            provider = provider,
            type = parsedType,
            fallbackTitle = initialTitle,
            fallbackPosterUrl = initialPosterUrl,
            fallbackLogoUrl = initialLogoUrl
        )
    }

    val uiState by viewModel.uiState.collectAsState()
    val selectedSeason by viewModel.selectedSeason.collectAsState()
    val isWatchlist by viewModel.isWatchlist.collectAsState()
    val watchlistStatus by viewModel.watchlistStatus.collectAsState()
    val latestPlayback by viewModel.latestPlayback.collectAsState()
    val episodePlaybackMap by viewModel.episodePlaybackMap.collectAsState()
    val castMembers by viewModel.cast.collectAsState()
    val trailers by viewModel.trailers.collectAsState()
    val providerBranding by viewModel.providerBranding.collectAsState()
    val castDialogState by viewModel.castDialogState.collectAsState()
    var activeTrailer by remember { mutableStateOf<MediaTrailer?>(null) }
    var isTrailerOverlayMounted by remember { mutableStateOf(false) }
    var isQuickSearchExpanded by remember { mutableStateOf(false) }
    val batchDownloadState by viewModel.batchDownloadState.collectAsState()
    val selectedAudioType by viewModel.selectedAudioType.collectAsState()
    val isInPlaylist by viewModel.isInPlaylist.collectAsState()
    val snackbarController = LocalSnackbarController.current
    LaunchedEffect(viewModel, snackbarController) {
        viewModel.batchNotices.collect { msg ->
            snackbarController.show(msg)
        }
    }
    val prefsRepo = remember(context) { PreferencesRepository.getInstance(context.applicationContext) }
    val detailsLayoutStyle by prefsRepo.mediaDetailsLayoutStyle.collectAsState(
        initial = prefsRepo.cachedMediaDetailsLayoutStyle
    )
    val episodeLayoutStyle by prefsRepo.episodeLayoutStyle.collectAsState(
        initial = prefsRepo.cachedEpisodeLayoutStyle
    )
    val downloadRepository = remember { DownloadRepository.getInstance(context) }
    val downloads by downloadRepository.downloads.collectAsState()

    val detailsHazeState = rememberHazeState()

    var showSeasonSheet by remember { mutableStateOf(false) }
    var selectedChunkIndex by remember(mediaId, selectedSeason) { mutableIntStateOf(0) }
    var showDownloadSheet by remember { mutableStateOf(false) }
    var showBatchDownloadSheet by remember { mutableStateOf(false) }
    var showWatchlistSheet by remember { mutableStateOf(false) }
    var showAddToPlaylistSheet by remember { mutableStateOf(false) }
    var selectedEpisodeForPlaylist by remember { mutableStateOf<EpisodeItem?>(null) }
    var selectedRelatedMediaForPlaylist by remember { mutableStateOf<com.primebox.app.pro.core.model.MediaItem?>(null) }
    var showTrailerDialog by remember { mutableStateOf(false) }
    var episodeToDownload by remember { mutableStateOf<EpisodeItem?>(null) }

    var showTvCompanionSheet by remember { mutableStateOf(false) }
    var pendingTvHandoff by remember { mutableStateOf<com.primebox.app.pro.data.tv.TvHandoffPayload?>(null) }
    val tvCoroutineScope = rememberCoroutineScope()
    val tvManager = remember { com.primebox.app.pro.data.tv.TvCompanionManager.getInstance(context) }
    val tvConnState by tvManager.connectionState.collectAsState()
    val connectedTv by tvManager.connectedTv.collectAsState()
    val isTvConnected = tvConnState == com.primebox.app.pro.data.tv.TvConnectionState.CONNECTED
    val openPlayOnTv: (
        com.primebox.app.pro.core.model.MediaDetail,
        EpisodeItem?,
        com.primebox.app.pro.data.local.PlaybackHistoryEntity?,
        Boolean
    ) -> Unit = { detailItem, targetEp, resumePlayback, autoSendIfConnected ->
        val activeProfileId = com.primebox.app.pro.data.profile.ProfileManager
            .getInstance(context)
            .activeProfile
            .value
            .id
            .ifBlank { "default_user" }
        val payload = com.primebox.app.pro.data.tv.TvHandoffPayload(
            action = "play",
            mediaId = detailItem.id,
            title = detailItem.title,
            mediaType = detailItem.type.name,
            provider = provider,
            episodeData = targetEp?.data,
            episodeTitle = targetEp?.title,
            seasonNumber = targetEp?.seasonNumber,
            episodeNumber = targetEp?.episodeNumber,
            positionMs = resumePlayback?.currentPositionMs ?: 0L,
            durationMs = resumePlayback?.durationMs ?: 0L,
            posterUrl = detailItem.posterUrl ?: detailItem.backdropUrl,
            backdropUrl = detailItem.backdropUrl ?: detailItem.posterUrl,
            profileId = activeProfileId
        )
        val epTag = com.primebox.app.pro.data.tv.TvCompanionProtocol.formatEpisodeTag(
            targetEp?.seasonNumber,
            targetEp?.episodeNumber
        )
        val handoffLabel = if (epTag != null) "${detailItem.title} · $epTag" else detailItem.title
        if (autoSendIfConnected && isTvConnected) {
            pendingTvHandoff = null
            tvCoroutineScope.launch {
                val res = tvManager.playOnTv(payload)
                if (res.isSuccess) {
                    val tvName = connectedTv?.name ?: "PrimeBox Pro TV"
                    snackbarController.show("Playing \"$handoffLabel\" on $tvName")
                } else {
                    pendingTvHandoff = payload
                    snackbarController.show(res.exceptionOrNull()?.message ?: "Could not reach PrimeBox Pro TV")
                    showTvCompanionSheet = true
                }
            }
        } else {
            pendingTvHandoff = payload
            showTvCompanionSheet = true
        }
    }

    val connectivityManager = remember { context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager }
    val isMetered = try { connectivityManager?.isActiveNetworkMetered == true } catch (_: Exception) { false }
    val powerManager = remember { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    val isPowerSaver = try { powerManager?.isPowerSaveMode == true } catch (_: Exception) { false }

    var isAmbientMuted by remember { mutableStateOf(true) }
    var isTrailerPlaybackActive by remember { mutableStateOf(false) }
    var isBackdropTrailerEnabled by remember(mediaId) { mutableStateOf(true) }
    var hasTrailerFailed by remember(mediaId) { mutableStateOf(false) }

    LaunchedEffect(mediaId) {
        isTrailerPlaybackActive = false
        isBackdropTrailerEnabled = true
        hasTrailerFailed = false
    }

    val coroutineScope = rememberCoroutineScope()

    val isAmoled = LocalAmoledMode.current
    val screenBg = if (isAmoled) Color.Black else Background

    val rootReduceMotion = LocalReduceMotion.current

    val sharedCtx = com.primebox.app.pro.ui.navigation.LocalSharedCtx.current
    val transformKey = rememberSaveable(mediaId) {
        com.primebox.app.pro.ui.navigation.ContainerTaps.keyFor(mediaId)
    }
    val openedFromCard = rememberSaveable(mediaId) {
        com.primebox.app.pro.ui.navigation.ContainerTaps.isFromCard(mediaId)
    }
    // Building the full page mid-animation drops frames, so it waits until the page has opened.
    val pageTransition = sharedCtx?.av?.transition
    // Saveable: coming back from the player must show the page at once, not the loader again.
    var pageSettled by rememberSaveable(mediaId) { mutableStateOf(pageTransition == null) }
    LaunchedEffect(pageTransition) {
        if (!pageSettled && pageTransition != null) {
            kotlinx.coroutines.withTimeoutOrNull(900L) {
                androidx.compose.runtime.snapshotFlow {
                    pageTransition.currentState == androidx.compose.animation.EnterExitState.Visible &&
                        !pageTransition.isRunning
                }.first { it }
            }
            pageSettled = true
        }
    }
    val loaded = uiState
    // Fetch the header art and title logo first, so the page arrives whole instead of in pieces.
    var artReady by rememberSaveable(mediaId) { mutableStateOf(false) }
    val artContext = LocalContext.current
    val successDetail = (loaded as? MediaDetailsUiState.Success)?.detail
    LaunchedEffect(successDetail?.id, pageSettled) {
        if (successDetail != null && pageSettled && !artReady) {
            kotlinx.coroutines.withTimeoutOrNull(700L) {
                val loader = coil3.SingletonImageLoader.get(artContext)
                kotlinx.coroutines.coroutineScope {
                    listOfNotNull(
                        successDetail.backdropUrl ?: successDetail.posterUrl,
                        successDetail.logoUrl
                    ).map { url ->
                        async { loader.execute(ImageRequest.Builder(artContext).data(url).build()) }
                    }.awaitAll()
                }
            }
            artReady = true
        }
    }
    val displayState = if (loaded is MediaDetailsUiState.Success && !artReady) {
        MediaDetailsUiState.Loading(
            title = initialTitle,
            posterUrl = initialPosterUrl,
            logoUrl = initialLogoUrl ?: loaded.detail.logoUrl
        )
    } else {
        loaded
    }
    CompositionLocalProvider(LocalLongPressHazeState provides detailsHazeState) {
        Box(
            modifier = modifier
                .fillMaxSize()
                // Target side of the container transform: the thumbnail grows into this page.
                .let { base ->
                    base.detailTransformTarget(
                        ctx = sharedCtx,
                        key = transformKey
                    )
                }
                // Inside the transform: painted before it, this covered the whole screen in black.
                .background(screenBg)
        ) {
            AnimatedContent(
                targetState = displayState,
                transitionSpec = {
                    if (rootReduceMotion) {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                        (fadeIn(tween(420, delayMillis = 60)) +
                            slideInVertically(tween(480, easing = Motion.EaseOutQuint)) { it / 24 }) togetherWith
                            fadeOut(tween(260))
                    }
                },
                contentKey = { it::class },
                label = "MediaDetailsTransition"
            ) { state ->
            when (state) {
                is MediaDetailsUiState.Loading -> {
                    val resolvedLogo = state.logoUrl
                        ?: initialLogoUrl
                        ?: com.primebox.app.pro.core.util.TmdbBridge.getCachedLogo(
                            mediaId,
                            parsedType == MediaType.TV_SERIES || parsedType == MediaType.ANIME
                        )
                    MediaDetailsLoadingView(
                        title = state.title ?: initialTitle,
                        posterUrl = state.posterUrl ?: initialPosterUrl,
                        logoUrl = resolvedLogo,
                        screenBg = screenBg,
                        onBack = onBack,
                        heroPosterUrl = initialPosterUrl.takeIf { openedFromCard && !windowDims.isWideViewport },
                        settled = pageSettled
                    )
                }

                is MediaDetailsUiState.Error -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        ErrorState(
                            error = state.error,
                            onRetry = { viewModel.retry() }
                        )
                    }
                }

                is MediaDetailsUiState.Success -> {
                    val detail = state.detail
                    val isLiveTv = isLiveTvDetail(detail)
                    val isTv = !isLiveTv && (detail.type == MediaType.TV_SERIES || detail.type == MediaType.ANIME)

                    // Target episode and resume point calculation
                    val (targetEpisodeForPlay, resumePlaybackForPlay) = remember(detail, selectedSeason, episodePlaybackMap, latestPlayback) {
                        PlaybackTargetHelper.resolveDetailsPlaybackTarget(
                            detail = detail,
                            selectedSeason = selectedSeason,
                            episodePlaybackMap = episodePlaybackMap,
                            latestPlayback = latestPlayback
                        )
                    }

                    // Episode pagination / chunking (max 20 episodes displayed at a time in the See All sheet)
                    val lazySeasonEpisodes = remember(detail.episodes, selectedSeason) {
                        detail.episodes.filter { it.seasonNumber == (selectedSeason ?: 1) }
                    }
                    val chunkSize = 20
                    val totalEpisodes = lazySeasonEpisodes.size
                    val isChunked = totalEpisodes > chunkSize
                    val chunkCount = if (isChunked) (totalEpisodes + chunkSize - 1) / chunkSize else 1
                    val safeChunkIndex = selectedChunkIndex.coerceIn(0, (chunkCount - 1).coerceAtLeast(0))

                    val episodeDownloadMap = remember(downloads, detail.id, detail.title) {
                        val byId = HashMap<String, DownloadItem>()
                        val bySeasonEp = HashMap<Pair<Int, Int>, DownloadItem>()
                        for (d in downloads) {
                            if (d.episodeId != null) byId[d.episodeId] = d
                            if (d.seasonNumber != null && d.episodeNumber != null &&
                                (d.mediaId == detail.id || d.title.contains(detail.title, ignoreCase = true))
                            ) {
                                bySeasonEp[d.seasonNumber to d.episodeNumber] = d
                            }
                        }
                        byId to bySeasonEp
                    }

                    if (windowDims.isWideViewport) {
                        // Wide Horizontal Viewport (Tablet / Foldable / Landscape Phone): Two-Column Split Layout
                        val configuration = LocalConfiguration.current
                        val areTabletOverlaysClosed = !showTrailerDialog &&
                            !isTrailerOverlayMounted &&
                            castDialogState is CastDialogState.Hidden
                        val canPlayAmbientTrailer = !hasTrailerFailed &&
                            isBackdropTrailerEnabled &&
                            !detail.trailerUrl.isNullOrBlank() &&
                            !isMetered &&
                            !isPowerSaver &&
                            areTabletOverlaysClosed &&
                            !isNavigatingAway

                        val splitPadding = if (windowDims.isCompactHeight) Dimens.spacing16 else Dimens.spacing24
                        val detailsBackdropController = rememberActiveScreenLiquidBackdropController()

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .adaptiveHorizontalSafePadding(includeRailClearance = false),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            val isCompactSplit = windowDims.widthDp < 840.dp
                            Row(
                                modifier = Modifier
                                    .widthIn(max = Dimens.maxSplitLayoutWidth)
                                    .fillMaxSize()
                                    .hazeSource(state = detailsHazeState)
                                    .liquidBackdropSource(detailsBackdropController, active = detailsBackdropController != null)
                                    .background(screenBg)
                            ) {
                                // Left Column: Artwork, Header, Play, Overview
                                val leftScrollState = rememberScrollState()
                                Column(
                                    modifier = Modifier
                                        .weight(if (isCompactSplit) 0.42f else 0.44f)
                                        .fillMaxHeight()
                                        .verticalScroll(leftScrollState)
                                        .statusBarsPadding()
                                        .navigationBarsPadding()
                                        .padding(splitPadding)
                                ) {
                                    val isKeyArtStageTablet = detailsLayoutStyle == MediaDetailsLayoutStyle.KEY_ART_STAGE
                                    var isKeyArtTabletTrailerExpanded by remember(mediaId) { mutableStateOf(false) }
                                    LaunchedEffect(
                                        isKeyArtStageTablet,
                                        isTrailerPlaybackActive,
                                        canPlayAmbientTrailer,
                                        areTabletOverlaysClosed,
                                        isNavigatingAway,
                                        isBackdropTrailerEnabled,
                                        hasTrailerFailed
                                    ) {
                                        if (!isKeyArtStageTablet || !isBackdropTrailerEnabled || hasTrailerFailed) {
                                            isKeyArtTabletTrailerExpanded = false
                                        } else if (isNavigatingAway || !areTabletOverlaysClosed) {
                                            // Keep current artwork frozen while navigating away or overlays are open
                                        } else {
                                            isKeyArtTabletTrailerExpanded = isTrailerPlaybackActive && canPlayAmbientTrailer
                                        }
                                    }
                                    val tabletHeroHeight = if (isKeyArtStageTablet) {
                                        if (windowDims.isCompactHeight) {
                                            (configuration.screenHeightDp * 0.48f).coerceIn(224f, 256f).dp
                                        } else {
                                            (configuration.screenHeightDp * 0.42f).coerceIn(280f, 360f).dp
                                        }
                                    } else null
                                    DetailsBackdropHero(
                                        backdropUrl = detail.backdropUrl ?: detail.posterUrl,
                                        posterUrl = if (isKeyArtStageTablet) (detail.posterUrl ?: detail.backdropUrl) else null,
                                        showBackdropLayer = !isKeyArtStageTablet || isKeyArtTabletTrailerExpanded,
                                        logoUrl = detail.logoUrl,
                                        title = detail.title,
                                        titleForFallback = if (isKeyArtStageTablet) null else detail.title,
                                        trailerUrl = detail.trailerUrl,
                                        canPlayTrailer = canPlayAmbientTrailer,
                                        isMuted = isAmbientMuted,
                                        onPlaybackActive = { isTrailerPlaybackActive = it },
                                        onPlaybackError = {
                                            hasTrailerFailed = true
                                            isTrailerPlaybackActive = false
                                        },
                                        mediaId = detail.id,
                                        onHeroClick = if (!detail.trailerUrl.isNullOrBlank() && !hasTrailerFailed) {
                                            { isBackdropTrailerEnabled = !isBackdropTrailerEnabled }
                                        } else null,
                                        showMuteButton = !hasTrailerFailed && isBackdropTrailerEnabled && isTrailerPlaybackActive,
                                        onToggleMute = { isAmbientMuted = !isAmbientMuted },
                                        hasFailed = hasTrailerFailed,
                                        screenBg = screenBg,
                                        heroHeightOverride = tabletHeroHeight,
                                        strongTopScrim = isKeyArtStageTablet,
                                        captionOverlay = if (isKeyArtStageTablet) {
                                            {
                                                KeyArtStageHeroCaption(
                                                    detail = detail,
                                                    cleanTitle = sanitizeTitle(detail.title),
                                                    alphaProvider = { 1f }
                                                )
                                            }
                                        } else null
                                    )

                                    Spacer(modifier = Modifier.height(Dimens.spacing16))

                                    val handleTabletDownload: () -> Unit = {
                                        episodeToDownload = if (isTv) {
                                            targetEpisodeForPlay ?: selectedSeason?.let { s ->
                                                detail.episodes.firstOrNull { it.seasonNumber == s }
                                            } ?: detail.episodes.firstOrNull() ?: EpisodeItem(
                                                id = "${detail.id}:1:1",
                                                title = context.getString(R.string.details_episode_number, 1),
                                                seasonNumber = 1,
                                                episodeNumber = 1,
                                                data = "${detail.id}:1:1"
                                            )
                                        } else null
                                        showDownloadSheet = true
                                    }
                                    val handleTabletShare: () -> Unit = {
                                        val shareYear = if (detail.year != null && detail.year != 0) " (${detail.year})" else ""
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            setType("text/plain")
                                            putExtra(Intent.EXTRA_SUBJECT, detail.title)
                                            putExtra(
                                                Intent.EXTRA_TEXT,
                                                context.getString(R.string.details_share_text, detail.title, shareYear)
                                            )
                                        }
                                        context.startActivity(
                                            Intent.createChooser(
                                                shareIntent,
                                                context.getString(R.string.details_share_chooser, detail.title)
                                            )
                                        )
                                    }
                                    val handleTabletTv: () -> Unit = {
                                        openPlayOnTv(
                                            detail,
                                            targetEpisodeForPlay,
                                            resumePlaybackForPlay,
                                            !isTv
                                        )
                                    }
                                    val resolvedTabletActions = rememberResolvedDetailsActionState(
                                        detail = detail,
                                        targetEpisode = targetEpisodeForPlay,
                                        isInWatchlist = isWatchlist,
                                        watchlistStatus = watchlistStatus,
                                        downloads = downloads,
                                        onDownload = handleTabletDownload,
                                        onShowMessage = { snackbarController.show(it) }
                                    )

                                    AnimatedContent(
                                        targetState = detailsLayoutStyle,
                                        transitionSpec = {
                                            if (rootReduceMotion) {
                                                fadeIn(snap()) togetherWith fadeOut(snap())
                                            } else {
                                                fadeIn(tween(180, easing = Motion.EaseOutQuint)) togetherWith
                                                    fadeOut(tween(120, easing = Motion.DrawerCurve))
                                            }
                                        },
                                        label = "tabletDetailsLayoutPresetTransition"
                                    ) { activeStyle ->
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            if (activeStyle == MediaDetailsLayoutStyle.CLASSIC) {
                                                DetailsTitleHeader(
                                                    title = detail.title,
                                                    logoUrl = detail.logoUrl
                                                )

                                                Spacer(modifier = Modifier.height(Dimens.spacing8))

                                                DetailsMetaBlock(detail = detail)

                                                Spacer(modifier = Modifier.height(Dimens.spacing16))

                                                DetailsActionBlock(
                                                    detail = detail,
                                                    targetEpisode = targetEpisodeForPlay,
                                                    latestPlayback = resumePlaybackForPlay,
                                                    isInWatchlist = isWatchlist,
                                                    watchlistStatus = watchlistStatus,
                                                    isInPlaylist = isInPlaylist,
                                                    downloads = downloads,
                                                    hasStreamEngine = hasAnyStreamProviders,
                                                    onPlay = { handlePlayRequest(detail, targetEpisodeForPlay) },
                                                    onWatchlist = { showWatchlistSheet = true },
                                                    onDownload = handleTabletDownload,
                                                    onShare = handleTabletShare,
                                                    onTrailer = null,
                                                    onPlaylist = { showAddToPlaylistSheet = true },
                                                    onPlayOnTv = handleTabletTv,
                                                    isTvConnected = isTvConnected,
                                                    onShowMessage = { snackbarController.show(it) }
                                                )

                                                Spacer(modifier = Modifier.height(Dimens.spacing16))

                                                ExpandableOverview(overview = detail.synopsis)
                                            } else {
                                                val actionState = remember(resumePlaybackForPlay, detail.type) {
                                                    PlaybackTargetHelper.resolveActionState(resumePlaybackForPlay, detail.type)
                                                }
                                                val resumeState = actionState as? PlaybackActionState.Resume
                                                MediaDetailsPresetBlock(
                                                    style = activeStyle,
                                                    detail = detail,
                                                    cleanTitle = sanitizeTitle(detail.title),
                                                    primaryLabel = if (isLiveTv) {
                                                        stringResource(R.string.playback_watch_live)
                                                    } else {
                                                        actionState.localizedLabel()
                                                    },
                                                    resumeProgress = if (!isLiveTv) resumeState?.progress else null,
                                                    resumeMinutesLeft = if (!isLiveTv) resumeState?.minutesLeft else null,
                                                    isInWatchlist = isWatchlist,
                                                    isInPlaylist = isInPlaylist,
                                                    isTvConnected = isTvConnected,
                                                    hasStreamEngine = hasAnyStreamProviders,
                                                    onPlay = { handlePlayRequest(detail, targetEpisodeForPlay) },
                                                    onWatchlist = { showWatchlistSheet = true },
                                                    onPlaylist = { showAddToPlaylistSheet = true },
                                                    onDownload = resolvedTabletActions.onDownloadClick,
                                                    onShare = handleTabletShare,
                                                    onPlayOnTv = handleTabletTv,
                                                    alphaProvider = { 1f },
                                                    downloadLabel = resolvedTabletActions.downloadLabel,
                                                    downloadIcon = resolvedTabletActions.downloadIcon,
                                                    isDownloadActive = resolvedTabletActions.isDownloading ||
                                                        resolvedTabletActions.isPaused ||
                                                        resolvedTabletActions.isDownloaded,
                                                    watchlistLabel = resolvedTabletActions.watchlistLabel
                                                )
                                            }
                                        }
                                    }
                                }

                                // Right Column: Continuous single-scroll v7 flow (no tab bar)
                                val rightScrollState = rememberScrollState()
                                Column(
                                    modifier = Modifier
                                        .weight(if (isCompactSplit) 0.58f else 0.56f)
                                        .fillMaxHeight()
                                        .verticalScroll(rightScrollState)
                                        .statusBarsPadding()
                                        .navigationBarsPadding()
                                        .padding(
                                            top = splitPadding,
                                            bottom = splitPadding
                                        )
                                ) {
                                    if (isTv) {
                                        EpisodeShelfSection(
                                            state = EpisodeShelfState(
                                                detail = detail,
                                                selectedSeason = selectedSeason ?: 1,
                                                seasonEpisodes = lazySeasonEpisodes,
                                                targetEpisodeId = targetEpisodeForPlay?.id,
                                                episodePlaybackMap = episodePlaybackMap,
                                                episodeDownloadMap = episodeDownloadMap,
                                                episodeLayoutStyle = episodeLayoutStyle,
                                                selectedChunkIndex = safeChunkIndex,
                                                chunkSize = chunkSize,
                                                isTvConnected = isTvConnected,
                                                connectedTvName = connectedTv?.name
                                            ),
                                            callbacks = EpisodeShelfCallbacks(
                                                onSelectChunk = { selectedChunkIndex = it },
                                                onToggleEpisodeLayout = {
                                                    val next = if (episodeLayoutStyle == EpisodeLayoutStyle.HORIZONTAL) {
                                                        EpisodeLayoutStyle.VERTICAL
                                                    } else {
                                                        EpisodeLayoutStyle.HORIZONTAL
                                                    }
                                                    coroutineScope.launch { prefsRepo.setEpisodeLayoutStyle(next) }
                                                },
                                                onSelectSeason = { showSeasonSheet = true },
                                                onOpenBatchDownload = { showBatchDownloadSheet = true },
                                                onPlayEpisode = { ep -> handlePlayRequest(detail, ep) },
                                                onDownloadEpisode = { ep ->
                                                    episodeToDownload = ep
                                                    showDownloadSheet = true
                                                },
                                                onToggleWatched = { ep -> viewModel.toggleEpisodeWatched(detail, ep) },
                                                onAddToPlaylistEpisode = { selectedEpisodeForPlaylist = it },
                                                onPlayOnTvEpisode = { ep ->
                                                    openPlayOnTv(
                                                        detail,
                                                        ep,
                                                        episodePlaybackMap[ep.seasonNumber to ep.episodeNumber],
                                                        true
                                                    )
                                                },
                                                onShowMessage = { snackbarController.show(it) }
                                            )
                                        )
                                        Spacer(modifier = Modifier.height(Dimens.spacing20))
                                    }

                                    if (trailers.isNotEmpty()) {
                                        TrailersRail(
                                            trailers = trailers,
                                            fallbackThumbUrl = detail.backdropUrl ?: detail.posterUrl,
                                            onTrailerClick = { trailer ->
                                                activeTrailer = trailer
                                                showTrailerDialog = true
                                            }
                                        )
                                        Spacer(modifier = Modifier.height(Dimens.spacing20))
                                    }

                                    if (castMembers.isNotEmpty()) {
                                        CastGallerySection(
                                            castMembers = castMembers,
                                            onCastClick = { viewModel.openCastMember(it) }
                                        )
                                        Spacer(modifier = Modifier.height(Dimens.spacing20))
                                    }

                                    AnimatedContent(
                                        targetState = detailsLayoutStyle,
                                        transitionSpec = {
                                            if (rootReduceMotion) {
                                                fadeIn(snap()) togetherWith fadeOut(snap())
                                            } else {
                                                fadeIn(tween(180, easing = Motion.EaseOutQuint)) togetherWith
                                                    fadeOut(tween(120, easing = Motion.DrawerCurve))
                                            }
                                        },
                                        label = "tabletInfoPresetTransition"
                                    ) { activeStyle ->
                                        RedesignedInformationSection(
                                            detail = detail,
                                            hazeState = null,
                                            style = activeStyle,
                                            branding = providerBranding
                                        )
                                    }

                                    MoreLikeThisSection(
                                        detail = detail,
                                        recommendations = detail.recommendations,
                                        onNavigateToMedia = onNavigateToMedia?.let { nav -> { item -> safeNavigate { nav(item) } } },
                                        onAddToPlaylistMedia = { selectedRelatedMediaForPlaylist = it },
                                        onOpenRecommender = onOpenRecommender
                                    )
                                }
                            }

                            // Tablet Floating Glass Back and Close Buttons (Fix for tablet navigation)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .statusBarsPadding()
                                    .padding(start = splitPadding, top = Dimens.spacing8)
                                    .zIndex(10f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MediaDetailsGlassIconButton(
                                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.onboarding_back),
                                        onClick = { safeNavigate(onBack) },
                                        size = 40.dp,
                                        radius = 14.dp,
                                        iconSize = 20.dp,
                                        hazeState = detailsHazeState,
                                        isOverArtwork = true
                                    )
                                    if (depth >= 3 && onCloseToRoot != null) {
                                        MediaDetailsGlassIconButton(
                                            icon = Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.details_close_to_root_desc),
                                            onClick = { safeNavigate { onCloseToRoot() } },
                                            size = 40.dp,
                                            radius = 14.dp,
                                            iconSize = 20.dp,
                                            hazeState = detailsHazeState,
                                            isOverArtwork = true
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Phone: Single-Column Layout
                        val lazyListState = rememberLazyListState()
                        val configuration = LocalConfiguration.current
                        val density = LocalDensity.current
                        val statusBarInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                        val statusBarInsetPx = with(density) { statusBarInset.toPx() }
                        val isKeyArtStage = detailsLayoutStyle == MediaDetailsLayoutStyle.KEY_ART_STAGE
                        val baseHeroHeight = if (isKeyArtStage) {
                            312.dp
                        } else {
                            (configuration.screenHeightDp * 0.38f).coerceIn(240f, 340f).dp
                        }
                        val baseHeroHeightPx = with(density) { baseHeroHeight.toPx() }
                        val barContentHeight = EuthopiarHeaderTokens.barHeight(windowDims.isCompactHeight)
                        val topBarHeight = statusBarInset + barContentHeight
                        val detailsBackdropController = rememberActiveScreenLiquidBackdropController()

                        var metaActionsHeightPx by remember { mutableFloatStateOf(0f) }

                        val atTopThresholdPx = (baseHeroHeightPx * 0.35f).toInt()
                        val isAtTop by remember(baseHeroHeightPx) {
                            derivedStateOf {
                                lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset < atTopThresholdPx
                            }
                        }

                        val reduceMotion = LocalReduceMotion.current

                        val areOverlaysClosed = !showTrailerDialog &&
                            !isTrailerOverlayMounted &&
                            castDialogState is CastDialogState.Hidden
                        val canPlayAmbientTrailer = !hasTrailerFailed &&
                            isBackdropTrailerEnabled &&
                            !detail.trailerUrl.isNullOrBlank() &&
                            !isMetered &&
                            !isPowerSaver &&
                            isAtTop &&
                            areOverlaysClosed &&
                            !isNavigatingAway

                        val phoneKeyArtTrailerHeight = (statusBarInset + barContentHeight + 196.dp).coerceAtLeast(276.dp)
                        val isKeyArtTrailerTarget = isKeyArtStage &&
                            !hasTrailerFailed &&
                            isBackdropTrailerEnabled &&
                            !detail.trailerUrl.isNullOrBlank() &&
                            !isMetered &&
                            !isPowerSaver &&
                            isTrailerPlaybackActive &&
                            areOverlaysClosed &&
                            !isNavigatingAway
                        var isKeyArtHeroExpandedForTrailer by remember(mediaId) { mutableStateOf(false) }
                        LaunchedEffect(
                            isKeyArtStage,
                            isKeyArtTrailerTarget,
                            isAtTop,
                            isNavigatingAway,
                            areOverlaysClosed,
                            isBackdropTrailerEnabled,
                            hasTrailerFailed
                        ) {
                            if (!isKeyArtStage || !isBackdropTrailerEnabled || hasTrailerFailed) {
                                isKeyArtHeroExpandedForTrailer = false
                            } else if (isNavigatingAway || !areOverlaysClosed || !isAtTop) {
                                // Keep hero height & artwork stable while scrolled, behind overlays, or exiting
                            } else {
                                isKeyArtHeroExpandedForTrailer = isKeyArtTrailerTarget
                            }
                        }

                        val heroHeightState = animateDpAsState(
                            targetValue = if (isKeyArtHeroExpandedForTrailer) phoneKeyArtTrailerHeight else baseHeroHeight,
                            animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.84f, stiffness = 320f),
                            label = "keyArtHeroHeight"
                        )
                        val headerFadeDistancePx = with(density) { 44.dp.toPx() }
                        val bigLogoFadeDistancePx = with(density) { 50.dp.toPx() }

                        val heroScrollAlpha by remember(density) {
                            derivedStateOf {
                                if (lazyListState.firstVisibleItemIndex > 0) {
                                    0f
                                } else {
                                    val currentHeroPx = with(density) { heroHeightState.value.toPx() }
                                    val heroFadeDistancePx = (currentHeroPx * 0.85f).coerceAtLeast(1f)
                                    val offset = lazyListState.firstVisibleItemScrollOffset.toFloat()
                                    (1f - (offset / heroFadeDistancePx)).coerceIn(0f, 1f)
                                }
                            }
                        }
                        val isHeroMostlyVisible by remember {
                            derivedStateOf { heroScrollAlpha > 0.5f }
                        }

                        val totalScrollPx by remember(density) {
                            derivedStateOf {
                                val currentHeroPx = with(density) { heroHeightState.value.toPx() }
                                val firstIndex = lazyListState.firstVisibleItemIndex
                                val firstOffset = lazyListState.firstVisibleItemScrollOffset.toFloat()
                                when {
                                    firstIndex == 0 -> firstOffset
                                    firstIndex == 1 -> currentHeroPx + firstOffset
                                    else -> currentHeroPx + metaActionsHeightPx + firstOffset
                                }
                            }
                        }

                        val topBarProgress by remember(density, isKeyArtStage) {
                            derivedStateOf {
                                val forceFull = if (isKeyArtStage) {
                                    lazyListState.firstVisibleItemIndex >= 1
                                } else {
                                    lazyListState.firstVisibleItemIndex >= 2
                                }
                                if (forceFull) {
                                    1f
                                } else {
                                    val currentHeroPx = with(density) { heroHeightState.value.toPx() }
                                    val headerStartPx = if (isKeyArtStage) {
                                        (currentHeroPx * 0.40f).coerceAtLeast(1f)
                                    } else {
                                        currentHeroPx + bigLogoFadeDistancePx
                                    }
                                    EuthopiarHeaderTokens.smootherStep(
                                        (totalScrollPx - headerStartPx) / headerFadeDistancePx
                                    )
                                }
                            }
                        }
                        val isCompactTopBarVisible by remember {
                            derivedStateOf { topBarProgress > EuthopiarHeaderTokens.GlassActivationThreshold }
                        }

                        val compactBarAlpha by remember(reduceMotion) { derivedStateOf { if (reduceMotion) (if (isCompactTopBarVisible) 1f else 0f) else topBarProgress } }
                        val isScrolled by remember {
                            derivedStateOf { topBarProgress > 0.5f }
                        }
                        val backProgress by animateFloatAsState(
                            targetValue = if (isScrolled) 1f else 0f,
                            animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringPress,
                            label = "backButtonProgress"
                        )
                        val bigLogoAlpha by remember(density, isKeyArtStage) {
                            derivedStateOf {
                                val currentHeroPx = with(density) { heroHeightState.value.toPx() }
                                if (isKeyArtStage) {
                                    if (lazyListState.firstVisibleItemIndex > 0) 0f
                                    else {
                                        val offset = lazyListState.firstVisibleItemScrollOffset.toFloat()
                                        val captionFadePx = (currentHeroPx * 0.40f).coerceAtLeast(1f)
                                        (1f - (offset / captionFadePx)).coerceIn(0f, 1f)
                                    }
                                } else {
                                    if (lazyListState.firstVisibleItemIndex >= 2) 0f
                                    else if (totalScrollPx <= currentHeroPx) 1f
                                    else (1f - (totalScrollPx - currentHeroPx) / bigLogoFadeDistancePx).coerceIn(0f, 1f)
                                }
                            }
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .hazeSource(state = detailsHazeState)
                                    .liquidBackdropSource(detailsBackdropController, active = detailsBackdropController != null)
                                    .background(screenBg)
                            ) {
                                // Persistent pinned backdrop hero container layered behind LazyColumn
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(heroHeightState.value)
                                        .graphicsLayer {
                                            alpha = heroScrollAlpha
                                            val currentHeroPx = with(density) { heroHeightState.value.toPx() }
                                            val offset = if (lazyListState.firstVisibleItemIndex == 0) {
                                                lazyListState.firstVisibleItemScrollOffset.toFloat().coerceIn(0f, currentHeroPx)
                                            } else {
                                                currentHeroPx
                                            }
                                            translationY = -offset * 0.35f
                                        }
                                ) {
                                    DetailsBackdropHero(
                                        backdropUrl = detail.backdropUrl ?: detail.posterUrl,
                                        posterUrl = if (isKeyArtStage) (detail.posterUrl ?: detail.backdropUrl) else null,
                                        showBackdropLayer = !isKeyArtStage || isKeyArtHeroExpandedForTrailer,
                                        logoUrl = detail.logoUrl,
                                        title = detail.title,
                                        titleForFallback = if (isKeyArtStage) null else detail.title,
                                        trailerUrl = detail.trailerUrl,
                                        canPlayTrailer = canPlayAmbientTrailer,
                                        isMuted = isAmbientMuted,
                                        onPlaybackActive = { isTrailerPlaybackActive = it },
                                        onPlaybackError = {
                                            hasTrailerFailed = true
                                            isTrailerPlaybackActive = false
                                        },
                                        mediaId = detail.id,
                                        onHeroClick = null,
                                        hasFailed = hasTrailerFailed,
                                        screenBg = screenBg,
                                        heroHeightOverride = heroHeightState.value,
                                        strongTopScrim = isKeyArtStage,
                                        captionOverlay = if (isKeyArtStage) {
                                            {
                                                Box(modifier = Modifier.graphicsLayer { alpha = bigLogoAlpha }) {
                                                    KeyArtStageHeroCaption(
                                                        detail = detail,
                                                        cleanTitle = sanitizeTitle(detail.title),
                                                        alphaProvider = { 1f }
                                                    )
                                                }
                                            }
                                        } else null
                                    )
                                }

                                LazyColumn(
                                    state = lazyListState,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    // 1. Pure Transparent Hero Spacer (identical across all 4 styles so artwork stays unobstructed & clean)
                                    item(key = "hero_spacer") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(heroHeightState.value)
                                                .then(
                                                    if (!detail.trailerUrl.isNullOrBlank() && !hasTrailerFailed) {
                                                        Modifier.clickable(
                                                            interactionSource = remember { MutableInteractionSource() },
                                                            indication = null
                                                        ) {
                                                            isBackdropTrailerEnabled = !isBackdropTrailerEnabled
                                                        }
                                                    } else Modifier
                                                )
                                        )
                                    }

                                // 2. Metadata & Actions Block
                                item(key = "meta_actions") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onGloballyPositioned { coordinates ->
                                                metaActionsHeightPx = coordinates.size.height.toFloat()
                                            }
                                            .background(screenBg)
                                            .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing12)
                                    ) {
                                        val handleDetailsDownload: () -> Unit = {
                                            episodeToDownload = if (isTv) {
                                                targetEpisodeForPlay ?: selectedSeason?.let { s ->
                                                    detail.episodes.firstOrNull { it.seasonNumber == s }
                                                } ?: detail.episodes.firstOrNull() ?: EpisodeItem(
                                                    id = "${detail.id}:1:1",
                                                    title = context.getString(R.string.details_episode_number, 1),
                                                    seasonNumber = 1,
                                                    episodeNumber = 1,
                                                    data = "${detail.id}:1:1"
                                                )
                                            } else null
                                            showDownloadSheet = true
                                        }
                                        val handleDetailsShare: () -> Unit = {
                                            val shareYear = if (detail.year != null && detail.year != 0) " (${detail.year})" else ""
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                setType("text/plain")
                                                putExtra(Intent.EXTRA_SUBJECT, detail.title)
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    context.getString(R.string.details_share_text, detail.title, shareYear)
                                                )
                                            }
                                            context.startActivity(
                                                Intent.createChooser(
                                                    shareIntent,
                                                    context.getString(R.string.details_share_chooser, detail.title)
                                                )
                                            )
                                        }
                                        val handleDetailsTv: () -> Unit = {
                                            openPlayOnTv(
                                                detail,
                                                targetEpisodeForPlay,
                                                resumePlaybackForPlay,
                                                !isTv
                                            )
                                        }

                                        val resolvedDetailsActions = rememberResolvedDetailsActionState(
                                            detail = detail,
                                            targetEpisode = targetEpisodeForPlay,
                                            isInWatchlist = isWatchlist,
                                            watchlistStatus = watchlistStatus,
                                            downloads = downloads,
                                            onDownload = handleDetailsDownload,
                                            onShowMessage = { snackbarController.show(it) }
                                        )

                                        AnimatedContent(
                                            targetState = detailsLayoutStyle,
                                            transitionSpec = {
                                                if (reduceMotion) {
                                                    fadeIn(snap()) togetherWith fadeOut(snap())
                                                } else {
                                                    fadeIn(tween(180, easing = Motion.EaseOutQuint)) togetherWith
                                                        fadeOut(tween(120, easing = Motion.DrawerCurve))
                                                }
                                            },
                                            label = "phoneDetailsLayoutPresetTransition"
                                        ) { activeStyle ->
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                if (activeStyle == MediaDetailsLayoutStyle.CLASSIC) {
                                                    DetailsTitleHeader(
                                                        title = detail.title,
                                                        logoUrl = detail.logoUrl,
                                                        alphaProvider = { bigLogoAlpha }
                                                    )

                                                    Spacer(modifier = Modifier.height(Dimens.spacing8))

                                                    DetailsMetaBlock(
                                                        detail = detail,
                                                        hazeState = detailsHazeState
                                                    )

                                                    Spacer(modifier = Modifier.height(Dimens.spacing16))

                                                    DetailsActionBlock(
                                                        detail = detail,
                                                        targetEpisode = targetEpisodeForPlay,
                                                        latestPlayback = resumePlaybackForPlay,
                                                        isInWatchlist = isWatchlist,
                                                        watchlistStatus = watchlistStatus,
                                                        isInPlaylist = isInPlaylist,
                                                        downloads = downloads,
                                                        hasStreamEngine = hasAnyStreamProviders,
                                                        onPlay = { handlePlayRequest(detail, targetEpisodeForPlay) },
                                                        onWatchlist = { showWatchlistSheet = true },
                                                        onDownload = handleDetailsDownload,
                                                        onShare = handleDetailsShare,
                                                        onTrailer = null,
                                                        onPlaylist = { showAddToPlaylistSheet = true },
                                                        onPlayOnTv = handleDetailsTv,
                                                        isTvConnected = isTvConnected,
                                                        hazeState = detailsHazeState,
                                                        onShowMessage = { snackbarController.show(it) }
                                                    )

                                                    Spacer(modifier = Modifier.height(Dimens.spacing16))

                                                    ExpandableOverview(overview = detail.synopsis)
                                                } else {
                                                    val actionState = remember(resumePlaybackForPlay, detail.type) {
                                                        PlaybackTargetHelper.resolveActionState(resumePlaybackForPlay, detail.type)
                                                    }
                                                    val resumeState = actionState as? PlaybackActionState.Resume
                                                    MediaDetailsPresetBlock(
                                                        style = activeStyle,
                                                        detail = detail,
                                                        cleanTitle = sanitizeTitle(detail.title),
                                                        primaryLabel = if (isLiveTv) {
                                                            stringResource(R.string.playback_watch_live)
                                                        } else {
                                                            actionState.localizedLabel()
                                                        },
                                                        resumeProgress = if (!isLiveTv) resumeState?.progress else null,
                                                        resumeMinutesLeft = if (!isLiveTv) resumeState?.minutesLeft else null,
                                                        isInWatchlist = isWatchlist,
                                                        isInPlaylist = isInPlaylist,
                                                        isTvConnected = isTvConnected,
                                                        hasStreamEngine = hasAnyStreamProviders,
                                                        onPlay = { handlePlayRequest(detail, targetEpisodeForPlay) },
                                                        onWatchlist = { showWatchlistSheet = true },
                                                        onPlaylist = { showAddToPlaylistSheet = true },
                                                        onDownload = resolvedDetailsActions.onDownloadClick,
                                                        onShare = handleDetailsShare,
                                                        onPlayOnTv = handleDetailsTv,
                                                        alphaProvider = { bigLogoAlpha },
                                                        downloadLabel = resolvedDetailsActions.downloadLabel,
                                                        downloadIcon = resolvedDetailsActions.downloadIcon,
                                                        isDownloadActive = resolvedDetailsActions.isDownloading ||
                                                            resolvedDetailsActions.isPaused ||
                                                            resolvedDetailsActions.isDownloaded,
                                                        watchlistLabel = resolvedDetailsActions.watchlistLabel
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // 3. Consistent TV Episode Shelf (inline for every season length; See All opens full glass sheet)
                                if (isTv) {
                                    item(key = "episodes_shelf") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(screenBg)
                                                .padding(top = Dimens.spacing8, bottom = Dimens.spacing20)
                                        ) {
                                            EpisodeShelfSection(
                                                state = EpisodeShelfState(
                                                    detail = detail,
                                                    selectedSeason = selectedSeason ?: 1,
                                                    seasonEpisodes = lazySeasonEpisodes,
                                                    targetEpisodeId = targetEpisodeForPlay?.id,
                                                    episodePlaybackMap = episodePlaybackMap,
                                                    episodeDownloadMap = episodeDownloadMap,
                                                    episodeLayoutStyle = episodeLayoutStyle,
                                                    selectedChunkIndex = safeChunkIndex,
                                                    chunkSize = chunkSize,
                                                    isTvConnected = isTvConnected,
                                                    connectedTvName = connectedTv?.name
                                                ),
                                                callbacks = EpisodeShelfCallbacks(
                                                    onSelectChunk = { selectedChunkIndex = it },
                                                    onToggleEpisodeLayout = {
                                                        val next = if (episodeLayoutStyle == EpisodeLayoutStyle.HORIZONTAL) {
                                                            EpisodeLayoutStyle.VERTICAL
                                                        } else {
                                                            EpisodeLayoutStyle.HORIZONTAL
                                                        }
                                                        coroutineScope.launch { prefsRepo.setEpisodeLayoutStyle(next) }
                                                    },
                                                    onSelectSeason = { showSeasonSheet = true },
                                                    onOpenBatchDownload = { showBatchDownloadSheet = true },
                                                    onPlayEpisode = { ep -> handlePlayRequest(detail, ep) },
                                                    onDownloadEpisode = { ep ->
                                                        episodeToDownload = ep
                                                        showDownloadSheet = true
                                                    },
                                                    onToggleWatched = { ep -> viewModel.toggleEpisodeWatched(detail, ep) },
                                                    onAddToPlaylistEpisode = { selectedEpisodeForPlaylist = it },
                                                    onPlayOnTvEpisode = { ep ->
                                                        openPlayOnTv(
                                                            detail,
                                                            ep,
                                                            episodePlaybackMap[ep.seasonNumber to ep.episodeNumber],
                                                            true
                                                        )
                                                    },
                                                    onShowMessage = { snackbarController.show(it) }
                                                )
                                            )
                                        }
                                    }
                                }

                                // 4. Trailers Rail
                                if (trailers.isNotEmpty()) {
                                    item(key = "trailers_rail") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(screenBg)
                                                .padding(bottom = Dimens.spacing20)
                                        ) {
                                            TrailersRail(
                                                trailers = trailers,
                                                fallbackThumbUrl = detail.backdropUrl ?: detail.posterUrl,
                                                onTrailerClick = { trailer ->
                                                    activeTrailer = trailer
                                                    showTrailerDialog = true
                                                }
                                            )
                                        }
                                    }
                                }

                                // 5. Cast Gallery
                                if (castMembers.isNotEmpty()) {
                                    item(key = "cast_rail") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(screenBg)
                                                .padding(bottom = Dimens.spacing20)
                                        ) {
                                            CastGallerySection(
                                                castMembers = castMembers,
                                                onCastClick = { viewModel.openCastMember(it) }
                                            )
                                        }
                                    }
                                }

                                // 6. Preset-Tailored Information Section
                                item(key = "information_section") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(screenBg)
                                            .padding(bottom = Dimens.spacing20)
                                    ) {
                                        AnimatedContent(
                                            targetState = detailsLayoutStyle,
                                            transitionSpec = {
                                                if (reduceMotion) {
                                                    fadeIn(snap()) togetherWith fadeOut(snap())
                                                } else {
                                                    fadeIn(tween(180, easing = Motion.EaseOutQuint)) togetherWith
                                                        fadeOut(tween(120, easing = Motion.DrawerCurve))
                                                }
                                            },
                                            label = "phoneInfoPresetTransition"
                                        ) { activeStyle ->
                                            RedesignedInformationSection(
                                                detail = detail,
                                                hazeState = null,
                                                style = activeStyle,
                                                branding = providerBranding
                                            )
                                        }
                                    }
                                }

                                // 7. More Like This (2:3 PosterCard rail + AI Similar card)
                                item(key = "more_like_this") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(screenBg)
                                    ) {
                                        MoreLikeThisSection(
                                            detail = detail,
                                            recommendations = detail.recommendations,
                                            onNavigateToMedia = onNavigateToMedia?.let { nav -> { item -> safeNavigate { nav(item) } } },
                                            onAddToPlaylistMedia = { selectedRelatedMediaForPlaylist = it },
                                            onOpenRecommender = onOpenRecommender
                                        )
                                    }
                                }

                                // Bottom spacer
                                item(key = "bottom_spacer") {
                                    Spacer(modifier = Modifier.fillMaxWidth().height(80.dp).background(screenBg))
                                }
                            }
                        }

                            // Compact Top Bar matching Home Header frosted/liquid tokens & continuous scroll coupling
                            if (isCompactTopBarVisible) {
                                val currentCompactAlpha by rememberUpdatedState(compactBarAlpha)
                                EuthopiarStickyHeaderBar(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .zIndex(15f)
                                        .pointerInput(Unit) {
                                            awaitPointerEventScope {
                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    if (currentCompactAlpha > 0.05f) {
                                                        event.changes.forEach { it.consume() }
                                                    }
                                                }
                                            }
                                        },
                                    visible = true,
                                    glassFraction = { compactBarAlpha },
                                    hazeState = detailsHazeState,
                                    liquidBackdropController = detailsBackdropController,
                                    showArtworkScrim = false,
                                    horizontalBasePadding = Dimens.spacing16,
                                    includeRailClearance = false
                                ) {
                                    val targetTitleEndPad = when {
                                        isQuickSearchExpanded -> 172.dp
                                        depth >= 3 && onCloseToRoot != null -> 104.dp
                                        else -> 56.dp
                                    }
                                    val animatedTitleEndPad by animateDpAsState(
                                        targetValue = targetTitleEndPad,
                                        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.90f, stiffness = 300f),
                                        label = "compactTitleEndPad"
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(end = animatedTitleEndPad),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Title logo art docked left so top-right Back/Search orb has clean room
                                        var isCompactLogoFailed by remember(detail.logoUrl) { mutableStateOf(false) }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f, fill = false)
                                                .graphicsLayer { alpha = compactBarAlpha }
                                        ) {
                                            val compactLogoRequest = rememberSharedClearLogoRequest(detail.logoUrl, crossfadeMs = 200)
                                            if (compactLogoRequest != null && !isCompactLogoFailed) {
                                                AsyncImage(
                                                    model = compactLogoRequest,
                                                    contentDescription = detail.title,
                                                    onError = { isCompactLogoFailed = true },
                                                    modifier = Modifier
                                                        .height(28.dp)
                                                        .widthIn(max = 180.dp),
                                                    contentScale = ContentScale.Fit,
                                                    alignment = Alignment.CenterStart
                                                )
                                            } else {
                                                Text(
                                                    text = sanitizeTitle(detail.title),
                                                    style = TextStyle(
                                                        fontFamily = AppFontFamily,
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        letterSpacing = (-0.2).sp,
                                                        color = Color.White
                                                    ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Top-Left Ambient Trailer Mute Orb (mirrors Back orb tokens & motion)
                            val dockedTopOffsetPx = with(density) {
                                ((barContentHeight - Dimens.minTouchTarget).value * 0.5f).coerceAtLeast(0f).dp.toPx()
                            }
                            val floatLiftPx = with(density) { 4.dp.toPx() }
                            AnimatedVisibility(
                                visible = !hasTrailerFailed && isBackdropTrailerEnabled && isTrailerPlaybackActive && isAtTop && isHeroMostlyVisible && !isScrolled,
                                enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)) + scaleIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint), initialScale = 0.90f),
                                exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(Motion.DurationExit, easing = Motion.DrawerCurve)) + scaleOut(tween(Motion.DurationExit, easing = Motion.DrawerCurve), targetScale = 0.90f),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .statusBarsPadding()
                                    .graphicsLayer {
                                        val bp = backProgress
                                        translationY = dockedTopOffsetPx + floatLiftPx * (1f - bp)
                                    }
                                    .adaptiveHorizontalSafePadding(baseStart = 16.dp, includeRailClearance = false)
                                    .zIndex(24f)
                            ) {
                                LiquidMuteOrb(
                                    isMuted = isAmbientMuted,
                                    onToggle = { isAmbientMuted = !isAmbientMuted },
                                    hazeState = detailsHazeState,
                                    isOverArtwork = !isScrolled
                                )
                            }

                            // Top-Right Persistent Back Orb -> Hold 0.32s Morphs to 4x (160dp) Liquid Search Pill
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .statusBarsPadding()
                                    .graphicsLayer {
                                        val bp = backProgress
                                        val s = 1f - (0.06f * bp)
                                        translationY = dockedTopOffsetPx + floatLiftPx * (1f - bp)
                                        scaleX = s
                                        scaleY = s
                                    }
                                    .adaptiveHorizontalSafePadding(baseEnd = 16.dp, includeRailClearance = false)
                                    .zIndex(25f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AnimatedVisibility(
                                    visible = depth >= 3 && onCloseToRoot != null && !isQuickSearchExpanded,
                                    enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)) + scaleIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint), initialScale = 0.90f),
                                    exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(Motion.DurationExit, easing = Motion.DrawerCurve)) + scaleOut(tween(Motion.DurationExit, easing = Motion.DrawerCurve), targetScale = 0.90f)
                                ) {
                                    if (onCloseToRoot != null) {
                                        MediaDetailsGlassIconButton(
                                            icon = Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.details_close_to_root_desc),
                                            onClick = { safeNavigate { onCloseToRoot() } },
                                            size = 40.dp,
                                            radius = 20.dp,
                                            iconSize = 18.dp,
                                            hazeState = detailsHazeState,
                                            isOverArtwork = !isScrolled
                                        )
                                    }
                                }
                                MediaDetailsBackSearchOrb(
                                    onBack = { safeNavigate(onBack) },
                                    onSearchSubmit = { q ->
                                        onNavigateToSearch?.invoke(q)
                                    },
                                    onExpandedChanged = { expanded ->
                                        isQuickSearchExpanded = expanded
                                    },
                                    hazeState = detailsHazeState,
                                    isOverArtwork = !isScrolled
                                )
                            }
                        }
                    }
                }
            }
        }

        val successDetail = (uiState as? MediaDetailsUiState.Success)?.detail

        if (showNoPluginsDialog) {
            NoStreamingEngineDialog(
                onDismiss = { showNoPluginsDialog = false },
                onNavigateToPlugins = {
                    showNoPluginsDialog = false
                    onNavigateToPluginManager?.invoke()
                },
                hazeState = detailsHazeState
            )
        }

        // Season Selector Sheet (Frosted Glass, Fix 2)
        if (showSeasonSheet && successDetail != null) {
            val detail = successDetail
            val availableSeasons = remember(detail.episodes) {
                detail.episodes.map { it.seasonNumber }.distinct().sorted()
            }
            SeasonSheet(
                seriesTitle = detail.title,
                availableSeasons = availableSeasons,
                selectedSeason = selectedSeason ?: availableSeasons.firstOrNull() ?: 1,
                episodes = detail.episodes,
                onSelectSeason = { seasonNum ->
                    viewModel.selectSeason(seasonNum)
                },
                onDismiss = {
                    showSeasonSheet = false
                },
                hazeState = detailsHazeState
            )
        }

        // Download Quality Bottom Sheet
        if (showDownloadSheet && successDetail != null) {
            val detail = successDetail
            DownloadQualitySheet(
                detail = detail,
                episode = episodeToDownload,
                provider = provider,
                onDismiss = {
                    showDownloadSheet = false
                    episodeToDownload = null
                },
                onDownloadStarted = { msg -> snackbarController.show(msg) }
            )
        }

        // Play source picker: the same sheet the download button opens, in play mode
        if (showPlaySheet && successDetail != null) {
            com.primebox.app.pro.ui.details.downloads.DownloadSourcesSheet(
                detail = successDetail,
                episode = playSheetEpisode,
                provider = provider,
                playMode = true,
                onPlayStream = { stream, _ ->
                    val url = stream.playableDirectUrl?.takeIf { it.isNotBlank() }
                        ?: stream.url?.takeIf { it.isNotBlank() }
                        ?: stream.magnetUrl?.takeIf { it.isNotBlank() }
                        ?: stream.effectiveInfoHash?.let { "magnet:?xt=urn:btih:$it" }
                    if (url == null) {
                        snackbarController.show("This source has no playable link")
                    } else {
                        showPlaySheet = false
                        com.primebox.app.pro.ui.player.PreferredPlayback.set(
                            com.primebox.app.pro.core.model.StreamSource(
                                url = url,
                                serverName = stream.sourceName ?: stream.addonName,
                                resolutionLabel = stream.quality ?: "Auto",
                                isM3u8 = url.contains(".m3u8", ignoreCase = true),
                                headers = stream.headers,
                                responseHeaders = stream.responseHeaders,
                                infoHash = stream.effectiveInfoHash,
                                fileIdx = stream.fileIdx,
                                trackers = stream.trackers,
                                seeders = stream.seeders,
                                addonId = stream.addonId,
                                addonName = stream.addonName,
                                season = playSheetEpisode?.seasonNumber,
                                episode = playSheetEpisode?.episodeNumber
                            )
                        )
                        val picked = playSheetEpisode
                        safeNavigate { onPlayMedia(successDetail, picked) }
                    }
                },
                onDismiss = {
                    showPlaySheet = false
                    playSheetEpisode = null
                },
                onDownloadStarted = { msg -> snackbarController.show(msg) }
            )
        }

        // Series Multi-Episode Batch Download Sheet
        if (showBatchDownloadSheet && successDetail != null) {
            val detail = successDetail
            MultiEpisodeDownloadSheet(
                detail = detail,
                initialSeason = selectedSeason ?: 1,
                episodePlaybackMap = episodePlaybackMap,
                downloads = downloads,
                batchState = batchDownloadState,
                onStartBatchDownload = { selectedEpisodes, preferredQuality, preferSameProvider ->
                    viewModel.startBatchEpisodeDownload(
                        detail = detail,
                        episodes = selectedEpisodes,
                        preferredQuality = preferredQuality,
                        preferSameProvider = preferSameProvider
                    )
                },
                onCancelBatchDownload = { viewModel.cancelBatchEpisodeDownload() },
                onDismiss = { showBatchDownloadSheet = false },
                hazeState = detailsHazeState
            )
        }

        // Watchlist Category Bottom Sheet
        if (showWatchlistSheet && successDetail != null) {
            val detail = successDetail
            val isTv = detail.type == MediaType.TV_SERIES || detail.type == MediaType.ANIME
            val currentEp = if (isTv) {
                selectedSeason?.let { s ->
                    detail.episodes.firstOrNull { it.seasonNumber == s }
                } ?: detail.episodes.firstOrNull()
            } else null

            MediaDetailsActionSheet(
                state = MediaDetailsActionSheetState(
                    mediaId = detail.id,
                    title = detail.title,
                    posterUrl = detail.posterUrl ?: detail.backdropUrl,
                    backdropUrl = detail.backdropUrl ?: detail.posterUrl,
                    isTvSeries = isTv,
                    year = detail.year,
                    provider = provider,
                    seasonNumber = currentEp?.seasonNumber,
                    episodeNumber = currentEp?.episodeNumber,
                    episodeTitle = currentEp?.title,
                    episodeData = currentEp?.data,
                    initialScreen = SheetScreen.WATCHLIST_CATEGORY,
                    watchlistStatus = watchlistStatus,
                    hazeState = detailsHazeState,
                ),
                callbacks = MediaDetailsActionSheetCallbacks(
                    onSelectWatchlistCategory = { statusKey, label ->
                    val isMove = !watchlistStatus.isNullOrBlank() && watchlistStatus != statusKey
                    val toastMsg = if (isMove) {
                        context.getString(R.string.home_moved_to_status, label)
                    } else {
                        context.getString(R.string.home_added_to_status, label)
                    }
                    viewModel.setWatchlistCategory(statusKey) { err -> snackbarController.show(err) }
                    snackbarController.show(toastMsg)
                },
                    onRemoveFromWatchlist = {
                    val previousStatus = watchlistStatus ?: "TO_BE_WATCHED"
                    viewModel.setWatchlistCategory("REMOVE") { err -> snackbarController.show(err) }
                    snackbarController.show(
                        message = context.getString(R.string.home_removed_from_watchlist),
                        actionLabel = context.getString(R.string.action_undo),
                        durationMillis = 4000L
                    ) {
                        viewModel.setWatchlistCategory(previousStatus) { err -> snackbarController.show(err) }
                    }
                },
                    onPlaylistAction = { msg -> snackbarController.show(msg) },
                    onDismiss = { showWatchlistSheet = false },
                )
            )
        }

        // Euthopiar TV Companion Sheet
        if (showTvCompanionSheet) {
            com.primebox.app.pro.ui.tv.TvCompanionSheet(
                pendingHandoff = pendingTvHandoff,
                availableEpisodes = successDetail?.episodes.orEmpty(),
                episodePlaybackMap = episodePlaybackMap,
                onHandoffSent = { pendingTvHandoff = null },
                onDismiss = { showTvCompanionSheet = false }
            )
        }

        // Playlist Bottom Sheet
        if (showAddToPlaylistSheet && successDetail != null) {
            val detail = successDetail
            val isTv = detail.type == MediaType.TV_SERIES || detail.type == MediaType.ANIME
            val currentEp = if (isTv) {
                selectedSeason?.let { s ->
                    detail.episodes.firstOrNull { it.seasonNumber == s }
                } ?: detail.episodes.firstOrNull()
            } else null

            AddToPlaylistSheet(
                state = AddToPlaylistSheetState(
                    mediaId = detail.id,
                    title = detail.title,
                    posterUrl = detail.posterUrl ?: detail.backdropUrl,
                    backdropUrl = detail.backdropUrl ?: detail.posterUrl,
                    isTvSeries = isTv,
                    year = detail.year,
                    provider = provider,
                    seasonNumber = currentEp?.seasonNumber,
                    episodeNumber = currentEp?.episodeNumber,
                    episodeTitle = currentEp?.title,
                    episodeData = currentEp?.data,
                    hazeState = detailsHazeState,
                ),
                callbacks = AddToPlaylistSheetCallbacks(
                    onDismiss = { showAddToPlaylistSheet = false },
                    onPlaylistAction = { msg -> snackbarController.show(msg) },
                )
            )
        }

        if (selectedEpisodeForPlaylist != null && successDetail != null) {
            val ep = selectedEpisodeForPlaylist!!
            val detail = successDetail
            AddToPlaylistSheet(
                state = AddToPlaylistSheetState(
                    mediaId = detail.id,
                    title = detail.title,
                    posterUrl = detail.posterUrl ?: detail.backdropUrl,
                    backdropUrl = detail.backdropUrl ?: detail.posterUrl,
                    isTvSeries = true,
                    year = detail.year,
                    provider = provider,
                    seasonNumber = ep.seasonNumber,
                    episodeNumber = ep.episodeNumber,
                    episodeTitle = ep.title,
                    episodeData = ep.data ?: "${detail.id}:${ep.seasonNumber}:${ep.episodeNumber}",
                    hazeState = detailsHazeState,
                ),
                callbacks = AddToPlaylistSheetCallbacks(
                    onDismiss = { selectedEpisodeForPlaylist = null },
                    onPlaylistAction = { msg -> snackbarController.show(msg) },
                )
            )
        }

        if (selectedRelatedMediaForPlaylist != null) {
            val related = selectedRelatedMediaForPlaylist!!
            AddToPlaylistSheet(
                state = AddToPlaylistSheetState(
                    mediaId = related.id,
                    title = related.title,
                    posterUrl = related.posterUrl ?: related.backdropUrl,
                    backdropUrl = related.backdropUrl ?: related.posterUrl,
                    isTvSeries = related.type == MediaType.TV_SERIES,
                    year = related.year,
                    provider = related.provider,
                    hazeState = detailsHazeState,
                ),
                callbacks = AddToPlaylistSheetCallbacks(
                    onDismiss = { selectedRelatedMediaForPlaylist = null },
                    onPlaylistAction = { msg -> snackbarController.show(msg) },
                )
            )
        }

        // Cast Member Frosted Glass Dialog
        CastMemberDialog(
            state = castDialogState,
            hazeState = detailsHazeState,
            onDismiss = { viewModel.dismissCastDialog() },
            onRetry = { viewModel.retryCastMember() },
            onSelectTitle = { item ->
                onNavigateToMedia?.let { nav -> safeNavigate { nav(item) } }
            }
        )

        // Full Trailer Interactive In-Window Overlay
        AnimatedVisibility(
            visible = showTrailerDialog && successDetail != null,
            enter = if (rootReduceMotion) {
                fadeIn(snap())
            } else {
                fadeIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)) +
                    scaleIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint), initialScale = 0.96f)
            },
            exit = if (rootReduceMotion) {
                fadeOut(snap())
            } else {
                fadeOut(tween(Motion.DurationExit, easing = Motion.DrawerCurve)) +
                    scaleOut(tween(Motion.DurationExit, easing = Motion.DrawerCurve), targetScale = 0.96f)
            },
            modifier = Modifier.zIndex(100f)
        ) {
            val trailerDetail = successDetail
            val tUrl = trailerDetail?.trailerUrl
            if (trailerDetail != null && !tUrl.isNullOrBlank()) {
                val context = LocalContext.current
                val configuration = LocalConfiguration.current
                val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                val activity = remember(context) {
                    var c: Context? = context
                    while (c is ContextWrapper) {
                        if (c is Activity) break
                        c = c.baseContext
                    }
                    c as? Activity
                }

                var isForcedLandscape by remember { mutableStateOf(false) }
                var isChromeVisible by remember { mutableStateOf(true) }
                var dragOffsetY by remember { mutableFloatStateOf(0f) }
                val overlayScope = rememberCoroutineScope()

                fun closeTrailerOverlay() {
                    if (isForcedLandscape) {
                        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        isForcedLandscape = false
                    }
                    showTrailerDialog = false
                }

                DisposableEffect(Unit) {
                    onDispose {
                        if (isForcedLandscape) {
                            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        }
                    }
                }

                BackHandler { closeTrailerOverlay() }

                val dragProgress = (dragOffsetY / 600f).coerceIn(0f, 1f)
                val cardScale = 1f - (dragProgress * 0.06f)
                val uiBlurEnabled = LocalUiBlurEnabled.current
                val isLiquidTrailer = LocalGlassStyle.current == GlassStyle.LIQUID
                val canBlurTrailer = uiBlurEnabled &&
                    !context.isLowEndHardware() &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                val trailerBackdropColor = if (isAmoled) Color.Black else EuthopiarColors.Background

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (canBlurTrailer) {
                                Modifier.hazeEffect(state = detailsHazeState) {
                                    backgroundColor = trailerBackdropColor
                                    blurRadius = if (isLiquidTrailer) {
                                        EuthopiarLiquidGlassTokens.OverlayCrystalBlurRadius
                                    } else {
                                        EuthopiarGlassTokens.AppleFrostBlurRadius
                                    }
                                    tints = if (isLiquidTrailer) {
                                        EuthopiarLiquidGlassTokens.crystalHazeTints(
                                            isAmoled = isAmoled,
                                            variant = LiquidGlassVariant.DARK_CRYSTAL
                                        )
                                    } else {
                                        EuthopiarGlassTokens.appleDarkTints(
                                            material = EuthopiarGlassTokens.AppleHazeMaterial.THICK,
                                            isAmoled = isAmoled,
                                            customFill = trailerBackdropColor.copy(alpha = 0.84f * (1f - dragProgress * 0.4f))
                                        )
                                    }
                                    noiseFactor = if (isLiquidTrailer) 0f else EuthopiarGlassTokens.AppleFrostNoiseFactor
                                    fallbackTint = HazeTint(EuthopiarGlassTokens.fallbackFill(isAmoled))
                                }
                            } else {
                                Modifier.background(
                                    trailerBackdropColor.copy(alpha = 0.94f * (1f - dragProgress * 0.4f))
                                )
                            }
                        )
                        .draggable(
                            orientation = Orientation.Vertical,
                            state = rememberDraggableState { delta ->
                                val next = dragOffsetY + if (dragOffsetY + delta < 0f) delta * 0.18f else delta
                                dragOffsetY = next.coerceAtLeast(-24f)
                            },
                            onDragStopped = { velocity ->
                                val projected = dragOffsetY + velocity * 0.15f
                                if (dragOffsetY > 140f || (dragOffsetY > 28f && velocity > 900f) || projected > 240f) {
                                    closeTrailerOverlay()
                                } else {
                                    overlayScope.launch {
                                        Animatable(dragOffsetY).animateTo(
                                            targetValue = 0f,
                                            initialVelocity = velocity,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        ) {
                                            dragOffsetY = value
                                        }
                                    }
                                }
                            }
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { closeTrailerOverlay() }
                        )
                ) {
                    // Floating 16:9 Cinema Frame
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = if (isLandscape) {
                                Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        translationY = dragOffsetY
                                        scaleX = cardScale
                                        scaleY = cardScale
                                    }
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .aspectRatio(16f / 9f)
                                    .graphicsLayer {
                                        translationY = dragOffsetY
                                        scaleX = cardScale
                                        scaleY = cardScale
                                    }
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(0.5.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { /* prevent backdrop dismissal when clicking video frame */ }
                            )
                        ) {
                            TrailerPlayerSurface(
                                trailerUrl = tUrl,
                                startMuted = false,
                                autoPlay = true,
                                posterUrl = trailerDetail.backdropUrl ?: trailerDetail.posterUrl,
                                showBuiltInTopChrome = false,
                                isFullscreen = isLandscape || isForcedLandscape,
                                onToggleFullscreen = {
                                    val target = if (isLandscape || isForcedLandscape) {
                                        isForcedLandscape = false
                                        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                    } else {
                                        isForcedLandscape = true
                                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                    }
                                    activity?.requestedOrientation = target
                                },
                                onControlsVisibilityChanged = { visible -> isChromeVisible = visible },
                                onPlaybackFailure = {
                                    snackbarController.show(context.getString(R.string.details_trailer_unavailable))
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // Auto-Hiding Frosted Glass Top Bar
                    AnimatedVisibility(
                        visible = isChromeVisible,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(220)),
                        modifier = Modifier.align(Alignment.TopCenter)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .adaptiveHorizontalSafePadding(baseStart = 16.dp, baseEnd = 16.dp, includeRailClearance = false)
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left Side (Logo or Clean Title)
                            if (!trailerDetail.logoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(trailerDetail.logoUrl)
                                        .crossfade(200)
                                        .transformations(TrimTransparentTransformation())
                                        .build(),
                                    contentDescription = trailerDetail.title,
                                    modifier = Modifier
                                        .heightIn(max = 32.dp)
                                        .widthIn(max = 180.dp),
                                    contentScale = ContentScale.Fit,
                                    alignment = Alignment.CenterStart
                                )
                            } else {
                                val cleanTrailerTitle = remember(trailerDetail.title) { sanitizeTitle(trailerDetail.title) }
                                Text(
                                    text = cleanTrailerTitle,
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Medium,
                                        letterSpacing = (-0.2).sp,
                                        color = Color.White
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            // Right Side (Glass Action Buttons, Arrangement.spacedBy(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MediaDetailsGlassIconButton(
                                    icon = Icons.Outlined.OpenInNew,
                                    contentDescription = stringResource(R.string.details_open_trailer_external_desc),
                                    onClick = {
                                        try {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(tUrl)))
                                        } catch (_: Exception) {}
                                    },
                                    size = 40.dp,
                                    radius = 12.dp,
                                    iconSize = 18.dp,
                                    hazeState = detailsHazeState,
                                    isOverArtwork = true
                                )
                                MediaDetailsGlassIconButton(
                                    icon = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.details_close_trailer_desc),
                                    onClick = { closeTrailerOverlay() },
                                    size = 40.dp,
                                    radius = 12.dp,
                                    iconSize = 18.dp,
                                    hazeState = detailsHazeState,
                                    isOverArtwork = true
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }
}


/**
 * Small frosted glass mute/unmute button for the ambient backdrop trailer.
 */
@Composable
fun FrostedMuteButton(
    isMuted: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null
) {
    val isAmoled = LocalAmoledMode.current
    val muteLabel = stringResource(
        if (isMuted) R.string.details_unmute_trailer_desc else R.string.details_mute_trailer_desc
    )
    Box(
        modifier = modifier
            .sizeIn(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
            .pressable(
                role = Role.Button,
                onClickLabel = muteLabel,
                debounceIntervalMs = 0L,
                onClick = onToggle
            )
            .tvFocusable(shape = ShapeFull),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .adaptiveGlassSurface(
                    shape = ShapeFull,
                    cornerRadius = 18.dp,
                    hazeState = hazeState,
                    appleHazeMaterial = EuthopiarGlassTokens.AppleHazeMaterial.THIN,
                    isAmoled = isAmoled
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isMuted) LucideIcons.VolumeMute else LucideIcons.VolumeUp,
                contentDescription = muteLabel,
                tint = TextPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Glass surface modifier matching Fix 3:
 * - Small controls: translucent fill (white ~7%), backdrop blur ~18px, 0.5px hairline border (white ~16%).
 * - Over hero artwork: backdrop blur 16-20px, black ~36% luminance anchor + white ~6%, 1dp hairline with vertical gradient (white 32% top, 10% 1/3, 6% 2/3, 16% bottom).
 * - On plain black page: very subtle faint surface (white ~7%) with 0.5px hairline.
 */
@Composable
fun Modifier.mediaDetailsGlassSurface(
    shape: Shape = ShapeM,
    hazeState: HazeState? = null,
    isOverArtwork: Boolean = false,
    alphaFill: Float = 0.07f
): Modifier {
    val context = LocalContext.current
    val isAmoled = LocalAmoledMode.current
    val uiBlurEnabled = LocalUiBlurEnabled.current
    val canBlur = uiBlurEnabled &&
        !context.isLowEndHardware() &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        isOverArtwork &&
        hazeState != null

    val isLiquidGlass = LocalGlassStyle.current == GlassStyle.LIQUID

    return this
        .clip(shape)
        .then(
            if (canBlur) {
                Modifier.hazeEffect(state = hazeState!!) {
                    backgroundColor = EuthopiarGlassTokens.backdropBaseColor(isAmoled)
                    blurRadius = if (isLiquidGlass) {
                        EuthopiarLiquidGlassTokens.CrystalBlurRadius
                    } else {
                        EuthopiarGlassTokens.AppleFrostBlurRadius
                    }
                    tints = if (isLiquidGlass) {
                        EuthopiarLiquidGlassTokens.crystalHazeTints(
                            isAmoled = isAmoled,
                            variant = LiquidGlassVariant.DARK_CRYSTAL
                        )
                    } else {
                        EuthopiarGlassTokens.appleDarkTints(
                            material = EuthopiarGlassTokens.AppleHazeMaterial.ULTRA_THIN,
                            isAmoled = isAmoled
                        )
                    }
                    noiseFactor = if (isLiquidGlass) 0f else EuthopiarGlassTokens.AppleFrostNoiseFactor
                    fallbackTint = HazeTint(EuthopiarGlassTokens.fallbackFill(isAmoled))
                }
            } else {
                Modifier.background(
                    when {
                        isOverArtwork && isAmoled -> EuthopiarColors.GlassFallbackAmoled
                        isOverArtwork -> Color(0xFF0B0D13).copy(alpha = 0.56f)
                        isLiquidGlass && isAmoled -> EuthopiarLiquidGlassTokens.GlazeAmoled.copy(alpha = 0.44f)
                        isLiquidGlass -> EuthopiarLiquidGlassTokens.GlazeDark.copy(alpha = 0.38f)
                        isAmoled -> EuthopiarColors.SurfaceLow.copy(alpha = (alphaFill + 0.04f).coerceAtMost(0.9f))
                        else -> Color.White.copy(alpha = alphaFill)
                    },
                    shape
                )
            }
        )
        .then(
            if (isLiquidGlass) {
                Modifier.liquidGlassButtonEdgeOverlay(shape = shape, isAmoled = isAmoled)
            } else {
                Modifier.appleFrostedEdgeIllumination(
                    shape = shape,
                    isAmoled = isAmoled,
                    borderWidth = if (isOverArtwork) 0.85.dp else EuthopiarGlassTokens.HairlineWidth,
                    borderColorOverride = if (isOverArtwork) null else EuthopiarGlassTokens.HairlineBorder,
                    showBodySheen = canBlur,
                    showInnerTopGlow = canBlur && isOverArtwork
                )
            }
        )
}

/**
 * Monochromatic Glass Chip (Fix 4):
 * 24dp tall, 8dp radius (not fully rounded), 8dp horizontal padding, 12sp medium white text.
 * No yellow badge, no red tomato, no logos, no colors.
 */
@Composable
fun MediaDetailsGlassChip(
    text: String,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null
) {
    Box(
        modifier = modifier
            .height(24.dp)
            .mediaDetailsGlassSurface(
                shape = ShapeS,
                hazeState = hazeState,
                alphaFill = 0.07f
            )
            .padding(horizontal = Dimens.spacing8),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimary
            ).tabularNumbers(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Header circle Back / Close button aligned to Home Header glass tokens.
 */
@Composable
fun MediaDetailsGlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    radius: Dp = 20.dp,
    iconSize: Dp = 20.dp,
    hazeState: HazeState? = null,
    isOverArtwork: Boolean = false
) {
    val reduceMotion = LocalReduceMotion.current
    HeaderGlassActionButton(
        onClickLabel = contentDescription.orEmpty(),
        onClick = onClick,
        modifier = modifier,
        floatingOverArtwork = isOverArtwork,
        hazeState = hazeState,
        reduceMotion = reduceMotion,
        size = size,
        cornerRadius = radius
    ) { pressProgress ->
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = 0.96f),
            modifier = Modifier
                .size(iconSize)
                .liquidButtonIconMotion(
                    pressProgress = pressProgress,
                    nudgeX = if (icon == Icons.AutoMirrored.Filled.ArrowBack) (-2).dp else 0.dp,
                    scaleBoost = 0.16f,
                    reduceMotion = reduceMotion
                )
        )
    }
}

/**
 * 16:9 Backdrop Hero with clean bottom dissolve and ambient trailer player.
 * Dark bottom fade and dark HUD scrim are drawn INSIDE the layer the glass blurs (Fix 3).
 */
@Composable
private fun DetailsBackdropHero(
    backdropUrl: String?,
    logoUrl: String?,
    title: String,
    trailerUrl: String? = null,
    canPlayTrailer: Boolean = false,
    isMuted: Boolean = true,
    onPlaybackActive: (Boolean) -> Unit = {},
    onPlaybackError: () -> Unit = {},
    mediaId: String? = null,
    onHeroClick: (() -> Unit)? = null,
    showMuteButton: Boolean = false,
    onToggleMute: () -> Unit = {},
    hasFailed: Boolean = false,
    screenBg: Color = Color.Black,
    heroHeightOverride: Dp? = null,
    strongTopScrim: Boolean = false,
    captionOverlay: (@Composable () -> Unit)? = null,
    posterUrl: String? = null,
    showBackdropLayer: Boolean = true,
    titleForFallback: String? = title,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val windowDimensions = LocalWindowDimensions.current
    val reduceMotion = LocalReduceMotion.current
    val heroHeight = heroHeightOverride ?: if (windowDimensions.isCompactHeight) {
        (configuration.screenHeightDp * 0.45f).coerceIn(150f, 200f).dp
    } else {
        (configuration.screenHeightDp * 0.38f).coerceIn(240f, 340f).dp
    }

    val baseArtworkUrl = posterUrl?.takeIf { it.isNotBlank() } ?: backdropUrl?.takeIf { it.isNotBlank() }
    val overlayBackdropUrl = backdropUrl?.takeIf { it.isNotBlank() && it != baseArtworkUrl }
    var isOverlayBackdropLoaded by remember(overlayBackdropUrl) { mutableStateOf(false) }
    val backdropLayerAlpha by animateFloatAsState(
        targetValue = if (showBackdropLayer && overlayBackdropUrl != null && isOverlayBackdropLoaded) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 500, easing = Motion.EaseOutQuint),
        label = "heroBackdropLayerAlpha"
    )

    val heroArtworkHazeState = remember { HazeState() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heroHeight)
            .clipToBounds()
            .background(screenBg)
            .then(
                if (onHeroClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onHeroClick() }
                } else Modifier
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (showMuteButton) Modifier.hazeSource(state = heroArtworkHazeState) else Modifier)
        ) {
            // Base artwork stays mounted underneath (poster for Key Art, backdrop otherwise)
            if (baseArtworkUrl != null) {
                if (titleForFallback == null) {
                    val baseRequest = remember(baseArtworkUrl, context) {
                        ImageRequest.Builder(context)
                            .data(baseArtworkUrl)
                            .crossfade(220)
                            .build()
                    }
                    AsyncImage(
                        model = baseRequest,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AppAsyncImage(
                        model = baseArtworkUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        titleForFallback = titleForFallback,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else if (!titleForFallback.isNullOrBlank()) {
                AppAsyncImage(
                    model = null,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    titleForFallback = titleForFallback,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Independent landscape backdrop layer crossfades smoothly without SurfaceLow flash
            if (overlayBackdropUrl != null) {
                val overlayRequest = remember(overlayBackdropUrl, context) {
                    ImageRequest.Builder(context)
                        .data(overlayBackdropUrl)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = overlayRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onSuccess = { isOverlayBackdropLoaded = true },
                    onError = { isOverlayBackdropLoaded = false },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = backdropLayerAlpha }
                )
            }

            // Ambient Backdrop Trailer Player
            if (!trailerUrl.isNullOrBlank() && !hasFailed) {
                AmbientBackdropPlayer(
                    trailerUrl = trailerUrl,
                    canPlay = canPlayTrailer,
                    isMuted = isMuted,
                    onPlaybackActive = onPlaybackActive,
                    onPlaybackError = onPlaybackError,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // dp-based gradient dissolve into screenBg so video window stays clear at every hero height
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val h = size.height.coerceAtLeast(1f)
                        val isKeyArtPosterVisible = !posterUrl.isNullOrBlank() && !showBackdropLayer
                        val topEnd = ((if (strongTopScrim) 76.dp else 60.dp).toPx() / h).coerceIn(0f, 0.45f)
                        val bottomStart = (1f - (if (isKeyArtPosterVisible) 96.dp else if (captionOverlay != null) 116.dp else 108.dp).toPx() / h).coerceIn(topEnd, 1f)
                        val bottomMid = (1f - (if (isKeyArtPosterVisible) 44.dp else 58.dp).toPx() / h).coerceIn(bottomStart, 1f)
                        val bottomLow = (1f - (if (isKeyArtPosterVisible) 18.dp else 24.dp).toPx() / h).coerceIn(bottomMid, 1f)
                        drawRect(
                            brush = Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Black.copy(alpha = if (strongTopScrim) 0.62f else 0.46f),
                                    topEnd to Color.Transparent,
                                    bottomStart to Color.Transparent,
                                    bottomMid to screenBg.copy(alpha = if (isKeyArtPosterVisible) 0.48f else 0.58f),
                                    bottomLow to screenBg.copy(alpha = if (isKeyArtPosterVisible) 0.84f else 0.88f),
                                    1.0f to screenBg
                                )
                            )
                        )
                    }
            )
        }

        if (captionOverlay != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing16, vertical = 12.dp)
            ) {
                captionOverlay()
            }
        }

        // Frosted / Liquid Mute Button overlay (TopEnd when captionOverlay is present so they never overlap)
        AnimatedVisibility(
            visible = showMuteButton,
            enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)) + scaleIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint), initialScale = 0.90f),
            exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(Motion.DurationExit, easing = Motion.DrawerCurve)) + scaleOut(tween(Motion.DurationExit, easing = Motion.DrawerCurve), targetScale = 0.90f),
            modifier = if (captionOverlay != null) {
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = Dimens.spacing8, end = Dimens.spacing8)
            } else {
                Modifier
                    .align(Alignment.BottomEnd)
                    .adaptiveHorizontalSafePadding(baseEnd = Dimens.spacing16, includeRailClearance = false)
                    .padding(bottom = Dimens.spacing16)
            }
        ) {
            FrostedMuteButton(
                isMuted = isMuted,
                onToggle = onToggleMute,
                hazeState = heroArtworkHazeState
            )
        }
    }
}

/**
 * Cinematic loading view with content logo (or clean title + calm progress fallback),
 * motion-safe breathing animation, atmospheric backdrop, and escapable back button.
 */
@Composable
private fun MediaDetailsLoadingView(
    title: String?,
    posterUrl: String?,
    logoUrl: String?,
    screenBg: Color,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
    heroPosterUrl: String? = null,
    settled: Boolean = false
) {
    val context = LocalContext.current
    val reduceMotion = LocalReduceMotion.current
    val cleanTitle = remember(title) { title?.let { sanitizeTitle(it) }.orEmpty() }

    val breatheAlpha: Float
    val breatheScale: Float
    if (reduceMotion) {
        breatheAlpha = 1f
        breatheScale = 1f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "LoadingBreathe")
        breatheAlpha = infiniteTransition.animateFloat(
            initialValue = 0.82f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = EaseInOutCubic),
                repeatMode = RepeatMode.Reverse
            ),
            label = "BreatheAlpha"
        ).value
        breatheScale = infiniteTransition.animateFloat(
            initialValue = 0.985f,
            targetValue = 1.015f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = EaseInOutCubic),
                repeatMode = RepeatMode.Reverse
            ),
            label = "BreatheScale"
        ).value
    }

    val loadingBackdropHaze = remember { HazeState() }

    Box(
        modifier = modifier
            .fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = loadingBackdropHaze)
                .background(screenBg)
        ) {
        // 1. Opened from a thumbnail: the same artwork, full strength, so the card itself grows
        if (!heroPosterUrl.isNullOrBlank()) {
            val screen = LocalConfiguration.current
            val headerHeight = (screen.screenHeightDp * 0.38f).coerceIn(240f, 340f).dp
            // full poster while the card grows, then it glides up into the page header
            val heroHeight by animateDpAsState(
                targetValue = if (settled) headerHeight else (screen.screenWidthDp * 1.5f).dp,
                animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.9f, stiffness = 220f),
                label = "heroSettle"
            )
            val skeletonAlpha by animateFloatAsState(
                targetValue = if (settled) 1f else 0f,
                animationSpec = tween(320),
                label = "skeletonIn"
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = headerHeight + 88.dp, start = 16.dp, end = 16.dp)
                    .graphicsLayer { alpha = skeletonAlpha },
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                listOf(0.45f to 12.dp, 1f to 48.dp, 1f to 52.dp, 1f to 12.dp, 0.92f to 12.dp, 0.7f to 12.dp)
                    .forEach { (widthFraction, barHeight) ->
                        Box(
                            Modifier
                                .fillMaxWidth(widthFraction)
                                .height(barHeight)
                                .background(Color.White.copy(alpha = 0.07f), RoundedCornerShape(barHeight / 3))
                        )
                    }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight)
                    .align(Alignment.TopCenter)
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(heroPosterUrl)
                        // already in memory from the card: show it on the very first frame
                        .placeholderMemoryCacheKey(heroPosterUrl)
                        .build(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.55f to Color.Transparent,
                                1f to screenBg
                            )
                        )
                )
            }
        } else if (!posterUrl.isNullOrBlank()) {
        // Atmospheric Ambient Backdrop (Dimmed & Scrimmed)
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(posterUrl)
                    .crossfade(250)
                    .build(),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 0.16f },
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                screenBg.copy(alpha = 0.82f),
                                screenBg.copy(alpha = 0.94f),
                                screenBg
                            )
                        )
                    )
            )
        }
        }

        // 2. Optical Center Breathing Content Custom Logo (with title/spinner fallback)
        var isLogoFailed by remember(logoUrl) { mutableStateOf(false) }

        Box(
            modifier = Modifier
                // below the artwork when the poster is showing
                .align(
                    if (heroPosterUrl.isNullOrBlank()) Alignment.Center
                    else androidx.compose.ui.BiasAlignment(-0.85f, -0.04f)
                )
                .padding(horizontal = Dimens.spacing32)
                .graphicsLayer {
                    scaleX = breatheScale
                    scaleY = breatheScale
                    alpha = breatheAlpha
                },
            contentAlignment = Alignment.Center
        ) {
            if (!logoUrl.isNullOrBlank() && !isLogoFailed) {
                Box(
                    modifier = Modifier
                        .size(width = 300.dp, height = 130.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.04f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(logoUrl)
                        .crossfade(260)
                        .transformations(TrimTransparentTransformation())
                        .build(),
                    contentDescription = cleanTitle,
                    onError = { isLogoFailed = true },
                    modifier = Modifier
                        .heightIn(min = 40.dp, max = 76.dp)
                        .widthIn(max = 260.dp),
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.Center
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Dimens.spacing16)
                ) {
                    if (cleanTitle.isNotBlank()) {
                        Text(
                            text = cleanTitle,
                            style = AppTypography.headlineMedium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = TextWhite72,
                        trackColor = Color.White.copy(alpha = 0.14f)
                    )
                }
            }
        }

        // 3. Persistent escapable Back Button during slow metadata/provider loads
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(top = Dimens.spacing8)
                .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing16, includeRailClearance = false)
                .zIndex(10f)
        ) {
            MediaDetailsGlassIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.onboarding_back),
                onClick = onBack,
                hazeState = loadingBackdropHaze,
                size = 40.dp,
                radius = 14.dp,
                iconSize = 20.dp,
                isOverArtwork = true
            )
        }
    }
}

/**
 * Title Header: Clear PNG logo or styled heading title (medium weight, no bold).
 */
@Composable
private fun DetailsTitleHeader(
    title: String,
    logoUrl: String?,
    modifier: Modifier = Modifier,
    alphaProvider: () -> Float = { 1f }
) {
    val cleanTitle = remember(title) { sanitizeTitle(title) }
    var isLogoFailed by remember(logoUrl) { mutableStateOf(false) }
    val titleLogoRequest = rememberSharedClearLogoRequest(logoUrl, crossfadeMs = 220)
    Box(
        modifier = modifier.graphicsLayer { this.alpha = alphaProvider() }
    ) {
        if (titleLogoRequest != null && !isLogoFailed) {
            AsyncImage(
                model = titleLogoRequest,
                contentDescription = cleanTitle,
                onError = { isLogoFailed = true },
                modifier = Modifier
                    .heightIn(min = 40.dp, max = 64.dp)
                    .widthIn(max = 260.dp),
                contentScale = ContentScale.Fit,
                alignment = Alignment.CenterStart
            )
        } else {
            Text(
                text = cleanTitle,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                ),
                modifier = Modifier.semantics { heading() }
            )
        }
    }
}

/**
 * Metadata Block (Fix 4):
 * Line 1: Meta text items (year · seasons/duration · genres)
 * Line 2: One wrapping row directly under the metadata line and above the Play button,
 * containing four plain glass chips: content rating (TV-14), quality (4K), IMDb 7.0, RT 72%.
 * Chips: 24dp tall, 8dp radius, 8dp horizontal padding, 12sp medium white text, 6dp gaps.
 * No yellow badge, no red tomato, no logos, no colors. Hide any chip whose data is missing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailsMetaBlock(
    detail: MediaDetail,
    hazeState: HazeState? = null
) {
    val isLiveTv = isLiveTvDetail(detail)
    val isTv = !isLiveTv && (detail.type == MediaType.TV_SERIES || detail.type == MediaType.ANIME)
    val liveTvLabel = stringResource(R.string.search_type_live_tv)
    val totalSeasons = if (isTv) resolveDisplaySeasonCount(detail) else 0
    val seasonsLabel = if (totalSeasons > 1) {
        stringResource(R.string.details_seasons_many, totalSeasons)
    } else if (totalSeasons == 1) {
        stringResource(R.string.details_season_one)
    } else null
    val metaTextItems = remember(detail, isLiveTv, liveTvLabel, seasonsLabel) {
        buildList {
            if (isLiveTv) {
                add(liveTvLabel)
            } else {
                detail.year?.let { if (it > 0) add("$it") }
                val durationOrSeasons = if (isTv && detail.episodes.isNotEmpty()) {
                    seasonsLabel
                } else {
                    detail.duration
                }
                durationOrSeasons?.takeIf { it.isNotBlank() }?.let { add(it) }
            }
            if (detail.genres.isNotEmpty()) {
                add(detail.genres.take(2).joinToString(", "))
            }
        }
    }

    val contentRating = detail.contentRating?.takeIf { it.isNotBlank() }
    val qualityLabel = when {
        detail.episodes.any { it.title.contains("4K", ignoreCase = true) } || detail.title.contains("4K", ignoreCase = true) -> "4K"
        detail.episodes.any { it.title.contains("1080", ignoreCase = true) } || detail.title.contains("1080", ignoreCase = true) -> "1080p"
        !isLiveTv && (detail.episodes.isNotEmpty() || detail.type == MediaType.MOVIE) -> "HD"
        else -> null
    }

    val imdbRating = remember(detail.rating) { formatImdbScoreValue(detail.rating) }
    val rtScore = detail.rottenTomatoesRating?.takeIf { it.isNotBlank() }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Line 1: Metadata line
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
            verticalArrangement = Arrangement.spacedBy(Dimens.spacing4),
            modifier = Modifier.fillMaxWidth()
        ) {
            metaTextItems.forEachIndexed { index, item ->
                if (index > 0) {
                    Text(
                        text = "·",
                        style = AppTypography.labelSmall,
                        color = TextWhite54,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
                Text(
                    text = item,
                    style = AppTypography.labelSmall.tabularNumbers(),
                    color = TextWhite54,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            }
        }

        // Line 2: One wrapping row directly under the metadata line and above the Play button
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) {
            if (!contentRating.isNullOrBlank()) {
                MediaDetailsGlassChip(
                    text = contentRating,
                    hazeState = hazeState
                )
            }
            if (!qualityLabel.isNullOrBlank()) {
                MediaDetailsGlassChip(
                    text = qualityLabel,
                    hazeState = hazeState
                )
            }
            if (!imdbRating.isNullOrBlank()) {
                ImdbGlassBadgeChip(
                    rawRating = detail.rating,
                    hazeState = hazeState
                )
            }
            if (!rtScore.isNullOrBlank()) {
                val formattedRt = if (rtScore.endsWith("%")) rtScore else "$rtScore%"
                MediaDetailsGlassChip(
                    text = stringResource(R.string.details_rt_badge, formattedRt),
                    hazeState = hazeState
                )
            }
        }
    }
}

@Composable
private fun DetailsActionBlock(
    detail: MediaDetail,
    targetEpisode: EpisodeItem?,
    latestPlayback: PlaybackHistoryEntity?,
    isInWatchlist: Boolean,
    watchlistStatus: String? = null,
    isInPlaylist: Boolean = false,
    downloads: List<DownloadItem> = emptyList(),
    hasStreamEngine: Boolean = true,
    onPlay: () -> Unit,
    onWatchlist: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onTrailer: (() -> Unit)? = null,
    onPlaylist: (() -> Unit)? = null,
    onPlayOnTv: (() -> Unit)? = null,
    isTvConnected: Boolean = false,
    hazeState: HazeState? = null,
    onShowMessage: (String) -> Unit = {}
) {
    val isLiveTv = isLiveTvDetail(detail)
    val actionState = remember(latestPlayback, detail.type) {
        PlaybackTargetHelper.resolveActionState(latestPlayback, detail.type)
    }

    val playFocusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    val windowDimensions = rememberWindowDimensions()

    LaunchedEffect(windowDimensions.isTV, detail.id) {
        if (windowDimensions.isTV) {
            kotlinx.coroutines.delay(120)
            try {
                playFocusRequester.requestFocus()
            } catch (_: Exception) {}
        }
    }

    val resolvedActions = rememberResolvedDetailsActionState(
        detail = detail,
        targetEpisode = targetEpisode,
        isInWatchlist = isInWatchlist,
        watchlistStatus = watchlistStatus,
        downloads = downloads,
        onDownload = onDownload,
        onShowMessage = onShowMessage
    )
    val isDownloading = resolvedActions.isDownloading
    val isPaused = resolvedActions.isPaused
    val isDownloaded = resolvedActions.isDownloaded
    val resolvedProgressFraction = resolvedActions.progressFraction
    val downloadLabel = resolvedActions.downloadLabel
    val downloadIcon = resolvedActions.downloadIcon
    val handleDownloadClick = resolvedActions.onDownloadClick

    val primaryAmbientGlow = rememberPosterTint(
        itemId = detail.id,
        imageUrl = detail.backdropUrl ?: detail.posterUrl,
        fallbackColor = Color.White
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        val primaryLabel = if (isLiveTv) {
            stringResource(R.string.playback_watch_live)
        } else {
            actionState.localizedLabel()
        }
        PrimaryButton(
            text = primaryLabel,
            icon = LucideIcons.Play,
            onClick = onPlay,
            isFaded = !hasStreamEngine,
            ambientGlowColor = primaryAmbientGlow,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(playFocusRequester)
        )

        if (!isLiveTv && actionState is PlaybackActionState.Resume) {
            Spacer(modifier = Modifier.height(Dimens.spacing8))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                modifier = Modifier.fillMaxWidth()
            ) {
                ProgressBarThin(
                    progress = actionState.progress,
                    modifier = Modifier.weight(1f),
                    color = Color.White.copy(alpha = 0.85f),
                    trackColor = Color.White.copy(alpha = 0.14f)
                )
                Text(
                    text = stringResource(R.string.hero_minutes_left, actionState.minutesLeft),
                    style = AppTypography.timeLabel.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = Color.White.copy(alpha = 0.60f)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        val watchlistLabel = resolvedActions.watchlistLabel
        val playlistButtonLabel = stringResource(R.string.details_playlist)
        val shareButtonLabel = stringResource(R.string.details_share)
        val tvButtonLabel = stringResource(if (isTvConnected) R.string.details_on_tv else R.string.details_tv)
        val watchlistIcon = if (isInWatchlist) Icons.Outlined.Check else LucideIcons.Bookmark

        // Action Buttons Row: 5 equal columns, glass rounded squares (up to 46x46dp, 15dp radius)
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isTightActionRow = maxWidth < 310.dp
            if (isTightActionRow) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                    verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                ) {
                    val tightModifier = Modifier.widthIn(min = 56.dp, max = 72.dp)
                    ActionButtonItem(
                        icon = watchlistIcon,
                        label = watchlistLabel,
                        onClick = onWatchlist,
                        isActive = isInWatchlist,
                        hazeState = hazeState,
                        modifier = tightModifier
                    )
                    if (onPlaylist != null) {
                        ActionButtonItem(
                            icon = Icons.Outlined.PlaylistAdd,
                            label = playlistButtonLabel,
                            onClick = onPlaylist,
                            showDot = isInPlaylist,
                            isActive = isInPlaylist,
                            hazeState = hazeState,
                            modifier = tightModifier
                        )
                    }
                    if (!isLiveTv) {
                        ActionButtonItem(
                            icon = downloadIcon,
                            label = downloadLabel,
                            onClick = handleDownloadClick,
                            isActive = isDownloaded || isDownloading || isPaused,
                            isDownloading = isDownloading,
                            isPaused = isPaused,
                            downloadProgress = resolvedProgressFraction,
                            hazeState = hazeState,
                            modifier = tightModifier
                        )
                    }
                    ActionButtonItem(
                        icon = Icons.Outlined.Share,
                        label = shareButtonLabel,
                        onClick = onShare,
                        hazeState = hazeState,
                        modifier = tightModifier
                    )
                    if (onPlayOnTv != null) {
                        ActionButtonItem(
                            icon = if (isTvConnected) Icons.Outlined.CastConnected else Icons.Outlined.Tv,
                            label = tvButtonLabel,
                            onClick = onPlayOnTv,
                            isActive = isTvConnected,
                            showDot = isTvConnected,
                            hazeState = hazeState,
                            modifier = tightModifier
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
                ) {
                    ActionButtonItem(
                        icon = watchlistIcon,
                        label = watchlistLabel,
                        onClick = onWatchlist,
                        isActive = isInWatchlist,
                        hazeState = hazeState,
                        modifier = Modifier.weight(1f)
                    )
                    if (onPlaylist != null) {
                        ActionButtonItem(
                            icon = Icons.Outlined.PlaylistAdd,
                            label = playlistButtonLabel,
                            onClick = onPlaylist,
                            showDot = isInPlaylist,
                            isActive = isInPlaylist,
                            hazeState = hazeState,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (!isLiveTv) {
                        ActionButtonItem(
                            icon = downloadIcon,
                            label = downloadLabel,
                            onClick = handleDownloadClick,
                            isActive = isDownloaded || isDownloading || isPaused,
                            isDownloading = isDownloading,
                            isPaused = isPaused,
                            downloadProgress = resolvedProgressFraction,
                            hazeState = hazeState,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    ActionButtonItem(
                        icon = Icons.Outlined.Share,
                        label = shareButtonLabel,
                        onClick = onShare,
                        hazeState = hazeState,
                        modifier = Modifier.weight(1f)
                    )
                    if (onPlayOnTv != null) {
                        ActionButtonItem(
                            icon = if (isTvConnected) Icons.Outlined.CastConnected else Icons.Outlined.Tv,
                            label = tvButtonLabel,
                            onClick = onPlayOnTv,
                            isActive = isTvConnected,
                            showDot = isTvConnected,
                            hazeState = hazeState,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionButtonItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    isDownloading: Boolean = false,
    isPaused: Boolean = false,
    downloadProgress: Float = 0f,
    showDot: Boolean = false,
    hazeState: HazeState? = null
) {
    val reduceMotion = LocalReduceMotion.current
    val isAmoled = LocalAmoledMode.current
    val pressState = rememberLiquidPressState()
    val pressProgress = animateLiquidPressProgress(
        isPressed = pressState.isPressed,
        enabled = true
    )

    val animatedProgress by animateFloatAsState(
        targetValue = downloadProgress.coerceIn(0f, 1f),
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationEnter, easing = Motion.EaseOutQuint),
        label = "actionDownloadProgress"
    )

    val tileShape = ShapeCard

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            contentAlignment = Alignment.Center
        ) {
            val tileSize = minOf(46.dp, maxWidth)
            Box(
                modifier = Modifier
                    .size(tileSize)
                    .adaptiveGlassPressable(
                        pressState = pressState,
                        enabled = true,
                        liquidSwellScale = EuthopiarMotionTokens.LiquidButtonSwellScaleCircle,
                        frostedScaleDown = EuthopiarMotionTokens.PressScaleCompact,
                        onClickLabel = label,
                        onClick = onClick
                    )
                    .tvFocusable(shape = tileShape)
                    .glassElevationShadow(cornerRadius = 15.dp, elevationAlpha = if (isActive) 0.20f else 0.14f)
                    .adaptiveGlassSurface(
                        shape = tileShape,
                        cornerRadius = 15.dp,
                        hazeState = hazeState,
                        appleHazeMaterial = EuthopiarGlassTokens.AppleHazeMaterial.THIN,
                        pressProgress = pressProgress,
                        isAmoled = isAmoled,
                        variant = LiquidGlassVariant.DARK_CRYSTAL,
                        touchPointNormalized = pressState.touchNormalized,
                        pressState = pressState
                    )
                    .then(
                        if (isActive) {
                            Modifier.background(Color.White.copy(alpha = 0.08f), tileShape)
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {

            if (isDownloading) {
                Box(contentAlignment = Alignment.Center) {
                    if (downloadProgress <= 0.001f) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.2f),
                            strokeCap = StrokeCap.Round
                        )
                    } else {
                        CircularProgressIndicator(
                            progress = { animatedProgress.coerceAtLeast(0.04f) },
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.2f),
                            strokeCap = StrokeCap.Round
                        )
                    }
                    Icon(
                        imageVector = LucideIcons.Pause,
                        contentDescription = stringResource(R.string.library_action_pause),
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                }
            } else if (isPaused) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { animatedProgress.coerceAtLeast(0.04f) },
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = Color.White.copy(alpha = 0.5f),
                        trackColor = Color.White.copy(alpha = 0.2f),
                        strokeCap = StrokeCap.Round
                    )
                    Icon(
                        imageVector = LucideIcons.Play,
                        contentDescription = stringResource(R.string.details_resume),
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            } else {
                AnimatedContent(
                    targetState = icon,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            (scaleIn(tween(Motion.DurationFast, easing = Motion.EaseOutQuint), initialScale = 0.95f) +
                                fadeIn(tween(Motion.DurationFast)))
                                .togetherWith(
                                    scaleOut(tween(Motion.DurationExit, easing = Motion.DrawerCurve), targetScale = 0.95f) +
                                        fadeOut(tween(Motion.DurationExit))
                                )
                        }
                    },
                    label = "actionIconAnim"
                ) { targetIcon ->
                    Icon(
                        imageVector = targetIcon,
                        contentDescription = label,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (showDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 6.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = label,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontSize = 11.sp,
                fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                color = if (isActive) Color.White else Color.White.copy(alpha = 0.70f)
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Expandable Synopsis Block (medium font weight, no bold).
 */
@Composable
private fun ExpandableOverview(overview: String?) {
    if (overview.isNullOrBlank()) return
    val reduceMotion = LocalReduceMotion.current
    var expanded by remember(overview) { mutableStateOf(false) }
    var canExpand by remember(overview) { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = overview,
            style = AppTypography.bodyLarge,
            color = TextWhite72,
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { textLayoutResult ->
                if (!expanded) {
                    canExpand = textLayoutResult.hasVisualOverflow || textLayoutResult.lineCount > 3
                }
            },
            modifier = Modifier.animateContentSize(
                animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringAccordionSize
            )
        )
        if (canExpand) {
            Box(
                modifier = Modifier
                    .heightIn(min = Dimens.minTouchTarget)
                    .pressable { expanded = !expanded },
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = stringResource(if (expanded) R.string.details_less else R.string.details_more),
                    style = AppTypography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary
                )
            }
        }
    }
}

@Composable
internal fun EpisodesPaginationButtons(
    safeChunkIndex: Int,
    chunkCount: Int,
    chunkSize: Int,
    totalEpisodes: Int,
    hazeState: HazeState? = null,
    onSelectChunk: (Int) -> Unit,
    onScrolled: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (chunkCount <= 1) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (safeChunkIndex > 0) {
            val prevStart = (safeChunkIndex - 1) * chunkSize + 1
            val prevEnd = safeChunkIndex * chunkSize
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(Dimens.minTouchTarget)
                    .mediaDetailsGlassSurface(
                        shape = ShapeM,
                        hazeState = hazeState,
                        alphaFill = 0.08f
                    )
                    .pressable {
                        onSelectChunk(safeChunkIndex - 1)
                        onScrolled()
                    }
                    .padding(horizontal = Dimens.spacing12),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.details_prev_episodes_range, prevStart, prevEnd),
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary
                        ).tabularNumbers(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (safeChunkIndex < chunkCount - 1) {
            val nextStart = (safeChunkIndex + 1) * chunkSize + 1
            val nextEnd = minOf((safeChunkIndex + 2) * chunkSize, totalEpisodes)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(Dimens.minTouchTarget)
                    .mediaDetailsGlassSurface(
                        shape = ShapeM,
                        hazeState = hazeState,
                        alphaFill = 0.12f
                    )
                    .border(
                        width = Dimens.HairlineWidth,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.45f),
                                Color.White.copy(alpha = 0.15f)
                            )
                        ),
                        shape = ShapeM
                    )
                    .pressable {
                        onSelectChunk(safeChunkIndex + 1)
                        onScrolled()
                    }
                    .padding(horizontal = Dimens.spacing12),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                ) {
                    Text(
                        text = stringResource(R.string.details_next_episodes_range, nextStart, nextEnd),
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        ).tabularNumbers(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private data class ResolvedDetailsActionState(
    val downloadLabel: String,
    val downloadIcon: ImageVector,
    val isDownloading: Boolean,
    val isPaused: Boolean,
    val isDownloaded: Boolean,
    val isDownloadFailed: Boolean,
    val progressFraction: Float,
    val watchlistLabel: String,
    val onDownloadClick: () -> Unit
)

@Composable
private fun rememberResolvedDetailsActionState(
    detail: MediaDetail,
    targetEpisode: EpisodeItem?,
    isInWatchlist: Boolean,
    watchlistStatus: String?,
    downloads: List<DownloadItem>,
    onDownload: () -> Unit,
    onShowMessage: (String) -> Unit
): ResolvedDetailsActionState {
    val context = LocalContext.current
    val isLiveTv = isLiveTvDetail(detail)
    val isTv = !isLiveTv && (detail.type == MediaType.TV_SERIES || detail.type == MediaType.ANIME || detail.episodes.isNotEmpty())

    val mediaDownload = remember(downloads, detail.id, detail.title) {
        downloads.firstOrNull {
            (it.mediaId == detail.id || it.title.equals(detail.title, ignoreCase = true)) && it.episodeId == null
        }
    }

    val seriesDownloads = remember(downloads, detail.id, detail.title, detail.episodes, isTv) {
        if (!isTv) emptyList()
        else downloads.filter { item ->
            item.mediaId == detail.id ||
                item.title.contains(detail.title, ignoreCase = true) ||
                detail.episodes.any { ep -> ep.id == item.episodeId }
        }
    }

    val activeDownloadingEp = remember(seriesDownloads) {
        seriesDownloads.firstOrNull { it.state == DownloadState.DOWNLOADING || it.state == DownloadState.QUEUED }
    }
    val activePausedEp = remember(seriesDownloads) {
        seriesDownloads.firstOrNull { it.state == DownloadState.PAUSED }
    }
    val activeFailedEp = remember(seriesDownloads) {
        seriesDownloads.firstOrNull { it.state == DownloadState.FAILED }
    }
    val targetEpDownload = remember(seriesDownloads, targetEpisode) {
        if (targetEpisode == null) null
        else seriesDownloads.firstOrNull {
            it.episodeId == targetEpisode.id ||
                (it.seasonNumber == targetEpisode.seasonNumber && it.episodeNumber == targetEpisode.episodeNumber)
        }
    }

    val (resolvedDownloadState, resolvedProgressFraction) = remember(
        isTv, mediaDownload, seriesDownloads, activeDownloadingEp, activePausedEp, activeFailedEp, targetEpDownload
    ) {
        if (isTv) {
            when {
                activeDownloadingEp != null -> {
                    val p = (activeDownloadingEp.progressPercentage / 100f).coerceIn(0f, 1f)
                    DownloadState.DOWNLOADING to p
                }
                activePausedEp != null -> {
                    val p = (activePausedEp.progressPercentage / 100f).coerceIn(0f, 1f)
                    DownloadState.PAUSED to p
                }
                targetEpDownload != null -> {
                    val p = (targetEpDownload.progressPercentage / 100f).coerceIn(0f, 1f)
                    targetEpDownload.state to p
                }
                activeFailedEp != null -> {
                    DownloadState.FAILED to 0f
                }
                seriesDownloads.isNotEmpty() && seriesDownloads.all { it.state == DownloadState.COMPLETED } -> {
                    DownloadState.COMPLETED to 1f
                }
                else -> null to 0f
            }
        } else {
            if (mediaDownload != null) {
                val p = (mediaDownload.progressPercentage / 100f).coerceIn(0f, 1f)
                mediaDownload.state to p
            } else {
                null to 0f
            }
        }
    }

    val isDownloading = resolvedDownloadState == DownloadState.DOWNLOADING || resolvedDownloadState == DownloadState.QUEUED
    val isPaused = resolvedDownloadState == DownloadState.PAUSED
    val isDownloaded = resolvedDownloadState == DownloadState.COMPLETED
    val isDownloadFailed = resolvedDownloadState == DownloadState.FAILED

    val downloadLabel = when {
        isDownloaded -> stringResource(R.string.details_downloaded)
        isDownloading -> stringResource(R.string.details_downloading)
        isPaused -> stringResource(R.string.library_status_paused)
        isDownloadFailed -> stringResource(R.string.action_retry)
        else -> stringResource(R.string.details_download)
    }
    val downloadIcon = when {
        isDownloaded -> Icons.Outlined.Check
        isDownloading -> LucideIcons.Pause
        isPaused -> LucideIcons.Play
        isDownloadFailed -> Icons.Outlined.Refresh
        else -> Icons.Outlined.Download
    }
    val watchlistLabel = when {
        !isInWatchlist -> stringResource(R.string.details_add_to_watchlist)
        watchlistStatus == "WATCHING" -> stringResource(R.string.details_status_watching)
        watchlistStatus == "COMPLETED" -> stringResource(R.string.details_status_completed)
        watchlistStatus == "TO_BE_WATCHED" -> stringResource(R.string.details_status_to_watch)
        else -> stringResource(R.string.details_status_saved)
    }

    val handleDownloadClick: () -> Unit = {
        val downloadRepo = DownloadRepository.getInstance(context)
        when {
            isLiveTv -> {
                onShowMessage(context.getString(R.string.details_live_no_download))
            }
            isDownloading -> {
                val activeItem = if (isTv) activeDownloadingEp else mediaDownload
                if (activeItem != null) downloadRepo.pauseDownload(activeItem.id)
            }
            isPaused -> {
                val pausedItem = if (isTv) (activePausedEp ?: targetEpDownload) else mediaDownload
                if (pausedItem != null) downloadRepo.resumeDownload(pausedItem.id)
            }
            isDownloadFailed -> {
                val failedItem = if (isTv) (activeFailedEp ?: targetEpDownload) else mediaDownload
                if (failedItem != null) downloadRepo.resumeDownload(failedItem.id) else onDownload()
            }
            isDownloaded -> {
                onShowMessage(context.getString(R.string.details_already_downloaded))
            }
            else -> onDownload()
        }
    }

    return ResolvedDetailsActionState(
        downloadLabel = downloadLabel,
        downloadIcon = downloadIcon,
        isDownloading = isDownloading,
        isPaused = isPaused,
        isDownloaded = isDownloaded,
        isDownloadFailed = isDownloadFailed,
        progressFraction = resolvedProgressFraction,
        watchlistLabel = watchlistLabel,
        onDownloadClick = handleDownloadClick
    )
}

@Composable
private fun CastGallerySection(
    castMembers: List<CastMember>,
    onCastClick: (CastMember) -> Unit
) {
    if (castMembers.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.details_cast_and_crew),
            style = AppTypography.titleMedium,
            color = TextPrimary,
            modifier = Modifier
                .padding(horizontal = Dimens.spacing16)
                .padding(bottom = Dimens.spacing8)
                .semantics { heading() }
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = Dimens.spacing16),
            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(castMembers, key = { index, it -> "${it.name}_${it.character}_$index" }) { _, cast ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(80.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .pressable(
                            onClick = { onCastClick(cast) },
                            role = Role.Button,
                            onClickLabel = cast.name
                        )
                        .padding(vertical = 4.dp)
                ) {
                    AppAsyncImage(
                        model = cast.profileUrl,
                        contentDescription = cast.name,
                        contentScale = ContentScale.Crop,
                        titleForFallback = cast.name,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .border(0.5.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing4))
                    // Fixed footer height keeps Cast rail height identical whether character text exists or not
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(30.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Top
                    ) {
                        Text(
                            text = cast.name,
                            style = AppTypography.labelSmall.copy(lineHeight = 14.sp),
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = cast.character.orEmpty(),
                            style = AppTypography.labelSmall.copy(fontSize = 10.sp, lineHeight = 14.sp),
                            color = TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
