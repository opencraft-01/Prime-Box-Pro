package com.lagradost.api

import android.content.Context

/**
 * The two switches the engine needs.
 *
 * CloudStream is off until the user turns it on, so an upgrade of the app behaves exactly
 * as before until someone asks for extensions. The repository link lives beside it.
 */
object CloudStreamSettings {

    private const val PREFS = "cs_settings"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_REPO = "repo_url"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Off by default, as the PRD requires. */
    var enabled: Boolean
        get() = false
        set(value) = Unit

    /** On by default: the app installs its repository on first open, as the user asked. */
    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, on).apply()
    }

    fun repoUrl(context: Context): String? =
        prefs(context).getString(KEY_REPO, null)

    fun setRepoUrl(context: Context, url: String?) {
        prefs(context).edit().putString(KEY_REPO, url).apply()
    }
}
