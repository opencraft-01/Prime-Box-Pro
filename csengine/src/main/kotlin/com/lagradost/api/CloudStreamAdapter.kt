package com.lagradost.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * Calls loaded CloudStream extensions with bounded concurrency (6), per-provider timeout (20s),
 * error isolation, and `loadLinks()` support matching PRD v2.0 §9.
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

    private fun invoke(obj: Any, name: String, vararg args: Any?): Any? = runCatching {
        obj.javaClass.methods.firstOrNull { m ->
            m.name == name && m.parameterTypes.size == args.size
        }?.invoke(obj, *args)
    }.getOrNull()

    private fun field(obj: Any, name: String): Any? = runCatching {
        obj.javaClass.getMethod("get" + name.replaceFirstChar { it.uppercase() }).invoke(obj)
    }.getOrNull()

    /** Home rows for one provider. */
    suspend fun home(provider: CloudStreamProviders.Provider): List<Row> = guarded({
        val requests = field(provider.api, "mainPage") as? List<*> ?: emptyList<Any?>()
        val first = requests.firstOrNull() ?: return@guarded emptyList()
        val response = invoke(provider.api, "getMainPage", 1, first) ?: return@guarded emptyList()
        val lists = field(response, "items") as? List<*> ?: return@guarded emptyList()
        lists.mapNotNull { list ->
            list ?: return@mapNotNull null
            val name = field(list, "name") as? String ?: return@mapNotNull null
            val cards = field(list, "list") as? List<*> ?: return@mapNotNull null
            Row(name, cards.mapNotNull { it?.let { c -> toItem(c, provider.name) } })
        }
    }, emptyList())

    /** Search results for one provider. */
    suspend fun search(provider: CloudStreamProviders.Provider, query: String): List<Item> = guarded({
        val response = invoke(provider.api, "search", query) ?: return@guarded emptyList()
        val items = when (response) {
            is List<*> -> response
            else -> field(response, "items") as? List<*> ?: emptyList<Any?>()
        }
        items.mapNotNull { it?.let { c -> toItem(c, provider.name) } }
    }, emptyList())

    /**
     * Play sources for one title URL. Calls upstream `loadLinks(data, isCasting, subtitleCb, linkCb)`
     * when present and falls back to `dataUrl` from `load(url)`.
     */
    suspend fun sources(provider: CloudStreamProviders.Provider, url: String): List<Link> = guarded({
        val loaded = invoke(provider.api, "load", url) ?: return@guarded emptyList()
        val dataUrl = field(loaded, "dataUrl")?.toString()?.takeIf { it.isNotBlank() }
            ?: return@guarded emptyList()

        val foundLinks = ArrayList<Link>()
        val foundSubs = ArrayList<Subtitle>()

        val loadLinksMethod = provider.api.javaClass.methods.firstOrNull { m ->
            m.name == "loadLinks" && m.parameterTypes.size >= 4
        }
        if (loadLinksMethod != null) {
            val subCb: (Any?) -> Unit = { sub ->
                if (sub != null) {
                    val lang = field(sub, "lang")?.toString().orEmpty()
                    val subUrl = field(sub, "url")?.toString().orEmpty()
                    if (subUrl.isNotBlank()) synchronized(foundSubs) { foundSubs.add(Subtitle(lang, subUrl)) }
                }
            }
            val linkCb: (Any?) -> Unit = { ext ->
                if (ext != null) {
                    val linkUrl = field(ext, "url")?.toString().orEmpty()
                    if (linkUrl.isNotBlank()) {
                        val quality = field(ext, "quality")?.toString()
                        val referer = field(ext, "referer")?.toString()
                        @Suppress("UNCHECKED_CAST")
                        val headers = (field(ext, "headers") as? Map<*, *>)
                            ?.entries
                            ?.mapNotNull { (k, v) -> if (k != null && v != null) k.toString() to v.toString() else null }
                            ?.toMap()
                            .orEmpty()
                        synchronized(foundLinks) {
                            foundLinks.add(
                                Link(
                                    url = linkUrl,
                                    quality = quality,
                                    provider = provider.name,
                                    referer = referer,
                                    headers = headers,
                                    subtitles = synchronized(foundSubs) { foundSubs.toList() }
                                )
                            )
                        }
                    }
                }
            }
            runCatching {
                when (loadLinksMethod.parameterTypes.size) {
                    4 -> loadLinksMethod.invoke(provider.api, dataUrl, false, subCb, linkCb)
                    else -> null
                }
            }
        }

        if (foundLinks.isNotEmpty()) foundLinks else listOf(Link(dataUrl, null, provider.name))
    }, emptyList())

    private fun toItem(card: Any, provider: String): Item? = runCatching {
        val title = field(card, "name") as? String ?: return null
        val url = field(card, "url") as? String ?: return null
        val poster = field(card, "posterUrl") as? String
        Item(title, url, poster, provider)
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
