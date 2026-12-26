package com.primebox.app.pro.core.js

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * FR-9: a provider whose domain dies should not need an app update. A small remote JSON
 * can override the hosts, and the file itself keeps a CONFIG BLOCK as the fallback.
 */
object ProviderDomainConfig {

    // The old community repo config link was removed; no remote override is fetched until a
    // new config URL is set here.
    private const val CONFIG_URL = ""

    private const val TTL_MS = 6 * 60 * 60 * 1000L

    private var loadedAtMs = 0L
    private val overrides = HashMap<String, List<String>>()

    /** Returns the hosts to try for a provider: remote override first, then the given defaults. */
    fun hostsFor(providerId: String, defaults: List<String> = emptyList()): List<String> {
        val remote = overrides[providerId].orEmpty()
        return (remote + defaults).distinct().take(3)
    }

    suspend fun refreshIfStale(): Boolean = withContext(Dispatchers.IO) {
        if (CONFIG_URL.isBlank()) return@withContext false
        if (System.currentTimeMillis() - loadedAtMs < TTL_MS) return@withContext false
        val body = runCatching {
            com.primebox.app.pro.core.js.network.httpRequestRaw("GET", CONFIG_URL, emptyMap(), "", followRedirects = true)
        }.getOrNull()?.takeIf { it.status in 200..299 }?.body ?: return@withContext false

        val json = runCatching { JSONObject(body) }.getOrNull() ?: return@withContext false
        val providers = json.optJSONObject("providers") ?: return@withContext false
        synchronized(overrides) {
            overrides.clear()
            providers.keys().forEach { id ->
                val entry = providers.optJSONObject(id) ?: return@forEach
                val hosts = entry.optJSONArray("hosts") ?: return@forEach
                val list = (0 until hosts.length()).mapNotNull { hosts.optString(it).takeIf { h -> h.isNotBlank() } }
                if (list.isNotEmpty()) overrides[id] = list
            }
        }
        loadedAtMs = System.currentTimeMillis()
        true
    }

    fun reset() {
        synchronized(overrides) { overrides.clear() }
        loadedAtMs = 0L
    }
}
