package com.primebox.app.pro.data

import com.lagradost.api.CloudStreamAdapter
import com.lagradost.api.CloudStreamMapper
import com.lagradost.api.CloudStreamProviders
import com.primebox.app.pro.core.model.CatalogRow
import com.primebox.app.pro.core.model.MediaItem
import com.primebox.app.pro.core.model.MediaType

/**
 * Turns the CloudStream engine's rows and results into the app's own models.
 *
 * Nothing here changes a screen: it only produces CatalogRow / MediaItem values that the
 * existing UI already knows how to draw. Ids are prefixed "cs:" so they can never collide
 * with the Nuvio or Stremio ids.
 */
object CloudStreamCatalog {

    fun hasProviders(): Boolean = CloudStreamProviders.count() > 0

    /**
     * Hands every loaded extension to the app's plugin registry, so the existing details,
     * sources and download screens can ask it exactly like a Nuvio or Stremio provider.
     * Safe to call more than once: the registry keeps one entry per name.
     */
    private val cs3StreamBridge = object : com.primebox.app.pro.core.streams.StreamsRepository.ExternalStreamBridge {
        override fun listProviders(): List<com.primebox.app.pro.core.streams.StreamsRepository.ExternalProviderDescriptor> =
            CloudStreamProviders.all().map { p ->
                com.primebox.app.pro.core.streams.StreamsRepository.ExternalProviderDescriptor(
                    id = p.internalName,
                    name = p.name
                )
            }

        override suspend fun fetchStreams(
            providerId: String,
            providerName: String,
            title: String?,
            year: Int?,
            mediaType: String,
            season: Int?,
            episode: Int?
        ): List<com.primebox.app.pro.core.streams.StreamItem> {
            val cleanTitle = title?.trim()?.takeIf { it.isNotBlank() } ?: return emptyList()
            val provider = CloudStreamProviders.all().firstOrNull {
                it.internalName == providerId || it.name == providerName
            } ?: return emptyList()

            val searchResults = CloudStreamAdapter.search(provider, cleanTitle)
            if (searchResults.isEmpty()) return emptyList()

            val titleLower = cleanTitle.lowercase()
            val yearToken = year?.toString()
            val matchedItem = searchResults.maxByOrNull { item ->
                val itemLower = item.title.lowercase()
                var score = 0
                if (itemLower == titleLower) score += 100
                else if (itemLower.contains(titleLower) || titleLower.contains(itemLower)) score += 60
                if (yearToken != null && itemLower.contains(yearToken)) score += 20
                score
            } ?: return emptyList()

            val links = CloudStreamAdapter.sources(provider, matchedItem.url)
            val addonId = "plugin:cs:${provider.internalName}"
            val addonName = "${provider.name} (CS3)"

            return links.mapNotNull { link ->
                val rawUrl = link.url.trim().takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val mergedHeaders = buildMap {
                    putAll(link.headers)
                    val ref = link.referer
                    if (!ref.isNullOrBlank() && keys.none { it.equals("Referer", ignoreCase = true) }) {
                        put("Referer", ref)
                    }
                }
                val isHls = rawUrl.contains(".m3u8", ignoreCase = true)
                val qualityLabel = link.quality?.takeIf { it.isNotBlank() }?.let { q ->
                    if (q.all { it.isDigit() }) "${q}p" else q
                } ?: "Auto"

                com.primebox.app.pro.core.streams.StreamItem(
                    name = "${provider.name} · $qualityLabel",
                    title = "${matchedItem.title} · $qualityLabel",
                    url = rawUrl,
                    quality = qualityLabel,
                    sourceName = provider.name,
                    addonName = addonName,
                    addonId = addonId,
                    streamType = if (isHls) "hls" else "direct",
                    headers = mergedHeaders,
                    externalSubtitles = link.subtitles.map { sub ->
                        com.primebox.app.pro.core.streams.StreamSubtitle(
                            url = sub.url,
                            language = sub.lang,
                            name = sub.lang
                        )
                    },
                    container = if (isHls) {
                        com.primebox.app.pro.core.model.StreamContainer.HLS
                    } else {
                        com.primebox.app.pro.core.model.StreamContainer.AUTO
                    },
                    server = provider.name,
                    subServer = "CS3",
                    sourceType = "CS3"
                )
            }
        }
    }

    fun installStreamBridge() {
        com.primebox.app.pro.core.streams.StreamsRepository.registerExternalBridge(cs3StreamBridge)
    }

    fun registerLoaded(registry: com.primebox.app.pro.core.registry.PluginRegistry): Int {
        installStreamBridge()
        var added = 0
        for (provider in CloudStreamProviders.all()) {
            runCatching {
                registry.registerPlugin(CloudStreamPlugin(provider))
                added++
            }
        }
        return added
    }

    /** Home rows from every loaded extension, provider name on each row. */
    suspend fun homeRows(): List<CatalogRow> =
        CloudStreamAdapter.homeAll().mapNotNull { row ->
            val items = row.items.mapNotNull { toMediaItem(it, MediaType.MOVIE) }
            if (items.isEmpty()) null
            else CatalogRow(
                title = row.name,
                items = items,
                subtitle = items.firstOrNull()?.provider,
                eyebrow = "CLOUDSTREAM"
            )
        }

    /** Search across every loaded extension. */
    suspend fun search(query: String): List<MediaItem> =
        CloudStreamAdapter.searchAll(query).mapNotNull { toMediaItem(it, MediaType.MOVIE) }

    private fun toMediaItem(item: CloudStreamAdapter.Item, type: MediaType): MediaItem? {
        if (item.url.isBlank()) return null
        val id = CloudStreamMapper.mediaId(item.provider, item.url)
        return MediaItem(
            id = id,
            title = item.title,
            url = item.url,
            posterUrl = sharpen(item.poster),
            type = type,
            provider = item.provider
        )
    }

    /**
     * The sharpest version of the same image.
     *
     * Extensions often hand back a thumbnail path; the same CDN almost always serves a
     * larger file at a predictable URL, so the size segment is rewritten rather than the
     * picture being downloaded twice.
     */
    fun sharpen(url: String?): String? {
        if (url.isNullOrBlank()) return null
        var out = url
        // TMDB style: /t/p/w200/xxx.jpg -> /t/p/original/xxx.jpg
        out = out.replace(Regex("/t/p/w[0-9]+/"), "/t/p/original/")
        out = out.replace(Regex("/t/p/h[0-9]+/"), "/t/p/original/")
        // IMDb / Amazon style: ..._SX300_.jpg -> ..._SX1000_.jpg
        out = out.replace(Regex("_SX[0-9]+_"), "_SX1000_")
        out = out.replace(Regex("_SY[0-9]+_"), "_SY1500_")
        // generic ?w= / &w= size parameters
        out = out.replace(Regex("([?&]w=)[0-9]+")) { m -> m.groupValues[1] + "1280" }
        return out
    }

    /** True when this media item came from a CloudStream extension. */
    fun isOurs(id: String?): Boolean = CloudStreamMapper.isCloudStreamId(id)
}
