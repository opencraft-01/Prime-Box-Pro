package com.primebox.desktop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

/** One card on the home screen. */
data class Title(
    val id: String,
    val name: String,
    val poster: String? = null,
    val year: String? = null,
    val overview: String? = null,
    val language: String? = null,
)

data class Row(val title: String, val items: List<Title>)

/**
 * Reads the same catalogue the Android app uses. The desktop app has no CloudStream
 * loader, so this is the only source of content here.
 */
object Catalog {

    /** Where the published catalogue lives; the Android build reads the same host. */
    private const val BASE = "https://thearcreactorguy.github.io/Euthopiar-Catalogs"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun get(url: String): String? = runCatching {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 12_000
        conn.readTimeout = 20_000
        conn.requestMethod = "GET"
        conn.setRequestProperty("User-Agent", "PrimeBoxPro-Desktop")
        try {
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun parseTitle(o: JsonObject): Title? {
        fun str(vararg keys: String): String? = keys.firstNotNullOfOrNull { k ->
            o[k]?.jsonPrimitive?.contentOrNullSafe()?.takeIf { it.isNotBlank() }
        }
        val name = str("title", "name", "original_title") ?: return null
        val id = str("id", "tmdb_id", "slug") ?: name
        return Title(
            id = id,
            name = name,
            poster = str("poster", "poster_path", "poster_url"),
            year = str("year", "release_date", "first_air_date")?.take(4),
            overview = str("overview", "description", "plot"),
            language = str("language", "original_language"),
        )
    }

    private fun JsonObject.jsonPrimitiveOrNull(key: String) =
        runCatching { this[key]?.jsonPrimitive }.getOrNull()

    private fun kotlinx.serialization.json.JsonPrimitive.contentOrNullSafe(): String? =
        runCatching { content }.getOrNull()

    /** Home rows: whatever the catalogue exposes, in the order it lists them. */
    suspend fun home(): List<Row> = withContext(Dispatchers.IO) {
        val body = get("$BASE/index.json") ?: get("$BASE/catalog.json") ?: return@withContext emptyList()
        runCatching {
            val root = json.parseToJsonElement(body).jsonObject
            val rows = mutableListOf<Row>()
            root["rows"]?.let { rowsEl ->
                rowsEl.jsonArray.forEach { r ->
                    val obj = r.jsonObject
                    val title = obj["title"]?.jsonPrimitive?.content ?: "Trending"
                    val items = obj["items"]?.jsonArray?.mapNotNull { parseTitle(it.jsonObject) }.orEmpty()
                    if (items.isNotEmpty()) rows += Row(title, items)
                }
            }
            if (rows.isEmpty()) {
                root["sections"]?.let { rowsEl ->
                    rowsEl.jsonArray.forEach { r ->
                        val obj = r.jsonObject
                        val title = obj["title"]?.jsonPrimitive?.content ?: "Trending"
                        val items = obj["items"]?.jsonArray?.mapNotNull { parseTitle(it.jsonObject) }.orEmpty()
                        if (items.isNotEmpty()) rows += Row(title, items)
                    }
                }
            }
            rows
        }.getOrDefault(emptyList())
    }

    /** Search across the catalogue. */
    suspend fun search(query: String): List<Title> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val body = get("$BASE/search.json") ?: get("$BASE/catalog.json") ?: return@withContext emptyList()
        runCatching {
            val root = json.parseToJsonElement(body)
            val all = mutableListOf<Title>()
            fun collect(el: kotlinx.serialization.json.JsonElement) {
                when (el) {
                    is kotlinx.serialization.json.JsonArray -> el.forEach { collect(it) }
                    is JsonObject -> {
                        parseTitle(el)?.let { all += it }
                        el.values.forEach { v ->
                            if (v is kotlinx.serialization.json.JsonArray) v.forEach { collect(it) }
                        }
                    }
                    else -> Unit
                }
            }
            collect(root)
            all.distinctBy { it.id }
                .filter { it.name.contains(query, ignoreCase = true) }
                .take(60)
        }.getOrDefault(emptyList())
    }
}
