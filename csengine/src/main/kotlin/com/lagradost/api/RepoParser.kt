package com.lagradost.api

import org.json.JSONObject

/**
 * Reads CloudStream repository files.
 *
 * A repository file looks like:
 * {
 *   "name": "...", "description": "...", "manifestVersion": 1,
 *   "pluginLists": [ "https://.../plugins.json" ]
 * }
 * and each list holds an array of plugin entries with `internalName`, `url`,
 * `version`, `status`, `fileHash` and so on.
 */
object RepoParser {

    data class Repository(
        val name: String,
        val description: String,
        val manifestVersion: Int,
        val pluginLists: List<String>
    )

    data class Plugin(
        val internalName: String,
        val url: String,
        val version: Int,
        val status: Int,
        val fileHash: String?,
        val iconUrl: String?,
        val apiVersion: Int,
        val description: String?
    )

    /** null when the text is not a repository file at all. */
    fun parseRepository(text: String): Repository? = runCatching {
        val o = JSONObject(text)
        val lists = o.optJSONArray("pluginLists") ?: return null
        val urls = (0 until lists.length()).mapNotNull { lists.optString(it).takeIf { u -> u.isNotBlank() } }
        if (urls.isEmpty()) return null
        Repository(
            name = o.optString("name", "Repository"),
            description = o.optString("description", ""),
            manifestVersion = o.optInt("manifestVersion", 1),
            pluginLists = urls
        )
    }.getOrNull()

    /** Parses one plugin list; a bad entry is skipped, the rest of the list is kept. */
    fun parsePlugins(text: String): List<Plugin> = runCatching {
        val arr = org.json.JSONArray(text)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val name = o.optString("internalName").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val url = o.optString("url").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Plugin(
                internalName = name,
                url = url,
                version = o.optInt("version", 1),
                status = o.optInt("status", 1),
                fileHash = o.optString("fileHash").takeIf { it.isNotBlank() },
                iconUrl = o.optString("iconUrl").takeIf { it.isNotBlank() },
                apiVersion = o.optInt("apiVersion", 1),
                description = o.optString("description").takeIf { it.isNotBlank() }
            )
        }
    }.getOrDefault(emptyList())
}
