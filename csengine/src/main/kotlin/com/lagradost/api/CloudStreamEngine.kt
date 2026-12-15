package com.lagradost.api

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/**
 * Entry point for the CloudStream extension engine.
 *
 * The engine keeps `com.lagradost.cloudstream3` and `com.lagradost.api` at their exact
 * names: a .cs3 file links to them by name at runtime, so renaming either breaks every
 * extension. Nothing here touches the app's screens — the app only asks for the
 * providers that were loaded.
 */
object CloudStreamEngine {

    sealed class State {
        object Idle : State()
        data class Loading(val message: String) : State()
        data class Ready(val installed: Int, val failed: Int) : State()
        data class Failed(val reason: String) : State()
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state

    /** Root for everything the engine writes: one folder per repository. */
    fun root(context: Context): File =
        File(context.filesDir, "cloudstream").apply { mkdirs() }

    fun repoDir(context: Context, repoUrl: String): File =
        File(root(context), sanitize(repoUrl)).apply { mkdirs() }

    /** A .cs3 name that is safe on every filesystem, and stable for the same plugin. */
    fun sanitize(name: String): String =
        name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120)

    @Volatile
    var initialized: Boolean = false
        private set

    fun initialize(context: Context) {
        if (initialized) return
        initialized = true
    }
}
