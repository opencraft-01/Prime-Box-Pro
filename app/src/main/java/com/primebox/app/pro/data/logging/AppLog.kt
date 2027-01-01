package com.primebox.app.pro.data.logging

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** One line of the live app log. */
data class AppLogEntry(
    val time: String,
    val level: String,
    val tag: String,
    val message: String
)

/**
 * Live developer log: streams `logcat` in real time into a ring buffer the App log screen
 * follows tail-style. Admin / developer only (the screen checks AdminGate).
 *
 * Two formats are accepted, because the line shape depends on the logcat flags:
 *  - threadtime: `01-01 10:43:42.257  1234  1250 I TagName : message`   (what we ask for)
 *  - time:       `01-01 10:43:42.257 I/TagName: message`                (fallback)
 * The old parser only matched a `TagName( 1234):` form that `-v time` never prints, so
 * every line was dropped and the App log screen stayed empty.
 */
object AppLog {

    private const val MAX_ENTRIES = 5000

    private val _entries = MutableStateFlow<List<AppLogEntry>>(emptyList())
    val entries: StateFlow<List<AppLogEntry>> = _entries

    @Volatile
    private var started = false

    private val pending = ArrayList<AppLogEntry>()
    private val buffer = ArrayDeque<AppLogEntry>()
    private val lock = Any()
    private var dirty = false

    // Used only by the reader thread: lets a restarted logcat resume without gaps or duplicates.
    private var lastStamp: String? = null
    private val linesAtLastStamp = HashMap<String, Int>()
    private var replay = HashMap<String, Int>()

    private val stampRegex = Regex("""^\d{2}-\d{2} \d{2}:\d{2}:\d{2}\.\d{3}""")
    private val headerSecretRegex =
        Regex("""(?i)\b(authorization|proxy-authorization|set-cookie|cookie|x-api-key)(["']?\s*[:=]\s*)[^\r\n]+""")
    private val paramSecretRegex =
        Regex("""(?i)([?&](?:token|access_token|auth|key|api_key|apikey|sig|signature|x-amz-signature|x-amz-credential|x-goog-signature)=)[^&\s"']+""")
    private val bearerRegex = Regex("""(?i)\b(bearer\s+)[A-Za-z0-9._~+/=-]{8,}""")

    /** `01-01 10:43:42.257  1234  1250 I TagName : message` */
    private val threadTimeRegex = Regex(
        """^(\d{2}-\d{2})\s+(\d{2}:\d{2}:\d{2}\.\d{3})\s+(\d+)\s+(\d+)\s+([VDIWEF])\s+(.*?)\s*:\s?(.*)$"""
    )

    /** `01-01 10:43:42.257 I/TagName: message` and the old `I/TagName( 1234): message` */
    private val timeRegex = Regex(
        """^(\d{2}-\d{2})\s+(\d{2}:\d{2}:\d{2}\.\d{3})\s+([VDIWEF])/([^(]*?)(?:\(\s*\d+\))?:\s?(.*)$"""
    )

    fun start(context: Context) {
        if (started) return
        started = true
        startReader()
        startFlusher()
    }

    private fun startReader() {
        try {
            Thread({
                // logcat can exit (buffer cleared, process killed): restart it so the log never stops.
                while (true) {
                    try {
                        replay = HashMap(linesAtLastStamp)
                        val since = lastStamp ?: "200"
                        val process = ProcessBuilder("logcat", "-T", since, "-v", "threadtime")
                            .redirectErrorStream(true)
                            .start()
                        process.inputStream.bufferedReader().useLines { lines ->
                            lines.forEach { line -> parseLine(line) }
                        }
                    } catch (_: Throwable) {
                    }
                    try {
                        Thread.sleep(1000L)
                    } catch (_: Throwable) {
                    }
                }
            }, "applog-reader").apply { isDaemon = true }.start()
        } catch (_: Throwable) {
        }
    }

    private fun parseLine(line: String) {
        val trimmed = line.trimEnd()
        if (trimmed.isBlank() || trimmed.startsWith("--------- ")) return
        if (isReplayed(trimmed)) return

        threadTimeRegex.matchEntire(trimmed)?.let { m ->
            synchronized(lock) {
                pending.add(
                    AppLogEntry(
                        time = m.groupValues[2],
                        level = m.groupValues[5],
                        tag = m.groupValues[6].trim(),
                        message = m.groupValues[7]
                    )
                )
                dirty = true
            }
            return
        }

        timeRegex.matchEntire(trimmed)?.let { m ->
            synchronized(lock) {
                pending.add(
                    AppLogEntry(
                        time = m.groupValues[2],
                        level = m.groupValues[3],
                        tag = m.groupValues[4].trim(),
                        message = m.groupValues[5]
                    )
                )
                dirty = true
            }
            return
        }

        // Stack trace / continuation line: glue it to the previous entry.
        synchronized(lock) {
            val last = pending.lastOrNull() ?: buffer.lastOrNull() ?: return
            val merged = last.copy(message = last.message + "\n" + trimmed)
            if (pending.isNotEmpty()) pending[pending.size - 1] = merged
            else if (buffer.isNotEmpty()) buffer[buffer.size - 1] = merged
            dirty = true
        }
    }

    /** True for a line that was already read before logcat restarted. */
    private fun isReplayed(line: String): Boolean {
        val stamp = stampRegex.find(line)?.value ?: return false
        val seen = replay[line] ?: 0
        if (seen > 0) {
            replay[line] = seen - 1
            return true
        }
        if (stamp != lastStamp) {
            lastStamp = stamp
            linesAtLastStamp.clear()
        }
        linesAtLastStamp[line] = (linesAtLastStamp[line] ?: 0) + 1
        return false
    }

    /** Masks credentials before log text leaves the app. */
    fun redact(text: String): String = text
        .replace(headerSecretRegex, "$1$2***")
        .replace(paramSecretRegex, "$1***")
        .replace(bearerRegex, "$1***")

    private fun startFlusher() {
        try {
            Thread({
                while (true) {
                    try {
                        Thread.sleep(250L)
                        val snapshot: List<AppLogEntry>? = synchronized(lock) {
                            if (pending.isEmpty() && !dirty) return@synchronized null
                            buffer.addAll(pending)
                            pending.clear()
                            dirty = false
                            while (buffer.size > MAX_ENTRIES) buffer.removeFirst()
                            buffer.toList()
                        }
                        if (snapshot != null) _entries.value = snapshot
                    } catch (_: Throwable) {
                    }
                }
            }, "applog-flusher").apply { isDaemon = true }.start()
        } catch (_: Throwable) {
        }
    }

    /** Hides everything logged so far; new lines keep arriving. */
    fun clear() {
        synchronized(lock) {
            buffer.clear()
            pending.clear()
            dirty = false
        }
        _entries.value = emptyList()
    }

    /** The given entries (default: whole buffer) as redacted plain text, for copy / export. */
    fun asText(list: List<AppLogEntry> = _entries.value): String =
        redact(list.joinToString("\n") { "${it.time} ${it.level}/${it.tag}: ${it.message}" })
}
