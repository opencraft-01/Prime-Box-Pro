package com.primebox.app.pro.core.streams

import com.primebox.app.pro.core.js.PluginRuntimeResult
import com.primebox.app.pro.core.js.PluginScraper
import com.primebox.app.pro.core.model.StreamContainer

private val QUALITY_BRAND_NOISE_REGEX =
    Regex("""(?i)\b(?:4khdhub|ds4k|4k\s*remaster(?:ed)?|hdr10\+?|hdr|hdrip|hdts|hdtv|hdtc|hdcam)\b""")

internal fun parseNormalizedStreamQuality(
    explicitQuality: String?,
    vararg fallbackTexts: String?
): String? {
    fun matchQualityFromText(text: String, allowBareAuto: Boolean): String? {
        if (text.isBlank()) return null
        val lower = text.lowercase()
        when {
            Regex("""\b2160p?\b""").containsMatchIn(lower) -> return "4K 2160p"
            Regex("""\b1440p?\b""").containsMatchIn(lower) -> return "1440p 2K"
            Regex("""\b1080p?\b""").containsMatchIn(lower) -> return "1080p FHD"
            Regex("""\b720p?\b""").containsMatchIn(lower) -> return "720p HD"
            Regex("""\b(?:576|480|360)p?\b""").containsMatchIn(lower) -> return "480p SD"
        }
        val stripped = text.replace(QUALITY_BRAND_NOISE_REGEX, " ").lowercase()
        return when {
            Regex("""\b(?:4k|uhd)\b""").containsMatchIn(stripped) -> "4K 2160p"
            Regex("""\b2k\b""").containsMatchIn(stripped) -> "1440p 2K"
            Regex("""\bfhd\b""").containsMatchIn(stripped) -> "1080p FHD"
            Regex("""\bhd\b""").containsMatchIn(stripped) -> "720p HD"
            Regex("""\bsd\b""").containsMatchIn(stripped) -> "480p SD"
            allowBareAuto && Regex("""\bauto\b""").containsMatchIn(stripped) -> "Adaptive Stream"
            else -> null
        }
    }

    val cleanExplicit = explicitQuality?.trim()?.takeIf { it.isNotBlank() && !it.equals("Auto", ignoreCase = true) }
    if (cleanExplicit != null) {
        matchQualityFromText(cleanExplicit, allowBareAuto = false)?.let { return it }
    }
    val combined = fallbackTexts.filterNotNull().joinToString(" ")
    return matchQualityFromText(combined, allowBareAuto = true)
}

fun PluginRuntimeResult.toStreamItem(
    scraper: PluginScraper,
    addonName: String = scraper.name,
    addonId: String = "plugin:${scraper.id}",
    originalLanguage: String? = null
): StreamItem {
    val combinedText = listOfNotNull(title, name, description, rawTitle, size).joinToString(" ")
    val detectedQuality = parseNormalizedStreamQuality(quality, combinedText)

    val effectiveTypeHint = streamType ?: type
    val isTorrent = url.startsWith("magnet:", ignoreCase = true) ||
            url.startsWith("torrent://", ignoreCase = true) ||
            url.startsWith("torrent:", ignoreCase = true) ||
            !infoHash.isNullOrBlank() ||
            effectiveTypeHint?.equals("torrent", ignoreCase = true) == true ||
            effectiveTypeHint?.equals("p2p", ignoreCase = true) == true

    val cleanQuality = detectedQuality
        ?: quality?.ifBlank { null }
        ?: if (isTorrent) "Torrent" else "Direct Stream"

    // Extract clean file size (avoid multiline strings from torrent descriptions)
    val sizeRegex = Regex("""(?:💾|size:?|\b)(\d+(?:\.\d+)?\s*(?:GB|MB|GiB|MiB|KB|KiB))\b""", RegexOption.IGNORE_CASE)
    val cleanSize = if (!size.isNullOrBlank() && size.length <= 25 && !size.contains("\n")) {
        size.trim()
    } else {
        val match = sizeRegex.find(listOfNotNull(size, title, name, description).joinToString(" "))
        match?.groupValues?.get(1)?.trim() ?: size?.lineSequence()?.firstOrNull { it.isNotBlank() }?.trim()
    }

    // Extract seeders count if not directly provided
    val seedersRegex = Regex("""(?:👤|👥|seeds?:?|seeders?:?)\s*(\d+)""", RegexOption.IGNORE_CASE)
    val parsedSeeders = seeders?.takeIf { it > 0 } ?: run {
        val match = seedersRegex.find(listOfNotNull(title, name, description, size).joinToString(" "))
        match?.groupValues?.get(1)?.toIntOrNull()
    }

    val subtitleParts = listOfNotNull(
        scraper.name.takeIf { it.isNotBlank() },
        cleanQuality.takeIf { it.isNotBlank() },
        cleanSize?.takeIf { it.isNotBlank() },
        parsedSeeders?.takeIf { it > 0 }?.let { "$it seeds" },
        language?.takeIf { it.isNotBlank() }
    )
    val finalDescription = description?.trim()?.takeIf { it.isNotBlank() }
        ?: subtitleParts.joinToString(" • ").ifBlank { null }

    val cleanHeaders = headers
        .orEmpty()
        .mapNotNull { (key, value) ->
            val headerName = key.trim()
            val headerValue = value.trim()
            if (headerName.isBlank() || headerValue.isBlank() || headerName.equals("Range", ignoreCase = true)) {
                null
            } else {
                headerName to headerValue
            }
        }
        .toMap()

    val extSubs = subtitles?.map {
        StreamSubtitle(
            url = it.url,
            language = it.language,
            name = it.name,
            headers = it.headers
        )
    } ?: emptyList()

    val (cleanStreamUrl, combinedHeaders) = com.primebox.app.pro.core.network.PlayerPlaybackNetworking.extractUrlAndInlineHeaders(url, cleanHeaders)

    val (detectedStreamType, detectedContainer) = if (isTorrent) {
        Pair("torrent", StreamContainer.P2P)
    } else {
        StreamParser.detectContainer(cleanStreamUrl, rawTitle, effectiveTypeHint, format)
    }

    val magnet = if (cleanStreamUrl.startsWith("magnet:", ignoreCase = true)) {
        cleanStreamUrl
    } else if (!infoHash.isNullOrBlank()) {
        "magnet:?xt=urn:btih:$infoHash"
    } else if (cleanStreamUrl.startsWith("torrent://", ignoreCase = true) || cleanStreamUrl.startsWith("torrent:", ignoreCase = true)) {
        val raw = cleanStreamUrl.removePrefix("torrent://").removePrefix("TORRENT://")
            .removePrefix("torrent:").removePrefix("TORRENT:")
            .substringBefore('/').substringBefore('?').trim()
        if (raw.isNotEmpty()) "magnet:?xt=urn:btih:$raw" else null
    } else null

    val audioLangs = AudioLanguageDiscovery.parseAudioLanguagesFromMetadata(
        listOfNotNull(title, name, description, language, size).joinToString(" "),
        originalLanguage
    )

    val displayName = listOfNotNull(
        server?.trim()?.takeIf { it.isNotBlank() },
        subServer?.trim()?.takeIf { it.isNotBlank() && !it.equals(server?.trim(), ignoreCase = true) }
    ).joinToString(" › ").ifBlank { name ?: title }

    return StreamItem(
        name = displayName,
        title = title,
        description = finalDescription,
        filename = rawTitle,
        url = cleanStreamUrl,
        infoHash = infoHash,
        fileIdx = fileIdx,
        magnetUrl = magnet,
        seeders = parsedSeeders,
        peers = peers,
        quality = cleanQuality,
        size = cleanSize,
        sourceName = scraper.name,
        addonName = addonName,
        addonId = addonId,
        streamType = effectiveTypeHint?.trim()?.takeIf { it.isNotBlank() } ?: detectedStreamType,
        headers = combinedHeaders,
        externalSubtitles = extSubs,
        audioLanguages = audioLangs,
        container = detectedContainer,
        trackers = trackers.orEmpty(),
        subtitles = extSubs,
        server = server?.trim()?.takeIf { it.isNotBlank() },
        subServer = subServer?.trim()?.takeIf { it.isNotBlank() },
        isAdaptive = isAdaptive,
        hdrType = hdrType?.trim()?.takeIf { it.isNotBlank() },
        codec = codec?.trim()?.takeIf { it.isNotBlank() },
        audioFormat = audioFormat?.trim()?.takeIf { it.isNotBlank() },
        sourceType = sourceType?.trim()?.takeIf { it.isNotBlank() },
        tags = tags.orEmpty(),
        isOfficialProvider = scraper.isOfficialEuthopiar
    )
}

/**
 * 0 = Hindi, 1 = Bengali, 2 = English, 3 = multi-language, 4 = anything else.
 *
 * Multi is checked first: a "Hindi + English" file is a multi-audio source, not a Hindi one,
 * and it belongs below English. The audio language list is authoritative when the scraper
 * fills it; otherwise the name, title, description and source name are searched for the
 * language words, because most scrapers only write "Hindi" into the stream's label.
 */
fun StreamItem.languageRank(): Int {
    val langTokens = audioLanguages
        .map { it.trim().lowercase() }
        .filter { it.isNotBlank() }
        .map { it.substringBefore('-').substringBefore('_').trim() }
        .distinct()
    val blob = listOfNotNull(name, title, description, sourceName, filename)
        .joinToString(" ")
        .lowercase()

    fun tokenIs(vararg codes: String) = langTokens.any { it in codes }

    val hasHindi = tokenIs("hi", "hin", "hindi") ||
        blob.contains("hindi") || blob.contains("हिन्दी") || blob.contains("हिंदी")
    val hasBengali = tokenIs("bn", "ben", "ban", "bengali", "bangla") ||
        blob.contains("bengali") || blob.contains("bangla") || blob.contains("বাংলা")
    val hasEnglish = tokenIs("en", "eng", "english") || blob.contains("english")

    // "Multi", "Dual audio" or simply more than one real language in the list.
    val multiWord = Regex("""\b(multi|dual)(\s*audio)?\b""").containsMatchIn(blob)
    val multiToken = tokenIs("multi", "dual")
    val realLangs = langTokens.filterNot { it == "multi" || it == "dual" || it == "und" || it == "vostfr" }
    val namedLanguages = listOf(hasHindi, hasBengali, hasEnglish).count { it }
    val isMulti = multiWord || multiToken || realLangs.size >= 2 || namedLanguages >= 2

    return when {
        isMulti -> 3
        hasHindi -> 0
        hasBengali -> 1
        hasEnglish -> 2
        else -> 4
    }
}

/**
 * 0 = 4K, 1 = 2K/1440p, 2 = 1080p, 3 = 720p, 4 = 480p, 5 = unknown.
 * Highest quality first, so the best sources sit at the very top of the list.
 */
fun StreamItem.qualityPriority(): Int {
    val q = quality?.lowercase().orEmpty()
    return when {
        q.contains("2160") || q.contains("4k") || q.contains("uhd") -> 0
        q.contains("1440") || q.contains("2k") -> 1
        q.contains("1080") || q.contains("fhd") -> 2
        q.contains("720") -> 3
        q.contains("480") || q.contains("sd") -> 4
        else -> 5
    }
}

fun List<StreamItem>.sortedForGroupedDisplay(): List<StreamItem> =
    sortedWith(
        // Best first: Hindi at the very top, then Bengali, then English, then multi, then the
        // rest; inside a language 4K, 2K, 1080p, 720p, 480p, unknown.
        compareBy<StreamItem> { it.languageRank() }
        .thenBy { it.qualityPriority() }
        .thenByDescending { it.matchScore >= 0.80 }
         .thenByDescending { it.matchScore }
         .thenByDescending { it.seeders ?: 0 }
         .thenBy { it.sourceName.orEmpty().lowercase() }
    )
