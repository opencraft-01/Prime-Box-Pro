package com.primebox.app.pro.ui.details.downloads

import com.primebox.app.pro.core.streams.StreamItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Resolves missing file sizes for direct HTTP/HTTPS streams using a lightweight
 * HEAD request (with Range: bytes=0-0 fallback), cached in memory per URL.
 * Adaptive playlists (HLS .m3u8 / DASH .mpd) and magnets have no single fixed Content-Length.
 */
object StreamSizeProbe {

    private val cache = ConcurrentHashMap<String, String>()
    private val failed = ConcurrentHashMap.newKeySet<String>()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun cachedSize(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return cache[url]
    }

    fun canProbe(stream: StreamItem): Boolean {
        if (!stream.size.isNullOrBlank()) return false
        if (stream.isTorrentStream) return false
        val url = stream.playableDirectUrl ?: stream.url ?: return false
        if (!url.startsWith(com.primebox.app.pro.core.security.ObfStr.d("MygpLmVPTg=="), ignoreCase = true) && !url.startsWith(com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQ="), ignoreCase = true)) {
            return false
        }
        val lower = url.substringBefore('?').lowercase(Locale.US)
        if (lower.endsWith(".m3u8") || lower.endsWith(".mpd")) return false
        return !failed.contains(url)
    }

    suspend fun probeSize(stream: StreamItem): String? {
        val url = stream.playableDirectUrl ?: stream.url ?: return null
        cache[url]?.let { return it }
        if (!canProbe(stream)) return null

        return withContext(Dispatchers.IO) {
            try {
                var bytes = executeHeadContentLength(url, stream.headers)
                if (bytes <= 0L) {
                    bytes = executeRangeTotalLength(url, stream.headers)
                }
                val formatted = formatBytes(bytes)
                if (formatted != null) {
                    cache[url] = formatted
                    formatted
                } else {
                    failed.add(url)
                    null
                }
            } catch (_: Throwable) {
                failed.add(url)
                null
            }
        }
    }

    private fun executeHeadContentLength(url: String, headers: Map<String, String>?): Long {
        val builder = Request.Builder().url(url).head()
        headers?.forEach { (k, v) -> if (k.isNotBlank() && v.isNotBlank()) builder.header(k, v) }
        client.newCall(builder.build()).execute().use { resp ->
            if (!resp.isSuccessful) return -1L
            val contentType = resp.header("Content-Type")?.lowercase(Locale.US).orEmpty()
            if (contentType.contains("mpegurl") || contentType.contains("dash+xml") || contentType.contains("text/html")) {
                return -1L
            }
            return resp.header("Content-Length")?.toLongOrNull() ?: -1L
        }
    }

    private fun executeRangeTotalLength(url: String, headers: Map<String, String>?): Long {
        val builder = Request.Builder().url(url).get().header("Range", "bytes=0-0")
        headers?.forEach { (k, v) -> if (k.isNotBlank() && v.isNotBlank()) builder.header(k, v) }
        client.newCall(builder.build()).execute().use { resp ->
            val range = resp.header("Content-Range") ?: return -1L
            val total = range.substringAfter('/', "").trim().toLongOrNull()
            return total ?: -1L
        }
    }

    private fun formatBytes(bytes: Long): String? {
        if (bytes < 1024L * 1024L) return null
        return when {
            bytes >= 1_073_741_824L -> String.format(Locale.US, "%.2f GB", bytes / 1_073_741_824.0)
            else -> String.format(Locale.US, "%.2f MB", bytes / 1_048_576.0)
        }
    }
}
