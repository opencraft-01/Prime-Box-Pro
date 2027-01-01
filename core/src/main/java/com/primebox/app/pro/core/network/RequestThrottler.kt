package com.primebox.app.pro.core.network

import com.primebox.app.pro.core.logging.DiagLog
import com.primebox.app.pro.core.logging.LogArea
import com.primebox.app.pro.core.logging.LogLevel
import okhttp3.Response
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Semaphore
import java.util.concurrent.ThreadLocalRandom
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Shared per-host adaptive rate-limit shield for Playback, Downloads, JS plugins, and Add-ons.
 *
 * Prevents burst HTTP 429 / 503 bans by combining:
 * 1. Per-host concurrency cap (prevents thunder-herding a single CDN/API).
 * 2. Per-host `Retry-After` parsing (seconds or HTTP-date).
 * 3. Exponential backoff with jitter on repeated 429/503 responses (capped at 30s).
 * 4. Adaptive inter-request pacing for hosts that recently rate-limited.
 *
 * Logs only hostnames (never URLs, tokens, or auth headers) to [DiagLog].
 */
object RequestThrottler {

    private const val MAX_CONCURRENT_PER_HOST = 4
    private const val BASE_BACKOFF_MS = 1_500L
    private const val MAX_BACKOFF_MS = 30_000L
    private const val MAX_JITTER_MS = 650L
    private const val HOT_HOST_PACING_MS = 350L
    private const val HOT_HOST_WINDOW_MS = 45_000L

    private class HostState {
        val semaphore = Semaphore(MAX_CONCURRENT_PER_HOST, true)
        val cooldownUntilMs = AtomicLong(0L)
        val lastRequestAtMs = AtomicLong(0L)
        val lastRateLimitAtMs = AtomicLong(0L)
        val consecutiveLimits = AtomicInteger(0)
    }

    private val hosts = ConcurrentHashMap<String, HostState>()

    private fun stateFor(host: String): HostState {
        val key = host.lowercase(Locale.US)
        return hosts.getOrPut(key) { HostState() }
    }

    /** Acquires a per-host slot and sleeps briefly if the host is cooling down or recently limited. */
    fun acquire(host: String) {
        if (host.isBlank() || PlayerPlaybackNetworking.isLoopbackHost(host)) return
        val state = stateFor(host)
        state.semaphore.acquire()
        try {
            val now = System.currentTimeMillis()
            val cooldownEnd = state.cooldownUntilMs.get()
            var waitMs = (cooldownEnd - now).coerceAtLeast(0L)

            // If this host recently threw a 429/503, space out requests slightly to prevent re-triggering.
            val lastLimit = state.lastRateLimitAtMs.get()
            if (lastLimit > 0L && now - lastLimit < HOT_HOST_WINDOW_MS) {
                val sinceLast = now - state.lastRequestAtMs.get()
                val pacingGap = (HOT_HOST_PACING_MS - sinceLast).coerceAtLeast(0L)
                if (pacingGap > waitMs) waitMs = pacingGap
            }

            if (waitMs > 0L) {
                Thread.sleep(waitMs.coerceAtMost(MAX_BACKOFF_MS))
            }
            state.lastRequestAtMs.set(System.currentTimeMillis())
        } catch (e: InterruptedException) {
            state.semaphore.release()
            Thread.currentThread().interrupt()
            throw e
        } catch (t: Throwable) {
            state.semaphore.release()
            throw t
        }
    }

    /** Releases the per-host slot after a request finishes (always call inside `finally`). */
    fun release(host: String) {
        if (host.isBlank() || PlayerPlaybackNetworking.isLoopbackHost(host)) return
        hosts[host.lowercase(Locale.US)]?.semaphore?.release()
    }

    /** Resets backoff cleanly when a host serves a normal response. */
    fun onSuccess(host: String) {
        if (host.isBlank() || PlayerPlaybackNetworking.isLoopbackHost(host)) return
        val state = hosts[host.lowercase(Locale.US)] ?: return
        state.consecutiveLimits.set(0)
    }

    /**
     * Records an HTTP 429 / 503 response, updates the host cooldown using `Retry-After`
     * or jittered exponential backoff, and returns the recommended wait duration in ms.
     */
    fun onRateLimited(host: String, statusCode: Int, retryAfterHeader: String?): Long {
        if (host.isBlank() || PlayerPlaybackNetworking.isLoopbackHost(host)) return 0L
        val state = stateFor(host)
        val now = System.currentTimeMillis()
        state.lastRateLimitAtMs.set(now)

        val attempt = state.consecutiveLimits.incrementAndGet().coerceAtMost(5)
        val headerWait = parseRetryAfterMs(retryAfterHeader, now)
        val backoff = (BASE_BACKOFF_MS * (1L shl (attempt - 1))).coerceAtMost(MAX_BACKOFF_MS)
        val jitter = ThreadLocalRandom.current().nextLong(0L, MAX_JITTER_MS)
        val waitMs = maxOf(headerWait ?: 0L, backoff + jitter).coerceAtMost(MAX_BACKOFF_MS)

        val newUntil = now + waitMs
        state.cooldownUntilMs.accumulateAndGet(newUntil) { cur, next -> maxOf(cur, next) }

        DiagLog.event(
            LogArea.NETWORK,
            LogLevel.W,
            "rate-limit shield: $host HTTP $statusCode -> cooldown ${waitMs}ms (attempt=$attempt${if (headerWait != null) ", Retry-After=${headerWait}ms" else ""})"
        )
        return waitMs
    }

    /** Helper to read `Retry-After` from an OkHttp [Response]. */
    fun onRateLimited(response: Response): Long =
        onRateLimited(
            host = response.request.url.host,
            statusCode = response.code,
            retryAfterHeader = response.header("Retry-After")
        )

    /** Parses integer seconds or HTTP-date `Retry-After` values safely. */
    fun parseRetryAfterMs(raw: String?, nowMs: Long = System.currentTimeMillis()): Long? {
        val value = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
        value.toLongOrNull()?.let { seconds ->
            return (seconds * 1000L).coerceIn(0L, MAX_BACKOFF_MS)
        }
        return runCatching {
            val fmt = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("GMT")
            }
            val date = fmt.parse(value) ?: return null
            (date.time - nowMs).coerceIn(0L, MAX_BACKOFF_MS)
        }.getOrNull()
    }
}
