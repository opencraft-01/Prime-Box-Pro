package com.lagradost.api

import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.SearchResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * Calls loaded CloudStream extensions directly in Kotlin with bounded concurrency (6),
 * per-provider timeout (20s), error isolation, and `loadLinks()` support matching PRD v2.0 §9.
 *
 * Note: `getMainPage`, `search`, `load`, and `loadLinks` are all `suspend fun` on [MainAPI].
 * Direct Kotlin dispatch passes the coroutine Continuation properly, unlike plain Java reflection.
 */
object CloudStreamAdapter {

    data class Item(val title: String, val url: String, val poster: String?, val provider: String)
    data class Row(val name: String, val items: List<Item>)
    data class Subtitle(val lang: String, val url: String)
    data class Link(
        val url: String,
        val quality: String?,
        val provider: String,
        val referer: String? = null,
        val headers: Map<String, String> = emptyMap(),
        val subtitles: List<Subtitle> = emptyList()
    )

    private const val CALL_TIMEOUT_MS = 20_000L
    private const val MAX_SEARCH_CONCURRENCY = 6

    private suspend fun <T> guarded(block: suspend () -> T, fallback: T): T =
        withContext(Dispatchers.IO) {
            runCatching {
                withTimeout(CALL_TIMEOUT_MS) { block() }
            }.getOrDefault(fallback)
        }

    private fun extractDataUrl(loaded: Any): String? = runCatching {
        loaded.javaClass.getMethod("getDataUrl").invoke(loaded)?.toString()
    }.getOrNull()?.takeIf { it.isNotBlank() }

    /** Home rows for one provider. */
    suspend fun home(provider: CloudStreamProviders.Provider): List<Row> = guarded({
        val api = provider.api as? MainAPI ?: return@guarded emptyList()
        val first = api.mainPage.firstOrNull() ?: return@guarded emptyList()
        val request = MainPageRequest(first.name, first.data, first.horizontalImages)
        val response = api.getMainPage(1, request) ?: return@guarded emptyList()
        response.items.mapNotNull { list ->
            val name = list.name.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Row(name, list.list.mapNotNull { c -> toItem(c, provider.name) })
        }
    }, emptyList())

    /** Search results for one provider. */
    suspend fun search(provider: CloudStreamProviders.Provider, query: String): List<Item> = guarded({
        val api = provider.api as? MainAPI ?: return@guarded emptyList()
        val items = runCatching { api.search(query, 1)?.items }.getOrNull()
            ?: runCatching { api.search(query) }.getOrNull()
            ?: emptyList()
        items.mapNotNull { c -> toItem(c, provider.name) }
    }, emptyList())

    /**
     * Play sources for one title URL. Calls upstream suspend `loadLinks(data, isCasting, subtitleCb, linkCb)`
     * directly and falls back to `dataUrl` from `load(url)` when no extractor links are emitted.
     */
    suspend fun sources(provider: CloudStreamProviders.Provider, url: String): List<Link> = guarded({
        val api = provider.api as? MainAPI ?: return@guarded emptyList()
        val loaded = api.load(url) ?: return@guarded emptyList()
        val dataUrl = extractDataUrl(loaded) ?: return@guarded emptyList()

        val foundLinks = ArrayList<Link>()
        val foundSubs = ArrayList<Subtitle>()

        runCatching {
            api.loadLinks(
                data = dataUrl,
                isCasting = false,
                subtitleCallback = { sub ->
                    val subUrl = sub.url
                    if (subUrl.isNotBlank()) {
                        synchronized(foundSubs) {
                            foundSubs.add(Subtitle(sub.lang, subUrl))
                        }
                    }
                },
                callback = { ext ->
                    val linkUrl = ext.url
                    if (linkUrl.isNotBlank()) {
                        val quality = ext.quality.takeIf { it > 0 }?.toString()
                        val referer = ext.referer.takeIf { it.isNotBlank() }
                        synchronized(foundLinks) {
                            foundLinks.add(
                                Link(
                                    url = linkUrl,
                                    quality = quality,
                                    provider = provider.name,
                                    referer = referer,
                                    headers = ext.headers,
                                    subtitles = synchronized(foundSubs) { foundSubs.toList() }
                                )
                            )
                        }
                    }
                }
            )
        }

        if (foundLinks.isNotEmpty()) foundLinks else listOf(Link(dataUrl, null, provider.name))
    }, emptyList())

    private fun toItem(card: SearchResponse, provider: String): Item? = runCatching {
        val title = card.name.takeIf { it.isNotBlank() } ?: return null
        val url = card.url.takeIf { it.isNotBlank() } ?: return null
        Item(title, url, card.posterUrl, provider)
    }.getOrNull()

    /** Every loaded provider's home rows, bounded concurrency. */
    suspend fun homeAll(): List<Row> = coroutineScope {
        val sem = Semaphore(MAX_SEARCH_CONCURRENCY)
        CloudStreamProviders.all().map { p ->
            async(Dispatchers.IO) { sem.withPermit { home(p) } }
        }.awaitAll().flatten()
    }

    /** Search every loaded provider concurrently (limit 6, 20s timeout per provider). */
    suspend fun searchAll(query: String): List<Item> = coroutineScope {
        val sem = Semaphore(MAX_SEARCH_CONCURRENCY)
        CloudStreamProviders.all().map { p ->
            async(Dispatchers.IO) { sem.withPermit { search(p, query) } }
        }.awaitAll().flatten()
    }
}
