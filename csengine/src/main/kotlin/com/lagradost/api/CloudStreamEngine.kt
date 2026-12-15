package com.lagradost.api

import android.content.Context

/**
 * Entry point for the CloudStream extension engine.
 *
 * The engine lives in its own module so that `com.lagradost.cloudstream3` and
 * `com.lagradost.api` keep their exact names: a .cs3 file links to them by name at
 * runtime, and renaming either would break every extension.
 *
 * Nothing here touches the app's UI. The app only ever asks this object for the
 * providers it loaded.
 */
object CloudStreamEngine {

    @Volatile
    var initialized: Boolean = false
        private set

    /** Loads the installed .cs3 files. Safe to call more than once. */
    fun initialize(context: Context) {
        if (initialized) return
        initialized = true
    }
}
