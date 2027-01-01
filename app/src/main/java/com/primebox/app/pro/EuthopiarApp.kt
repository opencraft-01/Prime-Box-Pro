package com.primebox.app.pro

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.allowHardware
import coil3.request.bitmapConfig
import coil3.request.crossfade
import com.primebox.app.pro.app.plugin.PluginRepositoryService
import com.primebox.app.pro.core.network.DohDns
import com.primebox.app.pro.core.registry.PluginRegistry
import com.primebox.app.pro.core.util.AppSessionManager
import com.primebox.app.pro.data.preferences.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okio.Path.Companion.toOkioPath
import java.util.concurrent.TimeUnit

class EuthopiarApp : Application(), SingletonImageLoader.Factory {

    companion object {
        /**
         * Bumped whenever the pre-installed repo/addon list changes, so an update re-runs the
         * pre-install once (normal users never see the list, but they get everything installed).
         */
        private const val PREINSTALL_VERSION = 2

        /** The retired community repo - removed from saved settings when found. */
        private const val RETIRED_REPO_HOST = "mdtt63729-ui"
    }

    /**
     * Auto-update on every app open: repositories, plugins and addons all refresh as soon as
     * the app starts. Nothing blocks the UI - the old copies keep serving until the new ones
     * are written.
     */
    private fun runAutoUpdateOnOpen() {
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val storage = com.primebox.app.pro.core.js.JsPluginStorage.getInstance(this@EuthopiarApp)
                storage.initialize()
                val addonRepo = com.primebox.app.pro.core.addons.AddonRepository.getInstance(this@EuthopiarApp)
                addonRepo.initialize()
                val prefsRepo = PreferencesRepository.getInstance(this@EuthopiarApp)

                // 1) Repositories: the pre-installed plugin repos are gone for good - wipe the
                //    retired repos and every plugin that came from them, on existing installs too.
                val retiredRepos = com.primebox.app.pro.core.js.RETIRED_PLUGIN_REPO_URLS
                val savedRepos = prefsRepo.repositoryUrls.first()
                savedRepos.filter { old ->
                    old.contains(RETIRED_REPO_HOST, ignoreCase = true) ||
                        retiredRepos.any { it.equals(old, ignoreCase = true) }
                }.forEach { old ->
                    runCatching { prefsRepo.removeRepositoryUrl(old) }
                    runCatching { storage.removeRepository(old) }
                }
                runCatching {
                    storage.scrapersFlow.value
                        .filter { sc -> retiredRepos.any { it.equals(sc.repositoryUrl, ignoreCase = true) } }
                        .forEach { sc -> runCatching { storage.deleteScraper(sc.id) } }
                }

                // 2) Plugins: read every repo manifest, update changed versions, install new ones.
                val repos = prefsRepo.repositoryUrls.first()
                    .filter { it.isNotBlank() }
                    .distinct()
                val syncResult = com.primebox.app.pro.app.plugin.ProviderSyncManager.sync(this@EuthopiarApp, repos)

                // 3) Addons: re-add a missing pre-installed addon, then refresh every manifest.
                val addonsNow = addonRepo.uiState.value.addons
                com.primebox.app.pro.core.js.PREINSTALLED_ADDON_MANIFEST_URLS.forEach { url ->
                    val norm = com.primebox.app.pro.core.addons.AddonRepository.normalizeAddonUrl(url)
                    val present = addonsNow.any { it.manifestUrl == norm || it.manifestUrl == url }
                    if (!present) runCatching { addonRepo.installAddon(url) }
                }
                addonRepo.uiState.value.addons.forEach { addon ->
                    runCatching { addonRepo.refreshAddon(addon.manifestUrl) }
                }

                // 4) CloudStream extensions: refresh the saved repo when there is one.
                runCatching { com.lagradost.api.CloudStreamStartup.refresh(this@EuthopiarApp) }

                com.primebox.app.pro.core.logging.DiagLog.event(
                    com.primebox.app.pro.core.logging.LogArea.UPDATE,
                    if (syncResult.failed > 0) com.primebox.app.pro.core.logging.LogLevel.W else com.primebox.app.pro.core.logging.LogLevel.I,
                    "auto-update result: updated=${syncResult.updated} failed=${syncResult.failed} addons=${addonRepo.uiState.value.addons.size}"
                )
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        // Hardening: runtime self-protection before anything else starts.
        try {
            com.primebox.app.pro.security.SecurityGuard.enforce(this)
        } catch (_: Throwable) {}
        // Live developer log: only the admin/developer keeps the logcat reader running.
        try {
            val isAdmin = com.primebox.app.pro.data.AdminGate.isAdmin(this)
            if (isAdmin) {
                com.primebox.app.pro.data.logging.AppLog.start(this)
            }
            com.lagradost.api.CloudStreamEngine.logSink = { level, category, extensionId, message ->
                val diagLevel = when (level) {
                    "E" -> com.primebox.app.pro.core.logging.LogLevel.E
                    "W" -> com.primebox.app.pro.core.logging.LogLevel.W
                    else -> com.primebox.app.pro.core.logging.LogLevel.I
                }
                com.primebox.app.pro.core.logging.DiagLog.event(
                    com.primebox.app.pro.core.logging.LogArea.PLUGIN,
                    diagLevel,
                    "cs3 [$category] $extensionId: $message"
                )
            }
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0)
            }
            val verName = pkgInfo.versionName ?: "unknown"
            val verCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pkgInfo.longVersionCode else @Suppress("DEPRECATION") pkgInfo.versionCode.toLong()
            com.primebox.app.pro.core.logging.DiagLog.event(
                com.primebox.app.pro.core.logging.LogArea.APP,
                com.primebox.app.pro.core.logging.LogLevel.I,
                "app start: version=$verName versionCode=$verCode role=${if (isAdmin) "admin" else "normal"}"
            )
        } catch (_: Throwable) {}
        // Language-first source selection: keep the core language profile in sync with the pref.
        try {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    val prefs = PreferencesRepository.getInstance(this@EuthopiarApp)
                    prefs.contentLanguagesSelected.collect { langs ->
                        com.primebox.app.pro.core.model.LanguageProfileStore.set(
                            com.primebox.app.pro.core.model.LanguageProfile(selected = langs)
                        )
                    }
                }
            }
        } catch (_: Throwable) {}
        // After an update the new version starts here: delete the APKs the updater left behind.
        try {
            com.primebox.app.pro.data.update.AppUpdateManager.getInstance(this).cleanupOldUpdateApks()
        } catch (_: Throwable) {}
        com.primebox.app.pro.ui.splash.SplashArtworkCache.preload(this)
        com.primebox.app.pro.data.gifts.OfficialVaultBootstrap.registerIfPresent(this)
        // Lightweight non-blocking reference wiring on main thread
        com.primebox.app.pro.core.util.TmdbBridge.initDiskCache(cacheDir)
        com.primebox.app.pro.core.util.TmdbHomeDiscoveryClient.initDiskCache(cacheDir)
        com.primebox.app.pro.core.util.TmdbBridge.configureStaticCatalog(com.primebox.app.pro.core.BuildConfig.STATIC_CATALOG_BASE_URL)
        com.primebox.app.pro.core.util.CatalogV2Client.configure(
            com.primebox.app.pro.core.BuildConfig.STATIC_CATALOG_BASE_URL,
            cacheDir
        )
        com.primebox.app.pro.core.js.JsPluginStorage.getInstance(this)
        com.primebox.app.pro.core.addons.AddonRepository.getInstance(this)

        // Typography: re-apply the font the user picked, so a restart keeps it.
        runCatching {
            com.primebox.app.pro.data.preferences.AppFontManager.restoreSync(this)
        }

        // These three are heavy and nothing on screen needs them during the splash:
        // run them one by one once the splash has finished.
        com.primebox.app.pro.ui.splash.AfterSplash.run {
            com.primebox.app.pro.core.p2p.P2pStreamingEngine.initialize(this)
        }
        com.primebox.app.pro.ui.splash.AfterSplash.run {
            com.primebox.app.pro.data.badges.StreamBadgeManager.getInstance(this).warmUp()
        }
        com.primebox.app.pro.ui.splash.AfterSplash.run {
            com.primebox.app.pro.core.browser.HeadlessWebResolver.getInstance(this)
        }

        // CloudStream extensions: reload what is installed, then refresh in the background.
        // warmUp scans the extensions folder and loads every .cs3 from disk, so it must not
        // run on the main thread — that stalled the splash's first frame.
        runCatching {
            val savedCsRepo = com.lagradost.api.CloudStreamStartup.savedRepo(this)
            if (savedCsRepo != null && savedCsRepo.contains(RETIRED_REPO_HOST, ignoreCase = true)) {
                com.lagradost.api.CloudStreamStartup.setRepo(this, null)
            }
            Thread {
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
                runCatching {
                            com.lagradost.api.CloudStreamStartup.warmUp(this)
                            com.primebox.app.pro.data.CloudStreamCatalog.registerLoaded(
                                com.primebox.app.pro.core.registry.PluginRegistry.Default
                            )
                        }
                runCatching { com.lagradost.api.CloudStreamStartup.refresh(this) }
            }.start()
        }

        // Pre-installed repositories + addons: installed for every user on a fresh install and
        // again after an update. Normal users never see the list; the admin sees it in Settings.
        runCatching {
            val csPrefs = getSharedPreferences("cs_engine", Context.MODE_PRIVATE)
            if (csPrefs.getInt("preinstall_version", 0) < PREINSTALL_VERSION) {
                Thread {
                    android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
                    runCatching {
                        val service = com.primebox.app.pro.app.plugin.PluginRepositoryService(this)
                        val prefsRepo = com.primebox.app.pro.data.preferences.PreferencesRepository.getInstance(this)
                        val addonRepo = com.primebox.app.pro.core.addons.AddonRepository.getInstance(this)

                        // Drop the retired repo link from saved settings.
                        val saved = kotlinx.coroutines.runBlocking { prefsRepo.repositoryUrls.first() }
                        saved.filter { it.contains(RETIRED_REPO_HOST, ignoreCase = true) }.forEach { old ->
                            runCatching { kotlinx.coroutines.runBlocking { prefsRepo.removeRepositoryUrl(old) } }
                        }

                        val targets = com.primebox.app.pro.core.js.PREINSTALLED_PLUGIN_REPO_URLS
                        for (url in targets) {
                            runCatching { kotlinx.coroutines.runBlocking { prefsRepo.addRepositoryUrl(url) } }
                        }
                        var installed = 0
                        for (url in (targets + saved.filterNot { it.contains(RETIRED_REPO_HOST, ignoreCase = true) }).distinct()) {
                            runCatching { installed += kotlinx.coroutines.runBlocking { service.installAllFromRepo(url) } }
                        }

                        // Pre-installed addons (manifest URLs). initialize() loads what is on
                        // disk first, otherwise the next loadFromDisk() would drop these.
                        runCatching { kotlinx.coroutines.runBlocking { addonRepo.initialize() } }
                        for (addonUrl in com.primebox.app.pro.core.js.PREINSTALLED_ADDON_MANIFEST_URLS) {
                            runCatching { kotlinx.coroutines.runBlocking { addonRepo.installAddon(addonUrl) } }
                        }

                        // Only mark done when something actually landed, so a failed first try
                        // (no network) retries on the next launch.
                        val have = runCatching { kotlinx.coroutines.runBlocking { service.installedPluginsFlow.value.isNotEmpty() } }.getOrDefault(false)
                        if (installed > 0 || have) {
                            csPrefs.edit().putInt("preinstall_version", PREINSTALL_VERSION).apply()
                        }
                    }
                }.start()
            }
        }

        // Upgrades never re-run onboarding: carry the existing profile name into the admin gate.
        Thread { runCatching { com.primebox.app.pro.data.AdminGate.backfillIfEmpty(this) } }.start()

        // The setup guide is retired for good.
        runCatching { com.primebox.app.pro.ui.walkthrough.WalkthroughCoordinator.instance.complete(this) }

        val appScope = CoroutineScope(Dispatchers.IO)

        // FR-1: seed the bundled providers so the list exists on first launch, offline too.
        appScope.launch {
            runCatching { com.primebox.app.pro.app.plugin.BundledProviders.ensureInstalled(this@EuthopiarApp) }
        }

        // FR-9: pick up remote domain overrides once per launch; a dead domain should not
        // need an app update.
        appScope.launch {
            runCatching { com.primebox.app.pro.core.js.ProviderDomainConfig.refreshIfStale() }
        }

        // Offload blocking SharedPreferences, 50MB OkHttp disk cache creation, DNS prefetch,
        // and companion network callback registration off the cold-start UI thread
        appScope.launch {
            try {
                val prefs = getSharedPreferences("euthopiar_session", Context.MODE_PRIVATE)
                val nextIndex = prefs.getInt("launch_session_index", 0) + 1
                prefs.edit().putInt("launch_session_index", nextIndex).apply()
                AppSessionManager.initialize(nextIndex)
            } catch (_: Exception) {}

            try {
                DohDns.initHttpCache(cacheDir)
                DohDns.DEFAULT.prefetch(
                    "euthopiar-vault.sehgalvansh716.workers.dev",
                    "thearcreactorguy.github.io",
                    "image.tmdb.org",
                    "api.themoviedb.org",
                    "graphql.anilist.co"
                )
            } catch (_: Exception) {}

            try {
                com.primebox.app.pro.core.p2p.P2pSettingsRepository.initialize(this@EuthopiarApp)
            } catch (_: Exception) {}

            try {
                com.primebox.app.pro.data.tv.TvCompanionManager.getInstance(this@EuthopiarApp)
            } catch (_: Exception) {}
        }

        // Critical startup path: initialize plugins & restore active provider immediately
        appScope.launch {
            try {
                com.primebox.app.pro.core.js.JsPluginStorage.getInstance(this@EuthopiarApp).initialize()
                com.primebox.app.pro.core.addons.AddonRepository.getInstance(this@EuthopiarApp).initialize()
            } catch (_: Exception) {}

            try {
                val savedProvider = PreferencesRepository.getInstance(this@EuthopiarApp).activeProvider.first()
                if (savedProvider.isNotBlank()) {
                    PluginRegistry.Default.setActivePlugin(savedProvider)
                }
            } catch (_: Exception) {}

            try {
                PluginRepositoryService.getInstance(this@EuthopiarApp).initializePlugins()
            } catch (_: Exception) {}

            try {
                val prefsRepo = PreferencesRepository.getInstance(this@EuthopiarApp)
                val savedProvider = prefsRepo.activeProvider.first()
                if (savedProvider.isNotBlank() && PluginRegistry.Default.getPlugin(savedProvider) != null) {
                    PluginRegistry.Default.setActivePlugin(savedProvider)
                } else {
                    val firstPublic = PluginRepositoryService.getInstance(this@EuthopiarApp)
                        .getInstalledPublicPlugins()
                        .firstOrNull { it.isEnabled }
                    if (firstPublic != null) {
                        PluginRegistry.Default.setActivePlugin(firstPublic.name)
                        prefsRepo.setActiveProvider(firstPublic.name)
                    }
                }
            } catch (_: Exception) {}

            try {
                val installedProviders = com.primebox.app.pro.core.js.JsPluginStorage.getInstance(this@EuthopiarApp).scrapersFlow.value.size
                val installedAddons = com.primebox.app.pro.core.addons.AddonRepository.getInstance(this@EuthopiarApp).uiState.value.addons.size
                val selectedProvider = PreferencesRepository.getInstance(this@EuthopiarApp).activeProvider.first().ifBlank { "none" }
                com.primebox.app.pro.core.logging.DiagLog.event(
                    com.primebox.app.pro.core.logging.LogArea.APP,
                    com.primebox.app.pro.core.logging.LogLevel.I,
                    "providers ready: scrapers=$installedProviders addons=$installedAddons selected=$selectedProvider"
                )
            } catch (_: Throwable) {}

            // Auto-update everything as soon as the app opens: repositories, plugins, addons.
            runAutoUpdateOnOpen()
        }

        // Independent preference observers (P2P policy & Debrid) — never block plugin init
        appScope.launch {
            try {
                val prefsRepo = PreferencesRepository.getInstance(this@EuthopiarApp)
                launch {
                    prefsRepo.p2pStreamsEnabled.collect { enabled ->
                        com.primebox.app.pro.core.p2p.P2pSettingsRepository.setP2pEnabled(enabled)
                    }
                }
                launch {
                    kotlinx.coroutines.flow.combine(
                        prefsRepo.debridEnabled,
                        prefsRepo.activeDebridProvider,
                        prefsRepo.realDebridApiKey,
                        prefsRepo.allDebridApiKey,
                        prefsRepo.torBoxApiKey
                    ) { enabled, provider, rdKey, adKey, tbKey ->
                        if (!enabled) {
                            com.primebox.app.pro.core.debrid.DebridManager.getInstance().setActiveProviders(emptyList())
                            return@combine
                        }
                        val pType = com.primebox.app.pro.core.debrid.DebridProviderType.fromId(provider)
                        val key = when (pType) {
                            com.primebox.app.pro.core.debrid.DebridProviderType.REAL_DEBRID -> rdKey
                            com.primebox.app.pro.core.debrid.DebridProviderType.ALL_DEBRID -> adKey
                            com.primebox.app.pro.core.debrid.DebridProviderType.TORBOX -> tbKey
                            com.primebox.app.pro.core.debrid.DebridProviderType.NONE -> ""
                        }
                        if (pType != com.primebox.app.pro.core.debrid.DebridProviderType.NONE && key.isNotBlank()) {
                            com.primebox.app.pro.core.debrid.DebridManager.getInstance().setActiveProviders(
                                listOf(com.primebox.app.pro.core.debrid.DebridManager.ActiveDebridProvider(pType, true))
                            )
                        } else {
                            com.primebox.app.pro.core.debrid.DebridManager.getInstance().setActiveProviders(emptyList())
                        }
                    }.collect { }
                }
            } catch (_: Exception) {}
        }

        // Deferred pre-warm for Discover Sakura/Winter botanical atlas after startup completes
        CoroutineScope(Dispatchers.Default).launch {
            delay(2_500L)
            try {
                com.primebox.app.pro.ui.recommender.SeasonalBotanicalAtlas.preloadAsync()
            } catch (_: Exception) {}
        }

        // Deferred smart cache maintenance: runs well after Home catalog & posters finish hydrating
        // so it NEVER competes with startup disk I/O or network fetches.
        appScope.launch {
            delay(20_000L)
            try {
                com.primebox.app.pro.data.cache.AppCacheManager.runAutomaticMaintenance(this@EuthopiarApp)
            } catch (_: Exception) {}
        }
    }

    private val imageHttpClient by lazy {
        DohDns.sharedBaseClient.newBuilder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .dispatcher(
                okhttp3.Dispatcher().apply {
                    maxRequests = 64
                    maxRequestsPerHost = 20
                }
            )
            .addInterceptor { chain ->
                val orig = chain.request()
                val req = if (orig.header("User-Agent") == null) {
                    orig.newBuilder()
                        .header(
                            "User-Agent",
                            "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                        )
                        .build()
                } else {
                    orig
                }
                try {
                    val response = chain.proceed(req)
                    if (!response.isSuccessful && (response.code == 429 || response.code in 500..599)) {
                        response.close()
                        chain.proceed(req)
                    } else {
                        response
                    }
                } catch (e: java.io.IOException) {
                    if (chain.call().isCanceled()) throw e
                    chain.proceed(req)
                }
            }
            .build()
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { imageHttpClient }
                    )
                )
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache").toOkioPath())
                    .maxSizeBytes(com.primebox.app.pro.data.cache.AppCacheManager.getCoilDiskCacheCapBytes(this))
                    .build()
            }
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    allowHardware(true)
                } else {
                    bitmapConfig(Bitmap.Config.ARGB_8888)
                    allowHardware(false)
                }
            }
            .crossfade(220)
            .build()
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Coil 3 trims memory proportionally on routine trim events.
        // Only clear the entire bitmap cache under extreme background eviction pressure
        // so browsing between Home, Details, Search, and Library never forces poster reloads.
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE) {
            runCatching {
                coil3.SingletonImageLoader.get(this).memoryCache?.clear()
            }
        }
    }
}
