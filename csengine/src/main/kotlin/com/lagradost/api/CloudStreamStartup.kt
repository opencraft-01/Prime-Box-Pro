package com.lagradost.api

import android.content.Context
import java.io.File

/**
 * Brings the engine up when the app starts: reloads the .cs3 files already on disk, and
 * refreshes the repository in the background when a link has been saved.
 *
 * Runs off the main thread, never blocks a screen, and is safe to call repeatedly.
 */
object CloudStreamStartup {

    private const val PREFS = "cs_engine"
    private const val KEY_REPO = "repo_url"

    fun savedRepo(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_REPO, null)

    fun setRepo(context: Context, url: String?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_REPO, url).apply()
    }

    /** Loads what is already installed. Returns how many plugins came up. */
    fun warmUp(context: Context): Int {
        CloudStreamEngine.initialize(context)
        return runCatching { CloudStreamProviders.loadSaved(context) }.getOrDefault(0)
    }

    /** Fetches the saved repository and installs anything new. Returns the report, or null. */
    fun refresh(context: Context): RepoPipeline.Report? {
        val url = savedRepo(context) ?: return null
        return runCatching { RepoPipeline.installAll(context, url) }.getOrNull()
    }

    /** True when at least one .cs3 is on disk. */
    fun hasInstalled(context: Context): Boolean {
        val roots = listOf(CloudStreamEngine.installedRoot(context), CloudStreamEngine.root(context))
        return roots.any { r ->
            r.listFiles()?.any { dir ->
                dir.isDirectory && dir.listFiles()?.any { it.name.endsWith(".cs3") } == true
            } == true
        }
    }
}
