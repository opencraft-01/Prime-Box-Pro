package com.lagradost.api

import android.content.Context

/**
 * Preferences for the CloudStream (.cs3) extension subsystem:
 * feature flag, multi-repository list, per-extension toggle, and Safe Mode state.
 */
object CloudStreamSettings {

    private const val PREFS = "cs_settings"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_REPO = "repo_url"
    private const val KEY_REPOS = "repo_urls"
    private const val KEY_SAFE_MODE = "safe_mode"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, on).apply()
    }

    fun isSafeMode(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SAFE_MODE, false)

    fun setSafeMode(context: Context, active: Boolean) {
        prefs(context).edit().putBoolean(KEY_SAFE_MODE, active).apply()
    }

    /** Per-extension switch: a disabled plugin is not loaded at start. */
    fun isPluginEnabled(context: Context, internalName: String): Boolean =
        prefs(context).getBoolean("plugin_$internalName", true)

    fun setPluginEnabled(context: Context, internalName: String, on: Boolean) {
        prefs(context).edit().putBoolean("plugin_$internalName", on).apply()
    }

    fun disabledPlugins(context: Context): Set<String> =
        prefs(context).all.filter { (k, v) -> k.startsWith("plugin_") && v == false }
            .keys.map { it.removePrefix("plugin_") }.toSet()

    fun savedRepos(context: Context): List<String> {
        val set = prefs(context).getStringSet(KEY_REPOS, null)?.toMutableSet() ?: LinkedHashSet()
        val legacy = prefs(context).getString(KEY_REPO, null)?.trim()
        if (!legacy.isNullOrBlank()) set.add(legacy)
        return set.filter { it.isNotBlank() }.distinct()
    }

    fun addRepo(context: Context, url: String) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return
        val next = savedRepos(context).toMutableSet().apply { add(trimmed) }
        prefs(context).edit()
            .putStringSet(KEY_REPOS, next)
            .putString(KEY_REPO, trimmed)
            .apply()
    }

    fun removeRepo(context: Context, url: String) {
        val trimmed = url.trim()
        val next = savedRepos(context).filterNot { it.equals(trimmed, ignoreCase = true) }.toSet()
        val editor = prefs(context).edit().putStringSet(KEY_REPOS, next)
        val legacy = prefs(context).getString(KEY_REPO, null)
        if (legacy != null && legacy.equals(trimmed, ignoreCase = true)) {
            editor.putString(KEY_REPO, next.firstOrNull())
        }
        editor.apply()
    }

    fun isCloudStreamRepoSaved(context: Context, url: String): Boolean {
        val trimmed = url.trim()
        return savedRepos(context).any { it.equals(trimmed, ignoreCase = true) }
    }

    fun repoUrl(context: Context): String? =
        savedRepos(context).firstOrNull()

    fun setRepoUrl(context: Context, url: String?) {
        if (url.isNullOrBlank()) {
            prefs(context).edit().putString(KEY_REPO, null).apply()
        } else {
            addRepo(context, url)
        }
    }
}
