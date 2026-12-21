package com.primebox.app.pro.app.plugin

import android.content.Context
import com.primebox.app.pro.core.js.JsPluginStorage
import com.primebox.app.pro.core.js.ProviderLogBuffer
import com.primebox.app.pro.core.js.ProviderStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.security.MessageDigest

/**
 * FR-1..FR-7: providers are fetched from the repository manifest and refreshed on every app
 * open, so a provider fix needs no APK update. The bundled copy only seeds the very first run.
 *
 * Nothing here blocks the UI: the sync runs on IO and the old code keeps serving until the
 * new file is fully written and swapped in.
 */
object ProviderSyncManager {

    private const val PREFS = "provider_sync"
    private const val KEY_LAST_SYNC = "last_sync_at"
    private const val KEY_LAST_ERROR = "last_error"
    private const val PER_FILE_TIMEOUT_MS = 8_000L
    private const val TOTAL_TIMEOUT_MS = 25_000L
    private const val MAX_PARALLEL = 4

    data class SyncResult(
        val updated: Int,
        val failed: Int,
        val error: String?,
        val syncedAt: Long
    )

    fun lastSyncAt(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_LAST_SYNC, 0L)

    fun lastError(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LAST_ERROR, null)

    /** Adds a cache-buster: raw.githubusercontent.com serves a stale manifest otherwise. */
    private fun withCacheBuster(url: String): String =
        if (url.contains("?")) "$url&_=${System.currentTimeMillis()}"
        else "$url?_=${System.currentTimeMillis()}"

    /** FR-7: jsDelivr serves the same path when GitHub raw is unreachable. */
    private fun mirrorUrl(url: String): String? {
        val marker = "raw.githubusercontent.com/"
        if (!url.startsWith("https://$marker")) return null
        val rest = url.removePrefix("https://$marker")
        val parts = rest.split("/", limit = 4)
        if (parts.size < 4) return null
        val (user, repo, branch, path) = parts
        return "https://cdn.jsdelivr.net/gh/$user/$repo@$branch/$path"
    }

    private suspend fun fetch(url: String): String? {
        val primary = runCatching {
            com.primebox.app.pro.core.js.network.httpRequestRaw(
                "GET", withCacheBuster(url),
                mapOf("Cache-Control" to "no-cache", "Pragma" to "no-cache"),
                "", followRedirects = true
            )
        }.getOrNull()?.takeIf { it.status in 200..299 }?.body
        if (!primary.isNullOrBlank()) return primary

        val mirror = mirrorUrl(url) ?: return null
        return runCatching {
            com.primebox.app.pro.core.js.network.httpRequestRaw("GET", mirror, emptyMap(), "", followRedirects = true)
        }.getOrNull()?.takeIf { it.status in 200..299 }?.body
    }

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
            .joinToString("") { "%02x".format(it) }

    /**
     * Runs one sync pass across every configured repository. Only providers whose version
     * differs are downloaded; the rest cost nothing but the manifest read.
     */
    suspend fun sync(context: Context, repoUrls: List<String>): SyncResult = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val storage = JsPluginStorage.getInstance(context)
        val installed = storage.scrapersFlow.value.associateBy { it.id }

        var updated = 0
        var failed = 0
        var firstError: String? = null

        val deadline = System.currentTimeMillis() + TOTAL_TIMEOUT_MS
        val gate = Semaphore(MAX_PARALLEL)

        for (repoUrl in repoUrls.filter { it.isNotBlank() }) {
            val manifestText = fetch(repoUrl)
            if (manifestText.isNullOrBlank()) {
                failed++
                if (firstError == null) firstError = "Sync failed · manifest unreachable"
                ProviderLogBuffer.record("manifest", ProviderStatus.ERROR, 0L, detail = repoUrl)
                continue
            }
            val manifest = runCatching { JSONObject(manifestText) }.getOrNull()
            if (manifest == null) {
                failed++
                if (firstError == null) firstError = "Sync failed · invalid manifest"
                continue
            }
            val base = repoUrl.substringBeforeLast("/") + "/"
            val scrapers = manifest.optJSONArray("scrapers") ?: continue

            val pending = ArrayList<JSONObject>()
            for (i in 0 until scrapers.length()) {
                val item = scrapers.optJSONObject(i) ?: continue
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                val remoteVersion = item.optString("version", "1.0.0")
                val local = installed[id]
                // FR-4: same version means no download at all.
                if (local != null && local.version == remoteVersion && local.code.isNotBlank()) continue
                pending.add(item)
            }

            val jobs = pending.map { item ->
                async(Dispatchers.IO) {
                    gate.withPermit {
                        val remaining = deadline - System.currentTimeMillis()
                        if (remaining <= 0L) return@withPermit false
                        val id = item.optString("id")
                        val filename = item.optString("filename", "providers/$id.js")
                        val fileUrl = base + filename
                        val code = withTimeoutOrNull(minOf(PER_FILE_TIMEOUT_MS, remaining)) { fetch(fileUrl) }
                            ?: return@withPermit false
                        if (code.isBlank()) return@withPermit false

                        // FR-5: reject a file whose hash does not match the manifest.
                        val expected = item.optString("sha256").takeIf { it.isNotBlank() }
                        if (expected != null && !sha256(code).equals(expected, ignoreCase = true)) {
                            ProviderLogBuffer.record(id, ProviderStatus.ERROR, 0L, detail = "sha256 mismatch")
                            return@withPermit false
                        }

                        val types = item.optJSONArray("supportedTypes")?.let { arr ->
                            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
                        } ?: emptyList()

                        // installScraper writes to a temp file and renames, so a half-written
                        // provider can never be loaded.
                        // The bundled copy is stored as "local:<id>" and the repo copy as
                        // "repo_x:<id>". Keeping both made every provider run twice and log
                        // twice, so the older duplicate is removed before installing.
                        val bare = id.substringAfterLast(":")
                        runCatching {
                            storage.scrapersFlow.value
                                .filter { it.id != id && it.id.substringAfterLast(":") == bare }
                                .forEach { storage.deleteScraper(it.id) }
                        }

                        val ok = runCatching {
                            storage.installScraper(
                                id = id,
                                name = item.optString("name", id),
                                version = item.optString("version", "1.0.0"),
                                repositoryUrl = repoUrl,
                                description = item.optString("description", ""),
                                filename = filename,
                                supportedTypes = types,
                                logo = item.optString("logo").takeIf { it.isNotBlank() },
                                code = code
                            )
                        }.isSuccess
                        if (ok) {
                            ProviderLogBuffer.record(id, ProviderStatus.OK, 0L, streams = 0, detail = "updated")
                        } else {
                            ProviderLogBuffer.record(id, ProviderStatus.ERROR, 0L, detail = "install failed")
                        }
                        ok
                    }
                }
            }
            val results = runCatching { jobs.awaitAll() }.getOrDefault(emptyList())
            updated += results.count { it }
            failed += results.count { !it }
        }

        val now = System.currentTimeMillis()
        prefs.edit().putLong(KEY_LAST_SYNC, now).putString(KEY_LAST_ERROR, firstError).apply()
        SyncResult(updated, failed, firstError, now)
    }
}
