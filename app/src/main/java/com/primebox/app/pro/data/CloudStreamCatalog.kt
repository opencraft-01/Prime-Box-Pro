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
    fun registerLoaded(registry: com.primebox.app.pro.core.registry.PluginRegistry): Int {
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
