package com.primebox.app.pro.app.plugin

import android.content.Context
import com.primebox.app.pro.core.js.JsPluginStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * FR-1: the provider set ships inside the APK, so the list is there on first launch and
 * with no internet. Remote updates (FR-11) can replace a provider later; this only seeds
 * what is missing.
 *
 * The adult provider is deliberately not bundled.
 */
object BundledProviders {

    private const val MANIFEST_ASSET = "providers.json"
    private const val PROVIDER_DIR = "providers"
    private const val PREFS = "bundled_providers"
    private const val KEY_VERSION = "installed_version"

    /** Installs whatever is missing. Safe to call on every launch. */
    suspend fun ensureInstalled(context: Context): Int = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val manifestText = runCatching {
            context.assets.open(MANIFEST_ASSET).bufferedReader().use { it.readText() }
        }.getOrNull() ?: return@withContext 0

        val manifest = runCatching { JSONObject(manifestText) }.getOrNull()
            ?: return@withContext 0
        val version = manifest.optString("version", "1.0.0")
        val scrapers = manifest.optJSONArray("scrapers") ?: return@withContext 0

        val storage = JsPluginStorage.getInstance(context)
        val alreadyInstalled = runCatching { storage.scrapersFlow.value.map { it.id }.toSet() }
            .getOrDefault(emptySet())

        var installed = 0
        for (i in 0 until scrapers.length()) {
            val item = scrapers.optJSONObject(i) ?: continue
            val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
            if (id in alreadyInstalled) continue

            val code = runCatching {
                context.assets.open("$PROVIDER_DIR/$id.js").bufferedReader().use { it.readText() }
            }.getOrNull() ?: continue
            if (code.isBlank()) continue

            val types = item.optJSONArray("supportedTypes")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
            } ?: emptyList()

            val ok = runCatching {
                storage.installScraper(
                    id = id,
                    name = item.optString("name", id),
                    version = item.optString("version", "1.0.0"),
                    repositoryUrl = "",
                    description = item.optString("description", ""),
                    filename = "$id.js",
                    supportedTypes = types,
                    logo = item.optString("logo").takeIf { it.isNotBlank() },
                    code = code
                )
            }.isSuccess
            if (ok) installed++
        }

        prefs.edit().putString(KEY_VERSION, version).apply()
        android.util.Log.i("BundledProviders", "Seeded $installed bundled provider(s), manifest v$version")
        installed
    }
}
