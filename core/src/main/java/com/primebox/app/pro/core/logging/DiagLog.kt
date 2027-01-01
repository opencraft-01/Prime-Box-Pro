package com.primebox.app.pro.core.logging

import android.util.Log
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogArea {
    APP,
    SOURCES,
    PLAYER,
    DOWNLOAD,
    PLUGIN,
    NETWORK,
    UPDATE,
    UI
}

enum class LogLevel(val code: String) {
    V("V"),
    D("D"),
    I("I"),
    W("W"),
    E("E"),
    F("F")
}

data class DiagEvent(
    val time: String,
    val area: LogArea,
    val level: LogLevel,
    val tag: String,
    val message: String,
    val detail: String? = null
)

/**
 * Shared app-level structured logging API accessible from both :core and :app.
 * Every event is sanitized, sent to android.util.Log under tag "PB/<AREA>",
 * and forwarded directly to any registered in-app sink (AppLog).
 */
object DiagLog {

    const val TAG_PREFIX = "PB/"

    @Volatile
    var sink: ((DiagEvent) -> Unit)? = null

    private val timeFormat = ThreadLocal.withInitial {
        SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    }

    private val queryTokenRegex = Regex(
        """(?i)(token|access_token|key|api_key|apikey|sig|signature|auth|authorization|password|pass|secret|cookie|expires|x-amz-[a-z0-9-]+|x-goog-[a-z0-9-]+)=[^&\s]+"""
    )
    private val urlRegex = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE)
    private val authHeaderValueRegex = Regex(
        """(?i)(authorization\s*[:=]\s*(?:bearer\s+|basic\s+)?)[^\s,;]+"""
    )
    private val bearerRegex = Regex("""(?i)\bbearer\s+[a-z0-9\-._~+/]+=*""")

    fun event(
        area: LogArea,
        level: LogLevel,
        message: String,
        detail: String? = null
    ) {
        val safeMsg = redact(message)
        val safeDetail = detail?.takeIf { it.isNotBlank() }?.let { redact(it) }
        val combined = if (safeDetail != null) "$safeMsg | $safeDetail" else safeMsg
        val tag = "$TAG_PREFIX${area.name}"

        try {
            when (level) {
                LogLevel.V -> Log.v(tag, combined)
                LogLevel.D -> Log.d(tag, combined)
                LogLevel.I -> Log.i(tag, combined)
                LogLevel.W -> Log.w(tag, combined)
                LogLevel.E -> Log.e(tag, combined)
                LogLevel.F -> Log.wtf(tag, combined)
            }
        } catch (_: Throwable) {
            // JVM unit test / non-Android environment safety
        }

        val currentSink = sink
        if (currentSink != null) {
            try {
                val time = timeFormat.get()?.format(Date()) ?: "00:00:00.000"
                currentSink(
                    DiagEvent(
                        time = time,
                        area = area,
                        level = level,
                        tag = tag,
                        message = safeMsg,
                        detail = safeDetail
                    )
                )
            } catch (_: Throwable) {
            }
        }
    }

    /** Returns only scheme/host (never path query signatures or tokens). */
    fun safeHost(rawUrl: String?): String {
        if (rawUrl.isNullOrBlank()) return "none"
        val trimmed = rawUrl.trim()
        if (trimmed.startsWith("magnet:", ignoreCase = true)) return "magnet"
        if (trimmed.startsWith("torrent:", ignoreCase = true)) return "torrent"
        if (trimmed.startsWith("file://", ignoreCase = true) || trimmed.startsWith("/")) return "local-file"
        return try {
            val uri = URI(trimmed)
            uri.host?.takeIf { it.isNotBlank() } ?: trimmed.substringBefore('?').substringBefore('#').take(48)
        } catch (_: Throwable) {
            trimmed.substringAfter("://", trimmed)
                .substringBefore('/')
                .substringBefore('?')
                .substringBefore('#')
                .take(48)
                .ifBlank { "unknown" }
        }
    }

    /** Returns only header NAMES sorted, never header values (no Authorization tokens). */
    fun headerNames(headers: Map<String, String>?): String {
        if (headers.isNullOrEmpty()) return "none"
        return headers.keys.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted().joinToString(",")
            .ifBlank { "none" }
    }

    /** Removes query strings, tokens, and Authorization header values from arbitrary text. */
    fun redact(text: String): String {
        if (text.isBlank()) return text
        var out = urlRegex.replace(text) { m ->
            val raw = m.value
            val qIdx = raw.indexOf('?')
            if (qIdx >= 0) "${raw.substring(0, qIdx)}?[redacted]" else raw
        }
        out = queryTokenRegex.replace(out, "$1=[redacted]")
        out = authHeaderValueRegex.replace(out, "$1[redacted]")
        out = bearerRegex.replace(out, "Bearer [redacted]")
        return if (out.length > 600) out.take(600) + "..." else out
    }
}
