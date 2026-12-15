package com.primebox.app.pro.data

import com.lagradost.api.CloudStreamAdapter
import com.lagradost.api.CloudStreamMapper
import com.lagradost.api.CloudStreamProviders
import com.primebox.app.pro.core.model.CatalogRow
import com.primebox.app.pro.core.model.MediaDetail
import com.primebox.app.pro.core.model.MediaItem
import com.primebox.app.pro.core.model.MediaType
import com.primebox.app.pro.core.model.StreamResult
import com.primebox.app.pro.core.model.StreamSource
import com.primebox.app.pro.core.model.UniversalPlugin

/**
 * Exposes one loaded CloudStream extension as one of the app's own providers.
 *
 * With this in place the existing screens — details, sources and downloads — ask a
 * CloudStream extension exactly the way they ask a Nuvio or Stremio one. No screen is
 * changed: the app simply has one more provider to ask.
 */
class CloudStreamPlugin(
    private val provider: CloudStreamProviders.Provider
) : UniversalPlugin {

    override val name: String get() = provider.name
    override val mainUrl: String get() = provider.mainUrl
    override val supportedTypes: Set<MediaType>
        get() = setOf(MediaType.MOVIE, MediaType.TV_SERIES, MediaType.ANIME)

    override suspend fun getHomeCatalog(): List<CatalogRow> =
        CloudStreamAdapter.home(provider).mapNotNull { row ->
            val items = row.items.mapNotNull { toItem(it) }
            if (items.isEmpty()) null else CatalogRow(row.name, items, provider.name, "CLOUDSTREAM")
        }

    override suspend fun search(query: String): List<MediaItem> =
        CloudStreamAdapter.search(provider, query).mapNotNull { toItem(it) }

    override suspend fun getDetails(mediaItem: MediaItem): MediaDetail = MediaDetail(
        id = mediaItem.id,
        title = mediaItem.title,
        url = mediaItem.url,
        posterUrl = mediaItem.posterUrl,
        backdropUrl = mediaItem.backdropUrl,
        type = mediaItem.type,
        year = mediaItem.year,
        synopsis = null,
        provider = provider.name
    )

    override suspend fun getStreamLinks(episodeData: String): StreamResult {
        val url = CloudStreamMapper.splitId(episodeData)?.second ?: episodeData
        val links = CloudStreamAdapter.sources(provider, url)
        return StreamResult(
            streams = links.map { link ->
                StreamSource(
                    url = link.url,
                    serverName = provider.name,
                    resolutionLabel = link.quality ?: "Auto",
                    isM3u8 = link.url.contains(".m3u8", true)
                )
            }
        )
    }

    private fun toItem(item: CloudStreamAdapter.Item): MediaItem? {
        if (item.url.isBlank()) return null
        return MediaItem(
            id = CloudStreamMapper.mediaId(provider.name, item.url),
            title = item.title,
            url = item.url,
            posterUrl = item.poster,
            type = MediaType.MOVIE,
            provider = provider.name
        )
    }
}
