package com.primebox.app.pro.data.logging

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.primebox.app.pro.core.logging.DiagEvent
import com.primebox.app.pro.core.logging.DiagLog
import com.primebox.app.pro.core.logging.LogArea
import com.primebox.app.pro.core.logging.LogLevel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** One line of the live app log. */
data class AppLogEntry(
    val time: String,
    val level: String,
    val tag: String,
    val message: String,
    val area: LogArea? = null
)

/**
 * Live developer log: streams `logcat` in real time, receives structured [DiagLog] events,
 * and captures uncaught fatal crashes into a 10,000-entry ring buffer the App log screen
 * follows tail-style. Admin / developer only (the screen checks AdminGate).
 *
 * Two logcat formats are accepted, because the line shape depends on the logcat flags:
 *  - threadtime: `01-01 10:43:42.257  1234  1250 I TagName : message`   (what we ask for)
 *  - time:       `01-01 10:43:42.257 I/TagName: message`                (fallback)
 */
object AppLog {

    private const val MAX_ENTRIES = 10000
    private const val MAX_PERSIST_ENTRIES = 3000
    private const val FLUSH_INTERVAL_MS = 150L
    private const val PERSIST_INTERVAL_MS = 3000L

    private val _entries = MutableStateFlow<List<AppLogEntry>>(emptyList())
    val entries: StateFlow<List<AppLogEntry>> = _entries

    @Volatile
    private var started = false

    @Volatile
    private var crashHandlerInstalled = false

    @Volatile
    private var persistFile: File? = null

    @Volatile
    private var lastPersistMs = 0L

    @Volatile
    private var cleared = false

    private val pending = ArrayList<AppLogEntry>()
    private val buffer = ArrayDeque<AppLogEntry>()
    private val lock = Any()
    private val wakeLock = Object()
    private var dirty = false
    private var persistDirty = false
    @Volatile
    private var urgentFlush = false

    /** `01-01 10:43:42.257  1234  1250 I TagName : message` */
    private val threadTimeRegex = Regex(
        """^(\d{2}-\d{2})\s+(\d{2}:\d{2}:\d{2}\.\d{3})\s+(\d+)\s+(\d+)\s+([VDIWEF])\s+(.*?)\s*:\s?(.*)$"""
    )

    /** `01-01 10:43:42.257 I/TagName: message` and the old `I/TagName( 1234): message` */
    private val timeRegex = Regex(
        """^(\d{2}-\d{2})\s+(\d{2}:\d{2}:\d{2}\.\d{3})\s+([VDIWEF])/([^(]*?)(?:\(\s*\d+\))?:\s?(.*)$"""
    )

    private val diagSink: (DiagEvent) -> Unit = { event ->
        val fullMsg = if (!event.detail.isNullOrBlank()) {
            "${event.message} | ${event.detail}"
        } else {
            event.message
        }
        val entry = AppLogEntry(
            time = event.time,
            level = event.level.code,
            tag = event.tag,
            message = fullMsg,
            area = event.area
        )
        enqueue(entry, urgent = event.level == LogLevel.E || event.level == LogLevel.F)
    }

    init {
        DiagLog.sink = diagSink
    }

    @Synchronized
    fun start(context: Context) {
        if (DiagLog.sink !== diagSink) {
            DiagLog.sink = diagSink
        }
        if (persistFile == null) {
            try {
                val appCtx = context.applicationContext ?: context
                val dir = File(appCtx.filesDir, "applog")
                if (!dir.exists()) dir.mkdirs()
                persistFile = File(dir, "last_session.tsv")
            } catch (_: Throwable) {
            }
        }
        if (!crashHandlerInstalled) {
            installCrashHandler()
        }
        if (started) return
        started = true
        Thread({ restorePersistedSnapshot() }, "applog-restore").apply { isDaemon = true }.start()
        startReader()
        startFlusher()
    }

    /**
     * Installs a chaining uncaught exception handler that synchronously records the fatal crash
     * and flushes `last_session.tsv` to disk before delegating to the previous handler.
     */
    private fun installCrashHandler() {
        try {
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                try {
                    val stack = DiagLog.redact(throwable.stackTraceToString())
                    val summary = "FATAL crash on thread '${thread.name}': ${throwable::class.simpleName}: ${throwable.message ?: "no message"}"
                    DiagLog.event(LogArea.APP, LogLevel.F, summary, stack)
                    val snapshot = synchronized(lock) {
                        buffer.addAll(pending)
                        pending.clear()
                        dirty = false
                        persistDirty = false
                        while (buffer.size > MAX_ENTRIES) buffer.removeFirst()
                        buffer.toList()
                    }
                    persistSnapshot(snapshot)
                } catch (_: Throwable) {
                }
                previous?.uncaughtException(thread, throwable)
            }
            crashHandlerInstalled = true
        } catch (_: Throwable) {
        }
    }

    private fun enqueue(entry: AppLogEntry, urgent: Boolean = false) {
        synchronized(lock) {
            pending.add(entry)
            dirty = true
            persistDirty = true
        }
        if (urgent) {
            urgentFlush = true
            synchronized(wakeLock) {
                wakeLock.notifyAll()
            }
        }
    }

    private fun startReader() {
        try {
            Thread({
                // logcat can exit (buffer cleared, process killed): restart it so the log never stops.
                while (true) {
                    try {
                        val process = ProcessBuilder("logcat", "-T", "200", "-v", "threadtime")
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

    private fun inferArea(tag: String): LogArea? {
        val t = tag.lowercase()
        return when {
            tag.startsWith(DiagLog.TAG_PREFIX) -> {
                val raw = tag.removePrefix(DiagLog.TAG_PREFIX)
                LogArea.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            }
            "player" in t || "exoplayer" in t || "mediacodec" in t || "audiotrack" in t || "subtitle" in t -> LogArea.PLAYER
            "download" in t -> LogArea.DOWNLOAD
            "streamsrepo" in t || "streamparser" in t || "stream" == t -> LogArea.SOURCES
            "plugin" in t || "provider" in t || "quickjs" in t || "addon" in t -> LogArea.PLUGIN
            "okhttp" in t || "dohdns" in t || "network" in t -> LogArea.NETWORK
            "update" in t -> LogArea.UPDATE
            "euthopiarapp" in t || "applog" in t -> LogArea.APP
            else -> null
        }
    }

    private fun parseLine(line: String) {
        val trimmed = line.trimEnd()
        if (trimmed.isBlank()) return

        threadTimeRegex.matchEntire(trimmed)?.let { m ->
            val tag = m.groupValues[6].trim()
            // Avoid duplicating structured DiagLog events that already went directly through diagSink.
            if (DiagLog.sink === diagSink && tag.startsWith(DiagLog.TAG_PREFIX)) return
            val level = m.groupValues[5]
            enqueue(
                AppLogEntry(
                    time = m.groupValues[2],
                    level = level,
                    tag = tag,
                    message = DiagLog.redact(m.groupValues[7]),
                    area = inferArea(tag)
                ),
                urgent = level == "E" || level == "F"
            )
            return
        }

        timeRegex.matchEntire(trimmed)?.let { m ->
            val tag = m.groupValues[4].trim()
            if (DiagLog.sink === diagSink && tag.startsWith(DiagLog.TAG_PREFIX)) return
            val level = m.groupValues[3]
            enqueue(
                AppLogEntry(
                    time = m.groupValues[2],
                    level = level,
                    tag = tag,
                    message = DiagLog.redact(m.groupValues[5]),
                    area = inferArea(tag)
                ),
                urgent = level == "E" || level == "F"
            )
            return
        }

        // Stack trace / unknown continuation line: glue it to the previous entry.
        val safeContinuation = DiagLog.redact(trimmed)
        synchronized(lock) {
            val last = pending.lastOrNull() ?: buffer.lastOrNull() ?: return
            val merged = last.copy(message = last.message + "\n" + safeContinuation)
            if (pending.isNotEmpty()) pending[pending.size - 1] = merged
            else if (buffer.isNotEmpty()) buffer[buffer.size - 1] = merged
            dirty = true
            persistDirty = true
        }
    }

    private fun startFlusher() {
        try {
            Thread({
                while (true) {
                    try {
                        synchronized(wakeLock) {
                            if (!urgentFlush) {
                                wakeLock.wait(FLUSH_INTERVAL_MS)
                            }
                            urgentFlush = false
                        }
                        val snapshot: List<AppLogEntry>?
                        val shouldPersist: Boolean
                        val now = System.currentTimeMillis()
                        synchronized(lock) {
                            if (pending.isEmpty() && !dirty) {
                                snapshot = null
                            } else {
                                buffer.addAll(pending)
                                pending.clear()
                                dirty = false
                                while (buffer.size > MAX_ENTRIES) buffer.removeFirst()
                                snapshot = buffer.toList()
                            }
                            shouldPersist = persistDirty && (now - lastPersistMs >= PERSIST_INTERVAL_MS)
                            if (shouldPersist) {
                                persistDirty = false
                                lastPersistMs = now
                            }
                        }
                        if (snapshot != null) {
                            _entries.value = snapshot
                        }
                        if (shouldPersist) {
                            persistSnapshot(snapshot ?: synchronized(lock) { buffer.toList() })
                        }
                    } catch (_: Throwable) {
                    }
                }
            }, "applog-flusher").apply { isDaemon = true }.start()
        } catch (_: Throwable) {
        }
    }

    private fun persistSnapshot(entries: List<AppLogEntry>) {
        val file = persistFile ?: return
        try {
            val tail = if (entries.size > MAX_PERSIST_ENTRIES) {
                entries.subList(entries.size - MAX_PERSIST_ENTRIES, entries.size)
            } else entries
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.bufferedWriter(Charsets.UTF_8).use { writer ->
                for (e in tail) {
                    val escapedMsg = e.message.replace("\t", " ").replace("\n", "\\n")
                    val escapedTag = e.tag.replace("\t", " ").replace("\n", " ")
                    writer.write("${e.time}\t${e.level}\t${e.area?.name.orEmpty()}\t$escapedTag\t$escapedMsg\n")
                }
            }
            if (file.exists()) file.delete()
            tmp.renameTo(file)
        } catch (_: Throwable) {
        }
    }

    private fun restorePersistedSnapshot() {
        val file = persistFile ?: return
        if (!file.exists()) return
        try {
            val restored = ArrayList<AppLogEntry>()
            file.bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { raw ->
                    val parts = raw.split('\t', limit = 5)
                    if (parts.size == 5) {
                        val area = parts[2].takeIf { it.isNotBlank() }?.let { name ->
                            LogArea.entries.firstOrNull { it.name == name }
                        }
                        restored.add(
                            AppLogEntry(
                                time = parts[0],
                                level = parts[1],
                                tag = parts[3],
                                message = parts[4].replace("\\n", "\n"),
                                area = area
                            )
                        )
                    }
                }
            }
            if (restored.isNotEmpty()) {
                val mergedSnapshot = synchronized(lock) {
                    if (cleared) return
                    val combined = (restored.takeLast(MAX_PERSIST_ENTRIES) + buffer).takeLast(MAX_ENTRIES)
                    buffer.clear()
                    buffer.addAll(combined)
                    buffer.toList()
                }
                _entries.value = mergedSnapshot
            }
        } catch (_: Throwable) {
        }
    }

    /** Hides everything logged so far; new lines keep arriving. */
    fun clear() {
        synchronized(lock) {
            cleared = true
            buffer.clear()
            pending.clear()
            dirty = false
            persistDirty = false
        }
        _entries.value = emptyList()
        try {
            persistFile?.delete()
        } catch (_: Throwable) {
        }
    }

    /** Builds a concise device + app diagnostic header for copied, exported, or shared logs. */
    fun buildDiagnosticHeader(context: Context, list: List<AppLogEntry>): String {
        val (verName, verCode) = try {
            val pkg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkg.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pkg.versionCode.toLong()
            }
            (pkg.versionName ?: "unknown") to code
        } catch (_: Throwable) {
            "unknown" to -1L
        }

        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US).format(Date())
        val errors = list.count { it.level == "E" || it.level == "F" }
        val warns = list.count { it.level == "W" }
        val areaSummary = LogArea.entries
            .mapNotNull { area ->
                val count = list.count { it.area == area }
                if (count > 0) "${area.name}=$count" else null
            }
            .joinToString(", ")
            .ifBlank { "none" }

        return buildString {
            appendLine("=== PrimeBox Pro Diagnostic Log ===")
            appendLine("Generated: $timestamp")
            appendLine("App: versionName=$verName versionCode=$verCode")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
            appendLine("Counts: total=${list.size}, errors=$errors, warnings=$warns")
            appendLine("Areas: $areaSummary")
            appendLine("===================================")
        }
    }

    /** Format any list of log entries as plain text, for copy / export / share. */
    fun formatEntries(list: List<AppLogEntry>): String {
        return list.joinToString("\n") { e ->
            val areaPart = e.area?.let { " [${it.name}]" }.orEmpty()
            "${e.time} ${e.level}/${e.tag}$areaPart: ${e.message}"
        }
    }

    /** Format diagnostic header + entries for full bug reporting via copy / export / share. */
    fun formatReport(context: Context, list: List<AppLogEntry>): String {
        return buildDiagnosticHeader(context, list) + formatEntries(list)
    }

    /** The whole buffer as plain text, for copy / share. */
    fun asText(): String = formatEntries(_entries.value)
}
