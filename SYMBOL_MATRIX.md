# SYMBOL_MATRIX.md — CloudStream Engine Integration (Verified Against Uploaded Upstream Source)

- **Upstream source:** `recloudstream/cloudstream`
- **Pinned commit:** `f2ffe6a21b62d1e79ae0db31db7fe5cfa4eef57c` (`cloudstream-engine-source.zip`)
- **License:** GPL-3.0 (compatible with PrimeBox Pro open-source GPL-3.0)

## 1. Toolchain & Dependency Comparison (Host vs Upstream)

| Component | Host (`PrimeBox Pro`) | Upstream (`f2ffe6a2`) | Status |
|---|---|---|---|
| AGP | `8.13.2` | `9.5.3` | Keep Host `8.13.2` (`android-library`) |
| Kotlin | `2.5.0` | `2.4.0` | Compatible |
| compileSdk / minSdk / targetSdk | `36` / `26` / `35` | `37` / `23` / `36` | Keep Host |
| JVM Target | `17` | `11` (JDK `17`) | Compatible |
| `kotlinx-coroutines` | `1.11.0` | `1.11.0` | **EXACT MATCH** (fixed `:csengine` from `1.9.0`) |
| `kotlinx-serialization-json` | `1.13.0` | `1.11.0` | Compatible |
| `jackson-module-kotlin` | `2.16.1` (`:core`) | `2.13.1` (for `<26`) | Safe on Host (`minSdk = 26`) |
| `jsoup` | `1.18.3` | `1.22.1` | Host compatible |
| `okhttp` | `4.12.0` | transitive via `nicehttp:0.4.18` | Check resolution in CI |
| Missing runtime deps for full `library/` | — | `nicehttp:0.4.18`, `ksoup:0.2.6`, `rhino:1.8.1`, `kotlinx-atomicfu:0.33.0`, `kotlinx-datetime:0.8.0`, `kotlinx-io-core:0.9.1`, `ktor-http:3.5.0`, `NewPipeExtractor:v0.26.3`, `cryptography-core/optimal:0.6.0` | Required when importing `library/` |

## 2. Core Plugin Lifecycle Symbols Verified

| Symbol | Upstream File | Current Host Handling | Status |
|---|---|---|---|
| `PathClassLoader(filePath, context.classLoader)` | `PluginManager.kt:616` | Matched in `PluginLoader.kt` | **VERIFIED** |
| `file.setReadOnly()` (Android 14+) | `PluginManager.kt:608` | Matched in `PluginLoader.kt` | **VERIFIED** |
| `manifest.json` (`name`, `pluginClassName`, `requiresResources`, `version`) | `PluginManager.kt:618-633`, `BasePlugin.kt:65-77` | Matched in `PluginLoader.readManifest()` | **VERIFIED** |
| `pluginInstance.filename = file.absolutePath` | `PluginManager.kt:649`, `BasePlugin.kt:62` | Set BEFORE `load()` in `PluginLoader.kt` | **VERIFIED** |
| `requiresResources` (`AssetManager.addAssetPath` + `Resources`) | `PluginManager.kt:650-664` | Matched in `PluginLoader.kt` | **VERIFIED** |
| `Plugin.load(context: Context)` fallback to `BasePlugin.load()` | `PluginManager.kt:674-678`, `Plugin.kt:16` | Matched in `PluginLoader.kt` | **VERIFIED** |
| `BasePlugin.beforeUnload()` | `PluginManager.kt:703`, `BasePlugin.kt:41` | Invoked in `PluginLoader.unload()` | **VERIFIED** |
| `cloudstreamrepo://` & `https://cs.repo/?` URL normalization | `RepositoryManager.kt:136-141` | Matched in `RepoParser.normalizeRepoUrl()` | **VERIFIED** |
| `fileHash` `sha256-<hex>` | `RepositoryManager.kt:110-122` | Supported (hex + base64) in `PluginDownloader.hashMatches()` | **VERIFIED** |
| `APIHolder.allProviders` (`atomicListOf<MainAPI>()`) | `MainAPI.kt:109-115` | Requires importing upstream `library/` | **PENDING IMPORT** |
| `MainAPI.loadLinks(data, isCasting, subtitleCallback, callback)` | `MainAPI.kt:692-699` | Requires importing upstream `library/` + adapter update | **PENDING IMPORT** |
| `ExtractorApi` & `extractorApis` | `ExtractorApi.kt` | Requires importing upstream `library/` | **PENDING IMPORT** |

## 3. Remaining Blocker for 100% Native `.cs3` Execution
- Real `.cs3` files were **not** uploaded yet, so `dexdump` per-`.cs3` audit has not been run.
- Upstream `library/` (`250` files) has **not** yet been compiled into `:csengine` because its Gradle dependencies (`nicehttp`, `ksoup`, `rhino`, `NewPipeExtractor`, `atomicfu`, `cryptography`) must be resolved by Gradle CI (`./gradlew :app:assembleRelease`).
