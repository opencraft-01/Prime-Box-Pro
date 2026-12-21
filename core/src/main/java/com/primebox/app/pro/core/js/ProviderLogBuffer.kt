package com.primebox.app.pro.core.js

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * FR-7: a small in-memory ring of what each provider did, so a failure can be explained
 * instead of guessed. Query strings are stripped so tokens never land in the log.
 */
object ProviderLogBuffer {

    private const val MAX_LINES = 500
    private val lines = ArrayDeque<String>()
    private val stamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)

    @Synchronized
    fun record(
        providerId: String,
        status: ProviderStatus,
        elapsedMs: Long,
        requests: Int = 0,
        streams: Int = 0,
        detail: String? = null
    ) {
        val line = buildString {
            append(stamp.format(Date()))
            append(" | ").append(providerId)
            append(" | ").append(status.name)
            append(" | ").append(elapsedMs).append("ms")
            append(" | ").append(requests).append(" req")
            append(" | ").append(streams).append(" streams")
            if (!detail.isNullOrBlank()) append(" | ").append(redact(detail))
        }
        lines.addLast(line)
        while (lines.size > MAX_LINES) lines.removeFirst()
    }

    /** Removes query strings and anything that looks like a credential. */
    fun redact(text: String): String {
        var out = text.substringBefore("?").let { head ->
            if (text.contains("?")) "$head?[redacted]" else head
        }
        out = out.replace(Regex("(?i)(token|key|sig|auth|password)=[^&\\s]+"), "$1=[redacted]")
        return out.take(200)
    }

    @Synchronized
    fun snapshot(): List<String> = lines.toList()

    @Synchronized
    fun asText(): String = lines.joinToString("\n")

    @Synchronized
    fun clear() = lines.clear()
}
