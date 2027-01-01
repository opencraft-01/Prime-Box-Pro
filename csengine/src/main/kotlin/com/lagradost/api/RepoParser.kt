package com.lagradost.api

import org.json.JSONArray
import org.json.JSONObject

/**
 * Parses CloudStream repository manifests (`repo.json`) and plugin lists (`plugins.json`).
 * Unknown JSON fields are ignored safely, and missing optional fields never crash.
 *
 * Status codes: 0 = Down, 1 = OK, 2 = Slow, 3 = Beta.
 */
object RepoParser {

    data class Repository(
        val name: String,
        val description: String,
        val iconUrl: String?,
        val manifestVersion: Int,
        val pluginLists: List<String>
    )

    data class Plugin(
        val internalName: String,
        val name: String,
        val url: String,
        val version: Int,
        val status: Int,
        val fileHash: String?,
        val iconUrl: String?,
        val apiVersion: Int,
        val description: String?,
        val authors: List<String>,
        val language: String?,
        val tvTypes: List<String>,
        val repositoryUrl: String?
    )

    /** Fast URL heuristic for routing unified repository input without blocking the UI. */
    /** Normalizes `cloudstreamrepo://` and `https://cs.repo/?` links (matches upstream RepositoryManager.kt). */
    fun normalizeRepoUrl(url: String): String {
        val trimmed = url.trim()
        val prefix = Regex("^(cloudstreamrepo://)|(https://cs\\.repo/\\??)", RegexOption.IGNORE_CASE)
        return if (prefix.containsMatchIn(trimmed)) {
            val rest = trimmed.replace(prefix, "")
            if (rest.startsWith("http://", ignoreCase = true) || rest.startsWith("https://", ignoreCase = true)) {
                rest
            } else {
                "https://$rest"
            }
        } else {
            trimmed
        }
    }

    fun isCloudStreamRepoUrl(url: String): Boolean {
        val raw = url.trim().lowercase()
        if (raw.startsWith("cloudstreamrepo://") || raw.startsWith("https://cs.repo/")) return true
        val clean = raw.substringBefore('?').substringBefore('#')
        return clean.endsWith("/repo.json") ||
            clean.endsWith("repo.json") ||
            clean.endsWith("/plugins.json") ||
            clean.contains("cloudstream")
    }

    /** True if the JSON payload has CloudStream's `pluginLists` repository schema. */
    fun looksLikeCloudStreamRepo(text: String): Boolean = parseRepository(text) != null

    /** Returns null when the text is not a valid CloudStream repository manifest. */
    fun parseRepository(text: String): Repository? = runCatching {
        val o = JSONObject(text)
        val lists = o.optJSONArray("pluginLists") ?: return null
        val urls = (0 until lists.length())
            .mapNotNull { lists.optString(it).trim().takeIf { u -> u.isNotBlank() } }
        if (urls.isEmpty()) return null
        Repository(
            name = o.optString("name", "CloudStream Repository").ifBlank { "CloudStream Repository" },
            description = o.optString("description", ""),
            iconUrl = o.optString("iconUrl").takeIf { it.isNotBlank() },
            manifestVersion = o.optInt("manifestVersion", 1),
            pluginLists = urls
        )
    }.getOrNull()

    /** Parses one `plugins.json` list; malformed items are skipped so valid entries survive. */
    fun parsePlugins(text: String): List<Plugin> = runCatching {
        val arr = JSONArray(text)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val internalName = o.optString("internalName").trim().takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val url = o.optString("url").trim().takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val authors = o.optJSONArray("authors")?.let { a ->
                (0 until a.length()).mapNotNull { a.optString(it).takeIf { s -> s.isNotBlank() } }
            }.orEmpty()
            val tvTypes = o.optJSONArray("tvTypes")?.let { t ->
                (0 until t.length()).mapNotNull { t.optString(it).takeIf { s -> s.isNotBlank() } }
            }.orEmpty()
            Plugin(
                internalName = internalName,
                name = o.optString("name").trim().ifBlank { internalName },
                url = url,
                version = o.optInt("version", 1),
                status = o.optInt("status", 1),
                fileHash = o.optString("fileHash").trim().takeIf { it.isNotBlank() },
                iconUrl = o.optString("iconUrl").trim().takeIf { it.isNotBlank() },
                apiVersion = o.optInt("apiVersion", 1),
                description = o.optString("description").trim().takeIf { it.isNotBlank() },
                authors = authors,
                language = o.optString("language").trim().takeIf { it.isNotBlank() },
                tvTypes = tvTypes,
                repositoryUrl = o.optString("repositoryUrl").trim().takeIf { it.isNotBlank() }
            )
        }
    }.getOrDefault(emptyList())
}
