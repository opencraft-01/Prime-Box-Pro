package com.primebox.app.pro.core.js

import java.util.concurrent.ConcurrentHashMap

/** FR-6 status for one provider. There is no "not responding" state. */
enum class ProviderStatus { OK, EMPTY, TIMEOUT, ERROR, DEAD }

/** One provider's health record. */
data class ProviderHealth(
    val providerId: String,
    val status: ProviderStatus = ProviderStatus.OK,
    val lastRunAtMs: Long = 0L,
    val lastSuccessAtMs: Long = 0L,
    val lastLatencyMs: Long = 0L,
    val consecutiveFailures: Int = 0,
    val autoDisabled: Boolean = false
)

/**
 * FR-6: keeps a per-provider record so the UI can show a real status instead of
 * "Not responding", and so a provider that keeps failing disables itself instead of
 * making every search slower.
 *
 * An empty result is not a failure: the site is alive, it just does not have that title.
 */
object ProviderHealthStore {

    private const val AUTO_DISABLE_AFTER = 5

    private val records = ConcurrentHashMap<String, ProviderHealth>()

    fun get(providerId: String): ProviderHealth? = records[providerId]

    fun all(): List<ProviderHealth> = records.values.toList()

    fun isAutoDisabled(providerId: String): Boolean = records[providerId]?.autoDisabled == true

    /** The user can always bring a provider back. */
    fun reEnable(providerId: String) {
        records.computeIfPresent(providerId) { _, prev ->
            prev.copy(autoDisabled = false, consecutiveFailures = 0, status = ProviderStatus.OK)
        }
    }

    fun recordSuccess(providerId: String, streams: Int, latencyMs: Long) {
        if (providerId.isBlank()) return
        val now = System.currentTimeMillis()
        records.compute(providerId) { _, prev ->
            val base = prev ?: ProviderHealth(providerId)
            base.copy(
                status = if (streams > 0) ProviderStatus.OK else ProviderStatus.EMPTY,
                lastRunAtMs = now,
                lastSuccessAtMs = if (streams > 0) now else base.lastSuccessAtMs,
                lastLatencyMs = latencyMs,
                // EMPTY is not a failure.
                consecutiveFailures = 0,
                autoDisabled = false
            )
        }
    }

    fun recordFailure(providerId: String, timedOut: Boolean, latencyMs: Long) {
        if (providerId.isBlank()) return
        val now = System.currentTimeMillis()
        records.compute(providerId) { _, prev ->
            val base = prev ?: ProviderHealth(providerId)
            val failures = base.consecutiveFailures + 1
            base.copy(
                status = when {
                    failures >= AUTO_DISABLE_AFTER -> ProviderStatus.DEAD
                    timedOut -> ProviderStatus.TIMEOUT
                    else -> ProviderStatus.ERROR
                },
                lastRunAtMs = now,
                lastLatencyMs = latencyMs,
                consecutiveFailures = failures,
                autoDisabled = failures >= AUTO_DISABLE_AFTER
            )
        }
    }

    fun reset() = records.clear()
}
