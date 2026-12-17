package com.primebox.app.pro.download

/** A parsed `Content-Range: bytes start-end/total` header. */
data class ContentRange(val start: Long, val end: Long, val total: Long) {
    val length: Long get() = end - start + 1L
}

/**
 * Pure helpers for the Ultra Download Engine. Kept free of Android types so they can be
 * unit tested on the JVM.
 */
object DownloadMath {

    private val RANGE_RE = Regex("""bytes\s+(\d+)-(\d+)/(\d+)""", RegexOption.IGNORE_CASE)

    /**
     * Parses a Content-Range header. Returns null for anything malformed, for a wildcard
     * total, or for an end that is before the start.
     */
    fun parseContentRange(value: String?): ContentRange? {
        val raw = value?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val match = RANGE_RE.find(raw) ?: return null
        val start = match.groupValues[1].toLongOrNull() ?: return null
        val end = match.groupValues[2].toLongOrNull() ?: return null
        val total = match.groupValues[3].toLongOrNull() ?: return null
        if (total <= 0L) return null
        if (start < 0L || end < start || end >= total) return null
        return ContentRange(start, end, total)
    }

    /**
     * Splits a file into inclusive, non-overlapping ranges of [chunkSize] bytes.
     * The last range is shorter when the size does not divide evenly.
     */
    fun planRanges(total: Long, chunkSize: Long): List<LongRange> {
        if (total <= 0L || chunkSize <= 0L) return emptyList()
        val out = ArrayList<LongRange>(((total - 1L) / chunkSize + 1L).toInt())
        var start = 0L
        while (start < total) {
            val end = minOf(total - 1L, start + chunkSize - 1L)
            out.add(start..end)
            start = end + 1L
        }
        return out
    }

    /**
     * Retry-After is either a number of seconds or an HTTP date. Returns milliseconds to
     * wait, clamped to [0, 30s]; 0 means "no instruction from the server".
     */
    fun parseRetryAfterMs(value: String?, nowMs: Long = System.currentTimeMillis()): Long {
        val raw = value?.trim().orEmpty()
        if (raw.isEmpty()) return 0L
        raw.toLongOrNull()?.let { return (it * 1000L).coerceIn(0L, 30_000L) }
        return try {
            val fmt = java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", java.util.Locale.US)
            val whenMs = fmt.parse(raw)?.time ?: return 0L
            (whenMs - nowMs).coerceIn(0L, 30_000L)
        } catch (_: Exception) {
            0L
        }
    }
}
