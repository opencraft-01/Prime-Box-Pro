# PATCHES.md — PrimeBox Pro CloudStream Integration

Upstream reference: `recloudstream/cloudstream` @ `f2ffe6a21b62d1e79ae0db31db7fe5cfa4eef57c` (GPL-3.0).

| File | Change | Reason |
|---|---|---|
| `csengine/build.gradle.kts` | Replaced hardcoded `kotlinx-coroutines-android:1.9.0` with `libs.kotlinx.coroutines.android` (`1.11.0`) | Matches root catalog & upstream CloudStream (`1.11.0`). |
| `csengine/src/main/kotlin/com/lagradost/api/PluginLoader.kt` | Switched to `PathClassLoader(file.absolutePath, context.classLoader)`, set `filename` before `load()`, added `requiresResources` `AssetManager` loading, invoked `load(context)` with `load()` fallback, added `beforeUnload()`, Android 14+ read-only, crash-loop marker, and classified `LinkageError` diagnostics | Exact parity with upstream `PluginManager.kt:600-706`. |
| `csengine/src/main/kotlin/com/lagradost/api/RepoParser.kt` | Added `normalizeRepoUrl()` (`cloudstreamrepo://` & `https://cs.repo/?`), `isCloudStreamRepoUrl()`, `looksLikeCloudStreamRepo()`, and full `SitePlugin` metadata fields | Parity with upstream `RepositoryManager.kt:132-141` and unified Plugins & Scrapers link install. |
| `csengine/src/main/kotlin/com/lagradost/api/RepoPipeline.kt` | Normalized URLs, added offline cache fallback, staging download, backup, atomic move, and rollback on load failure | PRD v2.0 `§8.1` atomic install & rollback pipeline. |
| `csengine/src/main/kotlin/com/lagradost/api/PluginDownloader.kt` | Enforced HTTP/HTTPS, 25 MB limit, zip-slip/zip-bomb protection, unverified hash flag | PRD v2.0 `§8.2` & `§10`. |
| `csengine/src/main/kotlin/com/lagradost/api/CloudStreamEngine.kt` | PRD `§8.3` directory layout + `§5.3` two-crash Safe Mode + diagnostics log | Reliability & crash-loop protection. |
| `csengine/src/main/kotlin/com/lagradost/api/CloudStreamSettings.kt` | Multi-repository storage + Safe Mode flag | Supports multiple CloudStream repositories alongside JS repos. |
| `csengine/src/main/kotlin/com/lagradost/api/CloudStreamManager.kt` | Multi-repo uninstall, cache cleanup, `beforeUnload()` call | Clean repository removal. |
| `app/src/main/java/com/primebox/app/pro/EuthopiarApp.kt` | Calls `CloudStreamCatalog.registerLoaded(PluginRegistry.Default)` after `CloudStreamStartup.warmUp(this)` | Registers loaded `.cs3` providers into app registry on startup. |
| `core/src/main/java/com/primebox/app/pro/core/streams/StreamsRepository.kt` | Priority order `addonGroups + cs3Groups + jsGroups` in `buildInitialGroups()` | Prioritizes Add-ons & CloudStream over JS plugins. |
| `app/src/main/java/com/primebox/app/pro/ui/settings/PluginManagerViewModel.kt` | Unified `addRepository()`, `removeRepository()`, `updateAllReposAndAddons()` routing CloudStream + JS + Stremio addons; removed official repo fallback | Same paste-link UI installs both CloudStream and JS repos. |
| `app/src/main/java/com/primebox/app/pro/ui/settings/pages/PluginsSettingsPage.kt` | Updated subtitle, removed `"Sync official repositories"` button, added `CS3` badge on CloudStream repos | Matches user requirements. |
| `app/src/main/java/com/primebox/app/pro/ui/settings/PluginManagerScreen.kt` | Removed `"Use All-in-One community catalog"` hardcoded quick chip | Removes pre-configured official/test repo link. |
| `core/src/main/java/com/primebox/app/pro/core/js/PluginModels.kt` | Set `OFFICIAL_EUTHOPIAR_REPO_URL = ""`, `isOfficialEuthopiarRepo = false` | Removes hardcoded default repo URL. |
| `app/src/main/java/com/primebox/app/pro/app/plugin/PluginRepositoryService.kt` | Cleared companion default/official/test repo constants | Removes hardcoded default repo URLs. |
