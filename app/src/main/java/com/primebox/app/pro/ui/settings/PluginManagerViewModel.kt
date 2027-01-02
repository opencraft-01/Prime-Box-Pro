package com.primebox.app.pro.ui.settings

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.primebox.app.pro.app.plugin.PluginRepositoryService
import com.primebox.app.pro.core.addons.AddonRepository
import com.primebox.app.pro.core.addons.AddonsUiState
import com.primebox.app.pro.core.addons.ManagedAddon
import com.primebox.app.pro.core.js.JsUniversalPlugin
import com.primebox.app.pro.core.js.network.httpRequestRaw
import com.primebox.app.pro.core.model.PluginManifest
import com.primebox.app.pro.core.registry.PluginRegistry
import com.primebox.app.pro.data.preferences.PreferencesRepository
import com.primebox.app.pro.data.sync.supabase.SupabaseSyncManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PluginManagerViewModel(
    application: Application,
    private val pluginService: PluginRepositoryService,
    private val preferencesRepository: PreferencesRepository,
    private val registry: PluginRegistry
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application,
        PluginRepositoryService.getInstance(application),
        PreferencesRepository.getInstance(application),
        PluginRegistry.Default
    )

    enum class Tab {
        INSTALLED,
        MARKETPLACE,
        REPOSITORIES
    }

    private val _selectedTab = MutableStateFlow(Tab.INSTALLED)
    val selectedTab: StateFlow<Tab> = _selectedTab.asStateFlow()

    data class ProviderRepoInfo(
        val url: String,
        val name: String,
        val description: String,
        val plugins: List<PluginManifest>
    )

    private val addonRepository = AddonRepository.getInstance(application)
    val addonsUiState: StateFlow<AddonsUiState> = addonRepository.uiState

    private val _installedPlugins = MutableStateFlow<List<PluginManifest>>(emptyList())
    val installedPlugins: StateFlow<List<PluginManifest>> = _installedPlugins.asStateFlow()

    private val _communityPlugins = MutableStateFlow<List<PluginManifest>>(emptyList())
    val communityPlugins: StateFlow<List<PluginManifest>> = _communityPlugins.asStateFlow()

    private val _providerRepos = MutableStateFlow<List<ProviderRepoInfo>>(emptyList())
    val providerRepos: StateFlow<List<ProviderRepoInfo>> = _providerRepos.asStateFlow()

    private val _selectedProviderRepo = MutableStateFlow<ProviderRepoInfo?>(null)
    val selectedProviderRepo: StateFlow<ProviderRepoInfo?> = _selectedProviderRepo.asStateFlow()

    fun selectProviderRepo(repo: ProviderRepoInfo?) {
        _selectedProviderRepo.value = repo
    }

    val repositoryUrls: StateFlow<Set<String>> = preferencesRepository.repositoryUrls
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val _installingPluginIds = MutableStateFlow<Set<String>>(emptySet())
    val installingPluginIds: StateFlow<Set<String>> = _installingPluginIds.asStateFlow()

    data class PluginHealth(
        val isWorking: Boolean,
        val message: String
    )

    private val _testingPluginIds = MutableStateFlow<Set<String>>(emptySet())
    val testingPluginIds: StateFlow<Set<String>> = _testingPluginIds.asStateFlow()

    private val _pluginHealthMap = MutableStateFlow<Map<String, PluginHealth>>(emptyMap())
    val pluginHealthMap: StateFlow<Map<String, PluginHealth>> = _pluginHealthMap.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    val p2pStreamsEnabled: StateFlow<Boolean> = preferencesRepository.p2pStreamsEnabled
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            com.primebox.app.pro.core.p2p.P2pSettingsRepository.isP2pEnabled()
        )

    val hasActiveDebrid: StateFlow<Boolean> = combine(
        preferencesRepository.debridEnabled,
        preferencesRepository.activeDebridProvider,
        preferencesRepository.realDebridApiKey,
        preferencesRepository.allDebridApiKey,
        preferencesRepository.torBoxApiKey
    ) { enabled, provider, rdKey, adKey, tbKey ->
        enabled && provider != "NONE" && (rdKey.isNotBlank() || adKey.isNotBlank() || tbKey.isNotBlank())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun setP2pStreamsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setP2pStreamsEnabled(enabled)
            com.primebox.app.pro.core.p2p.P2pSettingsRepository.setP2pEnabled(enabled)
            com.primebox.app.pro.core.streams.StreamsRepository.clear()
            if (!enabled) {
                com.primebox.app.pro.core.p2p.P2pStreamingEngine.shutdownForDisable()
            }
        }
    }

    val activePluginName: StateFlow<String> = registry.activePlugin.map { it.name }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), registry.activePlugin.value.name)

    /** One row of the Test All sheet. */
    data class TestAllRow(
        val id: String,
        val name: String,
        val status: String,
        val message: String,
        val latencyMs: Long
    )

    data class TestAllState(
        val running: Boolean = false,
        val total: Int = 0,
        val done: Int = 0,
        val rows: List<TestAllRow> = emptyList(),
        val finished: Boolean = false
    )

    private val _testAllState = MutableStateFlow(TestAllState())
    val testAllState: StateFlow<TestAllState> = _testAllState.asStateFlow()

    /**
     * Runs every installed provider's test one after another and collects the outcome, so the
     * sheet can show which ones are broken and what their log lines say.
     */
    fun testAllProviders() {
        if (_testAllState.value.running) return
        viewModelScope.launch {
            val all = _installedPlugins.value
            _testAllState.value = TestAllState(running = true, total = all.size)
            val rows = mutableListOf<TestAllRow>()
            for (manifest in all) {
                val started = System.currentTimeMillis()
                val result = kotlinx.coroutines.CompletableDeferred<Pair<Boolean, String>>()
                testPlugin(manifest) { ok, msg -> result.complete(ok to msg) }
                val (ok, msg) = runCatching {
                    kotlinx.coroutines.withTimeoutOrNull(30_000L) { result.await() }
                }.getOrNull() ?: (false to "No answer")
                val status = when {
                    msg.startsWith("Working", true) -> "OK"
                    msg.startsWith("Reachable", true) -> "EMPTY"
                    msg.startsWith("Timed out", true) -> "TIMEOUT"
                    msg.startsWith("Not installed", true) -> "MISSING"
                    ok -> "OK"
                    else -> "ERROR"
                }
                rows.add(
                    TestAllRow(
                        id = manifest.id,
                        name = manifest.name,
                        status = status,
                        message = msg,
                        latencyMs = System.currentTimeMillis() - started
                    )
                )
                _testAllState.value = _testAllState.value.copy(done = rows.size, rows = rows.toList())
            }
            _testAllState.value = _testAllState.value.copy(running = false, finished = true, rows = rows.toList())
        }
    }

    fun resetTestAll() {
        _testAllState.value = TestAllState()
    }

    fun testPlugin(manifest: PluginManifest, onResult: ((Boolean, String) -> Unit)? = null) {
        viewModelScope.launch {
            _testingPluginIds.value = _testingPluginIds.value + manifest.id
            val startTime = System.currentTimeMillis()
            try {
                val cleanId = manifest.id.substringAfter(":")
                val registered = registry.plugins.value.find {
                    it.name.equals(manifest.name, ignoreCase = true) ||
                    (it is JsUniversalPlugin && (it.scraper.id == manifest.id || it.scraper.id.substringAfter(":") == cleanId))
                }
                val isHealthy: Boolean
                val message: String
                // FR-3: the host budget must be the runtime's own value, not a hardcoded 8s.
                val hostBudget = com.primebox.app.pro.core.js.PluginRuntime
                    .effectiveTimeoutMs(manifest.id, isOfficial = false)

                if (registered != null) {
                    var streamCount = 0
                    val timedOut = try {
                        kotlinx.coroutines.withTimeout(hostBudget) {
                            // FR-2/FR-3: a provider searches its site by name, so send a real sample.
                            streamCount = if (registered is com.primebox.app.pro.core.js.JsUniversalPlugin) {
                                var count = 0
                                registered.getStreamFlowWithContext(
                                    episodeData = "603",
                                    title = "The Matrix",
                                    year = 1999,
                                    imdbId = "tt0133093"
                                ).collect { emission ->
                                    if (emission is com.primebox.app.pro.core.model.StreamEmission.SourceFound) count++
                                }
                                count
                            } else {
                                registered.getStreams("603").streams.size
                            }
                        }
                        false
                    } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
                        true
                    }

                    val latency = System.currentTimeMillis() - startTime
                    when {
                        timedOut -> {
                            isHealthy = false
                            message = "Timed out after ${hostBudget} ms"
                            com.primebox.app.pro.core.js.PluginRuntime.recordScraperTimeout(manifest.id)
                        }
                        streamCount > 0 -> {
                            isHealthy = true
                            message = "Working · $streamCount streams · ${latency}ms"
                            com.primebox.app.pro.core.js.PluginRuntime.recordScraperSuccess(manifest.id, streamCount, latency)
                        }
                        else -> {
                            // FR-5: an empty result is not a failure — the site answered.
                            isHealthy = true
                            message = "Reachable · 0 streams · ${latency}ms"
                            com.primebox.app.pro.core.js.ProviderHealthStore.recordSuccess(manifest.id, 0, latency)
                        }
                    }
                } else if (manifest.siteUrl.isNotBlank()) {
                    val response = kotlinx.coroutines.withTimeout(hostBudget) {
                        httpRequestRaw("GET", manifest.siteUrl, emptyMap(), "", followRedirects = true)
                    }
                    val latency = System.currentTimeMillis() - startTime
                    if (response.status in 200..399) {
                        isHealthy = true
                        message = "Working · ${latency} ms"
                    } else {
                        isHealthy = false
                        message = "HTTP ${response.status}"
                    }
                } else {
                    // FR-3: say what is actually true instead of a generic status.
                    isHealthy = false
                    message = "Not installed · run Sync"
                }

                val health = PluginHealth(isWorking = isHealthy, message = message)
                val newMap = _pluginHealthMap.value.toMutableMap()
                newMap[manifest.id] = health
                newMap[cleanId] = health
                _pluginHealthMap.value = newMap
                withContext(Dispatchers.Main) {
                    onResult?.invoke(isHealthy, message)
                }
            } catch (e: Exception) {
                val cleanId = manifest.id.substringAfter(":")
                val err = e.message?.takeIf { it.isNotBlank() } ?: "Error · ${e::class.simpleName}"
                val health = PluginHealth(isWorking = false, message = err)
                val newMap = _pluginHealthMap.value.toMutableMap()
                newMap[manifest.id] = health
                newMap[cleanId] = health
                _pluginHealthMap.value = newMap
                withContext(Dispatchers.Main) {
                    onResult?.invoke(false, err)
                }
            } finally {
                _testingPluginIds.value = _testingPluginIds.value - manifest.id
            }
        }
    }

    fun selectTab(tab: Tab) {
        _selectedTab.value = tab
    }

    fun setActivePlugin(pluginName: String) {
        viewModelScope.launch {
            registry.setActivePlugin(pluginName)
            preferencesRepository.setActiveProvider(pluginName)
        }
    }

    fun syncCommunityRepository(onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                val urls = preferencesRepository.repositoryUrls.first().filter { it.isNotBlank() }.distinct()
                if (urls.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        onResult(false, "No repositories added yet")
                    }
                    return@launch
                }
                var total = 0
                for (url in urls) {
                    val count = pluginService.installAllFromRepo(url)
                    if (count > 0) total += count
                }
                loadPlugins()
                _selectedTab.value = Tab.MARKETPLACE
                withContext(Dispatchers.Main) {
                    onResult(true, "Synced $total plugins across ${urls.size} repo(s)")
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onResult(false, e.message ?: "Failed to sync repositories")
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun fetchTestEupsRepository(onResult: (Boolean, String?) -> Unit) = syncCommunityRepository(onResult)

    /** CloudStream `.cs3` extensions loaded by the CS3 engine, as scraper rows (isCs3 = true). */
    private fun cs3ScraperManifests(): List<PluginManifest> {
        val app = getApplication<android.app.Application>()
        return runCatching {
            com.lagradost.api.CloudStreamManager.installed(app).map { name ->
                PluginManifest(
                    id = "cs3:$name",
                    name = name,
                    version = 0,
                    versionName = "",
                    author = "",
                    siteUrl = "",
                    description = "CloudStream extension",
                    className = "",
                    isEnabled = runCatching {
                        com.lagradost.api.CloudStreamSettings.isPluginEnabled(app, name)
                    }.getOrDefault(true),
                    isCs3 = true
                )
            }
        }.getOrDefault(emptyList())
    }

    /** JS scrapers + CS3 extensions in one list, so the Scrapers tab shows both. */
    private fun withCs3Scrapers(list: List<PluginManifest>): List<PluginManifest> =
        (list + cs3ScraperManifests()).distinctBy { it.id }.filterNot { it.isAdultPlugin }


    init {
        viewModelScope.launch {
            pluginService.installedPluginsFlow.collect { list ->
                _installedPlugins.value = withCs3Scrapers(list)
            }
        }
        viewModelScope.launch {
            try {
                pluginService.checkAndAutoUpdatePlugins(installNewFromRepos = false)
            } catch (_: Exception) {}
        }
        loadPlugins()
    }

    fun loadPlugins() {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                addonRepository.initialize()
                val installed = pluginService.getInstalledPlugins().distinctBy { it.id }
                _installedPlugins.value = withCs3Scrapers(installed)

                // Fetch community plugins from configured repos in parallel
                val urls = preferencesRepository.repositoryUrls.first()
                val activeUrls = urls.filter { it.isNotBlank() }

                val repoResults = coroutineScope {
                    activeUrls.map { url ->
                        async(Dispatchers.IO) {
                            try {
                                val repoIndex = pluginService.fetchRepository(url)
                                val repoPlugins = repoIndex.plugins.filterNot { it.isAdultPlugin }
                                if (repoPlugins.isNotEmpty()) {
                                    val repoInfo = ProviderRepoInfo(
                                        url = url,
                                        name = repoIndex.name.ifBlank { url.substringAfterLast("/").substringBefore(".json") },
                                        description = repoIndex.description,
                                        plugins = repoPlugins
                                    )
                                    Pair(repoInfo, repoPlugins)
                                } else null
                            } catch (_: Exception) {
                                null
                            }
                        }
                    }.awaitAll().filterNotNull()
                }

                val discoveredRepos = repoResults.map { it.first }
                val discovered = repoResults.flatMap { it.second }

                _providerRepos.value = discoveredRepos
                _communityPlugins.value = discovered.distinctBy { it.id }

                val currentSelected = _selectedProviderRepo.value
                if (currentSelected != null) {
                    _selectedProviderRepo.value = discoveredRepos.find { it.url == currentSelected.url }
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun togglePluginEnabled(manifest: PluginManifest) {
        viewModelScope.launch {
            val newEnabled = !manifest.isEnabled
            pluginService.setPluginEnabled(manifest, newEnabled)
            _installedPlugins.value = _installedPlugins.value.map {
                if (it.id == manifest.id) it.copy(isEnabled = newEnabled) else it
            }
        }
    }

    fun installPlugin(manifest: PluginManifest, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            _installingPluginIds.value = _installingPluginIds.value + manifest.id
            val success = pluginService.downloadAndInstallPlugin(manifest)
            _installingPluginIds.value = _installingPluginIds.value - manifest.id

            if (success) {
                loadPlugins()
            }
            withContext(Dispatchers.Main) {
                onComplete(success)
            }
        }
    }

    fun installFromUri(uri: Uri, onComplete: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            _isRefreshing.value = true
            val result = pluginService.installFromUri(uri)
            _isRefreshing.value = false
            if (result.isSuccess) {
                loadPlugins()
                withContext(Dispatchers.Main) {
                    onComplete(true, result.getOrNull()?.name)
                }
            } else {
                val err = result.exceptionOrNull()
                android.util.Log.w("PluginManagerViewModel", "Failed to install plugin from URI", err)
                withContext(Dispatchers.Main) {
                    onComplete(false, "Installation failed")
                }
            }
        }
    }

    fun uninstallPlugin(manifest: PluginManifest, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val success = pluginService.uninstallPlugin(manifest.id)
            if (success) {
                loadPlugins()
            }
            withContext(Dispatchers.Main) {
                onComplete(success)
            }
        }
    }

    private val repoTogglePrefs by lazy {
        getApplication<android.app.Application>().getSharedPreferences("repo_toggles", android.content.Context.MODE_PRIVATE)
    }

    private val _disabledRepoUrls = MutableStateFlow<Set<String>>(
        runCatching {
            repoTogglePrefs.getStringSet("disabled_repos", emptySet())?.toSet() ?: emptySet()
        }.getOrDefault(emptySet())
    )
    val disabledRepoUrls: StateFlow<Set<String>> = _disabledRepoUrls

    fun isRepositoryEnabled(url: String): Boolean = url.trim() !in _disabledRepoUrls.value

    fun setRepositoryEnabled(url: String, enabled: Boolean) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return
        val next = _disabledRepoUrls.value.toMutableSet()
        if (enabled) next.remove(trimmed) else next.add(trimmed)
        _disabledRepoUrls.value = next
        repoTogglePrefs.edit().putStringSet("disabled_repos", next).apply()

        viewModelScope.launch {
            val app = getApplication<android.app.Application>()
            val isCs = com.lagradost.api.CloudStreamSettings.isCloudStreamRepoSaved(app, trimmed) ||
                com.lagradost.api.RepoParser.isCloudStreamRepoUrl(trimmed)
            if (isCs) {
                withContext(Dispatchers.IO) {
                    val repoDir = com.lagradost.api.CloudStreamEngine.repoDir(app, trimmed)
                    val csFiles = repoDir.listFiles()?.filter { it.name.endsWith(".cs3") }.orEmpty()
                    for (file in csFiles) {
                        val name = file.nameWithoutExtension
                        com.lagradost.api.CloudStreamSettings.setPluginEnabled(app, name, enabled)
                        if (enabled) {
                            com.lagradost.api.PluginLoader.load(app, name, file)
                        } else {
                            com.lagradost.api.PluginLoader.unload(name)
                        }
                    }
                    if (enabled) {
                        runCatching {
                            com.primebox.app.pro.data.CloudStreamCatalog.registerLoaded(
                                com.primebox.app.pro.core.registry.PluginRegistry.Default
                            )
                        }
                    }
                }
            } else {
                val matching = installedPlugins.value.filter {
                    it.siteUrl.equals(trimmed, ignoreCase = true) ||
                        it.siteUrl.startsWith(trimmed.substringBeforeLast("/"), ignoreCase = true)
                }
                for (plugin in matching) {
                    pluginService.setPluginEnabled(plugin, enabled)
                }
            }
            com.primebox.app.pro.core.logging.DiagLog.event(
                com.primebox.app.pro.core.logging.LogArea.PLUGIN,
                com.primebox.app.pro.core.logging.LogLevel.I,
                "repo ${if (enabled) "enabled" else "disabled"}: ${com.primebox.app.pro.core.logging.DiagLog.safeHost(trimmed)}"
            )
            loadPlugins()
        }
    }

    fun addRepository(url: String, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val trimmed = url.trim()
            if (!trimmed.startsWith(com.primebox.app.pro.core.security.ObfStr.d("MygpLmVPTg==")) && !trimmed.startsWith(com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQ="))) {
                withContext(Dispatchers.Main) {
                    onResult(false, com.primebox.app.pro.core.security.ObfStr.d("EjIrPzMJBXsJDxJlQCwuLyl+LBQAKSh9KTYUCXs0KSovWk50fDIsfwgVLywuZHBP"))
                }
                return@launch
            }

            try {
                val app = getApplication<android.app.Application>()
                val isCsRepo = withContext(Dispatchers.IO) {
                    com.lagradost.api.RepoParser.isCloudStreamRepoUrl(trimmed) ||
                        com.lagradost.api.RepoPipeline.fetchRepositoryManifest(trimmed) != null
                }
                if (isCsRepo) {
                    val report = withContext(Dispatchers.IO) {
                        com.lagradost.api.CloudStreamSettings.setEnabled(app, true)
                        com.lagradost.api.CloudStreamSettings.addRepo(app, trimmed)
                        com.lagradost.api.RepoPipeline.installAll(app, trimmed)
                    }
                    preferencesRepository.addRepositoryUrl(trimmed)
                    preferencesRepository.removePendingDeletedAddonUrl(trimmed)
                    withContext(Dispatchers.IO) {
                        runCatching {
                            com.primebox.app.pro.data.CloudStreamCatalog.registerLoaded(
                                com.primebox.app.pro.core.registry.PluginRegistry.Default
                            )
                        }
                    }
                    loadPlugins()
                    SupabaseSyncManager.getInstance(app).scheduleSync()
                    com.primebox.app.pro.core.logging.DiagLog.event(
                        com.primebox.app.pro.core.logging.LogArea.PLUGIN,
                        if (report.failed.isEmpty()) com.primebox.app.pro.core.logging.LogLevel.I else com.primebox.app.pro.core.logging.LogLevel.W,
                        "cs3 addRepository repo=${report.repoName} found=${report.found} installed=${report.installed} unverified=${report.unverified} failed=${report.failed.size}",
                        report.failed.take(15).joinToString(" | ").ifBlank { null }
                    )
                    val summary = buildString {
                        append("[CS3] ${report.repoName}: ${report.installed}/${report.found} loaded")
                        if (report.unverified > 0) append(" (${report.unverified} unverified)")
                        if (report.failed.isNotEmpty()) append(" · ${report.failed.size} failed")
                    }
                    withContext(Dispatchers.Main) {
                        onResult(true, summary)
                    }
                    return@launch
                }

                val count = pluginService.installAllFromRepo(trimmed)
                if (count >= 0) {
                    preferencesRepository.addRepositoryUrl(trimmed)
                    preferencesRepository.removePendingDeletedAddonUrl(trimmed)
                    loadPlugins()
                    SupabaseSyncManager.getInstance(app).scheduleSync()
                    withContext(Dispatchers.Main) {
                        onResult(true, "Installed $count plugins from repository")
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        onResult(false, "Failed to load repository")
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("PluginManagerViewModel", "Failed to load repository: $trimmed", e)
                withContext(Dispatchers.Main) {
                    onResult(false, "Failed to load repository")
                }
            }
        }
    }

    fun installAllInRepo(repoUrl: String, onResult: (Int) -> Unit) {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                val count = pluginService.installAllFromRepo(repoUrl)
                loadPlugins()
                withContext(Dispatchers.Main) {
                    onResult(count)
                }
            } catch (e: Exception) {
                android.util.Log.e("PluginManagerViewModel", "Failed to install all plugins from repo: $repoUrl", e)
                withContext(Dispatchers.Main) {
                    onResult(0)
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun removeRepository(url: String) {
        viewModelScope.launch {
            val app = getApplication<android.app.Application>()
            if (com.lagradost.api.CloudStreamSettings.isCloudStreamRepoSaved(app, url) ||
                com.lagradost.api.RepoParser.isCloudStreamRepoUrl(url)
            ) {
                withContext(Dispatchers.IO) {
                    com.lagradost.api.CloudStreamManager.removeRepository(app, url)
                }
                preferencesRepository.removeRepositoryUrl(url)
            } else {
                pluginService.removeRepository(url)
                preferencesRepository.addPendingDeletedAddonUrl(url, "js_repo")
            }
            loadPlugins()
            SupabaseSyncManager.getInstance(app).scheduleSync()
        }
    }

    fun installAddon(url: String, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val res = addonRepository.installAddon(url)
            if (res.isSuccess) {
                preferencesRepository.removePendingDeletedAddonUrl(url)
                SupabaseSyncManager.getInstance(getApplication()).scheduleSync()
            }
            withContext(Dispatchers.Main) {
                if (res.isSuccess) {
                    onResult(true, res.getOrNull()?.manifest?.name)
                } else {
                    onResult(false, res.exceptionOrNull()?.message ?: "Failed to install addon")
                }
            }
        }
    }

    fun removeAddon(manifestUrl: String) {
        viewModelScope.launch {
            addonRepository.removeAddon(manifestUrl)
            preferencesRepository.addPendingDeletedAddonUrl(manifestUrl, "stremio")
            SupabaseSyncManager.getInstance(getApplication()).scheduleSync()
        }
    }

    fun toggleAddon(manifestUrl: String, enabled: Boolean) {
        viewModelScope.launch {
            addonRepository.toggleAddon(manifestUrl, enabled)
        }
    }

    fun refreshAddon(manifestUrl: String) {
        viewModelScope.launch {
            addonRepository.refreshAddon(manifestUrl)
        }
    }


    /**
     * Updates and installs all plugins from all configured repositories and refreshes all Stremio addons.
     */
    fun updateAllReposAndAddons(onResult: ((Boolean, String) -> Unit)? = null) {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                val userUrls = preferencesRepository.repositoryUrls.first()
                val allRepoUrls = userUrls
                    .distinct()
                    .filter { it.isNotBlank() }

                val app = getApplication<android.app.Application>()
                val repoCounts = coroutineScope {
                    allRepoUrls.map { repoUrl ->
                        async(Dispatchers.IO) {
                            try {
                                if (com.lagradost.api.CloudStreamSettings.isCloudStreamRepoSaved(app, repoUrl) ||
                                    com.lagradost.api.RepoParser.isCloudStreamRepoUrl(repoUrl)
                                ) {
                                    val rep = com.lagradost.api.RepoPipeline.installAll(app, repoUrl)
                                    com.primebox.app.pro.core.logging.DiagLog.event(
                                        com.primebox.app.pro.core.logging.LogArea.PLUGIN,
                                        if (rep.failed.isEmpty()) com.primebox.app.pro.core.logging.LogLevel.I else com.primebox.app.pro.core.logging.LogLevel.W,
                                        "cs3 refresh repo=${rep.repoName} found=${rep.found} installed=${rep.installed} failed=${rep.failed.size}",
                                        rep.failed.take(15).joinToString(" | ").ifBlank { null }
                                    )
                                    rep.installed
                                } else {
                                    pluginService.installAllFromRepo(repoUrl)
                                }
                            } catch (e: Exception) {
                                android.util.Log.w("PluginManagerViewModel", "Failed to update repository: $repoUrl", e)
                                -1
                            }
                        }
                    }.awaitAll()
                }

                var totalScrapersUpdated = 0
                var reposUpdated = 0
                for (cnt in repoCounts) {
                    if (cnt >= 0) {
                        totalScrapersUpdated += cnt
                        reposUpdated++
                    }
                }

                val currentAddons = addonRepository.uiState.value.addons
                val addonsRefreshed = coroutineScope {
                    currentAddons.map { addon ->
                        async(Dispatchers.IO) {
                            try {
                                addonRepository.refreshAddon(addon.manifestUrl)
                                1
                            } catch (e: Exception) {
                                android.util.Log.w("PluginManagerViewModel", "Failed to refresh addon: ${addon.manifestUrl}", e)
                                0
                            }
                        }
                    }.awaitAll().sum()
                }

                loadPlugins()

                val summary = buildString {
                    append("Updated $reposUpdated repos ($totalScrapersUpdated scrapers installed/updated)")
                    if (addonsRefreshed > 0) {
                        append(" and refreshed $addonsRefreshed addons")
                    }
                }

                withContext(Dispatchers.Main) {
                    onResult?.invoke(true, summary)
                }
            } catch (e: Exception) {
                android.util.Log.e("PluginManagerViewModel", "Failed to update all repos and addons", e)
                withContext(Dispatchers.Main) {
                    onResult?.invoke(false, e.message ?: "Failed to update repositories and addons")
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    /**
     * Updates a single repository and installs all plugins from its manifest.
     */
    fun updateRepositoryAndPlugins(repoUrl: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                val count = pluginService.installAllFromRepo(repoUrl)
                loadPlugins()
                withContext(Dispatchers.Main) {
                    if (count >= 0) {
                        onResult(true, "Updated repository · $count scrapers installed/updated")
                    } else {
                        onResult(false, "Failed to update repository")
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("PluginManagerViewModel", "Failed to update repo $repoUrl", e)
                withContext(Dispatchers.Main) {
                    onResult(false, e.message ?: "Failed to update repository")
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    /**
     * Refreshes all installed Stremio Addons.
     */
    fun updateAllAddons(onResult: ((Boolean, String) -> Unit)? = null) {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                val currentAddons = addonRepository.uiState.value.addons
                var count = 0
                for (addon in currentAddons) {
                    try {
                        addonRepository.refreshAddon(addon.manifestUrl)
                        count++
                    } catch (e: Exception) {
                        android.util.Log.w("PluginManagerViewModel", "Failed to refresh addon ${addon.manifestUrl}", e)
                    }
                }
                withContext(Dispatchers.Main) {
                    onResult?.invoke(true, "Refreshed $count addons")
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onResult?.invoke(false, "Failed to refresh addons")
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    suspend fun fetchRepoDetails(url: String): com.primebox.app.pro.core.model.PluginRepositoryIndex? =
        withContext(Dispatchers.IO) {
            runCatching { pluginService.fetchRepository(url) }.getOrNull()
        }
}
