package com.lagradost.api

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/**
 * Entry point and storage layout for the CloudStream (.cs3) extension engine.
 *
 * Keeps `com.lagradost.*` package names intact so compiled `.cs3` extensions resolve
 * expected host symbols. Uses app-private storage matching PRD v2.0 §8.3 and includes
 * crash-loop Safe Mode tracking matching §5.3.
 */
object CloudStreamEngine {

    sealed class State {
        object Idle : State()
        data class Loading(val message: String) : State()
        data class Ready(val installed: Int, val failed: Int, val safeMode: Boolean = false) : State()
        data class Failed(val reason: String) : State()
    }

    /** Optional host logging sink (bypasses R8 stripping of android.util.Log in release builds). */
    @Volatile
    var logSink: ((level: String, category: String, extensionId: String, message: String) -> Unit)? = null

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state

    @Volatile
    var initialized: Boolean = false
        private set

    /** Root directory: `files/cloudstream/`. */
    fun root(context: Context): File =
        File(context.filesDir, "cloudstream").apply { mkdirs() }

    fun repoCacheDir(context: Context): File =
        File(root(context), "repository_cache").apply { mkdirs() }

    fun extensionsDir(context: Context): File =
        File(root(context), "extensions").apply { mkdirs() }

    fun installedRoot(context: Context): File =
        File(extensionsDir(context), "installed").apply { mkdirs() }

    fun stagingDir(context: Context): File =
        File(extensionsDir(context), "staging").apply { mkdirs() }

    fun backupsDir(context: Context): File =
        File(extensionsDir(context), "backups").apply { mkdirs() }

    fun diagnosticsDir(context: Context): File =
        File(root(context), "diagnostics").apply { mkdirs() }

    fun logsDir(context: Context): File =
        File(root(context), "logs").apply { mkdirs() }

    /** Directory holding installed `.cs3` files for one repository. */
    fun repoDir(context: Context, repoUrl: String): File =
        File(installedRoot(context), sanitize(repoUrl)).apply { mkdirs() }

    /** Legacy flat repo dir helper kept for backward migration lookups. */
    fun legacyRepoDir(context: Context, repoUrl: String): File =
        File(root(context), sanitize(repoUrl))

    /** A filesystem-safe, stable name for a repository or extension. */
    fun sanitize(name: String): String =
        name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120)

    private fun crashMarkerFile(context: Context): File =
        File(diagnosticsDir(context), "loading_marker.txt")

    private fun crashCountFile(context: Context): File =
        File(diagnosticsDir(context), "crash_count.txt")

    /**
     * Checks at startup if the previous launch died while loading an extension.
     * Two consecutive crashes trigger Safe Mode and disable the suspect extension.
     */
    fun checkCrashLoopOnStart(context: Context): String? {
        val marker = crashMarkerFile(context)
        if (!marker.exists()) {
            runCatching { crashCountFile(context).delete() }
            return null
        }
        val suspect = runCatching { marker.readText(Charsets.UTF_8).trim() }.getOrNull().orEmpty()
        runCatching { marker.delete() }
        val countFile = crashCountFile(context)
        val count = (runCatching { countFile.readText(Charsets.UTF_8).trim().toInt() }.getOrDefault(0)) + 1
        runCatching { countFile.writeText(count.toString(), Charsets.UTF_8) }
        if (count >= 2 && suspect.isNotBlank()) {
            CloudStreamSettings.setSafeMode(context, true)
            CloudStreamSettings.setPluginEnabled(context, suspect, false)
            recordDiagnostic(context, suspect, "SAFE_MODE", "Disabled after $count consecutive load crashes")
            return suspect
        }
        return suspect.ifBlank { null }
    }

    /** Writes a marker before loading an extension so a crash can be attributed on next launch. */
    fun markLoading(context: Context, internalName: String) {
        runCatching { crashMarkerFile(context).writeText(internalName, Charsets.UTF_8) }
    }

    /** Clears the marker after an extension finishes loading cleanly (or fails gracefully). */
    fun clearLoading(context: Context) {
        runCatching { crashMarkerFile(context).delete() }
        runCatching { crashCountFile(context).delete() }
    }

    /** Appends a compact diagnostic line to `cloudstream/diagnostics/events.log` (capped). */
    fun recordDiagnostic(context: Context, extensionId: String, category: String, message: String) {
        runCatching {
            val file = File(diagnosticsDir(context), "events.log")
            val ts = System.currentTimeMillis()
            val cleanMsg = message.replace('\n', ' ').replace('\r', ' ').take(400)
            Log.w("PB/CS3", "[$category] $extensionId: $cleanMsg")
            runCatching { logSink?.invoke("W", category, extensionId, cleanMsg) }
            file.appendText("$ts [$category] $extensionId: $cleanMsg\n", Charsets.UTF_8)
            if (file.length() > 256 * 1024L) {
                val tail = file.readLines(Charsets.UTF_8).takeLast(400)
                file.writeText(tail.joinToString("\n") + "\n", Charsets.UTF_8)
            }
        }
    }

    /** Emits a structured CS3 diagnostic event to the host sink (survives R8 Log stripping). */
    fun logEvent(level: String, category: String, extensionId: String, message: String) {
        val cleanMsg = message.replace('\n', ' ').replace('\r', ' ').take(400)
        runCatching { logSink?.invoke(level, category, extensionId, cleanMsg) }
    }

    fun updateState(newState: State) {
        _state.value = newState
    }

    fun initialize(context: Context) {
        if (initialized) return
        initialized = true
        repoCacheDir(context)
        installedRoot(context)
        stagingDir(context)
        backupsDir(context)
        diagnosticsDir(context)
        logsDir(context)
        // Clean orphaned staging files from interrupted installs.
        runCatching { stagingDir(context).listFiles()?.forEach { it.delete() } }
        val suspect = checkCrashLoopOnStart(context)
        if (suspect != null && CloudStreamSettings.isSafeMode(context)) {
            _state.value = State.Ready(installed = 0, failed = 1, safeMode = true)
        }
    }
}
