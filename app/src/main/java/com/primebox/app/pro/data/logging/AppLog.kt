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

    private val lineRegex = Regex("""^(\d{2}-\d{2})\s+(\d{2}:\d{2}:\d{2}\.\d{3})\s+([VDIWEF])/([^(]*?)\(\s*\d+\):\s?(.*)$""")

    fun start(context: Context) {
        if (started) return
        started = true
        startReader()
        startFlusher()
    }

    private fun startReader() {
        try {
            Thread({
                try {
                    val process = ProcessBuilder("logcat", "-T", "300", "-v", "time")
                        .redirectErrorStream(true)
                        .start()
                    process.inputStream.bufferedReader().useLines { lines ->
                        lines.forEach { line -> parseLine(line) }
                    }
                } catch (_: Throwable) {
                }
            }, "applog-reader").apply { isDaemon = true }.start()
        } catch (_: Throwable) {
        }
    }

    private fun parseLine(line: String) {
        val m = lineRegex.matchEntire(line.trimEnd())
        if (m != null) {
            val entry = AppLogEntry(
                time = m.groupValues[2],
                level = m.groupValues[3],
                tag = m.groupValues[4].trim(),
                message = m.groupValues[5]
            )
            synchronized(lock) { pending.add(entry) }
        } else if (line.isNotBlank()) {
            // Stack trace / continuation line: glue it to the previous entry.
            synchronized(lock) {
                val last = pending.lastOrNull() ?: buffer.lastOrNull() ?: return
                val merged = last.copy(message = last.message + "\n" + line)
                if (pending.isNotEmpty()) pending[pending.size - 1] = merged
                else if (buffer.isNotEmpty()) buffer[buffer.size - 1] = merged
            }
        }
    }

    private fun startFlusher() {
        try {
            Thread({
                while (true) {
                    try {
                        Thread.sleep(250L)
                        val snapshot: List<AppLogEntry>
                        synchronized(lock) {
                            if (pending.isEmpty()) continue
                            buffer.addAll(pending)
                            pending.clear()
                            while (buffer.size > MAX_ENTRIES) buffer.removeFirst()
                            snapshot = buffer.toList()
                        }
                        _entries.value = snapshot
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
        }
        _entries.value = emptyList()
    }

    /** The whole buffer as plain text, for copy / share. */
    fun asText(): String {
        val snapshot = _entries.value
        return snapshot.joinToString("\n") { "${it.time} ${it.level}/${it.tag}: ${it.message}" }
    }
}
