package com.primebox.app.pro.core.streams

import com.primebox.app.pro.core.addons.isCustomStremioAddonId
import com.primebox.app.pro.core.js.JsPluginStorage
import com.primebox.app.pro.core.js.PluginRuntime
import com.primebox.app.pro.core.js.normalizePluginType
import com.primebox.app.pro.core.js.pluginContentId
import com.primebox.app.pro.core.logging.DiagLog
import com.primebox.app.pro.core.logging.LogArea
import com.primebox.app.pro.core.logging.LogLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

object StreamsRepository {
    data class ExternalProviderDescriptor(
        val id: String,
        val name: String
    )

    interface ExternalStreamBridge {
        fun listProviders(): List<ExternalProviderDescriptor>
        suspend fun fetchStreams(
            providerId: String,
            providerName: String,
            title: String?,
            year: Int?,
            mediaType: String,
            season: Int?,
            episode: Int?
        ): List<StreamItem>
    }

    private val externalBridges = java.util.concurrent.CopyOnWriteArrayList<ExternalStreamBridge>()

    fun registerExternalBridge(bridge: ExternalStreamBridge) {
        if (!externalBridges.contains(bridge)) {
            externalBridges.add(bridge)
        }
    }

    fun clearExternalBridges() {
        externalBridges.clear()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _uiState = MutableStateFlow(StreamsUiState())
    val uiState: StateFlow<StreamsUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null
    private var activeRequestKey: String? = null
    private var lastLoadedKey: String? = null
    private var lastLoadedHadImdb: Boolean = false
    private var lastLoadedHadTitle: Boolean = false

    fun requestToken(
        type: String,
        videoId: String,
        season: Int? = null,
        episode: Int? = null,
        title: String? = null,
        year: Int? = null,
        imdbId: String? = null
    ): String {
        val p2pEnabled = com.primebox.app.pro.core.p2p.P2pSettingsRepository.isP2pEnabled()
        val hasActiveDebrid = com.primebox.app.pro.core.debrid.DebridManager.hasActiveDebrid()
        val langHash = com.primebox.app.pro.core.model.LanguageProfileStore.current().hash
        return "$type::$videoId::$season::$episode::$title::$year::$imdbId::p2p=$p2pEnabled::debrid=$hasActiveDebrid::lang=$langHash"
    }

    fun load(
        type: String,
        videoId: String,
        season: Int? = null,
        episode: Int? = null,
        title: String? = null,
        year: Int? = null,
        forceRefresh: Boolean = false,
        originalLanguage: String? = null,
        imdbId: String? = null
    ) {
        val requestToken = requestToken(type, videoId, season, episode, title, year, imdbId)
        val currentState = _uiState.value

        if (!forceRefresh &&
            lastLoadedKey == requestToken &&
            currentState.allStreams.isNotEmpty() &&
            (imdbId == null || lastLoadedHadImdb) &&
            (title == null || lastLoadedHadTitle)
        ) {
            return
        }

        // A load for this exact request is already in flight (sheet reopened / recomposed):
        // keep it running instead of cancelling and starting over from zero.
        if (!forceRefresh && activeRequestKey == requestToken && activeJob?.isActive == true) {
            return
        }

        lastLoadedKey = requestToken
        lastLoadedHadImdb = !imdbId.isNullOrBlank()
        lastLoadedHadTitle = !title.isNullOrBlank()
        activeRequestKey = requestToken
        activeJob?.cancel()

        val prepared = prepareStreamQuery(
            type = type,
            videoId = videoId,
            season = season,
            episode = episode,
            title = title,
            year = year,
            originalLanguage = originalLanguage,
            imdbId = imdbId
        )

        DiagLog.event(
            LogArea.SOURCES,
            LogLevel.I,
            "load start: type=${prepared.normType} id=$videoId s=${season ?: "-"} e=${episode ?: "-"} title=${title.orEmpty()} year=${year ?: "-"} providers=${prepared.scrapers.size + prepared.addons.size + prepared.externalProviders.size}"
        )

        if (prepared.scrapers.isEmpty() && prepared.addons.isEmpty() && prepared.externalProviders.isEmpty()) {
            _uiState.value = StreamsUiState(
                requestToken = requestToken,
                isAnyLoading = false,
                emptyStateReason = StreamsEmptyStateReason.NoCompatibleAddons
            )
            DiagLog.event(
                LogArea.SOURCES,
                LogLevel.W,
                "load done: 0 streams from 0 providers, emptyStateReason=NoCompatibleAddons"
            )
            return
        }

        val initialGroups = buildInitialGroups(prepared)

        _uiState.value = StreamsUiState(
            requestToken = requestToken,
            groups = initialGroups,
            isAnyLoading = true,
            emptyStateReason = null
        )

        activeJob = scope.launch {
            try {
                runStreamTasks(prepared, requestToken)
                // Language-first fallback: when the selected languages returned nothing, retry
                // with every enabled source (tier 3) and mark the tier so the UI can say so.
                runLanguageFallback(prepared, requestToken)
                if (activeRequestKey == requestToken) {
                    val finalState = _uiState.value
                    val reason = finalState.emptyStateReason?.name ?: "none"
                    DiagLog.event(
                        LogArea.SOURCES,
                        if (finalState.allStreams.isEmpty()) LogLevel.W else LogLevel.I,
                        "load done: ${finalState.allStreams.size} streams from ${finalState.groups.size} providers, emptyStateReason=$reason"
                    )
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (t: Throwable) {
                DiagLog.event(
                    LogArea.SOURCES,
                    LogLevel.E,
                    "load done: 0 streams, emptyStateReason=StreamFetchFailed",
                    t.localizedMessage ?: t.javaClass.simpleName
                )
                // The task group died (e.g. a plugin coroutine was cancelled): clear the
                // loading flags so the sheet can never sit on a spinner forever.
                if (activeRequestKey == requestToken) {
                    _uiState.update { current ->
                        val doneGroups = current.groups.map { it.copy(isLoading = false) }
                        current.copy(
                            groups = doneGroups,
                            isAnyLoading = false,
                            emptyStateReason = if (doneGroups.flatMap { it.streams }.isEmpty()) {
                                StreamsEmptyStateReason.StreamFetchFailed
                            } else current.emptyStateReason
                        )
                    }
                }
            }
        }
    }

    private suspend fun runStreamTasks(prepared: PreparedStreamQuery, requestToken: String) {
            executeStreamTasks(prepared) { completion ->
                _uiState.update { current ->
                    val updatedGroups = current.groups.map { group ->
                        if (group.addonId != completion.addonId) {
                            group
                        } else {
                            val mergedStreams = if (prepared.isLiveTv || prepared.isCustomId) {
                                (group.streams + completion.streams)
                            } else {
                                (group.streams + completion.streams).sortedForGroupedDisplay()
                            }
                            group.copy(
                                streams = mergedStreams,
                                isLoading = false,
                                error = if (mergedStreams.isEmpty()) completion.error else null
                            )
                        }
                    }

                    val stillLoading = updatedGroups.any { it.isLoading }
                    val allAvailable = updatedGroups.flatMap { it.streams }
                    val bestAutoPlay = current.autoPlayStream ?: allAvailable.firstOrNull { it.playableDirectUrl != null }

                    current.copy(
                        groups = updatedGroups,
                        isAnyLoading = stillLoading,
                        autoPlayStream = bestAutoPlay,
                        emptyStateReason = if (!stillLoading && allAvailable.isEmpty()) {
                            StreamsEmptyStateReason.NoStreamsFound
                        } else null
                    )
                }
            }
    }

    /**
     * Tier 3: the language-filtered fetch produced no stream at all -> fetch again from every
     * enabled source for this type and flag [StreamsUiState.fallbackTier] = 3.
     */
    private suspend fun runLanguageFallback(prepared: PreparedStreamQuery, requestToken: String) {
        if (requestToken != activeRequestKey) return
        val profile = com.primebox.app.pro.core.model.LanguageProfileStore.current()
        if (profile.selected.isEmpty() || !profile.fallback) return
        if (_uiState.value.allStreams.isNotEmpty()) return
        if (prepared.isLiveTv || prepared.isCustomId) return
        val storage = JsPluginStorage.getInstanceOrNull() ?: return
        // Tier 2: multi-audio / unknown-language sources only.
        val multiOnly = prepared.scrapers.filter {
            com.primebox.app.pro.core.model.LanguageTags.isMultiOrUnknown(it.contentLanguage)
        }
        if (multiOnly.isNotEmpty() && multiOnly.size < prepared.scrapers.size) {
            val tier2 = prepared.copy(scrapers = multiOnly)
            DiagLog.event(LogArea.SOURCES, LogLevel.I, "language fallback tier 2 started (${multiOnly.size} providers)")
            _uiState.update { current ->
                current.copy(
                    groups = buildInitialGroups(tier2),
                    isAnyLoading = true,
                    emptyStateReason = null,
                    autoPlayStream = null,
                    fallbackTier = 2
                )
            }
            runStreamTasks(tier2, requestToken)
            if (requestToken != activeRequestKey) return
            val tier2Count = _uiState.value.allStreams.size
            DiagLog.event(LogArea.SOURCES, LogLevel.I, "language fallback tier 2 returned $tier2Count streams")
            if (tier2Count > 0) return
        }
        val allScrapers = storage.getEnabledScrapersForType(prepared.normType, ignoreLanguage = true)
        if (allScrapers.size <= prepared.scrapers.size) return
        val tier3 = prepared.copy(scrapers = allScrapers)
        DiagLog.event(LogArea.SOURCES, LogLevel.I, "language fallback tier 3 started (${allScrapers.size} providers)")
        _uiState.update { current ->
            current.copy(
                groups = buildInitialGroups(tier3),
                isAnyLoading = true,
                emptyStateReason = null,
                autoPlayStream = null,
                fallbackTier = 3
            )
        }
        runStreamTasks(tier3, requestToken)
        if (requestToken == activeRequestKey) {
            DiagLog.event(LogArea.SOURCES, LogLevel.I, "language fallback tier 3 returned ${_uiState.value.allStreams.size} streams")
        }
    }

    /**
     * Fetches streams in an isolated coroutine without mutating [uiState] or cancelling
     * any foreground stream loading (used by background batch episode downloads).
     */
    suspend fun fetchStreamsSnapshot(
        type: String,
        videoId: String,
        season: Int? = null,
        episode: Int? = null,
        title: String? = null,
        year: Int? = null,
        originalLanguage: String? = null,
        imdbId: String? = null,
        timeoutMs: Long = 35_000L
    ): List<StreamItem> {
        val prepared = prepareStreamQuery(
            type = type,
            videoId = videoId,
            season = season,
            episode = episode,
            title = title,
            year = year,
            originalLanguage = originalLanguage,
            imdbId = imdbId
        )
        if (prepared.scrapers.isEmpty() && prepared.addons.isEmpty() && prepared.externalProviders.isEmpty()) return emptyList()

        val collected = java.util.Collections.synchronizedList(mutableListOf<StreamItem>())
        withTimeoutOrNull(timeoutMs) {
            executeStreamTasks(prepared) { completion ->
                if (completion.streams.isNotEmpty()) {
                    collected.addAll(completion.streams)
                }
            }
        }
        val snapshot = synchronized(collected) { collected.toList() }
        return if (prepared.isLiveTv || prepared.isCustomId) {
            snapshot
        } else {
            snapshot.sortedForGroupedDisplay()
        }
    }

    private data class PreparedStreamQuery(
        val normType: String,
        val isCustomId: Boolean,
        val isLiveTv: Boolean,
        val cleanTmdbId: String,
        val effectiveOriginalLanguage: String?,
        val season: Int?,
        val episode: Int?,
        val title: String?,
        val year: Int?,
        val imdbId: String?,
        val scrapers: List<com.primebox.app.pro.core.js.PluginScraper>,
        val addons: List<com.primebox.app.pro.core.addons.ManagedAddon>,
        val externalProviders: List<Pair<ExternalStreamBridge, ExternalProviderDescriptor>>
    )

    private fun prepareStreamQuery(
        type: String,
        videoId: String,
        season: Int?,
        episode: Int?,
        title: String?,
        year: Int?,
        originalLanguage: String?,
        imdbId: String?
    ): PreparedStreamQuery {
        val normType = normalizePluginType(type)
        val isCustomId = isCustomStremioAddonId(videoId)
        val isLiveTv = normType == "live" || normType == "channel" || normType == "live_tv" || (normType == "tv" && isCustomId)
        val cleanTmdbId = if (isLiveTv) videoId.trim() else pluginContentId(videoId, season, episode)
        val effectiveOriginalLanguage = originalLanguage ?: if (normType == "anime") "ja" else null

        val storage = JsPluginStorage.getInstanceOrNull()
        val scrapers = if (isLiveTv) emptyList() else (storage?.getEnabledScrapersForType(normType) ?: emptyList())
        val addonRepo = com.primebox.app.pro.core.addons.AddonRepository.getInstanceOrNull()
        val targetAddonType = if (isLiveTv) "live" else normType
        val addons = addonRepo?.getEnabledAddonsForType(targetAddonType, cleanTmdbId) ?: emptyList()
        val externalProviders = if (isLiveTv) {
            emptyList()
        } else {
            externalBridges.flatMap { bridge ->
                runCatching { bridge.listProviders().map { descriptor -> bridge to descriptor } }
                    .getOrDefault(emptyList())
            }
        }

        return PreparedStreamQuery(
            normType = normType,
            isCustomId = isCustomId,
            isLiveTv = isLiveTv,
            cleanTmdbId = cleanTmdbId,
            effectiveOriginalLanguage = effectiveOriginalLanguage,
            season = season,
            episode = episode,
            title = title,
            year = year,
            imdbId = imdbId,
            scrapers = scrapers,
            addons = addons,
            externalProviders = externalProviders
        )
    }

    private fun buildInitialGroups(prepared: PreparedStreamQuery): List<AddonStreamGroup> {
        val scraperGroups = prepared.scrapers.map { scraper ->
            AddonStreamGroup(
                addonName = scraper.name,
                addonId = "plugin:${scraper.id}",
                streams = emptyList(),
                isLoading = true
            )
        }
        val externalGroups = prepared.externalProviders.map { (_, descriptor) ->
            AddonStreamGroup(
                addonName = "${descriptor.name} (CS3)",
                addonId = "plugin:cs:${descriptor.id}",
                streams = emptyList(),
                isLoading = true
            )
        }
        val addonGroups = prepared.addons.map { addon ->
            AddonStreamGroup(
                addonName = addon.displayTitle,
                addonId = addon.streamAddonInstanceId(addon.manifest?.id ?: addon.displayTitle),
                streams = emptyList(),
                isLoading = true
            )
        }
        val (cs3Groups, jsGroups) = scraperGroups.partition {
            it.addonId.startsWith("plugin:cs:", ignoreCase = true) ||
                it.addonName.contains("CS3", ignoreCase = true)
        }
        return addonGroups + externalGroups + cs3Groups + jsGroups
    }

    private suspend fun executeStreamTasks(
        prepared: PreparedStreamQuery,
        onCompletion: (StreamLoadCompletion.PluginScraper) -> Unit
    ) {
        coroutineScope {
            val normType = prepared.normType
            val isCustomId = prepared.isCustomId
            val isLiveTv = prepared.isLiveTv
            val cleanTmdbId = prepared.cleanTmdbId
            val effectiveOriginalLanguage = prepared.effectiveOriginalLanguage
            val season = prepared.season
            val episode = prepared.episode
            val title = prepared.title
            val year = prepared.year
            val imdbId = prepared.imdbId
            val scrapers = prepared.scrapers
            val addons = prepared.addons
            val externalProviders = prepared.externalProviders

            val totalTasks = scrapers.size + addons.size + externalProviders.size
            val completions = Channel<StreamLoadCompletion>(capacity = Channel.BUFFERED)

            val baseId = if (isLiveTv || isCustomId) cleanTmdbId else cleanTmdbId.substringBefore(':')
            val isTv = !isLiveTv && (normType == "series" || normType == "tv")
            val p2pEnabled = com.primebox.app.pro.core.p2p.P2pSettingsRepository.isP2pEnabled()
            val hasActiveDebrid = com.primebox.app.pro.core.debrid.DebridManager.hasActiveDebrid()

            val canonicalTmdbId: String
            val effectiveImdbId: String?
            val effectiveTitle: String?
            val effectiveYear: Int?
            var cachedEnriched: com.primebox.app.pro.core.util.TmdbBridge.EnrichedMetadata? = null

            if (isLiveTv || isCustomId) {
                canonicalTmdbId = cleanTmdbId
                effectiveImdbId = null
                effectiveTitle = title
                effectiveYear = year
            } else {
                var resolvedTmdbId = if (baseId.startsWith("tt") && scrapers.isNotEmpty()) {
                    com.primebox.app.pro.core.util.TmdbBridge.findTmdbIdByImdb(
                        client = com.primebox.app.pro.core.network.DohDns.metadataClient,
                        imdbId = baseId,
                        isTv = isTv
                    ) ?: baseId
                } else {
                    baseId
                }

                if (resolvedTmdbId.startsWith("mal:", ignoreCase = true) ||
                    resolvedTmdbId.startsWith("jikan:", ignoreCase = true) ||
                    (!resolvedTmdbId.all { it.isDigit() } && !resolvedTmdbId.startsWith("tt"))
                ) {
                    if (!title.isNullOrBlank()) {
                        val searched = com.primebox.app.pro.core.util.TmdbBridge.searchTmdbId(
                            client = com.primebox.app.pro.core.network.DohDns.metadataClient,
                            title = title,
                            year = year,
                            isTv = isTv
                        )
                        if (searched != null) {
                            resolvedTmdbId = searched
                        }
                    }
                }

                canonicalTmdbId = resolvedTmdbId

                val canonicalImdbId = when {
                    !imdbId.isNullOrBlank() && imdbId.startsWith("tt") -> imdbId
                    baseId.startsWith("tt") -> baseId
                    canonicalTmdbId.all { it.isDigit() } -> com.primebox.app.pro.core.util.TmdbBridge.resolveImdbId(
                        tmdbId = canonicalTmdbId,
                        isTv = isTv
                    )
                    else -> null
                }

                cachedEnriched = com.primebox.app.pro.core.util.TmdbBridge.loadCachedEnrichedDetails(canonicalTmdbId, isTv = isTv)
                val preliminaryImdbId = canonicalImdbId?.takeIf { it.startsWith("tt") }
                    ?: cachedEnriched?.imdbId?.takeIf { it.startsWith("tt") }
                val needsLiveEnrichment = title.isNullOrBlank() ||
                    year == null ||
                    preliminaryImdbId.isNullOrBlank() ||
                    normType.equals("anime", ignoreCase = true)
                if (cachedEnriched == null &&
                    needsLiveEnrichment &&
                    (canonicalTmdbId.all { it.isDigit() } || canonicalTmdbId.startsWith("tt"))
                ) {
                    cachedEnriched = com.primebox.app.pro.core.util.TmdbBridge.fetchEnrichedDetails(
                        client = com.primebox.app.pro.core.network.DohDns.metadataClient,
                        tmdbId = canonicalTmdbId,
                        isTv = isTv,
                        providerName = "tmdb"
                    )
                }

                effectiveImdbId = canonicalImdbId?.takeIf { it.startsWith("tt") }
                    ?: cachedEnriched?.imdbId?.takeIf { it.startsWith("tt") }
                    ?: if (canonicalTmdbId.all { it.isDigit() }) {
                        com.primebox.app.pro.core.util.TmdbBridge.resolveImdbId(
                            tmdbId = canonicalTmdbId,
                            isTv = isTv
                        )
                    } else null
                effectiveTitle = title ?: cachedEnriched?.title
                effectiveYear = year ?: cachedEnriched?.year
            }

            val isAnime = !isLiveTv && (normType == "anime" || effectiveOriginalLanguage.equals("ja", ignoreCase = true))
            val absoluteEpisode = if (!isLiveTv && season != null && episode != null) {
                val shouldCalculate = isAnime || (cachedEnriched?.isAnime == true)
                if (shouldCalculate) {
                    com.primebox.app.pro.core.util.TmdbBridge.resolveAnimeAbsoluteEpisode(
                        tmdbId = canonicalTmdbId,
                        imdbId = effectiveImdbId,
                        season = season,
                        episode = episode,
                        seasonEpisodeCounts = cachedEnriched?.seasonEpisodeCounts ?: emptyMap()
                    )
                } else null
            } else null

            val effectiveAddonId = effectiveImdbId ?: canonicalTmdbId
            val addonStreamId = if (!isLiveTv && season != null && episode != null && season > 0) "$effectiveAddonId:$season:$episode" else effectiveAddonId

            val streamHints = cachedEnriched?.toMatchHints(
                isTv = isTv,
                season = season,
                episode = episode,
                absoluteEpisode = absoluteEpisode
            ) ?: com.primebox.app.pro.core.model.MatchHints(
                tmdbId = canonicalTmdbId.toIntOrNull() ?: 0,
                imdbId = effectiveImdbId,
                type = if (isAnime) com.primebox.app.pro.core.model.ContentType.ANIME else if (isTv) com.primebox.app.pro.core.model.ContentType.TV_SERIES else com.primebox.app.pro.core.model.ContentType.MOVIE,
                titles = setOfNotNull(effectiveTitle).filter { it.isNotBlank() }.toSet(),
                year = effectiveYear,
                season = season,
                episode = episode,
                absoluteEpisode = absoluteEpisode
            )

            // Concurrently query each enabled JS scraper using 3-tier priority scheduling
            // Tier 0: Euthopiar Official Plugins (0ms)
            // Tier 1: Healthy non-anime-specialist 3rd-party scrapers (150ms yield when official present)
            // Tier 2: Degraded scrapers or anime-specialist 3rd-party scrapers on non-anime lookups (400ms yield)
            val isAnimeLookup = normType.equals("anime", ignoreCase = true)
            val hasOfficial = scrapers.any { it.isOfficialEuthopiar }
            val prioritizedScrapers = scrapers.map { scraper ->
                val tier = when {
                    scraper.isOfficialEuthopiar -> 0
                    !isAnimeLookup && scraper.isAnimeSpecialized -> 2
                    PluginRuntime.isScraperDegraded(scraper.id) -> 2
                    else -> 1
                }
                scraper to tier
            }.sortedBy { it.second }
            val hasTier0Or1 = prioritizedScrapers.any { it.second <= 1 }

            prioritizedScrapers.forEach { (scraper, tier) ->
                val addonId = "plugin:${scraper.id}"
                val jsMediaType = when {
                    normType.equals("movie", ignoreCase = true) && (season == null || season <= 0) -> "movie"
                    scraper.supportedTypes.any { it.equals("tv", ignoreCase = true) } -> "tv"
                    scraper.supportedTypes.any { it.equals("series", ignoreCase = true) } -> "tv"
                    else -> normType.lowercase()
                }
                launch(Dispatchers.IO) {
                    val providerStartMs = System.currentTimeMillis()
                    try {
                        if (tier == 1 && hasOfficial) {
                            delay(150L)
                        } else if (tier == 2 && hasTier0Or1) {
                            delay(400L)
                        }
                        val timedOutResults = withTimeoutOrNull(120_000L) {
                            PluginRuntime.executePlugin(
                                code = scraper.code,
                                tmdbId = canonicalTmdbId,
                                mediaType = jsMediaType,
                                season = season,
                                episode = episode,
                                scraperId = scraper.id,
                                imdbId = effectiveImdbId,
                                absoluteEpisode = absoluteEpisode,
                                title = effectiveTitle,
                                year = effectiveYear,
                                repoId = scraper.canonicalRepoId,
                                originalTitle = cachedEnriched?.originalTitle,
                                alternativeTitles = cachedEnriched?.alternativeTitles ?: emptySet(),
                                tvdbId = cachedEnriched?.tvdbId,
                                seasonYear = season?.let { cachedEnriched?.seasonYears?.get(it) },
                                seasonName = season?.let { cachedEnriched?.seasonNames?.get(it) },
                                malId = cachedEnriched?.malId,
                                anilistId = cachedEnriched?.anilistId,
                                romajiTitle = cachedEnriched?.romajiTitle,
                                englishTitle = cachedEnriched?.englishTitle,
                                seasonSpecificTitle = season?.let { cachedEnriched?.seasonSpecificTitles?.get(it)?.firstOrNull() },
                                isOfficial = scraper.isOfficialEuthopiar
                            )
                        }
                        val timedOut = timedOutResults == null
                        val results = timedOutResults ?: emptyList()

                        val streamItems = results.map { res ->
                            res.toStreamItem(
                                scraper = scraper,
                                addonName = scraper.name,
                                addonId = addonId,
                                originalLanguage = if (isAnime) effectiveOriginalLanguage else null
                            )
                        }
                        val verifiedStreams = com.primebox.app.pro.core.matcher.MatchScorer.filterAndRankStreams(streamHints, streamItems)
                            .filter { item ->
                                com.primebox.app.pro.core.p2p.P2pStreamPolicy.shouldIncludeStream(
                                    isTorrentStream = item.isTorrentStream,
                                    p2pEnabled = p2pEnabled,
                                    hasActiveDebrid = hasActiveDebrid
                                )
                            }

                        val elapsed = System.currentTimeMillis() - providerStartMs
                        val status = when {
                            timedOut -> "TIMEOUT"
                            verifiedStreams.isEmpty() -> "EMPTY"
                            else -> "OK"
                        }
                        val detail = when {
                            timedOut -> "timed out"
                            streamItems.size != verifiedStreams.size -> "raw=${streamItems.size}"
                            else -> ""
                        }
                        DiagLog.event(
                            LogArea.SOURCES,
                            if (timedOut) LogLevel.W else LogLevel.I,
                            "provider ${scraper.id} $status in $elapsed ms, req=1, streams=${verifiedStreams.size}${if (detail.isNotEmpty()) ", $detail" else ""}"
                        )
                        completions.trySend(
                            StreamLoadCompletion.PluginScraper(
                                addonId = addonId,
                                addonName = scraper.name,
                                streams = verifiedStreams,
                                error = null
                            )
                        )
                    } catch (t: Throwable) {
                        val elapsed = System.currentTimeMillis() - providerStartMs
                        if (t !is kotlinx.coroutines.CancellationException) {
                            DiagLog.event(
                                LogArea.SOURCES,
                                LogLevel.E,
                                "provider ${scraper.id} ERROR in $elapsed ms, req=1, streams=0, ${t.localizedMessage ?: t.javaClass.simpleName}"
                            )
                        }
                        completions.trySend(
                            StreamLoadCompletion.PluginScraper(
                                addonId = addonId,
                                addonName = scraper.name,
                                streams = emptyList(),
                                error = t.localizedMessage ?: "Failed to resolve streams"
                            )
                        )
                        if (t is kotlinx.coroutines.CancellationException) throw t
                    }
                }
            }

            // Concurrently query each enabled Stremio addon
            addons.forEach { addon ->
                val addonId = addon.streamAddonInstanceId(addon.manifest?.id ?: addon.displayTitle)
                val streamResource = addon.manifest?.resources?.firstOrNull { it.name.equals("stream", ignoreCase = true) }
                val streamTypes = streamResource?.types?.takeIf { it.isNotEmpty() } ?: addon.manifest?.types.orEmpty()
                val declaredTypes = streamTypes.map { it.lowercase() }
                val effectivePrefixes = if (!streamResource?.idPrefixes.isNullOrEmpty()) {
                    streamResource!!.idPrefixes
                } else {
                    addon.manifest?.idPrefixes.orEmpty()
                }
                val addonSupportsTt = effectivePrefixes.isEmpty() || effectivePrefixes.any { it.startsWith("tt", ignoreCase = true) }
                val matchesPrefixes = effectivePrefixes.any { prefix ->
                    cleanTmdbId.startsWith(prefix, ignoreCase = true) ||
                    (prefix.endsWith(":") && cleanTmdbId.startsWith(prefix.removeSuffix(":"), ignoreCase = true))
                }
                val isSeries = !isLiveTv && (normType == "tv" || normType == "series" || (season != null && episode != null && season > 0))

                val perAddonStreamId = when {
                    isLiveTv -> cleanTmdbId
                    matchesPrefixes || (isCustomId && !addonSupportsTt) -> {
                        if (isSeries && season != null && episode != null && season > 0 && !cleanTmdbId.endsWith(":$season:$episode")) {
                            "$cleanTmdbId:$season:$episode"
                        } else {
                            cleanTmdbId
                        }
                    }
                    !effectiveImdbId.isNullOrBlank() && effectiveImdbId.startsWith("tt") && addonSupportsTt -> {
                        if (isSeries && season != null && episode != null && season > 0 && !effectiveImdbId.endsWith(":$season:$episode")) {
                            "$effectiveImdbId:$season:$episode"
                        } else {
                            effectiveImdbId
                        }
                    }
                    isCustomId -> {
                        if (isSeries && season != null && episode != null && season > 0 && !cleanTmdbId.endsWith(":$season:$episode")) {
                            "$cleanTmdbId:$season:$episode"
                        } else {
                            cleanTmdbId
                        }
                    }
                    else -> addonStreamId
                }

                val targetType = when {
                    isLiveTv -> {
                        listOf("tv", "channel", "live", "live_tv").firstOrNull { it in declaredTypes } ?: "tv"
                    }
                    normType == "anime" && ("anime" in declaredTypes) -> {
                        "anime"
                    }
                    isSeries -> {
                        when {
                            normType == "other" && "other" in declaredTypes && isCustomId -> "other"
                            "series" in declaredTypes -> "series"
                            "tv" in declaredTypes -> "tv"
                            normType in declaredTypes -> normType
                            "other" in declaredTypes -> "other"
                            else -> "series"
                        }
                    }
                    normType == "movie" -> {
                        when {
                            "movie" in declaredTypes -> "movie"
                            "movies" in declaredTypes -> "movies"
                            "other" in declaredTypes -> "other"
                            else -> "movie"
                        }
                    }
                    else -> {
                        listOf(normType, "movie", "other").firstOrNull { it in declaredTypes } ?: normType
                    }
                }

                launch(Dispatchers.IO) {
                    val addonStartMs = System.currentTimeMillis()
                    try {
                        val url = com.primebox.app.pro.core.addons.buildAddonResourceUrl(
                            manifestUrl = addon.manifestUrl,
                            resource = "stream",
                            type = targetType,
                            id = perAddonStreamId,
                            extraPathSegment = null
                        )
                        val response = withTimeoutOrNull(20_000L) {
                            com.primebox.app.pro.core.js.network.httpRequestRaw("GET", url, emptyMap(), "", followRedirects = true)
                        }
                        if (response != null && response.status !in 200..299) {
                            DiagLog.event(
                                LogArea.NETWORK,
                                LogLevel.W,
                                "addon request failed: host=${DiagLog.safeHost(url)} http=${response.status}"
                            )
                        }
                        val streamItems = if (response != null && response.status in 200..299 && response.body.isNotBlank()) {
                            StreamParser.parse(
                                payload = response.body,
                                addonName = addon.displayTitle,
                                addonId = addonId,
                                addonLogo = addon.manifest?.logoUrl,
                                originalLanguage = if (isAnime) effectiveOriginalLanguage else null
                            ).filter { item ->
                                !item.directPlaybackUrl.isNullOrBlank() || item.isTorrentStream
                            }
                        } else emptyList()

                        val shouldBypassMatchScorer = isLiveTv ||
                            isCustomId ||
                            !perAddonStreamId.startsWith("tt", ignoreCase = true) ||
                            streamItems.any { it.isLive }

                        val verifiedStreams = if (shouldBypassMatchScorer) {
                            streamItems.map { item ->
                                if (item.matchScore <= 0.0) {
                                    item.copy(matchScore = 1.0, isLive = item.isLive || isLiveTv)
                                } else {
                                    item.copy(isLive = item.isLive || isLiveTv)
                                }
                            }
                        } else {
                            com.primebox.app.pro.core.matcher.MatchScorer.filterAndRankStreams(streamHints, streamItems)
                        }.filter { item ->
                            com.primebox.app.pro.core.p2p.P2pStreamPolicy.shouldIncludeStream(
                                isTorrentStream = item.isTorrentStream,
                                p2pEnabled = p2pEnabled,
                                hasActiveDebrid = hasActiveDebrid
                            )
                        }

                        val elapsed = System.currentTimeMillis() - addonStartMs
                        val status = when {
                            response == null -> "TIMEOUT"
                            response.status !in 200..299 -> "ERROR"
                            verifiedStreams.isEmpty() -> "EMPTY"
                            else -> "OK"
                        }
                        val detail = when {
                            response == null -> "timed out"
                            response.status !in 200..299 -> "http=${response.status}"
                            streamItems.size != verifiedStreams.size -> "raw=${streamItems.size}"
                            else -> ""
                        }
                        DiagLog.event(
                            LogArea.SOURCES,
                            when (status) {
                                "ERROR" -> LogLevel.E
                                "TIMEOUT" -> LogLevel.W
                                else -> LogLevel.I
                            },
                            "provider $addonId $status in $elapsed ms, req=1, streams=${verifiedStreams.size}${if (detail.isNotEmpty()) ", $detail" else ""}"
                        )
                        completions.trySend(
                            StreamLoadCompletion.PluginScraper(
                                addonId = addonId,
                                addonName = addon.displayTitle,
                                streams = verifiedStreams,
                                error = null
                            )
                        )
                    } catch (t: Throwable) {
                        val elapsed = System.currentTimeMillis() - addonStartMs
                        if (t !is kotlinx.coroutines.CancellationException) {
                            DiagLog.event(
                                LogArea.SOURCES,
                                LogLevel.E,
                                "provider $addonId ERROR in $elapsed ms, req=1, streams=0, ${t.localizedMessage ?: t.javaClass.simpleName}"
                            )
                        }
                        completions.trySend(
                            StreamLoadCompletion.PluginScraper(
                                addonId = addonId,
                                addonName = addon.displayTitle,
                                streams = emptyList(),
                                error = t.localizedMessage ?: "Failed to resolve addon streams"
                            )
                        )
                        if (t is kotlinx.coroutines.CancellationException) throw t
                    }
                }
            }

            // Concurrently query every loaded external (CS3) provider alongside JS scrapers & addons
            externalProviders.forEach { (bridge, descriptor) ->
                val csAddonId = "plugin:cs:${descriptor.id}"
                val csDisplayName = "${descriptor.name} (CS3)"
                launch(Dispatchers.IO) {
                    val csStartMs = System.currentTimeMillis()
                    try {
                        val csResults = withTimeoutOrNull(25_000L) {
                            bridge.fetchStreams(
                                providerId = descriptor.id,
                                providerName = descriptor.name,
                                title = effectiveTitle,
                                year = effectiveYear,
                                mediaType = normType,
                                season = season,
                                episode = episode
                            )
                        } ?: emptyList()

                        val verifiedCs = if (isLiveTv || isCustomId) {
                            csResults
                        } else {
                            csResults.filter { !it.playableDirectUrl.isNullOrBlank() }
                        }
                        val elapsed = System.currentTimeMillis() - csStartMs
                        DiagLog.event(
                            LogArea.SOURCES,
                            LogLevel.I,
                            "provider $csAddonId ${if (verifiedCs.isEmpty()) "EMPTY" else "OK"} in $elapsed ms, req=1, streams=${verifiedCs.size}"
                        )
                        completions.trySend(
                            StreamLoadCompletion.PluginScraper(
                                addonId = csAddonId,
                                addonName = csDisplayName,
                                streams = verifiedCs,
                                error = null
                            )
                        )
                    } catch (t: Throwable) {
                        val elapsed = System.currentTimeMillis() - csStartMs
                        if (t !is kotlinx.coroutines.CancellationException) {
                            DiagLog.event(
                                LogArea.SOURCES,
                                LogLevel.E,
                                "provider $csAddonId ERROR in $elapsed ms, req=1, streams=0, ${t.localizedMessage ?: t.javaClass.simpleName}"
                            )
                        }
                        completions.trySend(
                            StreamLoadCompletion.PluginScraper(
                                addonId = csAddonId,
                                addonName = csDisplayName,
                                streams = emptyList(),
                                error = t.localizedMessage ?: "Failed to resolve CS3 streams"
                            )
                        )
                        if (t is kotlinx.coroutines.CancellationException) throw t
                    }
                }
            }

            repeat(totalTasks) {
                val completion = completions.receive()
                if (completion is StreamLoadCompletion.PluginScraper) {
                    onCompletion(completion)
                }
            }
        }
    }

    fun reload(
        type: String,
        videoId: String,
        season: Int? = null,
        episode: Int? = null,
        title: String? = null,
        year: Int? = null,
        imdbId: String? = null
    ) {
        load(type, videoId, season, episode, title, year, forceRefresh = true, imdbId = imdbId)
    }

    fun clear() {
        activeJob?.cancel()
        activeJob = null
        activeRequestKey = null
        _uiState.value = StreamsUiState()
    }
}
