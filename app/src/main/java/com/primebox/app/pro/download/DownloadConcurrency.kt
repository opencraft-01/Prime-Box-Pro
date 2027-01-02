package com.primebox.app.pro.download

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import java.util.concurrent.ConcurrentHashMap

/**
 * Phase 3 of the Ultra Download Engine: keep concurrency at the level the source and the
 * network can actually sustain, instead of a fixed number picked from the file size.
 *
 * Permits live in a channel. Giving a permit back adds capacity, taking one away removes
 * capacity the moment a worker goes idle, so the pool never has to be restarted.
 */
class AdaptiveConcurrency(
    initial: Int,
    private val ceiling: Int,
    private val floor: Int = 2,
) {
    private val permits = Channel<Unit>(Channel.UNLIMITED)
    @Volatile var current: Int = initial.coerceIn(floor, ceiling)
        private set

    init {
        repeat(current) { permits.trySend(Unit) }
    }

    suspend fun acquire() = permits.receive()

    fun release() {
        permits.trySend(Unit)
    }

    /** One more connection, up to the ceiling. Returns the new count. */
    @Synchronized
    fun grow(): Int {
        if (current < ceiling) {
            current += 1
            permits.trySend(Unit)
        }
        return current
    }

    /** One fewer connection, never below the floor. Returns the new count. */
    @Synchronized
    fun shrink(): Int {
        if (current > floor) {
            val taken = permits.tryReceive()
            if (taken.isSuccess) current -= 1
        }
        return current
    }
}

/**
 * A short cooldown per host after the source asked us to slow down. Every worker for that
 * host waits, instead of each one retrying and making the throttling worse.
 */
object HostCooldown {
    private val until = ConcurrentHashMap<String, Long>()

    fun hostOf(url: String): String = runCatching {
        java.net.URI(url).host?.lowercase().orEmpty()
    }.getOrDefault("")

    /** Called on 429/503 with the server's Retry-After value in milliseconds. */
    fun apply(url: String, waitMs: Long) {
        val host = hostOf(url)
        if (host.isBlank()) return
        val target = System.currentTimeMillis() + waitMs.coerceIn(1_000L, 30_000L)
        until.merge(host, target) { a, b -> maxOf(a, b) }
    }

    /** Suspends while the host is cooling down. */
    suspend fun awaitIfCooling(url: String) {
        val host = hostOf(url)
        if (host.isBlank()) return
        val target = until[host] ?: return
        val wait = target - System.currentTimeMillis()
        if (wait > 0L) delay(wait.coerceAtMost(30_000L))
        if (System.currentTimeMillis() >= target) until.remove(host)
    }

    fun isCooling(url: String): Boolean {
        val host = hostOf(url)
        val target = until[host] ?: return false
        if (System.currentTimeMillis() >= target) { until.remove(host); return false }
        return true
    }
}

/**
 * App-wide ceiling on how many download requests may be in flight at once, so one
 * multi-connection movie cannot starve every other queued download.
 */
object DownloadConnectionBudget {
    private val gate = kotlinx.coroutines.sync.Semaphore(48)

    suspend fun <T> withConnection(block: suspend () -> T): T {
        gate.acquire()
        return try {
            block()
        } finally {
            gate.release()
        }
    }
}

/**
 * Decides whether to add or remove a connection, from measured throughput.
 *
 * Growth needs two consecutive windows that are both faster than the last accepted rate;
 * a single error or a slowdown halves the gain instead of dropping straight to the floor.
 */
class ThroughputController(
    private val gate: AdaptiveConcurrency,
) {
    private var lastRate = 0.0
    private var improvingWindows = 0
    private var errorCount = 0

    /** @return a short status line for the UI. */
    fun onSample(bytesPerSecond: Double, recentErrors: Int): String {
        errorCount = recentErrors
        if (errorCount > 0) {
            improvingWindows = 0
            gate.shrink()
            return "${gate.current} connections"
        }
        val improved = bytesPerSecond > lastRate * 1.05
        val stalled = bytesPerSecond < lastRate * 0.90
        when {
            improved -> {
                improvingWindows += 1
                if (improvingWindows >= 2) {
                    gate.grow()
                    improvingWindows = 0
                }
            }
            stalled -> {
                improvingWindows = 0
                gate.shrink()
            }
            else -> improvingWindows = 0
        }
        lastRate = bytesPerSecond
        return "${gate.current} connections"
    }
}
