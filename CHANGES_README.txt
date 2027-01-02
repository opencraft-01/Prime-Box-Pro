PrimeBox Pro v2.0.291 — All Changed Files (drop-in over v2.0.290 source)
=========================================================================

Replace these 8 files at the exact same relative paths in PrimeBox_Pro_Android_v2.0.290-source:

1. csengine/consumer-rules.pro
   - Keeps kotlin.**, kotlinx.coroutines.**, kotlinx.serialization.**, com.lagradost.nicehttp.**,
     org.jsoup.**, com.fleeksoft.ksoup.**, okhttp3.**, and com.fasterxml.jackson.** so R8
     -repackageclasses '' does not strip classes required by dynamically loaded .cs3 plugins.

2. csengine/src/main/kotlin/com/lagradost/api/CloudStreamProviders.kt
   - Reads APIHolder.allProviders directly using AtomicList.withLock (matching MainAPI.kt).

3. csengine/src/main/kotlin/com/lagradost/api/CloudStreamAdapter.kt
   - Calls suspend MainAPI methods (getMainPage, search, load, loadLinks) directly in Kotlin
     instead of plain Java reflection without Continuation.

4. app/src/main/java/com/primebox/app/pro/download/DownloadConcurrency.kt
   - Makes AdaptiveConcurrency.grow() and shrink() @Synchronized to prevent concurrent shrink
     deadlocks below floor.

5. app/src/main/java/com/primebox/app/pro/download/DownloadEngine.kt
   - Caps strict hosts (pixeldrain, hakunaymatata, bunkr, gofile) to initial=2, ceiling=3, floor=1.
   - Tracks real recentErrors and passes them to ThroughputController.onSample().
   - Shrinks concurrency and applies HostCooldown on HTTP 403/401/429/503.
   - Eliminates double-sleep backoff on HTTP 429/503 and extends chunk attempts from 3 to 4.
   - Uses AtomicReference<String> (effectiveUrlRef) for thread-safe token refresh across workers.

6. app/src/main/java/com/primebox/app/pro/download/DownloadRepository.kt
   - Fixes automatic pause/resume ping-pong and restarting after manual pause:
     * Adds pendingResumes map so Pause/Remove cancels in-flight async header-restore coroutines
       and blocks duplicate JobService resumeDownload() calls.
     * Adds manuallyPausedIds guard so JobService, network callbacks, late progress callbacks,
       and handleDownloadError() never auto-resume or overwrite a manually paused download.
     * Debounces transient offline blips in handleNetworkStateChange() by 3 seconds.

7. app/src/main/java/com/primebox/app/pro/download/EuthopiarDownloadJobService.kt
   - Overrides onNetworkChanged(params: JobParameters) to clear Android 14-16 UIDT warning.

8. core/src/main/java/com/primebox/app/pro/core/network/PlayerPlaybackNetworking.kt
   - Adds nativeUaRejectedHosts (5-min TTL) so hosts where ua-libmpv itself fails with
     HTTP 401/403/429 do not keep doubling every chunk into two failing requests.
