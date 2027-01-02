package com.primebox.app.pro.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Environment
import android.os.StatFs
import com.primebox.app.pro.core.logging.DiagLog
import com.primebox.app.pro.core.logging.LogArea
import com.primebox.app.pro.core.logging.LogLevel
import com.primebox.app.pro.core.network.DohDns
import com.primebox.app.pro.data.preferences.PreferencesRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class DownloadStorageVolume(
    val label: String,
    val directory: File,
    val availableBytes: Long,
    val isRemovable: Boolean,
    val isDefault: Boolean
)

/**
 * Resumable download engine supporting both direct progressive video files (MKV, MP4)
 * and HLS segmented video streams (M3U8).
 */
class DownloadEngine(private val context: Context) {

    // Keep download sockets/dispatcher independent from playback so a large download
    // cannot consume the player's connection budget.
    private val downloadDispatcher = Dispatcher().apply {
        maxRequests = 32
        maxRequestsPerHost = 16
    }
    private val client = com.primebox.app.pro.core.network.PlayerPlaybackNetworking.playbackHttpClient.newBuilder()
        .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
        .dispatcher(downloadDispatcher)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .addInterceptor { chain ->
            val req = chain.request()
            val b = req.newBuilder()
            if (req.header("User-Agent").isNullOrBlank()) {
                b.header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
            }
            if (req.header("Accept-Encoding").isNullOrBlank()) {
                b.header("Accept-Encoding", "identity")
            }
            chain.proceed(b.build())
        }
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val p2pDownloadSemaphore = kotlinx.coroutines.sync.Semaphore(1)
    private val directDownloadSemaphore = kotlinx.coroutines.sync.Semaphore(2)

    private fun isNetworkAvailable(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val activeNet = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(activeNet) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    fun getDownloadDirectory(): File {
        val customPath = runBlocking {
            try {
                PreferencesRepository.getInstance(context).customDownloadDir.first()
            } catch (_: Exception) { null }
        }
        if (!customPath.isNullOrBlank()) {
            val resolvedPath = resolveCustomDownloadPath(customPath)
            val customDir = File(resolvedPath)
            if (isDirectoryWritable(customDir)) {
                return customDir
            }
            android.util.Log.w(
                "DownloadEngine",
                "Configured download directory is not writable ($resolvedPath); falling back to app storage"
            )
        }
        return resolveDefaultWritableDirectory()
    }

    /**
     * Verifies actual POSIX file creation access rather than trusting `exists()` or `canWrite()`,
     * which report false positives on Android 11+ Scoped Storage paths.
     */
    fun isDirectoryWritable(dir: File): Boolean {
        var probe: File? = null
        return try {
            if (!dir.exists() && !dir.mkdirs()) return false
            if (!dir.isDirectory) return false
            probe = File(dir, ".euthopiar_write_probe_${Thread.currentThread().id}_${System.nanoTime()}")
            FileOutputStream(probe).use { it.write(0) }
            probe.exists()
        } catch (_: Exception) {
            false
        } finally {
            try {
                probe?.delete()
            } catch (_: Exception) {}
        }
    }

    fun isAppManagedDirectory(dir: File): Boolean {
        val targetPath = try { dir.canonicalPath } catch (_: Exception) { dir.absolutePath }
        val appRoots = mutableListOf<File>()
        try { appRoots.add(context.filesDir) } catch (_: Exception) {}
        try { context.getExternalFilesDir(null)?.let { appRoots.add(it) } } catch (_: Exception) {}
        try { context.getExternalFilesDirs(null)?.filterNotNull()?.forEach { appRoots.add(it) } } catch (_: Exception) {}
        return appRoots.any { root ->
            val rootPath = try { root.canonicalPath } catch (_: Exception) { root.absolutePath }
            targetPath == rootPath || targetPath.startsWith("$rootPath${File.separator}")
        }
    }

    fun resolveWritableCustomPath(rawPath: String): String = resolveCustomDownloadPath(rawPath)

    fun getAvailableWritableVolumes(): List<DownloadStorageVolume> {
        val seenPaths = HashSet<String>()
        val volumes = mutableListOf<DownloadStorageVolume>()
        val defaultExternal = try { context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) } catch (_: Exception) { null }
        val defaultCanonical = defaultExternal?.let { try { it.canonicalPath } catch (_: Exception) { it.absolutePath } }

        val candidates = mutableListOf<File>()
        if (defaultExternal != null) candidates.add(defaultExternal)
        try {
            context.getExternalFilesDirs(Environment.DIRECTORY_DOWNLOADS)?.filterNotNull()?.forEach {
                candidates.add(it)
            }
        } catch (_: Exception) {}
        try {
            candidates.add(File(context.filesDir, "downloads"))
        } catch (_: Exception) {}

        var sdIndex = 1
        for (dir in candidates) {
            val canonical = try { dir.canonicalPath } catch (_: Exception) { dir.absolutePath }
            if (!seenPaths.add(canonical)) continue
            if (!isDirectoryWritable(dir)) continue

            val isRemovable = try {
                Environment.isExternalStorageRemovable(dir)
            } catch (_: Exception) {
                false
            }
            val isPrivate = try {
                val filesCanonical = context.filesDir.canonicalPath
                canonical == filesCanonical || canonical.startsWith("$filesCanonical${File.separator}")
            } catch (_: Exception) {
                false
            }
            val label = when {
                isRemovable -> if (sdIndex == 1) "SD Card (App Storage)" else "SD Card $sdIndex (App Storage)"
                isPrivate -> "Private App Storage"
                else -> "Internal Storage (App Folder)"
            }
            if (isRemovable) sdIndex++

            val available = try { StatFs(dir.path).availableBytes } catch (_: Exception) { 0L }
            volumes.add(
                DownloadStorageVolume(
                    label = label,
                    directory = dir,
                    availableBytes = available,
                    isRemovable = isRemovable,
                    isDefault = (defaultCanonical != null && canonical == defaultCanonical) || (defaultCanonical == null && isPrivate)
                )
            )
        }
        return volumes
    }

    private fun resolveDefaultWritableDirectory(): File {
        try {
            val primary = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            if (primary != null && isDirectoryWritable(primary)) {
                return primary
            }
        } catch (_: Exception) {}

        try {
            val externalDirs = context.getExternalFilesDirs(Environment.DIRECTORY_DOWNLOADS)
            if (externalDirs != null) {
                for (candidate in externalDirs) {
                    if (candidate != null && isDirectoryWritable(candidate)) {
                        return candidate
                    }
                }
            }
        } catch (_: Exception) {}

        val internalFallback = File(context.filesDir, "downloads")
        if (!internalFallback.exists()) {
            internalFallback.mkdirs()
        }
        return internalFallback
    }

    companion object {
        fun sanitizeFileId(id: String): String {
            return id.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        }

        fun resolveTreeUriToPath(uri: android.net.Uri): String {
            return try {
                val docId = android.provider.DocumentsContract.getTreeDocumentId(uri)
                val split = docId.split(":", limit = 2)
                val type = split.getOrNull(0).orEmpty()
                val relativePath = split.getOrNull(1).orEmpty().trim('/')
                if (type.equals("primary", ignoreCase = true)) {
                    val base = Environment.getExternalStorageDirectory().absolutePath
                    if (relativePath.isNotEmpty()) "$base/$relativePath" else base
                } else if (type.isNotBlank()) {
                    if (relativePath.isNotEmpty()) "/storage/$type/$relativePath" else "/storage/$type"
                } else {
                    uri.path ?: uri.toString()
                }
            } catch (_: Exception) {
                uri.path ?: uri.toString()
            }
        }

        private val NEGATIVE_HLS_START_REGEX =
            Regex("^#EXT-X-START:.*TIME-OFFSET\\s*=\\s*-", RegexOption.IGNORE_CASE)

        /**
         * Ensures a local HLS playlist uses VOD semantics with `#EXT-X-ENDLIST` and without
         * negative live-edge `#EXT-X-START` offsets so downloaded HLS videos seek freely.
         */
        internal fun normalizeDownloadedHlsPlaylistToVod(rawContent: String): String {
            val normalizedLines = mutableListOf<String>()
            var seenHeader = false
            var hasPlaylistType = false
            var hasEndList = false

            rawContent.replace("\r\n", "\n").replace("\r", "\n").split("\n").forEach { rawLine ->
                val trimmed = rawLine.trim()
                when {
                    trimmed.equals("#EXTM3U", ignoreCase = true) -> {
                        if (!seenHeader) {
                            normalizedLines.add("#EXTM3U")
                            seenHeader = true
                        }
                    }
                    trimmed.startsWith("#EXT-X-PLAYLIST-TYPE", ignoreCase = true) -> {
                        if (!hasPlaylistType) {
                            normalizedLines.add("#EXT-X-PLAYLIST-TYPE:VOD")
                            hasPlaylistType = true
                        }
                    }
                    trimmed.equals("#EXT-X-ENDLIST", ignoreCase = true) -> {
                        if (!hasEndList) {
                            normalizedLines.add("#EXT-X-ENDLIST")
                            hasEndList = true
                        }
                    }
                    NEGATIVE_HLS_START_REGEX.containsMatchIn(trimmed) -> {
                        // Omit negative live-edge offset tags on downloaded VOD playlists
                    }
                    else -> {
                        normalizedLines.add(rawLine)
                    }
                }
            }

            while (normalizedLines.isNotEmpty() && normalizedLines.last().isEmpty()) {
                normalizedLines.removeAt(normalizedLines.lastIndex)
            }

            if (!seenHeader) {
                normalizedLines.add(0, "#EXTM3U")
            }
            if (!hasPlaylistType) {
                val headerIdx = normalizedLines.indexOfFirst { it.equals("#EXTM3U", ignoreCase = true) }
                normalizedLines.add(if (headerIdx >= 0) headerIdx + 1 else 0, "#EXT-X-PLAYLIST-TYPE:VOD")
            }
            if (!hasEndList) {
                normalizedLines.add("#EXT-X-ENDLIST")
            }

            return normalizedLines.joinToString("\n") + "\n"
        }
    }

    private fun resolveCustomDownloadPath(rawPath: String): String {
        val trimmed = rawPath.trim()
        if (trimmed.startsWith("content://")) {
            return try {
                val uri = android.net.Uri.parse(trimmed)
                val docId = android.provider.DocumentsContract.getTreeDocumentId(uri)
                resolveTreeDocId(docId) ?: trimmed
            } catch (_: Exception) {
                trimmed
            }
        }
        if (trimmed.startsWith("/tree/")) {
            val docId = trimmed.removePrefix("/tree/").substringBefore("/document/")
            resolveTreeDocId(docId)?.let { return it }
        }
        return trimmed
    }

    private fun resolveTreeDocId(docId: String): String? {
        if (!docId.contains(":")) return null
        val split = docId.split(":", limit = 2)
        val type = split.getOrNull(0).orEmpty()
        val relativePath = split.getOrNull(1).orEmpty().trim('/')
        return if (type.equals("primary", ignoreCase = true)) {
            val base = Environment.getExternalStorageDirectory().absolutePath
            if (relativePath.isNotEmpty()) "$base/$relativePath" else base
        } else if (type.isNotBlank()) {
            if (relativePath.isNotEmpty()) "/storage/$type/$relativePath" else "/storage/$type"
        } else null
    }

    fun startOrResumeDownload(
        item: DownloadItem,
        onProgress: (bytesDownloaded: Long, totalBytes: Long, percent: Float, speed: String) -> Unit,
        onCompleted: (finalFilePath: String, totalBytes: Long) -> Unit,
        onError: (errorMessage: String) -> Unit
    ) {
        val existing = activeJobs[item.id]
        if (existing != null && existing.isActive) {
            return
        }
        activeJobs[item.id]?.cancel()

        var job: Job? = null
        val startMs = System.currentTimeMillis()
        val loggedCompleted: (String, Long) -> Unit = { path, totalBytes ->
            val elapsedMs = System.currentTimeMillis() - startMs
            DiagLog.event(
                LogArea.DOWNLOAD,
                LogLevel.I,
                "download done: $totalBytes bytes in ${elapsedMs}ms (id=${item.id})"
            )
            onCompleted(path, totalBytes)
        }
        val loggedError: (String) -> Unit = { errMsg ->
            DiagLog.event(
                LogArea.DOWNLOAD,
                LogLevel.E,
                "download error: $errMsg",
                "id=${item.id}"
            )
            onError(errMsg)
        }
        job = scope.launch {
            try {
                val (extractedUrl, extractedHeaders) = com.primebox.app.pro.core.network.PlayerPlaybackNetworking.extractUrlAndInlineHeaders(
                    item.streamUrl,
                    item.headers
                )
                val cleanUrl = sanitizeUrl(extractedUrl)
                val effectiveItem = if (cleanUrl != item.streamUrl || extractedHeaders != item.headers) {
                    item.copy(streamUrl = cleanUrl, headers = extractedHeaders)
                } else item

                val urlWithoutQuery = cleanUrl.substringBefore('?').trim()
                val isTorrent = cleanUrl.startsWith("magnet:", ignoreCase = true) ||
                        cleanUrl.startsWith("torrent://", ignoreCase = true) ||
                        cleanUrl.startsWith("torrent:", ignoreCase = true) ||
                        ((urlWithoutQuery.length == 40 || urlWithoutQuery.length == 64) && urlWithoutQuery.all { it in '0'..'9' || it.lowercaseChar() in 'a'..'f' }) ||
                        (urlWithoutQuery.length == 32 && urlWithoutQuery.all { it.uppercaseChar() in 'A'..'Z' || it in '2'..'7' }) ||
                        com.primebox.app.pro.core.p2p.extractP2pStreamRequest(cleanUrl) != null
                val isHls = !isTorrent && (
                    effectiveItem.container == com.primebox.app.pro.core.model.StreamContainer.HLS ||
                    effectiveItem.isM3u8 ||
                    isHlsStream(cleanUrl, effectiveItem.headers)
                )
                val dlType = when {
                    isTorrent -> "p2p"
                    isHls -> "hls"
                    else -> "direct"
                }
                DiagLog.event(
                    LogArea.DOWNLOAD,
                    LogLevel.I,
                    "download enqueue: id=${effectiveItem.id} title=${effectiveItem.title} quality=${effectiveItem.qualityLabel} type=$dlType host=${DiagLog.safeHost(cleanUrl)} headers=${DiagLog.headerNames(effectiveItem.headers)}"
                )

                when {
                    isTorrent -> downloadTorrentViaP2p(effectiveItem, cleanUrl, onProgress, loggedCompleted, loggedError)
                    isHls -> downloadHlsStream(effectiveItem, cleanUrl, onProgress, loggedCompleted, loggedError)
                    else -> downloadDirectFile(effectiveItem, cleanUrl, onProgress, loggedCompleted, loggedError)
                }
            } catch (e: CancellationException) {
                // User paused or canceled
            } catch (e: Exception) {
                loggedError(e.localizedMessage ?: "Download failed: connection interrupted")
            } finally {
                // Only drop our own entry: a paused job finishing after a resume must not
                // remove the freshly started job (that made pause/resume do nothing).
                if (activeJobs[item.id] === job) activeJobs.remove(item.id)
            }
        }

        activeJobs[item.id] = job
    }

    /**
     * Bytes already on disk for this item (sequential .part, parallel chunk session or HLS
     * segments). Used to seed the first progress callback so a resume never drops the UI to 0.
     */
    fun existingBytesOnDisk(item: DownloadItem): Long {
        return try {
            val dir = getDownloadDirectory()
            val safeId = sanitizeFileId(item.id)
            val part = File(dir, "$safeId.part")
            val partBytes = if (part.exists()) part.length() else 0L
            val chunkDir = File(dir, "$safeId.range-download")
            val chunkBytes = if (chunkDir.exists()) {
                chunkDir.listFiles()?.filter { it.name.startsWith("chunk-") }?.sumOf { it.length() } ?: 0L
            } else 0L
            val hlsDir = File(dir, safeId)
            val hlsBytes = if (hlsDir.exists() && hlsDir.isDirectory) {
                hlsDir.listFiles()?.filter { it.isFile && it.name != "index.m3u8" }?.sumOf { it.length() } ?: 0L
            } else 0L
            maxOf(partBytes, chunkBytes, hlsBytes)
        } catch (_: Throwable) {
            0L
        }
    }

    private suspend fun downloadDirectFile(
        item: DownloadItem,
        cleanUrl: String,
        onProgress: (bytesDownloaded: Long, totalBytes: Long, percent: Float, speed: String) -> Unit,
        onCompleted: (finalFilePath: String, totalBytes: Long) -> Unit,
        onError: (errorMessage: String) -> Unit
    ) = withContext(Dispatchers.IO) {
        val queuedTotal = item.totalBytes.takeIf { it > 0L } ?: 0L
        val alreadyOnDisk = existingBytesOnDisk(item)
        val initialPct = if (queuedTotal > 0L) {
            (alreadyOnDisk.toFloat() / queuedTotal * 100f).coerceIn(0f, 100f)
        } else 0f
        if (directDownloadSemaphore.availablePermits <= 0) {
            onProgress(alreadyOnDisk, queuedTotal, initialPct, "Queued...")
        } else {
            onProgress(alreadyOnDisk, queuedTotal, initialPct, if (alreadyOnDisk > 0L) "Resuming..." else "Connecting...")
        }
        directDownloadSemaphore.withPermit {
            onProgress(alreadyOnDisk, queuedTotal, initialPct, if (alreadyOnDisk > 0L) "Resuming..." else "Connecting...")
            val dir = getDownloadDirectory()
            if (!isDirectoryWritable(dir)) {
                onError("Download folder is not writable")
                return@withPermit
            }
            val safeId = sanitizeFileId(item.id)
            val ext = inferExtension(cleanUrl)
            val safeFilename = sanitizeFilename(item.title)
            val partFile = File(dir, "$safeId.part")
            if (!partFile.exists() && safeId != item.id) {
                val legacyPart = File(dir, "${item.id}.part")
                if (legacyPart.exists()) {
                    try { legacyPart.renameTo(partFile) } catch (_: Exception) {}
                }
            }
            val finalFile = File(dir, "$safeFilename-$safeId.$ext")

            // Prefer parallel byte-range mode for fresh files and resumable chunk sessions.
            // Existing legacy sequential .part files continue through the proven sequential path.
            // Kill switch: if the user turned parallel mode off, never probe the source.
            val parallelAllowed = runCatching {
                !PreferencesRepository.getInstance(context).forceSequentialDownloads.first()
            }.getOrDefault(true)

            val parallelHandled = try {
                if (parallelAllowed && (!partFile.exists() || partFile.length() == 0L)) {
                    downloadParallelRangesIfSupported(
                        item = item,
                        url = cleanUrl,
                        dir = dir,
                        safeId = safeId,
                        finalFile = finalFile,
                        onProgress = onProgress,
                        onCompleted = onCompleted,
                        onError = onError
                    )
                } else false
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (parallelError: Exception) {
                android.util.Log.w("DownloadEngine", "Parallel download unavailable; using sequential fallback", parallelError)
                false
            }
            if (parallelHandled) return@withPermit

            var currentUrl = cleanUrl
            var retryCount = 0
            val maxRetries = 4
            var forceFullHeaders = false
            var totalBytes = item.totalBytes.takeIf { it > 0 } ?: 0L
            // Only server-provided Content-Length / Content-Range is valid for premature-EOF detection;
            // UI fallback estimates (e.g. "~2.0 GB") must not falsely reject shorter completed streams.
            var authoritativeTotalBytes = 0L
            var skipRangeOnNextRequest = false
            var isDownloadComplete = false

            var lastProgressUpdateMs = System.currentTimeMillis()
            var bytesReadSinceLastUpdate = 0L

            while (!isDownloadComplete && coroutineContext.isActive) {
                var existingBytes = if (partFile.exists()) partFile.length() else 0L

                if (authoritativeTotalBytes > 0L && existingBytes >= authoritativeTotalBytes) {
                    isDownloadComplete = true
                    break
                }

                val requestBuilder = Request.Builder()
                    .url(currentUrl)
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                    .header("Accept-Encoding", "identity")

                applyHeaders(requestBuilder, currentUrl, item.headers, forceFullHeaders)

                if (existingBytes > 0L && !skipRangeOnNextRequest) {
                    requestBuilder.header("Range", "bytes=$existingBytes-")
                }
                skipRangeOnNextRequest = false

                var response: Response? = null
                try {
                    response = client.newCall(requestBuilder.build()).execute()
                } catch (e: Exception) {
                    if (!coroutineContext.isActive) {
                        return@withPermit
                    }
                    if (!isNetworkAvailable()) {
                        onError("Waiting for network")
                        return@withPermit
                    }
                    if (retryCount < maxRetries) {
                        retryCount++
                        val backoffMs = (1000L * (1L shl (retryCount - 1))).coerceAtMost(8000L)
                        delay(backoffMs)
                        continue
                    } else {
                        onError("Download interrupted: connection lost")
                        return@withPermit
                    }
                }

                val resp = response
                val code = resp.code
                val isPartial = code == 206
                val isOk = resp.isSuccessful
                val rangeLog = if (existingBytes > 0L) "$existingBytes-" else "0-"
                val reqHeaderNames = DiagLog.headerNames(
                    buildMap {
                        resp.request.headers.names().forEach { put(it, "") }
                    }
                )
                DiagLog.event(
                    LogArea.DOWNLOAD,
                    if (isOk || isPartial) LogLevel.D else LogLevel.W,
                    "http $code for ${DiagLog.safeHost(currentUrl)} attempt=${retryCount + 1} range=$rangeLog headers=$reqHeaderNames"
                )
                if (!isOk && !isPartial) {
                    DiagLog.event(
                        LogArea.NETWORK,
                        LogLevel.W,
                        "download request failed: host=${DiagLog.safeHost(currentUrl)} http=$code"
                    )
                }

                if (code == 416 && existingBytes > 0L) {
                    val rangeTotal = parseContentRangeTotal(resp.header("Content-Range"))
                    resp.close()
                    val knownTotal = rangeTotal.takeIf { it > 0L } ?: authoritativeTotalBytes
                    if (knownTotal > 0L && existingBytes >= (knownTotal * 0.95)) {
                        isDownloadComplete = true
                        break
                    }
                    if (retryCount < maxRetries) {
                        retryCount++
                        if (rangeTotal > 0L && existingBytes > rangeTotal) {
                            partFile.delete()
                            existingBytes = 0L
                        } else {
                            skipRangeOnNextRequest = true
                        }
                        continue
                    } else if (knownTotal <= 0L && existingBytes >= 100 * 1024L) {
                        isDownloadComplete = true
                        break
                    }
                }

                if (!isOk && !isPartial) {
                    val errStatusMsg = resp.message.trim()
                    val retryAfterMs = if (code == 429 || code == 503) {
                        parseRetryAfterMs(resp.header("Retry-After"))
                    } else 0L
                    resp.close()
                    if (code == 429 || code == 503) {
                        val waitMs = if (retryAfterMs > 0L) retryAfterMs.coerceAtMost(30_000L) else (2000L * (retryCount + 1)).coerceAtMost(12_000L)
                        com.primebox.app.pro.download.HostCooldown.apply(currentUrl, waitMs)
                        if (retryCount < maxRetries) {
                            retryCount++
                            DiagLog.event(
                                LogArea.DOWNLOAD,
                                LogLevel.W,
                                "rate-limit retry: code=$code waitMs=$waitMs attempt=$retryCount host=${DiagLog.safeHost(currentUrl)}"
                            )
                            delay(waitMs)
                            continue
                        }
                    }
                    // A stripped Referer/Authorization can make a CDN answer 401/403: retry once
                    // with every header the plugin supplied before giving up or refreshing.
                    if ((code == 401 || code == 403) && !forceFullHeaders) {
                        DiagLog.event(
                            LogArea.DOWNLOAD,
                            LogLevel.W,
                            "403/401 retry with full headers: code=$code host=${DiagLog.safeHost(currentUrl)}"
                        )
                        forceFullHeaders = true
                        retryCount++
                        continue
                    }
                    if ((code == 401 || code == 403 || code == 410) && retryCount < maxRetries) {
                        retryCount++
                        val refreshedUrl = tryRefreshToken(item, currentUrl)
                        if (refreshedUrl != null) {
                            DiagLog.event(
                                LogArea.DOWNLOAD,
                                LogLevel.I,
                                "token refresh -> ${DiagLog.safeHost(refreshedUrl)}"
                            )
                            currentUrl = refreshedUrl
                            delay(1000L * retryCount)
                            continue
                        }
                    }
                    if (code == 416 && partFile.exists() && partFile.length() > 0L) {
                        isDownloadComplete = true
                        break
                    }
                    val errorMsg = when (code) {
                        402 -> "Payment required or traffic limit reached (HTTP 402)"
                        403 -> "Stream access forbidden or signature expired (HTTP 403)"
                        401 -> "Stream unauthorized (HTTP 401)"
                        404 -> "Video stream not found (HTTP 404)"
                        410 -> "Video stream expired or gone (HTTP 410)"
                        429 -> "Rate limited by server, try again shortly (HTTP 429)"
                        503 -> "Server temporarily unavailable (HTTP 503)"
                        else -> if (errStatusMsg.isNotEmpty()) "HTTP Error $code: $errStatusMsg" else "HTTP Error $code"
                    }
                    if (code == 404 || code == 410 || code == 402 || code == 401 || code == 403) {
                        onError(errorMsg)
                        return@withPermit
                    }
                    if (retryCount < maxRetries) {
                        retryCount++
                        delay(1000L * retryCount)
                        continue
                    }
                    onError(errorMsg)
                    return@withPermit
                }

                val body = resp.body
                if (body == null) {
                    resp.close()
                    if (retryCount < maxRetries) {
                        retryCount++
                        delay(1000L)
                        continue
                    }
                    onError("Empty response body from server")
                    return@withPermit
                }

                // Safety check: If server responded with an HLS playlist instead of direct media
                val contentType = resp.header("Content-Type")?.lowercase() ?: ""
                val isPlaylistResponse = contentType.contains("mpegurl") ||
                        contentType.contains("application/x-mpegurl") ||
                        try {
                            resp.peekBody(512).string().contains("#EXTM3U")
                        } catch (_: Exception) { false }

                if (isPlaylistResponse) {
                    resp.close()
                    downloadHlsStream(item, currentUrl, onProgress, onCompleted, onError)
                    return@withPermit
                }

                // Safety check: Reject web pages (HTML) masquerading as direct video files
                if (contentType.contains("text/html") || contentType.contains("text/plain")) {
                    resp.close()
                    partFile.delete()
                    onError("Source returned a web page instead of a direct video stream.")
                    return@withPermit
                }

                val contentLength = body.contentLength()
                val contentRangeTotal = if (isPartial) parseContentRangeTotal(resp.header("Content-Range")) else 0L

                // Validate Range response:
                // If 206 Partial Content was returned, append to existing partial file
                // If 200 OK was returned, server ignored Range: reset partFile and stream from byte 0!
                // Server ignored our Range header and sent 200 OK with the whole file.
                // Instead of deleting what is already on disk (which restarted the download
                // from zero), keep the partial file, append, and skip the bytes we already have.
                val appendMode = existingBytes > 0L
                var skipAlreadyHave = if (!isPartial && existingBytes > 0L) existingBytes else 0L
                if (!appendMode && existingBytes > 0L) {
                    partFile.delete()
                    existingBytes = 0L
                }

                val serverReportedTotal = when {
                    contentRangeTotal > 0L -> contentRangeTotal
                    isPartial && contentLength > 0L -> existingBytes + contentLength
                    contentLength > 0L -> contentLength
                    else -> 0L
                }
                if (serverReportedTotal > 0L) {
                    authoritativeTotalBytes = serverReportedTotal
                    totalBytes = serverReportedTotal
                    val initialPct = (existingBytes.toFloat() / serverReportedTotal * 100f).coerceIn(0f, 100f)
                    onProgress(existingBytes, serverReportedTotal, initialPct, "Downloading...")
                }

                var bytesReadTotal = existingBytes
                var readError: Exception? = null
                var storageErrorMsg: String? = null

                try {
                    resp.use {
                        body.byteStream().use { input ->
                            java.io.BufferedOutputStream(FileOutputStream(partFile, appendMode), 1024 * 1024).use { output ->
                                val buffer = ByteArray(512 * 1024)
                                var read: Int
                                while (input.read(buffer).also { read = it } != -1) {
                                    if (!coroutineContext.isActive) {
                                        output.flush()
                                        return@withPermit
                                    }

                                    var offset = 0
                                    if (skipAlreadyHave > 0L) {
                                        val skipped = minOf(skipAlreadyHave, read.toLong()).toInt()
                                        skipAlreadyHave -= skipped
                                        offset = skipped
                                    }
                                    if (offset < read) {
                                        val effectiveCap = authoritativeTotalBytes.takeIf { it > 0L } ?: totalBytes
                                        var fresh = read - offset
                                        if (effectiveCap > 0L) {
                                            val remaining = effectiveCap - bytesReadTotal
                                            if (remaining <= 0L) break
                                            if (fresh.toLong() > remaining) fresh = remaining.toInt()
                                        }
                                        output.write(buffer, offset, fresh)
                                        bytesReadTotal += fresh
                                        bytesReadSinceLastUpdate += fresh
                                    }

                                    val now = System.currentTimeMillis()
                                    val elapsed = now - lastProgressUpdateMs

                                    if (elapsed >= 500L) {
                                        val speedBytesPerSec = if (elapsed > 0) {
                                            (bytesReadSinceLastUpdate * 1000L) / elapsed
                                        } else 0L

                                        val speedStr = formatSpeed(speedBytesPerSec)
                                        val effectiveTotal = authoritativeTotalBytes.takeIf { it > 0L } ?: totalBytes
                                        val safeBytes = if (effectiveTotal > 0L) bytesReadTotal.coerceAtMost(effectiveTotal) else bytesReadTotal
                                        val percent = if (effectiveTotal > 0L) {
                                            (safeBytes.toFloat() / effectiveTotal * 100f).coerceIn(0f, 100f)
                                        } else 0f

                                        onProgress(safeBytes, effectiveTotal, percent, speedStr)

                                        lastProgressUpdateMs = now
                                        bytesReadSinceLastUpdate = 0L
                                    }
                                }
                                output.flush()
                            }
                        }
                    }
                } catch (ioe: Exception) {
                    if (!coroutineContext.isActive) {
                        return@withPermit
                    }
                    storageErrorMsg = classifyStorageException(ioe)
                    readError = ioe
                }

                if (storageErrorMsg != null) {
                    onError(storageErrorMsg)
                    return@withPermit
                }

                // Check stream result after draining socket:
                val currentFileLength = if (partFile.exists()) partFile.length() else 0L

                if (readError != null) {
                    // Socket read error (e.g. timeout, connection reset, cellular drop)
                    if (!isNetworkAvailable()) {
                        onError("Waiting for network")
                        return@withPermit
                    }
                    if (retryCount < maxRetries) {
                        retryCount++
                        val backoffMs = (1000L * (1L shl (retryCount - 1))).coerceAtMost(8000L)
                        delay(backoffMs)
                        continue
                    } else {
                        onError("Download interrupted: ${readError.localizedMessage ?: "connection lost"}")
                        return@withPermit
                    }
                }

                // Premature EOF detection (only against server-authoritative length, never fallback estimates):
                if (authoritativeTotalBytes > 0L && currentFileLength < (authoritativeTotalBytes * 0.98)) {
                    if (retryCount < maxRetries) {
                        retryCount++
                        delay(1000L * retryCount)
                        continue
                    } else {
                        onError("Waiting for network")
                        return@withPermit
                    }
                }

                isDownloadComplete = true
            }

            if (!isDownloadComplete) {
                return@withPermit
            }

            if (finalFile.exists()) {
                finalFile.delete()
            }
            val targetFile = relocateOrRenamePartFile(partFile, finalFile)

            // Safety check: Ensure downloaded file is valid and non-empty
            val finalLen = targetFile.length()
            if (finalLen < 100 * 1024L) {
                targetFile.delete()
                onError("Download failed: incomplete data received ($finalLen bytes)")
                return@withPermit
            }

            onCompleted(targetFile.absolutePath, targetFile.length())
        }
    }

    /**
     * Attempts a validated, resumable parallel range download.
     *
     * Returns true when the request was handled (success or a user-visible failure),
     * and false only when the source is not safe/compatible for parallel ranges.
     */

    /** Retry-After is either a number of seconds or an HTTP date. */
    /** "1h 04m", "3m 12s" or "45s" from a remaining byte count and a bytes/sec rate. */
    private fun formatEta(remainingBytes: Long, bytesPerSecond: Long): String? {
        if (remainingBytes <= 0L || bytesPerSecond <= 0L) return null
        val totalSeconds = remainingBytes / bytesPerSecond
        if (totalSeconds <= 0L) return null
        val h = totalSeconds / 3600L
        val m = (totalSeconds % 3600L) / 60L
        val sec = totalSeconds % 60L
        return when {
            h > 0L -> "%dh %02dm".format(h, m)
            m > 0L -> "%dm %02ds".format(m, sec)
            else -> "${sec}s"
        }
    }

    private fun parseRetryAfterMs(value: String?): Long {
        val raw = value?.trim().orEmpty()
        if (raw.isEmpty()) return 0L
        raw.toLongOrNull()?.let { return it * 1000L }
        return try {
            val whenMs = java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", java.util.Locale.US)
                .parse(raw)?.time ?: return 0L
            (whenMs - System.currentTimeMillis()).coerceAtLeast(0L)
        } catch (_: Exception) { 0L }
    }

    private suspend fun downloadParallelRangesIfSupported(
        item: DownloadItem,
        url: String,
        dir: File,
        safeId: String,
        finalFile: File,
        onProgress: (Long, Long, Float, String) -> Unit,
        onCompleted: (String, Long) -> Unit,
        onError: (String) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        // Fast resume path: reuse existing manifest.properties immediately instead of
        // blocking 2-5s on a Range: bytes=0-0 probe every time a user taps Resume.
        val sessionKey = try {
            MessageDigest.getInstance("SHA-256")
                .digest("${item.mediaId}:${item.id}:${item.title}".toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        } catch (_: Exception) { item.id.hashCode().toString() }
        val chunkDir = File(dir, "$safeId.range-download")
        val manifest = File(chunkDir, "manifest.properties")
        val cachedManifestInfo: Triple<Long, String, String>? = runCatching {
            if (!manifest.exists()) return@runCatching null
            val kv = manifest.readLines().mapNotNull { line ->
                val idx = line.indexOf('=')
                if (idx <= 0) null else line.substring(0, idx).trim() to line.substring(idx + 1).trim()
            }.toMap()
            if (kv["url"] != sessionKey) return@runCatching null
            val cachedTotal = kv["total"]?.toLongOrNull()?.takeIf { it >= 2L * 1024L * 1024L } ?: return@runCatching null
            val cachedValidator = kv["validator"]?.takeIf { it == "ETag" || it == "Last-Modified" } ?: return@runCatching null
            val cachedValue = kv["value"]?.takeIf { it.isNotBlank() } ?: return@runCatching null
            Triple(cachedTotal, cachedValidator, cachedValue)
        }.getOrNull()

        val probeBuilder = Request.Builder().url(url)
        applyHeaders(probeBuilder, url, item.headers)
        probeBuilder.header("Accept-Encoding", "identity")
            .header("Range", "bytes=0-0")

        // A resume days later usually hits an expired signed link. Refresh it once and
        // probe again, so the chunks already on disk are not thrown away.
        val effectiveUrlRef = AtomicReference(url)
        val probeInfo = cachedManifestInfo ?: try {
            var probeCall = client.newCall(probeBuilder.build()).execute()
            if (probeCall.code == 401 || probeCall.code == 403) {
                val firstProbeCode = probeCall.code
                probeCall.close()
                DiagLog.event(
                    LogArea.DOWNLOAD,
                    LogLevel.W,
                    "403/401 retry with full headers: code=$firstProbeCode host=${DiagLog.safeHost(url)} (probe)"
                )
                val fullProbeBuilder = Request.Builder().url(url)
                applyHeaders(fullProbeBuilder, url, item.headers, forceAll = true)
                fullProbeBuilder.header("Accept-Encoding", "identity").header("Range", "bytes=0-0")
                probeCall = client.newCall(fullProbeBuilder.build()).execute()
            }
            if (probeCall.code == 401 || probeCall.code == 403 || probeCall.code == 410) {
                val probeCode = probeCall.code
                probeCall.close()
                DiagLog.event(
                    LogArea.DOWNLOAD,
                    LogLevel.W,
                    "http $probeCode for ${DiagLog.safeHost(url)} attempt=1 range=0-0 headers=${DiagLog.headerNames(item.headers)}"
                )
                val refreshed = tryRefreshToken(item, url)
                if (refreshed != null && refreshed != url) {
                    DiagLog.event(
                        LogArea.DOWNLOAD,
                        LogLevel.I,
                        "token refresh -> ${DiagLog.safeHost(refreshed)}"
                    )
                    effectiveUrlRef.set(refreshed)
                    val retryBuilder = Request.Builder().url(refreshed)
                    applyHeaders(retryBuilder, refreshed, item.headers)
                    retryBuilder.header("Accept-Encoding", "identity").header("Range", "bytes=0-0")
                    probeCall = client.newCall(retryBuilder.build()).execute()
                }
            }
            probeCall.use { probe ->
                if (probe.code != 206) return@withContext false
                val range = Regex("""bytes\s+0-0/(\d+)""", RegexOption.IGNORE_CASE)
                    .find(probe.header("Content-Range").orEmpty()) ?: return@withContext false
                val probedTotal = range.groupValues[1].toLongOrNull()?.takeIf { it > 0L }
                    ?: return@withContext false
                val etag = probe.header("ETag")?.takeIf { it.isNotBlank() && !it.startsWith("W/") }
                val modified = probe.header("Last-Modified")?.takeIf { it.isNotBlank() }
                // A stable validator is required so chunks from different object versions
                // can never be assembled into one corrupt media file.
                if (etag == null && modified == null) return@withContext false
                val body = probe.body ?: return@withContext false
                if (body.byteStream().read() < 0) return@withContext false
                Triple(probedTotal, if (etag != null) "ETag" else "Last-Modified", etag ?: modified!!)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return@withContext false
        }
        val total = probeInfo.first
        val validatorName = probeInfo.second
        val validatorValue = probeInfo.third
        DiagLog.event(
            LogArea.DOWNLOAD,
            LogLevel.I,
            "probe result: total=$total validator=$validatorName host=${DiagLog.safeHost(effectiveUrlRef.get())}"
        )

        if (total < 2L * 1024L * 1024L) return@withContext false
        val available = try { android.os.StatFs(dir.path).availableBytes } catch (_: Exception) { 0L }
        if (available > 0L && available < total + (8L * 1024L * 1024L)) {
            onError("Not enough storage space for this download")
            return@withContext true
        }

        if (!chunkDir.exists() && !chunkDir.mkdirs()) {
            return@withContext false
        }

        val expectedManifest = "url=$sessionKey\ntotal=$total\nvalidator=$validatorName\nvalue=$validatorValue\n"
        if (manifest.exists() && manifest.readText() != expectedManifest) {
            chunkDir.listFiles()?.forEach { it.delete() }
        }
        if (!manifest.exists() || manifest.readText() != expectedManifest) {
            val tmpManifest = File(chunkDir, "manifest.tmp")
            tmpManifest.writeText(expectedManifest)
            if (manifest.exists()) manifest.delete()
            if (!tmpManifest.renameTo(manifest)) {
                tmpManifest.delete()
                return@withContext false
            }
        }

        val chunkSize = 8L * 1024L * 1024L
        val chunkCountLong = ((total - 1L) / chunkSize) + 1L
        if (chunkCountLong > Int.MAX_VALUE) {
            onError("File is too large for parallel download")
            return@withContext true
        }
        val chunkCount = chunkCountLong.toInt()
        val chunkFiles = ArrayList<File>(chunkCount)
        val expectedSizes = LongArray(chunkCount)
        var alreadyComplete = 0L
        for (index in 0 until chunkCount) {
            val start = index * chunkSize
            val end = minOf(total - 1L, start + chunkSize - 1L)
            val expectedSize = end - start + 1L
            expectedSizes[index] = expectedSize
            val chunk = File(chunkDir, "chunk-$index.bin")
            val temp = File(chunkDir, "chunk-$index.tmp")
            if (chunk.exists() && chunk.length() == expectedSize) {
                alreadyComplete += expectedSize
                if (temp.exists()) temp.delete()
            } else {
                if (chunk.exists()) chunk.delete()
                // Keep a partial temp from a paused session: the chunk continues from its
                // last byte instead of starting over from the beginning of the chunk.
                if (temp.exists() && temp.length() >= expectedSize) temp.delete()
            }
            chunkFiles.add(chunk)
        }
        // Bytes already on disk from a paused session (complete chunks + partial chunks).
        val resumedBytes = alreadyComplete + chunkFiles.indices.sumOf { i ->
            if (chunkFiles[i].exists()) 0L
            else File(chunkDir, "chunk-$i.tmp").takeIf { it.exists() }?.length() ?: 0L
        }

        // Phase 3: start conservative and let measured throughput decide how far to climb.
        // Hosts like pixeldrain.dev and sbcdnw.hakunaymatata.com throttle/403 aggressive parallel ranges.
        val hostLower = com.primebox.app.pro.download.HostCooldown.hostOf(effectiveUrlRef.get())
        val isStrictHost = hostLower.contains("pixeldrain") ||
            hostLower.contains("hakunaymatata") ||
            hostLower.contains("bunkr") ||
            hostLower.contains("gofile")
        val ceiling = when {
            isStrictHost -> 3
            total >= 1024L * 1024L * 1024L -> 16
            total >= 256L * 1024L * 1024L -> 8
            else -> 4
        }.coerceAtMost(chunkCount).coerceAtLeast(1)
        val gate = com.primebox.app.pro.download.AdaptiveConcurrency(
            initial = if (isStrictHost) minOf(2, ceiling) else minOf(6, ceiling),
            ceiling = ceiling,
            floor = 1
        )
        val recentErrors = java.util.concurrent.atomic.AtomicInteger(0)
        val controller = com.primebox.app.pro.download.ThroughputController(gate)

        val startedAt = android.os.SystemClock.elapsedRealtime()
        onProgress(resumedBytes, total, (resumedBytes.toFloat() / total * 100f).coerceIn(0f, 100f), "Rocket mode • ${gate.current} connections")
        val completedBytes = AtomicLong(alreadyComplete)
        val transferredBytes = AtomicLong(0L)
        // Exact per-chunk byte tracker so retries or pause/resume cycles NEVER double-count.
        val chunkOnDisk = java.util.concurrent.atomic.AtomicLongArray(chunkCount)
        for (i in 0 until chunkCount) {
            val initBytes = if (chunkFiles[i].exists() && chunkFiles[i].length() == expectedSizes[i]) {
                expectedSizes[i]
            } else {
                File(chunkDir, "chunk-$i.tmp").takeIf { it.exists() }?.length()?.coerceIn(0L, expectedSizes[i]) ?: 0L
            }
            chunkOnDisk.set(i, initBytes)
        }
        fun currentDownloadedTotal(): Long {
            var sum = 0L
            for (i in 0 until chunkCount) sum += chunkOnDisk.get(i)
            return sum.coerceIn(0L, total)
        }
        val error = AtomicReference<String?>(null)
        val progressLock = Any()
        var lastUpdate = android.os.SystemClock.elapsedRealtime()
        var lastBytes = 0L

        coroutineScope {
            val channel = kotlinx.coroutines.channels.Channel<Int>(kotlinx.coroutines.channels.Channel.UNLIMITED)
            for (i in 0 until chunkCount) {
                if (!chunkFiles[i].exists() || chunkFiles[i].length() != expectedSizes[i]) channel.send(i)
            }
            channel.close()

            val jobs = List(ceiling) {
                launch(Dispatchers.IO) {
                    for (index in channel) {
                        if (!isActive || error.get() != null) break
                        gate.acquire()
                        try {
                        val start = index * chunkSize
                        val end = start + expectedSizes[index] - 1L
                        val chunkFile = chunkFiles[index]
                        val tempFile = File(chunkDir, "chunk-$index.tmp")
                        var success = false
                        var lastFailure: Exception? = null
                        var forceFullChunkHeaders = false

                        for (attempt in 1..4) {
                            if (!isActive || error.get() != null) break
                            try {
                                // Resume inside the chunk: whatever the temp file already holds is
                                // kept and only the remaining bytes are requested.
                                if (tempFile.exists() && tempFile.length() > expectedSizes[index]) {
                                    tempFile.delete()
                                }
                                val alreadyInTemp = if (tempFile.exists()) tempFile.length().coerceIn(0L, expectedSizes[index]) else 0L
                                if (alreadyInTemp >= expectedSizes[index]) {
                                    if (chunkFile.exists()) chunkFile.delete()
                                    if (!tempFile.renameTo(chunkFile)) throw IOException("Unable to commit downloaded chunk")
                                    completedBytes.addAndGet(expectedSizes[index])
                                    success = true
                                    break
                                }
                                val reqStart = start + alreadyInTemp
                                val requestBuilder = Request.Builder().url(effectiveUrlRef.get())
                                applyHeaders(requestBuilder, effectiveUrlRef.get(), item.headers, forceFullChunkHeaders)
                                requestBuilder.header("Accept-Encoding", "identity")
                                    .header("Range", "bytes=$reqStart-$end")
                                    .header("If-Range", validatorValue)
                                com.primebox.app.pro.download.HostCooldown.awaitIfCooling(effectiveUrlRef.get())
                                val response = com.primebox.app.pro.download.DownloadConnectionBudget
                                    .withConnection { client.newCall(requestBuilder.build()).execute() }
                                response.use { response ->
                                    if (response.code == 429 || response.code == 503) {
                                        // Respect the server's own back-off instruction via HostCooldown (no double-sleep).
                                        val rateCode = response.code
                                        recentErrors.incrementAndGet()
                                        gate.shrink()
                                        val waitMs = parseRetryAfterMs(response.header("Retry-After"))
                                            .takeIf { it > 0L }?.coerceAtMost(30_000L) ?: (2000L * attempt)
                                        com.primebox.app.pro.download.HostCooldown.apply(effectiveUrlRef.get(), waitMs)
                                        response.close()
                                        throw IOException("Rate limited by source (HTTP $rateCode)")
                                    }
                                    if (response.code == 401 || response.code == 403 || response.code == 410) {
                                        val authCode = response.code
                                        recentErrors.incrementAndGet()
                                        gate.shrink()
                                        DiagLog.event(
                                            LogArea.DOWNLOAD,
                                            LogLevel.W,
                                            "http $authCode for ${DiagLog.safeHost(effectiveUrlRef.get())} attempt=$attempt range=$reqStart-$end headers=${DiagLog.headerNames(item.headers)}"
                                        )
                                        if (authCode != 410) {
                                            // Pause all workers briefly when a host throws 403/401 mid-download
                                            // so parallel range bursts do not trigger prolonged bans.
                                            com.primebox.app.pro.download.HostCooldown.apply(effectiveUrlRef.get(), (1_500L * attempt).coerceAtMost(10_000L))
                                        }
                                        if (authCode != 410 && !forceFullChunkHeaders) {
                                            forceFullChunkHeaders = true
                                            DiagLog.event(
                                                LogArea.DOWNLOAD,
                                                LogLevel.W,
                                                "403/401 retry with full headers: code=$authCode host=${DiagLog.safeHost(effectiveUrlRef.get())}"
                                            )
                                            throw IOException("Retrying chunk with full headers (HTTP $authCode)")
                                        }
                                        val refreshed = tryRefreshToken(item, effectiveUrlRef.get())
                                        if (refreshed != null && refreshed != effectiveUrlRef.get()) {
                                            effectiveUrlRef.set(refreshed)
                                            DiagLog.event(
                                                LogArea.DOWNLOAD,
                                                LogLevel.I,
                                                "chunk token refresh -> ${DiagLog.safeHost(refreshed)}"
                                            )
                                            throw IOException("Retrying chunk with refreshed link (HTTP $authCode)")
                                        }
                                    }
                                    if (response.code != 206) throw IOException("Range request returned HTTP ${response.code}")
                                    val actualRange = response.header("Content-Range").orEmpty()
                                    val expectedRange = "bytes $reqStart-$end/$total"
                                    if (!actualRange.equals(expectedRange, ignoreCase = true)) {
                                        throw IOException("Server returned an invalid byte range")
                                    }
                                    val actualValidator = response.header(validatorName)
                                    if (actualValidator != null && actualValidator != validatorValue) {
                                        throw IOException("Source file changed during download")
                                    }
                                    val body = response.body ?: throw IOException("Empty range response")
                                    java.io.FileOutputStream(tempFile, alreadyInTemp > 0L).buffered(256 * 1024).use { output ->
                                        body.byteStream().use { input ->
                                            val buffer = ByteArray(512 * 1024)
                                            var read: Int
                                            var chunkBytes = alreadyInTemp
                                            while (input.read(buffer).also { read = it } != -1) {
                                                ensureActive()
                                                if (chunkBytes + read > expectedSizes[index]) {
                                                    throw IOException("Chunk exceeded expected size (${chunkBytes + read} > ${expectedSizes[index]})")
                                                }
                                                output.write(buffer, 0, read)
                                                chunkBytes += read
                                                chunkOnDisk.set(index, chunkBytes.coerceAtMost(expectedSizes[index]))
                                                transferredBytes.addAndGet(read.toLong())
                                                val now = android.os.SystemClock.elapsedRealtime()
                                                synchronized(progressLock) {
                                                    val elapsed = now - lastUpdate
                                                    if (elapsed >= 400L) {
                                                        val currentTransfer = transferredBytes.get()
                                                        val speed = if (elapsed > 0L) ((currentTransfer - lastBytes) * 1000L / elapsed) else 0L
                                                        val downloaded = currentDownloadedTotal()
                                                        onProgress(downloaded, total,
                                                            (downloaded.toFloat() / total * 100f).coerceIn(0f, 100f),
                                                            formatSpeed(speed))
                                                        lastUpdate = now
                                                        lastBytes = currentTransfer
                                                    }
                                                }
                                            }
                                            if (chunkBytes != expectedSizes[index]) {
                                                throw IOException("Incomplete range: expected ${expectedSizes[index]} bytes, received $chunkBytes")
                                            }
                                        }
                                    }
                                }
                                if (chunkFile.exists()) chunkFile.delete()
                                if (!tempFile.renameTo(chunkFile)) throw IOException("Unable to commit downloaded chunk")
                                chunkOnDisk.set(index, expectedSizes[index])
                                completedBytes.addAndGet(expectedSizes[index])
                                success = true
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                lastFailure = e
                                if (e.message?.contains("changed during download", true) == true ||
                                    e.message?.contains("invalid byte range", true) == true) {
                                    tempFile.delete()
                                    error.compareAndSet(null, e.message)
                                    break
                                }
                                // Keep the partial temp file: the next attempt resumes from its
                                // last byte instead of downloading the whole chunk again.
                                if (attempt < 4 && !com.primebox.app.pro.download.HostCooldown.isCooling(effectiveUrlRef.get())) delay(350L * attempt)
                            }
                            if (success) break
                        }
                        if (!success && error.get() == null) {
                            error.compareAndSet(null, "Download interrupted: ${lastFailure?.localizedMessage ?: "range request failed"}")
                        }
                        val downloaded = currentDownloadedTotal()
                        val now = android.os.SystemClock.elapsedRealtime()
                        synchronized(progressLock) {
                            val elapsed = now - lastUpdate
                            if (elapsed >= 250L || downloaded >= total) {
                                val currentTransfer = transferredBytes.get()
                                val speed = if (elapsed > 0L) ((currentTransfer - lastBytes) * 1000L / elapsed) else 0L
                                val eta = formatEta(total - downloaded, speed)
                                onProgress(downloaded.coerceAtMost(total), total,
                                    (downloaded.toFloat() / total * 100f).coerceIn(0f, 100f),
                                    if (eta != null) "${formatSpeed(speed)} • $eta left" else formatSpeed(speed))
                                lastUpdate = now
                                lastBytes = currentTransfer
                            }
                        }
                        } finally {
                            gate.release()
                        }
                    }
                }
            }
            val controllerJob = launch(Dispatchers.IO) {
                var prevBytes = transferredBytes.get()
                var prevAt = android.os.SystemClock.elapsedRealtime()
                while (isActive && error.get() == null) {
                    delay(2_000L)
                    val nowAt = android.os.SystemClock.elapsedRealtime()
                    val nowBytes = transferredBytes.get()
                    val elapsed = (nowAt - prevAt).coerceAtLeast(1L)
                    val rate = ((nowBytes - prevBytes) * 1000.0) / elapsed
                    prevBytes = nowBytes
                    prevAt = nowAt
                    val status = controller.onSample(rate, recentErrors.getAndSet(0))
                    val done = currentDownloadedTotal()
                    onProgress(done, total, (done.toFloat() / total * 100f).coerceIn(0f, 100f), status)
                }
            }
            jobs.joinAll()
            controllerJob.cancel()
            runCatching {
                val secs = ((android.os.SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(1L)) / 1000.0
                val mbps = (transferredBytes.get() / 1_048_576.0) / secs
                android.util.Log.i(
                    "DownloadBench",
                    "BENCH parallel title=${item.title} bytes=${transferredBytes.get()} " +
                        "seconds=${"%.1f".format(secs)} MBps=${"%.2f".format(mbps)} " +
                        "workers=${gate.current} ceiling=$ceiling total=$total"
                )
            }
        }

        val failure = error.get()
        if (failure != null) {
            onError(if (!isNetworkAvailable()) "Waiting for network" else failure)
            return@withContext true
        }
        if (completedBytes.get() != total || chunkFiles.any { !it.exists() }) {
            onError("Download interrupted: one or more chunks are incomplete")
            return@withContext true
        }

        val merged = File(dir, "$safeId.parallel.tmp")
        try {
            merged.outputStream().buffered(1024 * 1024).use { output ->
                chunkFiles.forEach { chunk ->
                    chunk.inputStream().buffered(256 * 1024).use { input ->
                        input.copyTo(output, 256 * 1024)
                    }
                }
            }
            if (merged.length() != total) throw IOException("Final file size verification failed")
            if (finalFile.exists() && !finalFile.delete()) throw IOException("Unable to replace existing output file")
            if (!merged.renameTo(finalFile)) throw IOException("Unable to finalize downloaded file")
        } catch (e: Exception) {
            merged.delete()
            onError("Unable to assemble downloaded file: ${e.localizedMessage ?: "storage error"}")
            return@withContext true
        }

        chunkDir.deleteRecursively()
        onProgress(total, total, 100f, "Completed")
        onCompleted(finalFile.absolutePath, total)
        true
    }

    private suspend fun isHlsStream(cleanUrl: String, headers: Map<String, String>): Boolean = withContext(Dispatchers.IO) {
        val lower = cleanUrl.lowercase()
        val pathOnly = lower.substringBefore('?')
        if (pathOnly.endsWith(".m3u8") ||
            lower.contains(".m3u8") ||
            (lower.contains("workers.dev") && lower.contains("payload="))
        ) {
            return@withContext true
        }

        // Fast probe via range GET to detect #EXTM3U
        try {
            val req = Request.Builder().url(cleanUrl)
            applyHeaders(req, cleanUrl, headers)
            req.header("Range", "bytes=0-511")
            client.newCall(req.build()).execute().use { resp ->
                val contentType = resp.header("Content-Type")?.lowercase() ?: ""
                if (contentType.contains("mpegurl") || contentType.contains("application/x-mpegurl")) {
                    return@withContext true
                }
                val peek = resp.peekBody(512).string()
                if (peek.contains("#EXTM3U")) {
                    return@withContext true
                }
            }
        } catch (_: Exception) {}
        false
    }

    private suspend fun downloadHlsStream(
        item: DownloadItem,
        cleanUrl: String,
        onProgress: (bytesDownloaded: Long, totalBytes: Long, percent: Float, speed: String) -> Unit,
        onCompleted: (finalFilePath: String, totalBytes: Long) -> Unit,
        onError: (errorMessage: String) -> Unit
    ) = withContext(Dispatchers.IO) {
        val dir = getDownloadDirectory()
        if (!isDirectoryWritable(dir)) {
            onError("Download folder is not writable")
            return@withContext
        }
        val safeId = sanitizeFileId(item.id)

        // Initial progress notification — seeded from what is already on disk so a resume
        // never flashes back to 0.
        val initialTotal = if (item.totalBytes > 0L) item.totalBytes else 0L
        val alreadyOnDisk = existingBytesOnDisk(item)
        val initialPct = if (initialTotal > 0L) {
            (alreadyOnDisk.toFloat() / initialTotal * 100f).coerceIn(0f, 100f)
        } else 0f
        onProgress(alreadyOnDisk, initialTotal, initialPct, if (alreadyOnDisk > 0L) "Resuming..." else "Connecting...")

        // 1. Fetch playlist with transient retry & token refresh support
        val primaryPlaylistFetch = fetchTextWithRetry(item, cleanUrl)
        if (primaryPlaylistFetch == null) {
            onError(if (!isNetworkAvailable()) "Waiting for network" else "Download interrupted: connection lost")
            return@withContext
        }
        val (resolvedPlaylistUrl, playlistText) = primaryPlaylistFetch

        if (playlistText.startsWith("HTTP_ERR:")) {
            val parts = playlistText.removePrefix("HTTP_ERR:").split(":", limit = 2)
            val code = parts.getOrNull(0)?.toIntOrNull() ?: 0
            onError(
                when (code) {
                    401 -> "Stream unauthorized (HTTP 401)"
                    402 -> "Payment required or traffic limit reached (HTTP 402)"
                    403 -> "Stream access forbidden or signature expired (HTTP 403)"
                    404 -> "Video stream not found (HTTP 404)"
                    410 -> "Video stream expired or gone (HTTP 410)"
                    429 -> "Rate limited by server, try again shortly (HTTP 429)"
                    503 -> "Server temporarily unavailable (HTTP 503)"
                    else -> "HTTP Error $code fetching HLS stream"
                }
            )
            return@withContext
        }

        if (playlistText.isBlank() || !playlistText.contains("#EXTM3U")) {
            onError("Invalid HLS playlist response")
            return@withContext
        }

        val baseUri = try { URI(resolvedPlaylistUrl) } catch (_: Exception) { null }

        // 2. If master playlist, resolve sub-playlist based on requested quality
        val (mediaPlaylistUrl, subPlaylistText) = if (playlistText.contains("#EXT-X-STREAM-INF")) {
            val lines = playlistText.lines()
            var selectedSubUrl: String? = null
            var bestBandwidth = -1L
            val target1080 = item.qualityLabel.contains("1080", ignoreCase = true)
            val target720 = item.qualityLabel.contains("720", ignoreCase = true)
            val target480 = item.qualityLabel.contains("480", ignoreCase = true)

            for (i in lines.indices) {
                val line = lines[i].trim()
                if (line.startsWith("#EXT-X-STREAM-INF:")) {
                    val bw = Regex("""BANDWIDTH=(\d+)""").find(line)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                    val res = Regex("""RESOLUTION=(\d+x\d+)""").find(line)?.groupValues?.get(1) ?: ""
                    val is1080 = res.contains("1080") || res.contains("800")
                    val is720 = res.contains("720") || res.contains("534")

                    var subLineUrl: String? = null
                    for (j in (i + 1) until lines.size) {
                        val subLine = lines[j].trim()
                        if (subLine.isNotBlank() && !subLine.startsWith("#")) {
                            subLineUrl = try { baseUri?.resolve(subLine)?.toString() ?: subLine } catch (_: Exception) { subLine }
                            break
                        }
                    }

                    if (subLineUrl != null) {
                        if ((target1080 && is1080) || (target720 && is720) || selectedSubUrl == null || (bw > bestBandwidth && !target480)) {
                            selectedSubUrl = subLineUrl
                            bestBandwidth = bw
                            if ((target1080 && is1080) || (target720 && is720)) break
                        }
                    }
                }
            }
            val targetSubUrl = selectedSubUrl ?: resolvedPlaylistUrl
            val subPlaylistFetch = fetchTextWithRetry(item, targetSubUrl)
            if (subPlaylistFetch == null) {
                onError(if (!isNetworkAvailable()) "Waiting for network" else "Download interrupted: connection lost")
                return@withContext
            }
            val (subResolved, text) = subPlaylistFetch
            if (text.startsWith("HTTP_ERR:")) {
                val code = text.removePrefix("HTTP_ERR:").substringBefore(':').toIntOrNull() ?: 0
                onError("HTTP Error $code fetching media segments")
                return@withContext
            }
            subResolved to text
        } else {
            resolvedPlaylistUrl to playlistText
        }

        val itemDir = File(dir, safeId)
        if (!itemDir.exists() && safeId != item.id) {
            val legacyDir = File(dir, item.id)
            if (legacyDir.exists()) {
                try { legacyDir.renameTo(itemDir) } catch (_: Exception) {}
            }
        }
        if (!itemDir.exists() && !itemDir.mkdirs()) {
            onError("Unable to create download folder")
            return@withContext
        }

        val isFmp4 = subPlaylistText.contains("#EXT-X-MAP:") || subPlaylistText.contains(".m4s") || subPlaylistText.contains(".mp4")
        val segExt = if (isFmp4) "m4s" else "ts"

        // 3. Build offline playlist and extract media assets
        val subUri = try { URI(mediaPlaylistUrl) } catch (_: Exception) { null }
        val outPlaylist = StringBuilder()
        val segmentEntries = mutableListOf<Pair<String, String>>()
        var initMapUrl: String? = null
        val keyEntries = mutableListOf<Pair<String, String>>()
        val uriAttr = Regex("""URI=[\"']([^\"']+)[\"']""")

        var segCounter = 0
        var keyCounter = 0
        var mapCounter = 0

        for (line in subPlaylistText.lines()) {
            val trimmed = line.trim()
            when {
                trimmed.startsWith("#EXT-X-KEY") && !trimmed.contains("METHOD=NONE") -> {
                    val match = uriAttr.find(trimmed)
                    if (match != null) {
                        val rawKeyUri = match.groupValues[1]
                        val resolvedKeyUrl = try { subUri?.resolve(rawKeyUri)?.toString() ?: rawKeyUri } catch (_: Exception) { rawKeyUri }
                        val localKeyName = "key_$keyCounter.bin"
                        keyCounter++
                        keyEntries.add(resolvedKeyUrl to localKeyName)
                        outPlaylist.appendLine(trimmed.replace(rawKeyUri, localKeyName))
                    } else {
                        outPlaylist.appendLine(trimmed)
                    }
                }
                trimmed.startsWith("#EXT-X-MAP:") -> {
                    val match = uriAttr.find(trimmed)
                    if (match != null) {
                        val rawMapUri = match.groupValues[1]
                        val resolvedMapUrl = try { subUri?.resolve(rawMapUri)?.toString() ?: rawMapUri } catch (_: Exception) { rawMapUri }
                        initMapUrl = resolvedMapUrl
                        val localMapName = "init_${mapCounter++}.mp4"
                        outPlaylist.appendLine(trimmed.replace(rawMapUri, localMapName))
                    } else {
                        outPlaylist.appendLine(trimmed)
                    }
                }
                trimmed.startsWith("#EXT-X-PLAYLIST-TYPE") || trimmed.startsWith("#EXT-X-ENDLIST") -> {
                    // Handled at finalize
                }
                trimmed.isBlank() -> {
                    // skip blank lines
                }
                trimmed.startsWith("#") -> {
                    outPlaylist.appendLine(trimmed)
                }
                else -> {
                    val resolvedSegUrl = try { subUri?.resolve(trimmed)?.toString() ?: trimmed } catch (_: Exception) { trimmed }
                    val localSegName = "seg_%05d.$segExt".format(segCounter++)
                    segmentEntries.add(resolvedSegUrl to localSegName)
                    outPlaylist.appendLine(localSegName)
                }
            }
        }

        val playlistKind = if (playlistText.contains("#EXT-X-STREAM-INF")) "master" else "media"
        DiagLog.event(
            LogArea.DOWNLOAD,
            LogLevel.I,
            "hls playlist: $playlistKind segments=${segmentEntries.size} host=${DiagLog.safeHost(mediaPlaylistUrl)}"
        )
        if (segmentEntries.isEmpty()) {
            onError("No video segments found in HLS stream")
            return@withContext
        }

        // Download init map if present
        initMapUrl?.let { mapUrl ->
            val initFile = File(itemDir, "init_0.mp4")
            if (!initFile.exists() || initFile.length() == 0L) {
                try {
                    val initReq = Request.Builder().url(mapUrl)
                    applyHeaders(initReq, mapUrl, item.headers)
                    client.newCall(initReq.build()).execute().use { initResp ->
                        if (initResp.isSuccessful) {
                            initResp.body?.bytes()?.let { initFile.writeBytes(it) }
                        }
                    }
                } catch (_: Exception) {}
            }
        }

        // Download keys if present
        for ((keyUrl, keyName) in keyEntries) {
            val keyFile = File(itemDir, keyName)
            if (!keyFile.exists() || keyFile.length() == 0L) {
                try {
                    val keyReq = Request.Builder().url(keyUrl)
                    applyHeaders(keyReq, keyUrl, item.headers)
                    client.newCall(keyReq.build()).execute().use { keyResp ->
                        if (keyResp.isSuccessful) {
                            keyResp.body?.bytes()?.let { keyFile.writeBytes(it) }
                        }
                    }
                } catch (_: Exception) {}
            }
        }

        val totalSegments = segmentEntries.size
        var totalBytesDownloaded = 0L

        // Pre-count already downloaded segments for resume
        for ((_, segName) in segmentEntries) {
            val segFile = File(itemDir, segName)
            if (segFile.exists()) {
                totalBytesDownloaded += segFile.length()
            }
        }

        val completedCount = java.util.concurrent.atomic.AtomicInteger(0)
        val downloadedBytesAtomic = java.util.concurrent.atomic.AtomicLong(totalBytesDownloaded)
        val bytesSinceUpdateAtomic = java.util.concurrent.atomic.AtomicLong(0L)
        val progressLock = Any()
        var lastProgressMs = System.currentTimeMillis()
        val errorSignal = java.util.concurrent.atomic.AtomicReference<String?>(null)

        // Larger VOD playlists can use more parallel segment requests; small playlists
        // stay conservative to avoid overwhelming the origin.
        val hlsWorkers = minOf(12, maxOf(3, segmentEntries.size / 8)).coerceAtMost(segmentEntries.size.coerceAtLeast(1))
        val semaphore = kotlinx.coroutines.sync.Semaphore(hlsWorkers)

        coroutineScope {
            val jobs = segmentEntries.mapIndexed { idx, (rawSegUrl, localSegName) ->
                launch(Dispatchers.IO) {
                    if (!isActive || errorSignal.get() != null) return@launch

                    val segFile = File(itemDir, localSegName)
                    if (segFile.exists() && segFile.length() > 0L) {
                        completedCount.incrementAndGet()
                        return@launch
                    }

                    semaphore.withPermit {
                        if (!isActive || errorSignal.get() != null) return@withPermit

                        val segUrl = sanitizeUrl(rawSegUrl)
                        var attempts = 0
                        var success = false
                        var forceFullSegHeaders = false

                        while (attempts < 3 && !success && isActive && errorSignal.get() == null) {
                            attempts++
                            try {
                                val segReq = Request.Builder().url(segUrl)
                                applyHeaders(segReq, segUrl, item.headers, forceFullSegHeaders)

                                client.newCall(segReq.build()).execute().use { segResp ->
                                    if (segResp.isSuccessful) {
                                        val body = segResp.body ?: throw java.io.IOException("Empty segment body")
                                        val partSeg = File(itemDir, "$localSegName.part")
                                        partSeg.outputStream().use { fos ->
                                            body.byteStream().copyTo(fos)
                                        }
                                        if (partSeg.length() > 0L) {
                                            partSeg.renameTo(segFile)
                                            val downloadedSize = segFile.length()
                                            downloadedBytesAtomic.addAndGet(downloadedSize)
                                            bytesSinceUpdateAtomic.addAndGet(downloadedSize)
                                            success = true
                                        } else {
                                            partSeg.delete()
                                            throw java.io.IOException("Empty segment file")
                                        }
                                    } else {
                                        val segCode = segResp.code
                                        if ((segCode == 401 || segCode == 403) && !forceFullSegHeaders) {
                                            forceFullSegHeaders = true
                                            DiagLog.event(
                                                LogArea.DOWNLOAD,
                                                LogLevel.W,
                                                "403/401 retry with full headers: code=$segCode host=${DiagLog.safeHost(segUrl)}"
                                            )
                                        } else if (segCode == 429 || segCode == 503) {
                                            val waitMs = parseRetryAfterMs(segResp.header("Retry-After"))
                                                .takeIf { it > 0L }?.coerceAtMost(30_000L) ?: (1500L * attempts)
                                            com.primebox.app.pro.download.HostCooldown.apply(segUrl, waitMs)
                                            segResp.close()
                                            delay(waitMs)
                                        }
                                        throw java.io.IOException("HTTP $segCode fetching segment $idx from ${DiagLog.safeHost(segUrl)}")
                                    }
                                }
                            } catch (e: Exception) {
                                val storageErr = classifyStorageException(e)
                                if (storageErr != null) {
                                    errorSignal.compareAndSet(null, storageErr)
                                    return@withPermit
                                }
                                if (attempts >= 3) {
                                    val msg = if (!isNetworkAvailable()) {
                                        "Waiting for network"
                                    } else {
                                        "Failed to download segment ${idx + 1}/$totalSegments: ${e.localizedMessage ?: "connection interrupted"}"
                                    }
                                    errorSignal.compareAndSet(null, msg)
                                    return@withPermit
                                }
                                delay(400L * attempts)
                            }
                        }

                        val done = completedCount.incrementAndGet()
                        val now = System.currentTimeMillis()
                        synchronized(progressLock) {
                            val elapsed = now - lastProgressMs
                            if (elapsed >= 300L || done == totalSegments) {
                                val bytesSince = bytesSinceUpdateAtomic.getAndSet(0L)
                                val speedBytesPerSec = if (elapsed > 0) (bytesSince * 1000L) / elapsed else 0L
                                val speedStr = formatSpeed(speedBytesPerSec)
                                val currentTotal = downloadedBytesAtomic.get()
                                // Byte-based progress: unequal segment sizes made the old
                                // segment count read wrong, so the total is the average
                                // segment size scaled up, and the percent comes from bytes.
                                val estimatedTotal = when {
                                    done > 0 && currentTotal > 0L -> (currentTotal / done) * totalSegments
                                    item.totalBytes > 0L -> item.totalBytes
                                    else -> currentTotal
                                }.coerceAtLeast(currentTotal)
                                val percent = if (estimatedTotal > 0L) {
                                    ((currentTotal.toFloat() / estimatedTotal) * 100f).coerceIn(0f, 100f)
                                } else 0f

                                onProgress(currentTotal, estimatedTotal, percent, speedStr)
                                lastProgressMs = now
                            }
                        }
                    }
                }
            }
            jobs.joinAll()
        }

        val finalError = errorSignal.get()
        if (finalError != null) {
            onError(finalError)
            return@withContext
        }
        totalBytesDownloaded = downloadedBytesAtomic.get()

        // Finalize index.m3u8 playlist as seekable VOD
        val finalPlaylistContent = normalizeDownloadedHlsPlaylistToVod(outPlaylist.toString())

        val playlistFile = File(itemDir, "index.m3u8")
        val tmpPlaylist = File(itemDir, "index.m3u8.tmp")
        tmpPlaylist.writeText(finalPlaylistContent)
        tmpPlaylist.renameTo(playlistFile)

        onCompleted(playlistFile.absolutePath, totalBytesDownloaded)
    }

    private fun applyHeaders(
        builder: Request.Builder,
        url: String,
        itemHeaders: Map<String, String>,
        forceAll: Boolean = false
    ) {
        val lower = url.lowercase()
        val isPreSignedCloud = lower.contains("r2.cloudflarestorage.com") ||
                lower.contains(".r2.dev") ||
                lower.contains("googleusercontent.com") ||
                lower.contains("storage.googleapis.com") ||
                lower.contains(".amazonaws.com")
        val stripAuth = com.primebox.app.pro.core.network.PlayerPlaybackNetworking.shouldStripAuthorization(url)

        // Ensure default User-Agent
        builder.header("User-Agent", itemHeaders["User-Agent"] ?: "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")

        if (!forceAll && (isPreSignedCloud || stripAuth)) {
            // Cloudflare R2, AWS S3, and GCS pre-signed URLs break with HTTP 403/400 when unsolicited Referer, Origin, or Authorization headers are attached
            itemHeaders.forEach { (k, v) ->
                val isExcluded = k.equals("Referer", ignoreCase = true) ||
                        k.equals("Origin", ignoreCase = true) ||
                        (stripAuth && k.equals("Authorization", ignoreCase = true))
                if (!isExcluded) {
                    builder.header(k, v)
                }
            }
            return
        }

        if (forceAll) {
            builder.tag(
                com.primebox.app.pro.core.network.PlayerPlaybackNetworking.BypassHeaderStripTag::class.java,
                com.primebox.app.pro.core.network.PlayerPlaybackNetworking.BypassHeaderStripTag
            )
        }

        // Apply all headers passed from the plugin/stream source
        itemHeaders.forEach { (k, v) -> builder.header(k, v) }

        // Many provider CDNs answer 401/403 when the Referer is missing, so fall back to the
        // stream's own origin when the plugin did not send one.
        if (!isPreSignedCloud && !stripAuth) {
            val hasReferer = itemHeaders.keys.any { it.equals("Referer", ignoreCase = true) }
            if (!hasReferer) {
                val origin = originOf(url)
                if (origin != null) builder.header("Referer", origin)
            }
        }
    }

    private fun originOf(url: String): String? {
        return try {
            val u = java.net.URI(url)
            val scheme = u.scheme ?: return null
            val host = u.host ?: return null
            "$scheme://$host/"
        } catch (_: Throwable) {
            null
        }
    }

    private suspend fun tryRefreshToken(item: DownloadItem, staleUrl: String): String? {
        val scraperId = item.scraperId ?: item.provider ?: return null
        return try {
            val refreshable = com.primebox.app.pro.core.streams.RefreshableSource(
                scraperId = scraperId,
                mediaType = item.mediaType ?: if (item.isTvSeries) "tv" else "movie",
                videoId = item.mediaId,
                season = item.seasonNumber,
                episode = item.episodeNumber,
                quality = item.qualityLabel,
                host = DiagLog.safeHost(staleUrl).takeIf { it != "none" && it != "unknown" },
                initialUrl = staleUrl,
                initialHeaders = item.headers,
                title = item.title
            )
            val newUrl = refreshable.refreshOnExpiredToken(staleUrl)
            if (newUrl != null && newUrl != staleUrl) {
                DownloadRepository.getInstance(context).updateDownloadUrl(item.id, newUrl, refreshable.currentHeaders)
                newUrl
            } else {
                null
            }
        } catch (e: Exception) {
            DiagLog.event(
                LogArea.DOWNLOAD,
                LogLevel.W,
                "token refresh failed: host=${DiagLog.safeHost(staleUrl)} msg=${e.message ?: e.javaClass.simpleName}"
            )
            null
        }
    }

    private suspend fun downloadTorrentViaP2p(
        item: DownloadItem,
        cleanUrl: String,
        onProgress: (bytesDownloaded: Long, totalBytes: Long, percent: Float, speed: String) -> Unit,
        onCompleted: (finalFilePath: String, totalBytes: Long) -> Unit,
        onError: (errorMessage: String) -> Unit
    ) = withContext(Dispatchers.IO) {
        val p2pRequest = com.primebox.app.pro.core.p2p.extractP2pStreamRequest(
            rawUrl = cleanUrl,
            defaultFileIdx = null,
            defaultSeason = item.seasonNumber,
            defaultEpisode = item.episodeNumber,
            trackers = item.trackers
        ) ?: run {
            onError("Invalid torrent magnet or info hash")
            return@withContext
        }

        com.primebox.app.pro.core.p2p.P2pStreamingEngine.initialize(context)

        val dir = getDownloadDirectory()
        if (!isDirectoryWritable(dir)) {
            onError("Download folder is not writable")
            return@withContext
        }
        val safeId = sanitizeFileId(item.id)
        val safeFilename = sanitizeFilename(item.title)
        val ext = inferExtension(p2pRequest.filename ?: item.title)
        val finalFile = File(dir, "$safeFilename-$safeId.$ext")

        onProgress(0L, 0L, 0f, "Queued...")

        p2pDownloadSemaphore.withPermit {
            try {
                onProgress(0L, 0L, 0f, "Connecting peers...")
                val downloadedFile = com.primebox.app.pro.core.p2p.P2pStreamingEngine.downloadFileDirect(
                    request = p2pRequest,
                    destinationFile = finalFile,
                    onProgress = onProgress,
                    isCancelled = { !coroutineContext.isActive }
                )
                if (downloadedFile.exists() && downloadedFile.length() > 0L) {
                    onCompleted(downloadedFile.absolutePath, downloadedFile.length())
                } else {
                    onError("P2P download incomplete or empty")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val storageErr = classifyStorageException(e)
                when {
                    storageErr != null -> onError(storageErr)
                    !isNetworkAvailable() -> onError("Waiting for network")
                    else -> onError("P2P download interrupted: ${e.message}")
                }
            }
        }
    }

    fun pauseDownload(id: String) {
        activeJobs[id]?.cancel()
        activeJobs.remove(id)
    }

    fun removeDownload(id: String, streamUrl: String? = null) {
        activeJobs[id]?.cancel()
        activeJobs.remove(id)

        try {
            val dir = getDownloadDirectory()
            val safeId = sanitizeFileId(id)
            val files = dir.listFiles() ?: return
            for (file in files) {
                if (file.name.contains(id) || file.name.contains(safeId)) {
                    if (file.isDirectory) file.deleteRecursively() else file.delete()
                }
            }

            // Clean up corresponding P2P workdir if stream was a torrent
            val p2pRequest = streamUrl?.let { com.primebox.app.pro.core.p2p.extractP2pStreamRequest(it) }
            val canonicalHash = p2pRequest?.infoHash?.let { com.primebox.app.pro.core.p2p.canonicalP2pInfoHash(it) }
            if (canonicalHash != null) {
                val workDir = File(dir, ".p2p_work_$canonicalHash")
                if (workDir.exists()) {
                    workDir.deleteRecursively()
                }
            }
        } catch (e: Exception) {
            // Ignore file deletion errors
        }
    }

    fun cleanupOrphanedP2pWorkDirs(activeCanonicalHashes: Set<String>, targetDir: File? = null): Int {
        var deletedCount = 0
        try {
            val dir = targetDir ?: getDownloadDirectory()
            val files = dir.listFiles() ?: return 0
            for (file in files) {
                if (file.isDirectory && file.name.startsWith(".p2p_work_")) {
                    val hash = file.name.removePrefix(".p2p_work_")
                    if (hash !in activeCanonicalHashes) {
                        if (file.deleteRecursively()) {
                            deletedCount++
                        }
                    }
                }
            }
        } catch (_: Exception) {}
        return deletedCount
    }

    fun isDownloading(id: String): Boolean {
        return activeJobs[id]?.isActive == true
    }

    private fun sanitizeUrl(url: String): String {
        if (!url.contains(" ") && !url.contains("[") && !url.contains("]") && !url.contains("|") && !url.contains("^") && !url.contains("`") && !url.contains("{") && !url.contains("}")) {
            return url
        }
        return try {
            val schemeEnd = url.indexOf("://")
            if (schemeEnd != -1) {
                val scheme = url.substring(0, schemeEnd + 3)
                val rest = url.substring(schemeEnd + 3)
                val slashIdx = rest.indexOf('/')
                if (slashIdx != -1) {
                    val host = rest.substring(0, slashIdx)
                    val pathAndQuery = rest.substring(slashIdx)
                    val cleanPathAndQuery = pathAndQuery
                        .replace(" ", "%20")
                        .replace("[", "%5B")
                        .replace("]", "%5D")
                        .replace("{", "%7B")
                        .replace("}", "%7D")
                        .replace("|", "%7C")
                        .replace("^", "%5E")
                        .replace("`", "%60")
                    scheme + host + cleanPathAndQuery
                } else {
                    url.replace(" ", "%20")
                }
            } else {
                url.replace(" ", "%20")
            }
        } catch (_: Exception) {
            url.replace(" ", "%20")
        }
    }

    private fun inferExtension(url: String): String {
        val lower = url.lowercase()
        return when {
            lower.contains(".mkv") -> "mkv"
            lower.contains(".mp4") -> "mp4"
            lower.contains(".webm") -> "webm"
            lower.contains(".ts") -> "ts"
            else -> "mkv"
        }
    }

    private fun sanitizeFilename(name: String): String {
        return name.replace(Regex("[^a-zA-Z0-9.-]"), "_").take(40)
    }

    private suspend fun fetchTextWithRetry(
        item: DownloadItem,
        initialUrl: String,
        maxRetries: Int = 3
    ): Pair<String, String>? {
        var currentUrl = initialUrl
        var attempts = 0
        var forceFullHeaders = false
        var lastHttpError: Pair<Int, String>? = null
        while (attempts < maxRetries && currentCoroutineContext().isActive) {
            attempts++
            var retryWithRefresh = false
            try {
                val req = Request.Builder().url(currentUrl)
                applyHeaders(req, currentUrl, item.headers, forceFullHeaders)
                client.newCall(req.build()).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string() ?: ""
                        return currentUrl to body
                    }
                    val code = resp.code
                    lastHttpError = code to resp.message.trim()
                    if ((code == 429 || code == 503) && attempts < maxRetries) {
                        val waitMs = parseRetryAfterMs(resp.header("Retry-After"))
                            .takeIf { it > 0L }?.coerceAtMost(30_000L) ?: (1500L * attempts)
                        com.primebox.app.pro.download.HostCooldown.apply(currentUrl, waitMs)
                        retryWithRefresh = true
                        DiagLog.event(
                            LogArea.DOWNLOAD,
                            LogLevel.W,
                            "rate-limit retry: code=$code waitMs=$waitMs attempt=$attempts host=${DiagLog.safeHost(currentUrl)}"
                        )
                        return@use
                    }
                    DiagLog.event(
                        LogArea.DOWNLOAD,
                        LogLevel.W,
                        "http $code for ${DiagLog.safeHost(currentUrl)} attempt=$attempts range=playlist headers=${DiagLog.headerNames(item.headers)}"
                    )
                    if ((code == 401 || code == 403) && !forceFullHeaders) {
                        DiagLog.event(
                            LogArea.DOWNLOAD,
                            LogLevel.W,
                            "403/401 retry with full headers: code=$code host=${DiagLog.safeHost(currentUrl)}"
                        )
                        forceFullHeaders = true
                        return@use
                    }
                    if ((code == 401 || code == 403 || code == 410) && attempts < maxRetries) {
                        val refreshed = tryRefreshToken(item, currentUrl)
                        if (refreshed != null) {
                            DiagLog.event(
                                LogArea.DOWNLOAD,
                                LogLevel.I,
                                "token refresh -> ${DiagLog.safeHost(refreshed)}"
                            )
                            currentUrl = refreshed
                            retryWithRefresh = true
                        }
                    }
                    if (!retryWithRefresh && code in listOf(401, 402, 403, 404, 410)) {
                        return currentUrl to "HTTP_ERR:$code:${resp.message.trim()}"
                    }
                }
            } catch (_: Exception) {
                if (!isNetworkAvailable()) {
                    return null
                }
            }
            if (attempts < maxRetries) {
                delay(if (retryWithRefresh) 400L * attempts else 600L * attempts)
            }
        }
        return lastHttpError?.let { (code, msg) -> currentUrl to "HTTP_ERR:$code:$msg" }
    }

    private fun parseContentRangeTotal(headerValue: String?): Long {
        if (headerValue.isNullOrBlank()) return 0L
        val totalPart = Regex("""/\s*(\d+)""").find(headerValue)?.groupValues?.get(1)
        return totalPart?.toLongOrNull() ?: 0L
    }

    private fun classifyStorageException(error: Throwable): String? {
        if (error is SecurityException) {
            return "Storage permission denied: ${error.localizedMessage ?: "cannot write file"}"
        }
        if (error is FileNotFoundException || error is IOException) {
            val msg = error.message?.lowercase().orEmpty()
            return when {
                msg.contains("enospc") || msg.contains("no space left") ->
                    "Insufficient storage space on device"
                msg.contains("eacces") || msg.contains("eperm") || msg.contains("permission denied") || msg.contains("operation not permitted") || msg.contains("erofs") || msg.contains("read-only") ->
                    "Storage write denied (${error.localizedMessage ?: "unwritable folder"})"
                else -> null
            }
        }
        return null
    }

    private fun relocateOrRenamePartFile(partFile: File, finalFile: File): File {
        if (partFile.renameTo(finalFile)) {
            return finalFile
        }
        return try {
            partFile.copyTo(finalFile, overwrite = true)
            partFile.delete()
            finalFile
        } catch (_: Exception) {
            partFile
        }
    }

    private fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "0 KB/s"
        val mb = bytesPerSec / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format("%.1f MB/s", mb)
        } else {
            val kb = bytesPerSec / 1024.0
            String.format("%.0f KB/s", kb)
        }
    }
}
