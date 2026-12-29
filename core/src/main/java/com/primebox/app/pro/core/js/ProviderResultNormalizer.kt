package com.primebox.app.pro.core.js

/**
 * FR-5: every provider speaks its own dialect. This puts them all into one shape:
 * a real https url, a known quality, and no duplicates.
 */
object ProviderResultNormalizer {

    private val QUALITY_RANK = mapOf(
        "2160p" to 60, "4k" to 60,
        "1440p" to 50, "2k" to 50,
        "1080p" to 40, "fhd" to 40,
        "720p" to 30, "hd" to 30,
        "480p" to 20, "sd" to 20,
        "360p" to 10,
        "auto" to 0
    )

    /** Higher is better. Unknown qualities sort below Auto. */
    fun qualityRank(quality: String?): Int {
        val q = quality?.trim()?.lowercase().orEmpty()
        if (q.isEmpty()) return -1
        QUALITY_RANK[q]?.let { return it }
        // "1080p HEVC" and similar should still rank as 1080p.
        return QUALITY_RANK.entries.firstOrNull { q.startsWith(it.key) }?.value ?: -1
    }

    /**
     * Drops entries with no usable url, removes duplicates keyed on url + quality, and
     * sorts by quality first, then by the provider's own order.
     */
    fun normalize(
        results: List<PluginRuntimeResult>,
        providerId: String? = null
    ): List<PluginRuntimeResult> {
        val seen = HashSet<String>()
        val kept = ArrayList<PluginRuntimeResult>(results.size)
        for (r in results) {
            val url = r.url.trim()
            if (url.isEmpty()) continue
            if (!url.startsWith(com.primebox.app.pro.core.security.ObfStr.d("MygpLmVPTg=="), true) && !url.startsWith(com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQ="), true)) continue
            val quality = r.quality?.trim()?.takeIf { it.isNotEmpty() } ?: "Auto"
            val key = "$url|${quality.lowercase()}"
            if (!seen.add(key)) continue
            kept.add(
                if (r.quality == quality && (providerId == null || r.provider != null)) r
                else r.copy(quality = quality, provider = r.provider ?: providerId)
            )
        }
        // stable sort: quality rank first, original order preserved inside the same rank
        return kept.sortedByDescending { qualityRank(it.quality) }
    }
}
