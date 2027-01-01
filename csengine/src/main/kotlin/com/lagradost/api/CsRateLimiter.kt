package com.lagradost.api

import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Semaphore
import java.util.concurrent.ThreadLocalRandom
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Lightweight per-host rate-limit shield for the CloudStream (`.cs3`) repository & downloader
 * pipeline (`:csengine` has no dependency on `:core`).
 */
object CsRateLimiter {

    private const val MAX_CONCURRENT_PER_HOST = 3
    private const val BASE_BACKOFF_MS = 1_500L
    private const val MAX_BACKOFF_MS = 25_000L
    private const val MIN_GAP_MS = 250L

    private class HostState {
        val sem = Semaphore(MAX_CONCURRENT_PER_HOST, true)
        val cooldownUntilMs = AtomicLong(0L)
        val lastAtMs = AtomicLong(0L)
        val hits = AtomicInteger(0)
    }

    private val states = ConcurrentHashMap<String, HostState>()

    private fun stateFor(host: String) =
        states.getOrPut(host.lowercase(Locale.US)) { HostState() }

    fun <T> withHostPermit(host: String, block: () -> T): T {
        if (host.isBlank()) return block()
        val s = stateFor(host)
        s.sem.acquire()
        try {
            val now = System.currentTimeMillis()
            val cooldown = (s.cooldownUntilMs.get() - now).coerceAtLeast(0L)
            val gap = (MIN_GAP_MS - (now - s.lastAtMs.get())).coerceAtLeast(0L)
            val waitMs = maxOf(cooldown, gap).coerceAtMost(MAX_BACKOFF_MS)
            if (waitMs > 0L) Thread.sleep(waitMs)
            s.lastAtMs.set(System.currentTimeMillis())
            return block()
        } finally {
            s.sem.release()
        }
    }

    fun onSuccess(host: String) {
        if (host.isBlank()) return
        states[host.lowercase(Locale.US)]?.hits?.set(0)
    }

    fun onRateLimited(host: String, retryAfterHeader: String?): Long {
        if (host.isBlank()) return 0L
        val s = stateFor(host)
        val n = s.hits.incrementAndGet().coerceAtMost(5)
        val headerMs = retryAfterHeader?.trim()?.toLongOrNull()?.let { (it * 1000L).coerceIn(0L, MAX_BACKOFF_MS) }
        val backoff = (BASE_BACKOFF_MS * (1L shl (n - 1))).coerceAtMost(MAX_BACKOFF_MS)
        val jitter = ThreadLocalRandom.current().nextLong(0L, 600L)
        val waitMs = maxOf(headerMs ?: 0L, backoff + jitter).coerceAtMost(MAX_BACKOFF_MS)
        val until = System.currentTimeMillis() + waitMs
        s.cooldownUntilMs.accumulateAndGet(until) { cur, next -> maxOf(cur, next) }
        return waitMs
    }
}
