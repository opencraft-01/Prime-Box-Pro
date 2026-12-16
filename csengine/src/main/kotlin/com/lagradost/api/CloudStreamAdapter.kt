package com.lagradost.api

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Calls a loaded extension the way CloudStream does, and hands back plain data the app can
 * use: rows of titles for home, results for search, episodes for details, links for sources.
 *
 * Everything is reflection, so no extension class is needed at compile time. Every call is
 * bounded by a timeout and every failure returns an empty result instead of throwing — one
 * broken extension must never stall a screen.
 */
object CloudStreamAdapter {

    data class Item(val title: String, val url: String, val poster: String?, val provider: String)
    data class Row(val name: String, val items: List<Item>)
    data class Link(val url: String, val quality: String?, val provider: String)

    private const val CALL_TIMEOUT_MS = 15_000L

    private suspend fun <T> guarded(block: suspend () -> T, fallback: T): T =
        withContext(Dispatchers.IO) {
            runCatching {
                kotlinx.coroutines.withTimeout(CALL_TIMEOUT_MS) { block() }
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
        // Verified against CloudStream's source: getMainPage(page: Int, request: MainPageRequest)
        // needs both arguments, so the extension's own request list is used.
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
        val items = field(response, "items") as? List<*> ?: return@guarded emptyList()
        items.mapNotNull { it?.let { c -> toItem(c, provider.name) } }
    }, emptyList())

    /** Play sources for one title url. */
    suspend fun sources(provider: CloudStreamProviders.Provider, url: String): List<Link> = guarded({
        val response = invoke(provider.api, "load", url) ?: return@guarded emptyList()
        val links = field(response, "dataUrl") ?: return@guarded emptyList()
        listOf(Link(links.toString(), null, provider.name))
    }, emptyList())

    private fun toItem(card: Any, provider: String): Item? = runCatching {
        val title = field(card, "name") as? String ?: return null
        val url = field(card, "url") as? String ?: return null
        val poster = field(card, "posterUrl") as? String
        Item(title, url, poster, provider)
    }.getOrNull()

    /** Every loaded provider's home rows, provider by provider. */
    suspend fun homeAll(): List<Row> =
        CloudStreamProviders.all().flatMap { home(it) }

    /** Search every loaded provider and merge, provider name kept on each item. */
    suspend fun searchAll(query: String): List<Item> =
        CloudStreamProviders.all().flatMap { search(it, query) }
}
