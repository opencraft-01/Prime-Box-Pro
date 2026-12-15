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
            posterUrl = item.poster,
            type = type,
            provider = item.provider
        )
    }

    /** True when this media item came from a CloudStream extension. */
    fun isOurs(id: String?): Boolean = CloudStreamMapper.isCloudStreamId(id)
}
