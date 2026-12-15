package com.lagradost.api

/**
 * Turns what a CloudStream extension returns into plain values the app already understands.
 *
 * The tables follow the PRD: a Movie type is a movie, a series type is a series, anime is
 * anime, live is live, and anything the app has no slot for is skipped rather than guessed.
 */
object CloudStreamMapper {

    enum class Kind { MOVIE, TV_SERIES, ANIME, LIVE_TV, SKIP }

    /** TvType name -> our kind. */
    fun kindOf(tvTypeName: String?): Kind = when (tvTypeName?.lowercase()) {
        "movie", "animemovie", "documentary", "others" -> Kind.MOVIE
        "tvseries", "asiandrama", "cartoon" -> Kind.TV_SERIES
        "anime", "ova" -> Kind.ANIME
        "live" -> Kind.LIVE_TV
        else -> Kind.SKIP
    }

    /** Readable quality for a source row, e.g. "1080p". */
    fun qualityLabel(height: Int?): String? = when {
        height == null || height <= 0 -> null
        height >= 2160 -> "4K"
        height >= 1080 -> "1080p"
        height >= 720 -> "720p"
        height >= 480 -> "480p"
        height >= 360 -> "360p"
        else -> "${height}p"
    }

    /** Episode label: "S2 E5" when both are known, "E5" when only the episode is. */
    fun episodeLabel(season: Int?, episode: Int?): String? = when {
        season != null && episode != null -> "S$season E$episode"
        episode != null -> "E$episode"
        season != null -> "S$season"
        else -> null
    }

    /** A stable id that cannot collide with the Nuvio or Stremio ids. */
    fun mediaId(internalName: String, url: String): String =
        "cs:$internalName:" + android.util.Base64.encodeToString(
            url.toByteArray(), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING
        )

    /** True when [id] was made by this engine. */
    fun isCloudStreamId(id: String?): Boolean = id?.startsWith("cs:") == true

    /** internalName and url back out of a media id. */
    fun splitId(id: String): Pair<String, String>? {
        if (!isCloudStreamId(id)) return null
        val parts = id.split(":", limit = 3)
        if (parts.size < 3) return null
        val url = runCatching {
            String(android.util.Base64.decode(parts[2], android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING))
        }.getOrNull() ?: return null
        return parts[1] to url
    }
}
