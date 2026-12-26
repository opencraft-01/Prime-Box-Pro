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

    val handlePlayRequest: (detail: MediaDetail, episode: EpisodeItem?) -> Unit = remember(hasAnyStreamProviders, onPlayMedia) {
        { d, ep ->
            if (!hasAnyStreamProviders) {
                showNoPluginsDialog = true
            } else {
                safeNavigate { onPlayMedia(d, ep) }
            }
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
    val episodeLayoutScope = rememberCoroutineScope()
    val onToggleEpisodeLayout: () -> Unit = {
        val next = if (episodeLayoutStyle == EpisodeLayoutStyle.HORIZONTAL) {
            EpisodeLayoutStyle.VERTICAL
        } else {
            EpisodeLayoutStyle.HORIZONTAL
        }
        episodeLayoutScope.launch { prefsRepo.setEpisodeLayoutStyle(next) }
    }
    val downloadRepository = remember { DownloadRepository.getInstance(context) }
    val downloads by downloadRepository.downloads.collectAsState()

    val detailsHazeState = rememberHazeState()
    var selectedTabIndex by remember { mutableIntStateOf(0) }

    var showSeasonSheet by remember { mutableStateOf(false) }
    var showDownloadSheet by remember { mutableStateOf(false) }
    var showPlaySheet by remember { mutableStateOf(false) }
    var playSheetEpisode by remember { mutableStateOf<EpisodeItem?>(null) }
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
                    val isLiveTv = detail.type == MediaType.LIVE_TV ||
                        detail.url.contains("stremio_type:channel", ignoreCase = true) ||
                        detail.url.contains("stremio_type:tv_channel", ignoreCase = true) ||
                        detail.url.contains("stremio_type:live", ignoreCase = true)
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

                    // Episode pagination / chunking (max 20 episodes displayed at a time)
                    val lazySeasonEpisodes = remember(detail.episodes, selectedSeason) {
                        detail.episodes.filter { it.seasonNumber == (selectedSeason ?: 1) }
                    }
                    val chunkSize = 20
                    val totalEpisodes = lazySeasonEpisodes.size
                    val isChunked = totalEpisodes > chunkSize
                    val chunkCount = if (isChunked) (totalEpisodes + chunkSize - 1) / chunkSize else 1
                    var selectedChunkIndex by remember(detail.id, selectedSeason) { mutableIntStateOf(0) }
                    val safeChunkIndex = selectedChunkIndex.coerceIn(0, (chunkCount - 1).coerceAtLeast(0))
                    val displayedEpisodes = remember(lazySeasonEpisodes, safeChunkIndex, isChunked) {
                        if (!isChunked) lazySeasonEpisodes
                        else {
                            val s = safeChunkIndex * chunkSize
                            lazySeasonEpisodes.subList(s, minOf(s + chunkSize, totalEpisodes))
                        }
                    }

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
                        val canPlayAmbientTrailer = !hasTrailerFailed &&
                            isBackdropTrailerEnabled &&
                            !detail.trailerUrl.isNullOrBlank() &&
                            !isMetered &&
                            !isPowerSaver &&
                            !showTrailerDialog &&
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
                                    DetailsBackdropHero(
                                        backdropUrl = detail.backdropUrl ?: detail.posterUrl,
                                        logoUrl = detail.logoUrl,
                                        title = detail.title,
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
                                        hasFailed = hasTrailerFailed
                                    )

                                    Spacer(modifier = Modifier.height(Dimens.spacing16))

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
                                        onPlay = {
                                            if (com.primebox.app.pro.data.AdminGate.isAdmin(context)) {
                                                playSheetEpisode = targetEpisodeForPlay
                                                showPlaySheet = true
                                            } else {
                                                safeNavigate { onPlayMedia(detail, targetEpisodeForPlay) }
                                            }
                                        },
                                        onWatchlist = { showWatchlistSheet = true },
                                        onDownload = {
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
                                        },
                                        onShare = {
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
                                        },
                                        onTrailer = if (!detail.trailerUrl.isNullOrBlank()) { { showTrailerDialog = true } } else null,
                                        onPlaylist = { showAddToPlaylistSheet = true },
                                        onPlayOnTv = {
                                            openPlayOnTv(
                                                detail,
                                                targetEpisodeForPlay,
                                                resumePlaybackForPlay,
                                                !isTv
                                            )
                                        },
                                        isTvConnected = isTvConnected,
                                        onShowMessage = { snackbarController.show(it) }
                                    )

                                    Spacer(modifier = Modifier.height(Dimens.spacing16))

                                    ExpandableOverview(overview = detail.synopsis)

                                    if (trailers.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(Dimens.spacing16))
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

                                // Right Column: Prime Video Style Tabs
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
                                            end = splitPadding,
                                            bottom = splitPadding
                                        )
                                ) {
                                    DetailsTabsContent(
                                        detail = detail,
                                        isTv = isTv,
                                        selectedSeason = selectedSeason ?: 1,
                                        castMembers = castMembers,
                                        onCastClick = { viewModel.openCastMember(it) },
                                        episodePlaybackMap = episodePlaybackMap,
                                        downloads = downloads,
                                        onSelectSeason = { showSeasonSheet = true },
                                        onPlayEpisode = { ep ->
                                            if (com.primebox.app.pro.data.AdminGate.isAdmin(context)) {
                                                playSheetEpisode = ep
                                                showPlaySheet = true
                                            } else {
                                                safeNavigate { onPlayMedia(detail, ep) }
                                            }
                                        },
                                        onDownloadEpisode = { ep ->
                                            episodeToDownload = ep
                                            showDownloadSheet = true
                                        },
                                        onToggleWatched = { ep -> viewModel.toggleEpisodeWatched(detail, ep) },
                                        onNavigateToMedia = onNavigateToMedia?.let { nav -> { item -> safeNavigate { nav(item) } } },
                                        onAddToPlaylistEpisode = { selectedEpisodeForPlaylist = it },
                                        onAddToPlaylistMedia = { selectedRelatedMediaForPlaylist = it },
                                        isTvConnected = isTvConnected,
                                        connectedTvName = connectedTv?.name,
                                        onPlayOnTvEpisode = { ep ->
                                            openPlayOnTv(
                                                detail,
                                                ep,
                                                episodePlaybackMap[ep.seasonNumber to ep.episodeNumber],
                                                true
                                            )
                                        },
                                        selectedTabIndex = selectedTabIndex,
                                        onTabSelected = { selectedTabIndex = it },
                                        hazeState = detailsHazeState,
                                        isTabRowVisible = true,
                                        displayedEpisodes = displayedEpisodes,
                                        totalEpisodesCount = totalEpisodes,
                                        chunkCount = chunkCount,
                                        selectedChunkIndex = safeChunkIndex,
                                        chunkSize = chunkSize,
                                        onSelectChunk = { selectedChunkIndex = it },
                                        onScrollToEpisodesHeader = {
                                            coroutineScope.launch {
                                                rightScrollState.animateScrollTo(0)
                                            }
                                        },
                                        renderEpisodes = true,
                                        batchDownloadState = batchDownloadState,
                                        onOpenBatchDownload = if (totalEpisodes > 0) {
                                            { showBatchDownloadSheet = true }
                                        } else null,
                                        onOpenRecommender = onOpenRecommender,
                                        episodeLayoutStyle = episodeLayoutStyle,
                                        onToggleEpisodeLayout = onToggleEpisodeLayout,
                                        detailsLayoutStyle = detailsLayoutStyle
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
                                    MediaDetailsBackSearchOrb(
                                        onBack = { safeNavigate(onBack) },
                                        onSearchSubmit = { q -> onNavigateToSearch?.invoke(q) },
                                        onExpandedChanged = { expanded -> isQuickSearchExpanded = expanded },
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
                        val heroHeight = (configuration.screenHeightDp * 0.38f).coerceIn(240f, 340f).dp
                        val heroHeightPx = with(density) { heroHeight.toPx() }
                        val barContentHeight = EuthopiarHeaderTokens.barHeight(windowDims.isCompactHeight)
                        val topBarHeight = statusBarInset + barContentHeight
                        val topBarHeightPx = with(density) { topBarHeight.toPx() }
                        val detailsBackdropController = rememberActiveScreenLiquidBackdropController()

                        var metaActionsHeightPx by remember { mutableFloatStateOf(0f) }

                        val isAtTop by remember {
                            derivedStateOf {
                                lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset < 70
                            }
                        }

                        val heroScrollAlpha by remember {
                            derivedStateOf {
                                if (lazyListState.firstVisibleItemIndex > 0) {
                                    0f
                                } else {
                                    val offset = lazyListState.firstVisibleItemScrollOffset.toFloat()
                                    (1f - (offset / 320f)).coerceIn(0f, 1f)
                                }
                            }
                        }
                        val isHeroMostlyVisible by remember {
                            derivedStateOf { heroScrollAlpha > 0.5f }
                        }

                        val totalScrollPx by remember {
                            derivedStateOf {
                                val firstIndex = lazyListState.firstVisibleItemIndex
                                val firstOffset = lazyListState.firstVisibleItemScrollOffset.toFloat()
                                when {
                                    firstIndex == 0 -> firstOffset
                                    firstIndex == 1 -> heroHeightPx + firstOffset
                                    else -> heroHeightPx + metaActionsHeightPx + firstOffset
                                }
                            }
                        }

                        val playButtonThresholdPx = heroHeightPx + with(density) { 90.dp.toPx() }
                        val fadeDistancePx = with(density) { 60.dp.toPx() }
                        val topBarProgress by remember {
                            derivedStateOf {
                                if (lazyListState.firstVisibleItemIndex >= 2) {
                                    1f
                                } else {
                                    EuthopiarHeaderTokens.smootherStep(
                                        (totalScrollPx - playButtonThresholdPx) / fadeDistancePx
                                    )
                                }
                            }
                        }
                        val isCompactTopBarVisible by remember {
                            derivedStateOf { topBarProgress > 0.01f }
                        }

                        val reduceMotion = LocalReduceMotion.current
                        val compactBarAlpha by remember(reduceMotion) { derivedStateOf { if (reduceMotion) (if (isCompactTopBarVisible) 1f else 0f) else topBarProgress } }
                        val isScrolled by remember {
                            derivedStateOf { topBarProgress > 0.5f }
                        }
                        val backProgress by animateFloatAsState(
                            targetValue = if (isScrolled) 1f else 0f,
                            animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringPress,
                            label = "backButtonProgress"
                        )
                        val bigLogoAlpha by remember {
                            derivedStateOf {
                                if (lazyListState.firstVisibleItemIndex >= 2) 0f
                                else if (totalScrollPx <= heroHeightPx) 1f
                                else (1f - (totalScrollPx - heroHeightPx) / with(density) { 50.dp.toPx() }).coerceIn(0f, 1f)
                            }
                        }
                        val isTabPinned by remember {
                            derivedStateOf {
                                lazyListState.firstVisibleItemIndex >= 2 ||
                                    (metaActionsHeightPx > 0f && totalScrollPx >= (heroHeightPx + metaActionsHeightPx - topBarHeightPx))
                            }
                        }

                        val canPlayAmbientTrailer = !hasTrailerFailed &&
                            isBackdropTrailerEnabled &&
                            !detail.trailerUrl.isNullOrBlank() &&
                            !isMetered &&
                            !isPowerSaver &&
                            isAtTop &&
                            !showTrailerDialog &&
                            !isNavigatingAway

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
                                        .height(heroHeight)
                                        .graphicsLayer {
                                            alpha = heroScrollAlpha
                                            val offset = if (lazyListState.firstVisibleItemIndex == 0) {
                                                lazyListState.firstVisibleItemScrollOffset.toFloat()
                                            } else {
                                                1000f
                                            }
                                            translationY = -offset * 0.4f
                                        }
                                ) {
                                    DetailsBackdropHero(
                                        backdropUrl = detail.backdropUrl ?: detail.posterUrl,
                                        logoUrl = detail.logoUrl,
                                        title = detail.title,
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
                                        hasFailed = hasTrailerFailed
                                    )
                                }

                                var expandedEpisodeId by remember(selectedSeason, safeChunkIndex) { mutableStateOf<String?>(null) }
                                LazyColumn(
                                    state = lazyListState,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    // 1. Transparent Hero Spacer (tapping toggles ambient trailer between video and poster; mute button overlay)
                                    item(key = "hero_spacer") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(heroHeight)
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
                                        ) {
                                            AnimatedVisibility(
                                                visible = !hasTrailerFailed && isBackdropTrailerEnabled && isTrailerPlaybackActive && isAtTop && isHeroMostlyVisible,
                                                enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)),
                                                exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(Motion.DurationExit, easing = Motion.DrawerCurve)),
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(end = Dimens.spacing16, bottom = Dimens.spacing16)
                                            ) {
                                                FrostedMuteButton(
                                                    isMuted = isAmbientMuted,
                                                    onToggle = { isAmbientMuted = !isAmbientMuted }
                                                )
                                            }
                                        }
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
                                            onPlay = {
                                                if (com.primebox.app.pro.data.AdminGate.isAdmin(context)) {
                                                    playSheetEpisode = targetEpisodeForPlay
                                                    showPlaySheet = true
                                                } else {
                                                    safeNavigate { onPlayMedia(detail, targetEpisodeForPlay) }
                                                }
                                            },
                                            onWatchlist = { showWatchlistSheet = true },
                                            onDownload = {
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
                                            },
                                            onShare = {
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
                                            },
                                            onTrailer = if (!detail.trailerUrl.isNullOrBlank()) { { showTrailerDialog = true } } else null,
                                            onPlaylist = { showAddToPlaylistSheet = true },
                                            onPlayOnTv = {
                                                openPlayOnTv(
                                                    detail,
                                                    targetEpisodeForPlay,
                                                    resumePlaybackForPlay,
                                                    !isTv
                                                )
                                            },
                                            isTvConnected = isTvConnected,
                                            hazeState = detailsHazeState,
                                            onShowMessage = { snackbarController.show(it) }
                                        )

                                        Spacer(modifier = Modifier.height(Dimens.spacing16))

                                        ExpandableOverview(overview = detail.synopsis)

                                        if (trailers.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(Dimens.spacing16))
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

                                // 3. Prime Video Style Tabs
                                item(key = "tabs_content") {
                                    Box(modifier = Modifier.background(screenBg)) {
                                        DetailsTabsContent(
                                            detail = detail,
                                            isTv = isTv,
                                            selectedSeason = selectedSeason ?: 1,
                                            castMembers = castMembers,
                                            onCastClick = { viewModel.openCastMember(it) },
                                            episodePlaybackMap = episodePlaybackMap,
                                            downloads = downloads,
                                            onSelectSeason = { showSeasonSheet = true },
                                            onPlayEpisode = { ep ->
                                                if (com.primebox.app.pro.data.AdminGate.isAdmin(context)) {
                                                    playSheetEpisode = ep
                                                    showPlaySheet = true
                                                } else {
                                                    safeNavigate { onPlayMedia(detail, ep) }
                                                }
                                            },
                                            onDownloadEpisode = { ep ->
                                                episodeToDownload = ep
                                                showDownloadSheet = true
                                            },
                                            onToggleWatched = { ep -> viewModel.toggleEpisodeWatched(detail, ep) },
                                            onNavigateToMedia = onNavigateToMedia?.let { nav -> { item -> safeNavigate { nav(item) } } },
                                            onAddToPlaylistEpisode = { selectedEpisodeForPlaylist = it },
                                            onAddToPlaylistMedia = { selectedRelatedMediaForPlaylist = it },
                                            isTvConnected = isTvConnected,
                                            connectedTvName = connectedTv?.name,
                                            onPlayOnTvEpisode = { ep ->
                                                openPlayOnTv(
                                                    detail,
                                                    ep,
                                                    episodePlaybackMap[ep.seasonNumber to ep.episodeNumber],
                                                    true
                                                )
                                            },
                                            selectedTabIndex = selectedTabIndex,
                                            onTabSelected = { selectedTabIndex = it },
                                            hazeState = detailsHazeState,
                                            isTabRowVisible = !isTabPinned,
                                            onOpenRecommender = onOpenRecommender,
                                            episodeLayoutStyle = episodeLayoutStyle,
                                            onToggleEpisodeLayout = onToggleEpisodeLayout,
                                            detailsLayoutStyle = detailsLayoutStyle
                                        )
                                    }
                                }

                                // 3b. Episodes: virtualized as real LazyColumn items so that series with
                                // hundreds/thousands of episodes only compose the visible rows.
                                if (isTv && selectedTabIndex == 0) {
                                    item(key = "episodes_header") {
                                        Box(modifier = Modifier.background(screenBg)) {
                                            EpisodesTabContent(
                                                selectedSeason = selectedSeason ?: 1,
                                                episodeCount = totalEpisodes,
                                                onSelectSeason = { showSeasonSheet = true },
                                                hazeState = detailsHazeState,
                                                chunkCount = chunkCount,
                                                selectedChunkIndex = safeChunkIndex,
                                                chunkSize = chunkSize,
                                                onSelectChunk = { idx ->
                                                    selectedChunkIndex = idx
                                                },
                                                batchDownloadState = batchDownloadState,
                                                onOpenBatchDownload = if (totalEpisodes > 0) {
                                                    { showBatchDownloadSheet = true }
                                                } else null,
                                                episodeLayoutStyle = episodeLayoutStyle,
                                                onToggleEpisodeLayout = onToggleEpisodeLayout
                                            )
                                        }
                                    }
                                    if (displayedEpisodes.isEmpty()) {
                                        item(key = "episodes_empty") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(screenBg)
                                                    .padding(vertical = 32.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.details_no_episodes_season),
                                                    style = TextStyle(
                                                        fontFamily = AppFontFamily,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Normal,
                                                        color = Color.White.copy(alpha = 0.50f)
                                                    )
                                                )
                                            }
                                        }
                                    } else if (episodeLayoutStyle == EpisodeLayoutStyle.HORIZONTAL) {
                                        item(key = "episodes_horizontal_shelf") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(screenBg)
                                            ) {
                                                EpisodeShelfSection(
                                                    state = EpisodeShelfState(
                                                        detail = detail,
                                                        selectedSeason = selectedSeason ?: 1,
                                                        seasonEpisodes = displayedEpisodes,
                                                        targetEpisodeId = null,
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
                                                        onToggleEpisodeLayout = onToggleEpisodeLayout,
                                                        onSelectSeason = { showSeasonSheet = true },
                                                        onOpenBatchDownload = { showBatchDownloadSheet = true },
                                                        onPlayEpisode = { ep ->
                                                            if (com.primebox.app.pro.data.AdminGate.isAdmin(context)) {
                                                                playSheetEpisode = ep
                                                                showPlaySheet = true
                                                            } else {
                                                                safeNavigate { onPlayMedia(detail, ep) }
                                                            }
                                                        },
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
                                    } else {
                                        itemsIndexed(
                                            items = displayedEpisodes,
                                            key = { index, ep -> "${ep.id}#${safeChunkIndex * chunkSize + index}" },
                                            contentType = { _, _ -> "episode_row" }
                                        ) { index, episode ->
                                            val playback = episodePlaybackMap[episode.seasonNumber to episode.episodeNumber]
                                            val progress = if (playback != null && playback.durationMs > 0) {
                                                (playback.currentPositionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
                                            } else 0f
                                            val isWatched = playback?.isCompleted == true || (playback != null && playback.durationMs > 0 && playback.currentPositionMs >= (playback.durationMs * 0.9f).toLong())
                                            val isExpanded = expandedEpisodeId == episode.id
                                            val epDownload = episodeDownloadMap.first[episode.id] ?: episodeDownloadMap.second[episode.seasonNumber to episode.episodeNumber]
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(screenBg)
                                                    .padding(horizontal = 16.dp)
                                            ) {
                                                EpisodeRowItem(
                                                    episode = episode,
                                                    detail = detail,
                                                    progress = progress,
                                                    isWatched = isWatched,
                                                    isExpanded = isExpanded,
                                                    downloadItem = epDownload,
                                                    staggerIndex = index,
                                                    hazeState = detailsHazeState,
                                                    onRowClick = { expandedEpisodeId = if (isExpanded) null else episode.id },
                                                    onPlayClick = {
                                                        if (com.primebox.app.pro.data.AdminGate.isAdmin(context)) {
                                                            playSheetEpisode = episode
                                                            showPlaySheet = true
                                                        } else {
                                                            safeNavigate { onPlayMedia(detail, episode) }
                                                        }
                                                    },
                                                    onDownloadClick = {
                                                        episodeToDownload = episode
                                                        showDownloadSheet = true
                                                    },
                                                    onToggleWatched = { viewModel.toggleEpisodeWatched(detail, episode) },
                                                    onAddToPlaylist = { selectedEpisodeForPlaylist = episode },
                                                    isTvConnected = isTvConnected,
                                                    connectedTvName = connectedTv?.name,
                                                    onPlayOnTvEpisode = {
                                                        openPlayOnTv(detail, episode, playback, true)
                                                    },
                                                    onShowMessage = { snackbarController.show(it) }
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(0.5.dp)
                                                        .background(Color.White.copy(alpha = 0.14f))
                                                )
                                            }
                                        }

                                        if (isChunked) {
                                            item(key = "episodes_chunk_pagination") {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .background(screenBg)
                                                        .padding(horizontal = 16.dp)
                                                ) {
                                                    EpisodesPaginationButtons(
                                                        safeChunkIndex = safeChunkIndex,
                                                        chunkCount = chunkCount,
                                                        chunkSize = chunkSize,
                                                        totalEpisodes = totalEpisodes,
                                                        hazeState = detailsHazeState,
                                                        onSelectChunk = { selectedChunkIndex = it },
                                                        onScrolled = {
                                                            coroutineScope.launch {
                                                                lazyListState.animateScrollToItem(3)
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Bottom spacer
                                item(key = "bottom_spacer") {
                                    Spacer(modifier = Modifier.height(80.dp).background(screenBg))
                                }
                            }
                        }

                            // Pinned Tab Row seamlessly extending Frosted/Liquid glass directly below compact top bar
                            if (isTabPinned) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = topBarHeight)
                                        .fillMaxWidth()
                                        .zIndex(14f)
                                ) {
                                    EuthopiarHeaderBackdrop(
                                        glassFraction = { 1f },
                                        hazeState = detailsHazeState,
                                        liquidBackdropController = detailsBackdropController
                                    )
                                    val episodesLabel = stringResource(R.string.details_episodes)
                                    val detailsCastLabel = stringResource(R.string.details_tab_details_cast)
                                    val moreLikeThisLabel = stringResource(R.string.details_tab_more_like_this)
                                    val tabTitles = if (isTv) {
                                        listOf(episodesLabel, detailsCastLabel, moreLikeThisLabel)
                                    } else {
                                        listOf(detailsCastLabel, moreLikeThisLabel)
                                    }
                                    AppTabRow(
                                        tabs = tabTitles,
                                        selectedTabIndex = selectedTabIndex,
                                        onTabSelected = { selectedTabIndex = it }
                                    )
                                }
                            }

                            // Compact Top Bar matching Home Header frosted/liquid tokens & appear/disappear physics
                            val showCompactTopBar = isCompactTopBarVisible || isTabPinned
                            EuthopiarStickyHeaderBar(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .zIndex(15f),
                                visible = showCompactTopBar,
                                glassFraction = { if (isTabPinned) 1f else compactBarAlpha },
                                hazeState = detailsHazeState,
                                liquidBackdropController = detailsBackdropController,
                                showArtworkScrim = false,
                                horizontalBasePadding = Dimens.spacing16,
                                includeRailClearance = false
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Reserved space for the single persistent back button (48dp touch target)
                                    Spacer(modifier = Modifier.width(Dimens.minTouchTarget))

                                    Spacer(modifier = Modifier.width(Dimens.spacing12))

                                    // Title logo art scaled down to 28dp tall (fallback title 15sp medium)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .graphicsLayer { alpha = (1f - bigLogoAlpha).coerceIn(0f, 1f) }
                                    ) {
                                        if (!detail.logoUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = ImageRequest.Builder(context)
                                                    .data(detail.logoUrl)
                                                    .crossfade(200)
                                                    .transformations(TrimTransparentTransformation())
                                                    .build(),
                                                contentDescription = detail.title,
                                                modifier = Modifier
                                                    .height(28.dp)
                                                    .widthIn(max = 200.dp),
                                                contentScale = ContentScale.Fit,
                                                alignment = Alignment.CenterStart
                                            )
                                        } else {
                                            val cleanDetailTitle = remember(detail.title) { sanitizeTitle(detail.title) }
                                            Text(
                                                text = cleanDetailTitle,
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

                                    if (depth >= 3 && onCloseToRoot != null) {
                                        Spacer(modifier = Modifier.weight(1f))
                                        Spacer(modifier = Modifier.width(Dimens.minTouchTarget))
                                    }
                                }
                            }

                            // Single Unified Persistent Back Button (Seamless Docking into 56dp/48dp Top Bar)
                            val dockedTopOffsetPx = with(density) {
                                ((barContentHeight - Dimens.minTouchTarget).value * 0.5f).coerceAtLeast(0f).dp.toPx()
                            }
                            val floatLiftPx = with(density) { 4.dp.toPx() }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .statusBarsPadding()
                                    .graphicsLayer {
                                        val bp = backProgress
                                        val s = 1f - (0.06f * bp)
                                        translationY = dockedTopOffsetPx + floatLiftPx * (1f - bp)
                                        scaleX = s
                                        scaleY = s
                                    }
                                    .adaptiveHorizontalSafePadding(baseStart = 16.dp, includeRailClearance = false)
                                    .zIndex(25f)
                            ) {
                                MediaDetailsGlassIconButton(
                                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.onboarding_back),
                                    onClick = { safeNavigate(onBack) },
                                    size = 40.dp,
                                    radius = 20.dp,
                                    iconSize = 20.dp,
                                    hazeState = detailsHazeState,
                                    isOverArtwork = !isScrolled
                                )
                            }

                            // Single Unified Persistent Close to Tab Root Button (when depth >= 3)
                            if (depth >= 3 && onCloseToRoot != null) {
                                Box(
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
                                        .zIndex(25f)
                                ) {
                                    MediaDetailsGlassIconButton(
                                        icon = Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.details_close_to_root_desc),
                                        onClick = { safeNavigate { onCloseToRoot() } },
                                        size = 40.dp,
                                        radius = 20.dp,
                                        iconSize = 20.dp,
                                        hazeState = detailsHazeState,
                                        isOverArtwork = !isScrolled
                                    )
                                }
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
                    showPlaySheet = false
                    val url = stream.playableDirectUrl ?: stream.url
                    if (url != null) {
                        // Hand the picked source to the player; the route only carries ids.
                        com.primebox.app.pro.ui.player.PreferredPlayback.set(
                            url = url,
                            headers = stream.headers,
                            label = stream.quality
                        )
                        safeNavigate {
                            onPlayMedia(
                                successDetail,
                                playSheetEpisode
                            )
                        }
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
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val windowDimensions = LocalWindowDimensions.current
    val heroHeight = if (windowDimensions.isCompactHeight) {
        (configuration.screenHeightDp * 0.45f).coerceIn(150f, 200f).dp
    } else {
        (configuration.screenHeightDp * 0.38f).coerceIn(240f, 340f).dp
    }

    val heroArtworkHazeState = remember { HazeState() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heroHeight)
            .clipToBounds()
            .background(Color.Black)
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
            // Static backdrop image (always present at base to ensure seamless backing)
            AppAsyncImage(
                model = backdropUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                titleForFallback = title,
                modifier = Modifier.fillMaxSize()
            )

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

            // Gradient dissolve into Black + top HUD scrim inside the blurred layer (Fix 3)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Black.copy(alpha = 0.55f),
                                0.25f to Color.Transparent,
                                0.60f to Color.Black.copy(alpha = 0.65f),
                                1.0f to Color.Black
                            )
                        )
                    )
            )
        }

        // Frosted / Liquid Mute Button overlay (if visible)
        val muteReduceMotion = LocalReduceMotion.current
        AnimatedVisibility(
            visible = showMuteButton,
            enter = if (muteReduceMotion) fadeIn(snap()) else fadeIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)),
            exit = if (muteReduceMotion) fadeOut(snap()) else fadeOut(tween(Motion.DurationExit, easing = Motion.DrawerCurve)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .adaptiveHorizontalSafePadding(baseEnd = Dimens.spacing16, includeRailClearance = false)
                .padding(bottom = Dimens.spacing16)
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
    val context = LocalContext.current
    val cleanTitle = remember(title) { sanitizeTitle(title) }
    Box(
        modifier = modifier.graphicsLayer { this.alpha = alphaProvider() }
    ) {
        if (!logoUrl.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(logoUrl)
                    .crossfade(220)
                    .transformations(TrimTransparentTransformation())
                    .build(),
                contentDescription = cleanTitle,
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
    val isLiveTv = detail.type == MediaType.LIVE_TV ||
        detail.url.contains("stremio_type:channel", ignoreCase = true) ||
        detail.url.contains("stremio_type:tv_channel", ignoreCase = true) ||
        detail.url.contains("stremio_type:live", ignoreCase = true)
    val isTv = !isLiveTv && (detail.type == MediaType.TV_SERIES || detail.type == MediaType.ANIME)
    val liveTvLabel = stringResource(R.string.search_type_live_tv)
    val totalSeasons = remember(detail.episodes, isTv) {
        if (isTv && detail.episodes.isNotEmpty()) {
            detail.episodes.map { it.seasonNumber }.distinct().size
        } else 0
    }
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
        detail.episodes.isNotEmpty() || detail.type == MediaType.MOVIE -> "HD"
        else -> null
    }

    val imdbRating = detail.rating?.toDoubleOrNull()?.let { imdbVal ->
        if (imdbVal > 0.0) String.format(java.util.Locale.US, "%.1f", imdbVal) else null
    }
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
                MediaDetailsGlassChip(
                    text = stringResource(R.string.details_imdb_badge, imdbRating),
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

/**
 * Action Block (Fix 4, Fix 5):
 * - Primary Play Pill (white).
 * - Thin progress bar if resume.
 * - Old separate rating row below Play button is REMOVED.
 * - Five equal columns. Each is a glass rounded square: 46x46dp, 15dp radius, outline icon 20dp in white.
 * - Label under it: 11sp, white 70%, regular weight. Full white at medium weight for active states (no bold).
 * - State indicators: small white dot on Playlist tile, checked bookmark on Watchlist tile.
 */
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
    val context = LocalContext.current
    val isLiveTv = detail.type == MediaType.LIVE_TV ||
        detail.url.contains("stremio_type:channel", ignoreCase = true) ||
        detail.url.contains("stremio_type:tv_channel", ignoreCase = true) ||
        detail.url.contains("stremio_type:live", ignoreCase = true)
    val isTv = !isLiveTv && (detail.type == MediaType.TV_SERIES || detail.type == MediaType.ANIME || detail.episodes.isNotEmpty())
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

    val mediaDownload = remember(downloads, detail.id, detail.title) {
        downloads.firstOrNull {
            (it.mediaId == detail.id || it.title.equals(detail.title, ignoreCase = true)) && it.episodeId == null
        }
    }

    val seriesDownloads = remember(downloads, detail.id, detail.title, detail.episodes) {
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

        val watchlistLabel = when {
            !isInWatchlist -> stringResource(R.string.details_add_to_watchlist)
            watchlistStatus == "WATCHING" -> stringResource(R.string.details_status_watching)
            watchlistStatus == "COMPLETED" -> stringResource(R.string.details_status_completed)
            watchlistStatus == "TO_BE_WATCHED" -> stringResource(R.string.details_status_to_watch)
            else -> stringResource(R.string.details_status_saved)
        }
        val playlistButtonLabel = stringResource(R.string.details_playlist)
        val shareButtonLabel = stringResource(R.string.details_share)
        val tvButtonLabel = stringResource(if (isTvConnected) R.string.details_on_tv else R.string.details_tv)
        val trailerButtonLabel = stringResource(R.string.details_trailer)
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
                    if (onTrailer != null) {
                        ActionButtonItem(
                            icon = Icons.Outlined.Movie,
                            label = trailerButtonLabel,
                            onClick = onTrailer,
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
                    if (onTrailer != null) {
                        ActionButtonItem(
                            icon = Icons.Outlined.Movie,
                            label = trailerButtonLabel,
                            onClick = onTrailer,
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

/**
 * Details Tabs: Episodes, Details & Cast, More Like This (Fix 7).
 * Transparent background on black page, 0.5px hairline underneath.
 */
@Composable
private fun DetailsTabsContent(
    detail: MediaDetail,
    isTv: Boolean,
    selectedSeason: Int,
    castMembers: List<CastMember>,
    onCastClick: (CastMember) -> Unit = {},
    episodePlaybackMap: Map<Pair<Int, Int>, PlaybackHistoryEntity>,
    downloads: List<DownloadItem> = emptyList(),
    onSelectSeason: () -> Unit,
    onPlayEpisode: (EpisodeItem) -> Unit,
    onDownloadEpisode: (EpisodeItem) -> Unit,
    onToggleWatched: (EpisodeItem) -> Unit,
    onNavigateToMedia: ((MediaItem) -> Unit)?,
    onAddToPlaylistEpisode: (EpisodeItem) -> Unit = {},
    onAddToPlaylistMedia: ((MediaItem) -> Unit)? = null,
    isTvConnected: Boolean = false,
    connectedTvName: String? = null,
    onPlayOnTvEpisode: ((EpisodeItem) -> Unit)? = null,
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    hazeState: HazeState? = null,
    isTabRowVisible: Boolean = true,
    displayedEpisodes: List<EpisodeItem> = emptyList(),
    totalEpisodesCount: Int = 0,
    chunkCount: Int = 1,
    selectedChunkIndex: Int = 0,
    chunkSize: Int = 20,
    onSelectChunk: (Int) -> Unit = {},
    onScrollToEpisodesHeader: (() -> Unit)? = null,
    renderEpisodes: Boolean = false,
    batchDownloadState: BatchDownloadState = BatchDownloadState(),
    onOpenBatchDownload: (() -> Unit)? = null,
    onOpenRecommender: (() -> Unit)? = null,
    episodeLayoutStyle: EpisodeLayoutStyle = EpisodeLayoutStyle.HORIZONTAL,
    onToggleEpisodeLayout: () -> Unit = {},
    detailsLayoutStyle: MediaDetailsLayoutStyle = MediaDetailsLayoutStyle.MONOGRAPH
) {
    val episodesTabTitle = stringResource(R.string.details_episodes)
    val detailsCastTabTitle = stringResource(R.string.details_tab_details_cast)
    val moreLikeThisTabTitle = stringResource(R.string.details_tab_more_like_this)
    val tabTitles = if (isTv) {
        listOf(episodesTabTitle, detailsCastTabTitle, moreLikeThisTabTitle)
    } else {
        listOf(detailsCastTabTitle, moreLikeThisTabTitle)
    }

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

    Column(modifier = Modifier.fillMaxWidth()) {
        if (isTabRowVisible) {
            AppTabRow(
                tabs = tabTitles,
                selectedTabIndex = selectedTabIndex,
                onTabSelected = onTabSelected
            )
        } else {
            // Keep identical height space when tab row is pinned outside to avoid jump
            Spacer(modifier = Modifier.height(44.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))

        val reduceMotion = LocalReduceMotion.current
        val density = LocalDensity.current
        val slideOffsetPx = with(density) { 6.dp.roundToPx() }
        val safeSelectedIndex = selectedTabIndex.coerceIn(0, tabTitles.lastIndex.coerceAtLeast(0))
        val tabSnackbarController = LocalSnackbarController.current
        AnimatedContent(
            targetState = safeSelectedIndex,
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    val slideDirection = if (targetState >= initialState) 1 else -1
                    (fadeIn(tween(180)) + slideInHorizontally(tween(180)) { slideOffsetPx * slideDirection })
                        .togetherWith(fadeOut(tween(140)) + slideOutHorizontally(tween(140)) { -slideOffsetPx * slideDirection })
                }
            },
            label = "tabContentAnim"
        ) { tabIdx ->
            val episodesIdx = if (isTv) 0 else -1
            val detailsIdx = if (isTv) 1 else 0
            val recsIdx = if (isTv) 2 else 1
            when (tabIdx) {
                episodesIdx -> {
                    if (renderEpisodes || displayedEpisodes.isNotEmpty() || totalEpisodesCount > 0) {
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
                        EpisodeShelfSection(
                            state = EpisodeShelfState(
                                detail = detail,
                                selectedSeason = selectedSeason,
                                seasonEpisodes = displayedEpisodes,
                                targetEpisodeId = null,
                                episodePlaybackMap = episodePlaybackMap,
                                episodeDownloadMap = episodeDownloadMap,
                                episodeLayoutStyle = episodeLayoutStyle,
                                selectedChunkIndex = selectedChunkIndex,
                                chunkSize = chunkSize,
                                isTvConnected = isTvConnected,
                                connectedTvName = connectedTvName
                            ),
                            callbacks = EpisodeShelfCallbacks(
                                onSelectChunk = onSelectChunk,
                                onToggleEpisodeLayout = onToggleEpisodeLayout,
                                onSelectSeason = onSelectSeason,
                                onOpenBatchDownload = { onOpenBatchDownload?.invoke() },
                                onPlayEpisode = onPlayEpisode,
                                onDownloadEpisode = onDownloadEpisode,
                                onToggleWatched = onToggleWatched,
                                onAddToPlaylistEpisode = onAddToPlaylistEpisode,
                                onPlayOnTvEpisode = onPlayOnTvEpisode,
                                onShowMessage = { tabSnackbarController.show(it) }
                            )
                        )
                    }
                }
                detailsIdx -> {
                    DetailsMetaTabContent(
                        detail = detail,
                        castMembers = castMembers,
                        onCastClick = onCastClick,
                        hazeState = hazeState,
                        layoutStyle = detailsLayoutStyle
                    )
                }
                recsIdx -> {
                    MoreLikeThisSection(
                        detail = detail,
                        recommendations = detail.recommendations,
                        onNavigateToMedia = onNavigateToMedia,
                        onAddToPlaylistMedia = onAddToPlaylistMedia,
                        onOpenRecommender = onOpenRecommender
                    )
                }
            }
        }
    }
}

/**
 * Episodes Tab Content (Fix 6):
 * - Season dropdown: 34dp tall visually (48dp tap target), 12dp radius, 13sp text, outline chevron icon.
 * - Right side: episode count for selected season in 11sp muted.
 * - Hairline under season control row.
 * - Episode rows: 104x60dp thumbnail (10dp radius, 0.5px hairline border, 2dp progress bar, tiny outline check when watched).
 * - Title: 15sp, Medium weight (not bold), single line with ellipsis.
 * - Description: 12sp, white 62%, line height 1.4, clamped to 2 lines, smooth expand/collapse.
 * - Glass download tile (32x32dp, 11dp radius, 16dp icon) + 40dp overflow menu.
 * - Hairline between every row and after the last one. Vertical padding 12dp.
 */
@Composable
private fun EpisodesTabContent(
    selectedSeason: Int,
    episodeCount: Int,
    onSelectSeason: () -> Unit,
    hazeState: HazeState? = null,
    chunkCount: Int = 1,
    selectedChunkIndex: Int = 0,
    chunkSize: Int = 20,
    onSelectChunk: (Int) -> Unit = {},
    batchDownloadState: BatchDownloadState = BatchDownloadState(),
    onOpenBatchDownload: (() -> Unit)? = null,
    episodeLayoutStyle: EpisodeLayoutStyle = EpisodeLayoutStyle.HORIZONTAL,
    onToggleEpisodeLayout: () -> Unit = {}
) {
    val reduceMotion = LocalReduceMotion.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        val isCompactHeader = maxWidth < 340.dp
        Column(modifier = Modifier.fillMaxWidth()) {
            // Season control row — FlowRow cleanly prevents collision on narrow horizontal split panes
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                // Glass dropdown
                val dropdownInteractionSource = remember { MutableInteractionSource() }
                val isDropdownPressed by dropdownInteractionSource.collectIsPressedAsState()
                val dropdownHaptic = LocalHapticFeedback.current
                val dropdownScale by animateFloatAsState(
                    targetValue = if (isDropdownPressed && !reduceMotion) 0.96f else 1f,
                    animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringPress,
                    label = "dropdownScale"
                )

                Box(
                    modifier = Modifier
                        .height(Dimens.minTouchTarget)
                        .graphicsLayer {
                            scaleX = dropdownScale
                            scaleY = dropdownScale
                        }
                        .clickable(
                            interactionSource = dropdownInteractionSource,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = "Select season, currently Season $selectedSeason",
                            onClick = {
                                try {
                                    dropdownHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                } catch (_: Throwable) {}
                                onSelectSeason()
                            }
                        ),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .mediaDetailsGlassSurface(
                                shape = ShapeM,
                                hazeState = hazeState,
                                alphaFill = 0.08f
                            )
                            .padding(horizontal = Dimens.spacing12),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
                        ) {
                            AnimatedContent(
                                targetState = selectedSeason,
                                transitionSpec = {
                                    if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                                    else fadeIn(tween(Motion.DurationFast)) togetherWith fadeOut(tween(Motion.DurationFast))
                                },
                                label = "seasonLabelCrossfade"
                            ) { s ->
                                Text(
                                    text = stringResource(R.string.details_season_number, s),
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

                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = null,
                                tint = TextPrimary.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Episode scroll layout toggle (Horizontal <-> Vertical)
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { onToggleEpisodeLayout() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (episodeLayoutStyle == EpisodeLayoutStyle.HORIZONTAL) {
                            Icons.Outlined.ViewAgenda
                        } else {
                            Icons.Outlined.ViewCarousel
                        },
                        contentDescription = if (episodeLayoutStyle == EpisodeLayoutStyle.HORIZONTAL) {
                            "Switch to vertical episodes"
                        } else {
                            "Switch to horizontal episodes"
                        },
                        tint = TextPrimary.copy(alpha = 0.88f),
                        modifier = Modifier.size(16.dp)
                    )
                }

                AnimatedContent(
                    targetState = episodeCount,
                    transitionSpec = {
                        if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                        else fadeIn(tween(Motion.DurationFast)) togetherWith fadeOut(tween(Motion.DurationFast))
                    },
                    label = "epCountCrossfade"
                ) { count ->
                    Text(
                        text = if (onOpenBatchDownload != null) {
                            if (count == 1) {
                                stringResource(R.string.details_ep_one_short)
                            } else {
                                stringResource(R.string.details_ep_many_short, count)
                            }
                        } else {
                            if (count == 1) {
                                stringResource(R.string.details_episodes_one)
                            } else {
                                stringResource(R.string.details_episodes_many, count)
                            }
                        },
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Normal,
                            color = TextWhite54
                        ).tabularNumbers(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onOpenBatchDownload != null) {
                val batchInteractionSource = remember { MutableInteractionSource() }
                val isBatchPressed by batchInteractionSource.collectIsPressedAsState()
                val batchHaptic = LocalHapticFeedback.current
                val batchScale by animateFloatAsState(
                    targetValue = if (isBatchPressed && !reduceMotion) 0.96f else 1f,
                    animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringPress,
                    label = "batchDownloadScale"
                )

                val downloadMultipleDesc = stringResource(R.string.details_download_multiple_desc)
                Box(
                    modifier = Modifier
                        .height(Dimens.minTouchTarget)
                        .graphicsLayer {
                            scaleX = batchScale
                            scaleY = batchScale
                        }
                        .clickable(
                            interactionSource = batchInteractionSource,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = downloadMultipleDesc,
                            onClick = {
                                try {
                                    batchHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                } catch (_: Throwable) {}
                                onOpenBatchDownload()
                            }
                        ),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .mediaDetailsGlassSurface(
                                shape = ShapeM,
                                hazeState = hazeState,
                                alphaFill = 0.08f
                            )
                            .padding(horizontal = Dimens.spacing12),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
                        ) {
                            if (batchDownloadState.isRunning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 1.75.dp,
                                    color = TextPrimary,
                                    trackColor = Color.White.copy(alpha = 0.2f)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Download,
                                    contentDescription = null,
                                    tint = TextPrimary.copy(alpha = 0.90f),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Text(
                                text = if (batchDownloadState.isRunning && batchDownloadState.totalCount > 0) {
                                    stringResource(
                                        R.string.details_resolving_count,
                                        batchDownloadState.processedCount,
                                        batchDownloadState.totalCount
                                    )
                                } else if (batchDownloadState.isRunning) {
                                    stringResource(R.string.details_resolving)
                                } else if (isCompactHeader) {
                                    stringResource(R.string.details_download_all)
                                } else {
                                    stringResource(R.string.details_download_episodes)
                                },
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPrimary
                                ).tabularNumbers()
                            )
                        }
                    }
                }
            }
        }

        // Frosted range pills for seasons with > 20 episodes
        if (chunkCount > 1) {
            Spacer(modifier = Modifier.height(Dimens.spacing4))
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Dimens.spacing4),
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
            ) {
                items(chunkCount) { chunkIdx ->
                    val startEp = chunkIdx * chunkSize + 1
                    val endEp = minOf((chunkIdx + 1) * chunkSize, episodeCount)
                    val isSelected = chunkIdx == selectedChunkIndex
                    val pillLabel = "Episodes $startEp–$endEp"

                    Box(
                        modifier = Modifier
                            .heightIn(min = Dimens.minTouchTarget)
                            .mediaDetailsGlassSurface(
                                shape = ShapeM,
                                hazeState = hazeState,
                                alphaFill = if (isSelected) 0.22f else 0.08f
                            )
                            .then(
                                if (isSelected) {
                                    Modifier.border(
                                        width = Dimens.HairlineWidth,
                                        brush = Brush.verticalGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.60f),
                                                Color.White.copy(alpha = 0.20f)
                                            )
                                        ),
                                        shape = ShapeM
                                    )
                                } else Modifier
                            )
                            .pressable {
                                onSelectChunk(chunkIdx)
                            }
                            .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing8),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = pillLabel,
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSelected) TextPrimary else TextWhite72
                            ).tabularNumbers(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Hairline under season control row (0.5dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.HairlineWidth)
                .background(EuthopiarGlassTokens.HairlineDivider)
        )

        Spacer(modifier = Modifier.height(4.dp))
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

@Composable
private fun EpisodeRowItem(
    episode: EpisodeItem,
    detail: MediaDetail,
    progress: Float,
    isWatched: Boolean,
    isExpanded: Boolean,
    downloadItem: DownloadItem? = null,
    staggerIndex: Int,
    hazeState: HazeState?,
    onRowClick: () -> Unit,
    onPlayClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onToggleWatched: () -> Unit,
    onAddToPlaylist: () -> Unit,
    isTvConnected: Boolean = false,
    connectedTvName: String? = null,
    onPlayOnTvEpisode: (() -> Unit)? = null,
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val reduceMotion = LocalReduceMotion.current
    val rowInteractionSource = remember { MutableInteractionSource() }
    val isRowPressed by rowInteractionSource.collectIsPressedAsState()

    val rowScale by animateFloatAsState(
        targetValue = if (isRowPressed && !reduceMotion) 0.96f else 1f,
        animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringPress,
        label = "epRowScale"
    )

    var showOptions by remember { mutableStateOf(false) }

    // Stagger animation for first 8 rows on enter
    val enterAnimProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(episode.id) {
        if (!reduceMotion && staggerIndex < 8) {
            delay(staggerIndex * Motion.DurationStaggerStep.toLong())
            enterAnimProgress.animateTo(1f, animationSpec = tween(Motion.DurationEnter, easing = Motion.EaseOutQuint))
        } else {
            enterAnimProgress.snapTo(1f)
        }
    }

    // 80ms delayed fade for expanded description
    val descFadeAlpha by animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0.85f,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(
                durationMillis = if (isExpanded) Motion.DurationFast else Motion.DurationExit,
                delayMillis = if (isExpanded) 80 else 0,
                easing = Motion.EaseOutQuint
            )
        },
        label = "descFadeAnim"
    )

    // Episode download state
    val epDownloadState = downloadItem?.state
    val epDownloadProgress = if (downloadItem != null && downloadItem.progressPercentage > 0f) {
        (downloadItem.progressPercentage / 100f).coerceIn(0f, 1f)
    } else 0f
    val isEpDownloading = epDownloadState == DownloadState.DOWNLOADING || epDownloadState == DownloadState.QUEUED
    val isEpPaused = epDownloadState == DownloadState.PAUSED
    val isEpDownloaded = epDownloadState == DownloadState.COMPLETED
    val isEpDownloadFailed = epDownloadState == DownloadState.FAILED

    val animatedEpProgress by animateFloatAsState(
        targetValue = epDownloadProgress,
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationEnter, easing = Motion.EaseOutQuint),
        label = "epProgress"
    )

    val epDownloadIcon = when {
        isEpDownloaded -> Icons.Outlined.Check
        isEpDownloadFailed -> Icons.Outlined.Refresh
        else -> Icons.Outlined.Download
    }

    // Clean title to avoid "1. 1. Title" or duplicate numbering
    val rawTitle = episode.title.trim()
    val episodeNumberFallback = stringResource(R.string.details_episode_number, episode.episodeNumber)
    val displayTitle = remember(episode.episodeNumber, rawTitle, episodeNumberFallback) {
        if (rawTitle.matches(Regex("""^(?:Episode\s+)?${episode.episodeNumber}[:.\s\-]+.*""", RegexOption.IGNORE_CASE))) {
            rawTitle
        } else if (rawTitle.isBlank()) {
            episodeNumberFallback
        } else {
            "${episode.episodeNumber}. $rawTitle"
        }
    }

    val isNarrowRow = LocalConfiguration.current.screenWidthDp < 360
    val thumbWidth = if (isNarrowRow) 84.dp else 104.dp
    val thumbHeight = if (isNarrowRow) 48.dp else 60.dp
    val thumbGap = if (isNarrowRow) Dimens.spacing8 else Dimens.spacing12
    val actionsGap = if (isNarrowRow) Dimens.spacing2 else Dimens.spacing4
    val downloadTapWidth = Dimens.minTouchTarget
    val overflowTapWidth = Dimens.minTouchTarget

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = rowScale
                scaleY = rowScale
                val enterP = enterAnimProgress.value
                translationY = (1f - enterP) * 10f
                alpha = enterP
            }
            .background(if (isRowPressed) Color.White.copy(alpha = 0.06f) else Color.Transparent)
            .clickable(
                interactionSource = rowInteractionSource,
                indication = null,
                onClick = onRowClick
            )
            .padding(vertical = 12.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Thumbnail: responsive up to 104x60dp, 10dp radius, with a 0.5px hairline border
                val playEpDesc = stringResource(R.string.details_play_episode_desc, episode.episodeNumber)
                Box(
                    modifier = Modifier
                        .size(width = thumbWidth, height = thumbHeight)
                        .clip(RoundedCornerShape(10.dp))
                        .border(0.5.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                        .background(Color(0xFF0F101A))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClickLabel = playEpDesc,
                            onClick = onPlayClick
                        )
                ) {
                    AppAsyncImage(
                        model = episode.thumbnail ?: detail.backdropUrl ?: detail.posterUrl,
                        contentDescription = episode.title,
                        contentScale = ContentScale.Crop,
                        titleForFallback = stringResource(R.string.details_episode_fallback_short, episode.episodeNumber),
                        modifier = Modifier.fillMaxSize()
                    )

                    // 2 dp white progress line runs along bottom edge
                    if (progress > 0f) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth(progress)
                                .height(2.dp)
                                .background(Color.White.copy(alpha = 0.90f))
                        )
                    }

                    // Watched indicator: crisp frosted check chip (zero per-row Haze GPU blur)
                    if (isWatched) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(18.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xB80E1017))
                                .border(0.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = stringResource(R.string.details_watched_desc),
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(thumbGap))

                // Title and Description
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = displayTitle,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = if (isNarrowRow) 14.sp else 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isWatched) TextWhite72 else TextPrimary
                        ).tabularNumbers(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    val epDuration = episode.duration
                    if (!epDuration.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = epDuration,
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Normal,
                                color = Color.White.copy(alpha = if (isWatched) 0.50f else 0.60f)
                            ).tabularNumbers(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val epDescription = episode.description
                    if (!epDescription.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = epDescription,
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.8.sp,
                                fontWeight = FontWeight.Normal,
                                color = Color.White.copy(alpha = (if (isWatched) 0.50f else 0.62f) * if (isExpanded) descFadeAlpha else 1f)
                            ),
                            maxLines = if (isExpanded) Int.MAX_VALUE else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.animateContentSize(
                                animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f)
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.width(actionsGap))

                if (isTvConnected && onPlayOnTvEpisode != null) {
                    Box(
                        modifier = Modifier
                            .size(width = 40.dp, height = 48.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClickLabel = "Play episode on ${connectedTvName ?: "PrimeBox Pro TV"}",
                                onClick = onPlayOnTvEpisode
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .mediaDetailsGlassSurface(
                                    shape = RoundedCornerShape(11.dp),
                                    hazeState = hazeState,
                                    alphaFill = 0.12f
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CastConnected,
                                contentDescription = "Play on TV",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Right side: glass download tile (32 by 32 dp, 11 dp radius, outline icon at 16 dp)
                val handleEpDownloadClick: () -> Unit = {
                    val downloadRepo = DownloadRepository.getInstance(context)
                    when {
                        isEpDownloading && downloadItem != null -> downloadRepo.pauseDownload(downloadItem.id)
                        isEpPaused && downloadItem != null -> downloadRepo.resumeDownload(downloadItem.id)
                        isEpDownloadFailed && downloadItem != null -> downloadRepo.resumeDownload(downloadItem.id)
                        isEpDownloaded -> {
                            onShowMessage(context.getString(R.string.details_episode_downloaded_msg))
                        }
                        else -> onDownloadClick()
                    }
                }

                val epDownloadA11yLabel = when {
                    isEpDownloaded -> stringResource(R.string.details_episode_downloaded_desc)
                    isEpDownloading -> stringResource(R.string.details_episode_downloading_pct, (animatedEpProgress * 100).toInt())
                    isEpPaused -> stringResource(R.string.details_episode_paused_pct, (animatedEpProgress * 100).toInt())
                    isEpDownloadFailed -> stringResource(R.string.details_episode_retry_desc)
                    else -> stringResource(R.string.details_episode_download_desc)
                }

                Box(
                    modifier = Modifier
                        .size(width = downloadTapWidth, height = 48.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClickLabel = epDownloadA11yLabel,
                            onClick = handleEpDownloadClick
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .mediaDetailsGlassSurface(
                                shape = RoundedCornerShape(11.dp),
                                hazeState = hazeState,
                                alphaFill = if (isEpDownloaded) 0.16f else 0.08f
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isEpDownloading) {
                            Box(contentAlignment = Alignment.Center) {
                                if (epDownloadProgress <= 0.001f) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 1.75.dp,
                                        color = Color.White,
                                        trackColor = Color.White.copy(alpha = 0.20f),
                                        strokeCap = StrokeCap.Round
                                    )
                                } else {
                                    CircularProgressIndicator(
                                        progress = { animatedEpProgress.coerceAtLeast(0.04f) },
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 1.75.dp,
                                        color = Color.White,
                                        trackColor = Color.White.copy(alpha = 0.20f),
                                        strokeCap = StrokeCap.Round
                                    )
                                }
                                Icon(
                                    imageVector = LucideIcons.Pause,
                                    contentDescription = stringResource(R.string.library_action_pause),
                                    tint = Color.White,
                                    modifier = Modifier.size(9.dp)
                                )
                            }
                        } else if (isEpPaused) {
                            Box(contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(
                                    progress = { animatedEpProgress.coerceAtLeast(0.04f) },
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 1.75.dp,
                                    color = Color.White.copy(alpha = 0.50f),
                                    trackColor = Color.White.copy(alpha = 0.20f),
                                    strokeCap = StrokeCap.Round
                                )
                                Icon(
                                    imageVector = LucideIcons.Play,
                                    contentDescription = stringResource(R.string.details_resume),
                                    tint = Color.White,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        } else {
                            AnimatedContent(
                                targetState = epDownloadIcon,
                                transitionSpec = {
                                    if (reduceMotion) {
                                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                    } else {
                                        (scaleIn(tween(160), initialScale = 0.94f) + fadeIn(tween(160)))
                                            .togetherWith(scaleOut(tween(140), targetScale = 0.94f) + fadeOut(tween(140)))
                                    }
                                },
                                label = "epDownloadIconAnim"
                            ) { targetIcon ->
                                Icon(
                                    imageVector = targetIcon,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = if (isEpDownloaded) 1f else 0.90f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Overflow menu icon as a small outline three-dot button with accessible tap area
                var overflowBounds by remember { mutableStateOf<Rect?>(null) }
                val isAmoledOptions = LocalAmoledMode.current
                val densityOptions = LocalDensity.current
                val epOptionsDesc = stringResource(R.string.details_episode_options_desc)
                Box(
                    modifier = Modifier
                        .size(width = overflowTapWidth, height = 48.dp)
                        .onGloballyPositioned { overflowBounds = it.boundsInRoot() }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClickLabel = epOptionsDesc,
                            onClick = { showOptions = true }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = epOptionsDesc,
                        tint = Color.White.copy(alpha = 0.70f),
                        modifier = Modifier.size(18.dp)
                    )

                    AnchoredInWindowGlassPopup(
                        overlayKey = "episode_options_${episode.id}",
                        visible = showOptions,
                        triggerBoundsInRoot = overflowBounds,
                        alignment = Alignment.TopEnd,
                        verticalOffsetPx = with(densityOptions) { Dimens.spacing40.roundToPx() },
                        onDismissRequest = { showOptions = false }
                    ) { inWindowHaze ->
                        Column(
                            modifier = Modifier
                                .width(IntrinsicSize.Max)
                                .widthIn(min = 196.dp, max = 260.dp)
                                .euthopiarGlassCard(
                                    shape = RoundedCornerShape(14.dp),
                                    hazeState = inWindowHaze,
                                    isAmoled = isAmoledOptions,
                                    useSpecularBrush = true
                                )
                                .padding(vertical = Dimens.spacing4)
                        ) {
                            if (onPlayOnTvEpisode != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                        .pressable(scaleDown = 0.98f, role = Role.Button) {
                                            showOptions = false
                                            onPlayOnTvEpisode()
                                        }
                                        .padding(horizontal = Dimens.spacing16),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CastConnected,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(Dimens.iconM)
                                    )
                                    Text(
                                        text = "Play on ${connectedTvName ?: "TV"}",
                                        style = AppTypography.bodyMedium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                    .pressable(scaleDown = 0.98f, role = Role.Button) {
                                        showOptions = false
                                        onToggleWatched()
                                    }
                                    .padding(horizontal = Dimens.spacing16),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
                            ) {
                                Icon(
                                    imageVector = if (isWatched) Icons.Filled.CheckCircleOutline else Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = if (isWatched) Color.White.copy(alpha = 0.70f) else Color.White,
                                    modifier = Modifier.size(Dimens.iconM)
                                )
                                Text(
                                    text = stringResource(
                                        if (isWatched) R.string.details_mark_unwatched else R.string.details_mark_watched
                                    ),
                                    style = AppTypography.bodyMedium,
                                    color = Color.White
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                    .pressable(scaleDown = 0.98f, role = Role.Button) {
                                        showOptions = false
                                        onAddToPlaylist()
                                    }
                                    .padding(horizontal = Dimens.spacing16),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PlaylistAdd,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(Dimens.iconM)
                                )
                                Text(
                                    text = stringResource(R.string.details_add_to_playlist_ellipsis),
                                    style = AppTypography.bodyMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Play action button inside expanded area (Fix 6 requirement)
            if (isExpanded) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = thumbWidth + thumbGap),
                    horizontalArrangement = Arrangement.Start
                ) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .mediaDetailsGlassSurface(
                                shape = RoundedCornerShape(10.dp),
                                hazeState = null,
                                alphaFill = 0.14f
                            )
                            .pressable(onClick = onPlayClick)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = LucideIcons.Play,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (progress > 0f && !isWatched) {
                                    stringResource(R.string.details_resume_episode_pct, (progress * 100).toInt())
                                } else {
                                    stringResource(R.string.details_play_episode)
                                },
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
                }
            }
        }
    }
}

@Composable
private fun RecommendationsTabContent(
    detail: MediaDetail,
    recommendations: List<MediaItem>,
    onNavigateToMedia: ((MediaItem) -> Unit)?,
    onAddToPlaylistMedia: ((MediaItem) -> Unit)? = null,
    onOpenRecommender: (() -> Unit)? = null
) {
    val showRecommenderPortal = onOpenRecommender != null && detail.type != MediaType.LIVE_TV
    val aiSimilarTitle = stringResource(R.string.details_ai_similar_title, detail.title)
    val aiSimilarSubtitle = stringResource(R.string.details_ai_similar_subtitle)
    val portalContent: (@Composable (Modifier) -> Unit)? = if (showRecommenderPortal) {
        { portalModifier ->
            DetailsAiSimilarCard(
                title = aiSimilarTitle,
                subtitle = aiSimilarSubtitle,
                onClick = {
                    RecommenderLaunchIntent.setPending(
                        PendingRecommenderLaunch(
                            seed = SeedMediaItem(
                                id = detail.id,
                                title = detail.title,
                                year = detail.year,
                                type = detail.type,
                                posterUrl = detail.posterUrl,
                                backdropUrl = detail.backdropUrl,
                                rating = detail.rating,
                                sourceHint = detail.provider
                            ),
                            autoCurate = true
                        )
                    )
                    onOpenRecommender?.invoke()
                },
                modifier = portalModifier
            )
        }
    } else null

    if (recommendations.isEmpty()) {
        if (portalContent != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing16),
                contentAlignment = Alignment.Center
            ) {
                portalContent(Modifier.fillMaxWidth())
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Dimens.spacing32),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.details_no_related),
                    style = AppTypography.bodyMedium,
                    color = TextTertiary
                )
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (portalContent != null) {
            portalContent(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing16)
                    .padding(bottom = Dimens.spacing12)
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = Dimens.spacing16),
            horizontalArrangement = Arrangement.spacedBy(Dimens.posterGap),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(recommendations, key = { index, item -> "${item.id}_$index" }) { _, item ->
                PosterCard(
                    posterUrl = item.posterUrl ?: item.backdropUrl,
                    title = item.title,
                    onClick = { onNavigateToMedia?.invoke(item) },
                    onLongClick = onAddToPlaylistMedia?.let { cb -> { cb(item) } }
                )
            }
        }
    }
}

@Composable
private fun DetailsAiSimilarCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAmoled = LocalAmoledMode.current
    val isLiquidGlass = LocalGlassStyle.current == GlassStyle.LIQUID
    val lightState = LocalLiquidLightState.current
    val pressState = rememberLiquidPressState()
    val pressProgress = animateLiquidPressProgress(isPressed = pressState.isPressed)
    val arrowTileShape = RoundedCornerShape(10.dp)
    val cardBase = if (isAmoled) Color(0xFF070709) else Color(0xFF101115)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .tvFocusable(shape = ShapeCard)
            .adaptiveGlassPressable(
                pressState = pressState,
                liquidSwellScale = 1.02f,
                frostedScaleDown = EuthopiarMotionTokens.PressScaleCard,
                role = Role.Button,
                onClickLabel = title,
                onClick = onClick
            )
            .clip(ShapeCard)
            .background(cardBase)
            .then(
                if (isLiquidGlass) {
                    Modifier.liquidGlassButtonEdgeOverlay(
                        shape = ShapeCard,
                        isAmoled = isAmoled,
                        variant = LiquidGlassVariant.DARK_CRYSTAL,
                        pressProgress = pressProgress,
                        touchNormalized = pressState.touchNormalized,
                        lightState = lightState,
                        pressState = pressState
                    )
                } else {
                    Modifier.appleFrostedEdgeIllumination(
                        shape = ShapeCard,
                        isAmoled = isAmoled,
                        borderWidth = 0.85.dp,
                        showBodySheen = false,
                        showInnerTopGlow = true,
                        pressProgress = pressProgress,
                        touchNormalized = pressState.touchNormalized
                    )
                }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.spacing20, vertical = Dimens.spacing16),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = Dimens.spacing16),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    style = AppTypography.titleSmall.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EuthopiarColors.TextWhite96
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = AppTypography.bodyMedium.copy(
                        fontSize = 12.5.sp,
                        color = TextWhite54
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .adaptiveGlassSurface(
                        shape = arrowTileShape,
                        cornerRadius = 10.dp,
                        hazeState = null,
                        pressProgress = pressProgress,
                        variant = LiquidGlassVariant.DARK_CRYSTAL
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = EuthopiarColors.TextWhite96,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun DetailsMetaTabContent(
    detail: MediaDetail,
    castMembers: List<CastMember>,
    onCastClick: (CastMember) -> Unit = {},
    hazeState: HazeState? = null,
    layoutStyle: MediaDetailsLayoutStyle = MediaDetailsLayoutStyle.CLASSIC
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.spacing16)
    ) {
        // Cast Gallery
        if (castMembers.isNotEmpty()) {
            Text(
                text = stringResource(R.string.details_cast_and_crew),
                style = AppTypography.titleMedium,
                color = TextPrimary,
                modifier = Modifier
                    .padding(bottom = Dimens.spacing8)
                    .semantics { heading() }
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12),
                modifier = Modifier.fillMaxWidth()
            ) {
                itemsIndexed(castMembers, key = { index, it -> "${it.name}_${it.character}_$index" }) { _, cast ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(80.dp)
                            .pressable(
                                role = Role.Button,
                                onClickLabel = cast.name,
                                onClick = { onCastClick(cast) }
                            )
                    ) {
                        AppAsyncImage(
                            model = cast.profileUrl,
                            contentDescription = cast.name,
                            contentScale = ContentScale.Crop,
                            titleForFallback = cast.name,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.height(Dimens.spacing4))
                        Text(
                            text = cast.name,
                            style = AppTypography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val character = cast.character
                        if (!character.isNullOrBlank()) {
                            Text(
                                text = character,
                                style = AppTypography.labelSmall.copy(fontSize = 10.sp),
                                color = TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(Dimens.spacing16))
        }

        // Redesigned information block (v1.9.7 layout presets)
        RedesignedInformationSection(
            detail = detail,
            hazeState = hazeState,
            style = layoutStyle
        )

        // Additional Metadata
        Text(
            text = stringResource(R.string.details_information),
            style = AppTypography.titleMedium,
            color = TextPrimary,
            modifier = Modifier
                .padding(bottom = Dimens.spacing8)
                .semantics { heading() }
        )

        detail.genres.takeIf { it.isNotEmpty() }?.let { genres ->
            MetaRow(
                label = stringResource(R.string.details_meta_genres),
                value = genres.joinToString(", ")
            )
        }

        detail.contentRating?.let { rating ->
            MetaRow(
                label = stringResource(R.string.details_meta_content_rating),
                value = rating
            )
        }

        // Provider names are an administrator detail; a normal user only sees the app brand.
        val showProviderRow = com.primebox.app.pro.data.AdminGate.isAdmin(
            androidx.compose.ui.platform.LocalContext.current
        )
        if (showProviderRow) {
            MetaRow(
                label = stringResource(R.string.details_meta_source_provider),
                value = detail.provider ?: stringResource(R.string.details_provider_default)
            )
        }
    }
}

@Composable
private fun MetaRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Dimens.spacing4),
        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing16),
        verticalAlignment = Alignment.Top
    ) {
        Text(text = label, style = AppTypography.bodyMedium, color = TextTertiary)
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = value,
            style = AppTypography.bodyMedium.tabularNumbers(),
            color = TextPrimary,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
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
