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
        /** The extension repository installed on first open. */
        const val DEFAULT_CS_REPO =
            "https://raw.githubusercontent.com/mdtt63729-ui/TestPlugins-by-aos/builds/repo.json"
    }

    override fun onCreate() {
        super.onCreate()
        val prefs = getSharedPreferences("euthopiar_session", Context.MODE_PRIVATE)
        val lastIndex = prefs.getInt("launch_session_index", 0)
        val nextIndex = lastIndex + 1
        prefs.edit().putInt("launch_session_index", nextIndex).apply()
        AppSessionManager.initialize(nextIndex)

        // CloudStream extensions: reload what is already installed, then refresh the
        // repository in the background. Nothing here touches a screen.
        runCatching {
            // extensions stay off until the switch is turned on in settings
            if (!com.lagradost.api.CloudStreamSettings.isEnabled(this)) return@runCatching
            com.lagradost.api.CloudStreamStartup.setRepo(
                this,
                com.lagradost.api.CloudStreamStartup.savedRepo(this) ?: DEFAULT_CS_REPO
            )
            com.lagradost.api.CloudStreamStartup.warmUp(this)
            runCatching {
                com.primebox.app.pro.data.CloudStreamCatalog.registerLoaded(
                    com.primebox.app.pro.core.registry.PluginRegistry
                )
            }
            Thread {
                runCatching { com.lagradost.api.CloudStreamStartup.refresh(this) }
            }.start()
        }

        // Community providers install themselves on first open, once. This runs the same
        // steps as Settings -> Plugins & Scrapers -> "Sync official repositories": the
        // official repository is registered, then every configured repository is installed.
        runCatching {
            val prefs = getSharedPreferences("cs_engine", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("community_preinstalled", false)) {
                Thread {
                    runCatching {
                        val service = com.primebox.app.pro.app.plugin.PluginRepositoryService(this)
                        val prefsRepo =
                            com.primebox.app.pro.data.preferences.PreferencesRepository.getInstance(this)

                        val official = com.primebox.app.pro.app.plugin.PluginRepositoryService.OFFICIAL_REPO_URL
                        val existing = kotlinx.coroutines.runBlocking {
                            prefsRepo.repositoryUrls.first()
                        }.filter { it.isNotBlank() }
                        if (existing.none { com.primebox.app.pro.core.js.isOfficialEuthopiarRepo(it) }) {
                            // suspend: the same call the settings button makes, from a coroutine
                            kotlinx.coroutines.runBlocking { prefsRepo.addRepositoryUrl(official) }
                        }

                        val urls = (listOf(official) + existing).distinct()
                        var installed = 0
                        for (url in urls) {
                            runCatching {
                                installed += kotlinx.coroutines.runBlocking { service.installAllFromRepo(url) }
                            }
                        }
                        // Only mark it done when something really landed: a first run with no
                        // network must try again next launch instead of silently staying empty.
                        val alreadyHave = runCatching {
                            kotlinx.coroutines.runBlocking {
                                service.installedPluginsFlow.value.isNotEmpty()
                            }
                        }.getOrDefault(false)
                        if (installed > 0 || alreadyHave) {
                            prefs.edit().putBoolean("community_preinstalled", true).apply()
                        }
                    }
                }.start()
            }
        }

        // The setup guide is retired for good: mark it finished so it can never come back,
        // even if its overlay is ever wired in again.
        runCatching {
            com.primebox.app.pro.ui.walkthrough.WalkthroughCoordinator.instance.complete(this)
        }

        // Initialize 50MB HTTP disk cache and connection pool immediately
        DohDns.initHttpCache(cacheDir)
        com.primebox.app.pro.core.util.TmdbBridge.initDiskCache(cacheDir)
        com.primebox.app.pro.core.util.TmdbBridge.configureStaticCatalog(com.primebox.app.pro.core.BuildConfig.STATIC_CATALOG_BASE_URL)

        // Immediately warm DNS in parallel for all critical media, poster CDN, and metadata hosts
        // BEFORE any UI, catalog, or Coil image requests fire!
        DohDns.DEFAULT.prefetch(
            "euthopiar-vault.sehgalvansh716.workers.dev",
            "thearcreactorguy.github.io",
            "image.tmdb.org",
            "api.themoviedb.org",
            "graphql.anilist.co"
        )

        // Synchronously initialize JsPluginStorage, AddonRepository, and P2P engine instances
        com.primebox.app.pro.core.js.JsPluginStorage.getInstance(this)
        com.primebox.app.pro.core.addons.AddonRepository.getInstance(this)
        com.primebox.app.pro.core.p2p.P2pStreamingEngine.initialize(this)
        com.primebox.app.pro.core.p2p.P2pSettingsRepository.initialize(this)
        com.primebox.app.pro.core.browser.HeadlessWebResolver.getInstance(this)
        com.primebox.app.pro.data.tv.TvCompanionManager.getInstance(this)

        val appScope = CoroutineScope(Dispatchers.IO)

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

            // Non-blocking plugin auto-update check after startup settles
            launch {
                delay(6_000L)
                try {
                    val updated = PluginRepositoryService.getInstance(this@EuthopiarApp)
                        .checkAndAutoUpdatePlugins(installNewFromRepos = false)
                    if (updated > 0) {
                        android.util.Log.i("EuthopiarApp", "Auto-updated $updated provider plugin(s) on launch")
                    }
                } catch (e: Exception) {
                    android.util.Log.w("EuthopiarApp", "Startup plugin auto-update error: ${e.message}")
                }
            }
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
