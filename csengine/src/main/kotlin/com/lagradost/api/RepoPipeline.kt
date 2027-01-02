package com.lagradost.api

import android.content.Context
import android.util.Log
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Full repository -> plugin list -> staging download -> hash/archive check -> backup ->
 * atomic move -> load -> rollback pipeline matching PRD v2.0 §8.1.
 */
object RepoPipeline {

    data class Report(
        val repoName: String,
        val found: Int,
        val installed: Int,
        val unverified: Int = 0,
        val failed: List<String> = emptyList()
    )

    private fun get(url: String): String? = runCatching {
        val parsed = URL(url)
        val host = parsed.host.orEmpty()
        for (attempt in 0..2) {
            val res = CsRateLimiter.withHostPermit(host) {
                val conn = (parsed.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 60_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "PrimeBox")
                }
                val code = conn.responseCode
                if (code == 429 || code == 503) {
                    val retryAfter = conn.getHeaderField("Retry-After")
                    conn.disconnect()
                    Triple(code, retryAfter, null as String?)
                } else if (code !in 200..299) {
                    conn.disconnect()
                    Triple(code, null as String?, null as String?)
                } else {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    conn.disconnect()
                    Triple(code, null as String?, body)
                }
            }
            when {
                res.third != null -> {
                    CsRateLimiter.onSuccess(host)
                    return@runCatching res.third
                }
                res.first == 429 || res.first == 503 -> {
                    val waitMs = CsRateLimiter.onRateLimited(host, res.second)
                    if (attempt < 2) Thread.sleep(waitMs) else return@runCatching null
                }
                else -> return@runCatching null
            }
        }
        null
    }.getOrNull()

    /** Checks quickly whether a remote URL returns a valid CloudStream `repo.json` manifest. */
    fun fetchRepositoryManifest(url: String): RepoParser.Repository? {
        val body = get(url.trim()) ?: return null
        return RepoParser.parseRepository(body)
    }

    /** Fetches (or reads the cached) plugins.json for one plugin list URL. */
    fun fetchPluginList(context: Context, listUrl: String): List<RepoParser.Plugin> {
        val listCache = File(
            CloudStreamEngine.repoCacheDir(context),
            CloudStreamEngine.sanitize(listUrl) + "_list.json"
        )
        val text = get(listUrl) ?: run {
            if (listCache.exists()) runCatching { listCache.readText(Charsets.UTF_8) }.getOrNull() else null
        } ?: return emptyList()
        runCatching { listCache.writeText(text, Charsets.UTF_8) }
        return RepoParser.parsePlugins(text)
    }

    /**
     * A CS3 repository's manifest and all its plugins (repo.json -> pluginLists -> plugins.json),
     * used by the repository detail screen. Falls back to the cached manifest when offline.
     */
    fun fetchRepositoryPlugins(context: Context, repoUrl: String): Pair<RepoParser.Repository?, List<RepoParser.Plugin>> {
        val normalized = RepoParser.normalizeRepoUrl(repoUrl)
        val cacheFile = File(
            CloudStreamEngine.repoCacheDir(context),
            CloudStreamEngine.sanitize(normalized) + ".json"
        )
        val repo = fetchRepositoryManifest(normalized) ?: run {
            if (cacheFile.exists()) {
                RepoParser.parseRepository(runCatching { cacheFile.readText(Charsets.UTF_8) }.getOrDefault(""))
            } else null
        } ?: return null to emptyList()
        val plugins = repo.pluginLists.flatMap { fetchPluginList(context, it) }
        return repo to plugins
    }

    /** Adds/refreshes a repository and installs each `.cs3` extension safely with rollback. */
    fun installAll(context: Context, repoUrl: String): Report {
        val trimmedUrl = RepoParser.normalizeRepoUrl(repoUrl)
        val cacheFile = File(
            CloudStreamEngine.repoCacheDir(context),
            CloudStreamEngine.sanitize(trimmedUrl) + ".json"
        )

        val rawManifest = get(trimmedUrl) ?: run {
            // Offline fallback: use cached repository manifest if available.
            if (cacheFile.exists()) {
                runCatching { cacheFile.readText(Charsets.UTF_8) }.getOrNull()
            } else null
        } ?: return Report(trimmedUrl, 0, 0, 0, listOf("repository not reachable"))

        val repo = RepoParser.parseRepository(rawManifest)
            ?: return Report(trimmedUrl, 0, 0, 0, listOf("not a valid CloudStream repo.json"))

        runCatching { cacheFile.writeText(rawManifest, Charsets.UTF_8) }
        CloudStreamSettings.addRepo(context, trimmedUrl)

        val installedDir = CloudStreamEngine.repoDir(context, trimmedUrl)
        val stagingDir = CloudStreamEngine.stagingDir(context)
        val backupsDir = CloudStreamEngine.backupsDir(context)

        val failed = ArrayList<String>()
        var found = 0
        var installed = 0
        var unverified = 0

        for (listUrl in repo.pluginLists) {
            val listCache = File(
                CloudStreamEngine.repoCacheDir(context),
                CloudStreamEngine.sanitize(listUrl) + "_list.json"
            )
            val listText = get(listUrl) ?: run {
                if (listCache.exists()) runCatching { listCache.readText(Charsets.UTF_8) }.getOrNull() else null
            }
            if (listText == null) {
                CloudStreamEngine.logEvent("W", "LIST_UNREACHABLE", repo.name, "plugin list unreachable: $listUrl")
                failed += "list unreachable: $listUrl"
                continue
            }
            runCatching { listCache.writeText(listText, Charsets.UTF_8) }

            for (plugin in RepoParser.parsePlugins(listText)) {
                found++
                if (plugin.status == 0) {
                    CloudStreamEngine.logEvent("W", "PLUGIN_DOWN", plugin.internalName, "plugin marked down in repo=${repo.name}")
                    failed += "${plugin.internalName}: down"
                    continue
                }
                val safeName = CloudStreamEngine.sanitize(plugin.internalName)
                val stagingFile = File(stagingDir, "$safeName.cs3.tmp")
                val targetFile = File(installedDir, "$safeName.cs3")
                val backupFile = File(backupsDir, "$safeName.cs3.bak")

                val dl = PluginDownloader.download(plugin.url, stagingFile, plugin.fileHash)
                if (dl.file == null) {
                    failed += "${plugin.internalName}: ${dl.error}"
                    CloudStreamEngine.recordDiagnostic(context, plugin.internalName, "DOWNLOAD_FAIL", dl.error.orEmpty())
                    continue
                }
                if (dl.unverified) unverified++

                // Backup previous version before replacing.
                val hadBackup = if (targetFile.exists()) {
                    runCatching {
                        if (backupFile.exists()) backupFile.setWritable(true, true)
                        targetFile.copyTo(backupFile, overwrite = true)
                        true
                    }.getOrDefault(false)
                } else false

                PluginLoader.unload(plugin.internalName)
                if (targetFile.exists()) {
                    runCatching { targetFile.setWritable(true, true) }
                    targetFile.delete()
                }
                if (!stagingFile.renameTo(targetFile)) {
                    stagingFile.delete()
                    if (hadBackup && backupFile.exists()) { runCatching { targetFile.setWritable(true, true); backupFile.copyTo(targetFile, overwrite = true) } }
                    failed += "${plugin.internalName}: atomic move failed"
                    continue
                }

                val loadResult = PluginLoader.load(context, plugin.internalName, targetFile)
                if (loadResult.ok) {
                    installed++
                    if (backupFile.exists()) {
                        runCatching { backupFile.setWritable(true, true) }
                        backupFile.delete()
                    }
                } else {
                    // Rollback to previous working binary if available.
                    if (hadBackup && backupFile.exists()) {
                        runCatching {
                            targetFile.setWritable(true, true)
                            targetFile.delete()
                            backupFile.setWritable(true, true)
                            backupFile.copyTo(targetFile, overwrite = true)
                            backupFile.delete()
                        }
                    }
                    failed += "${plugin.internalName}: ${loadResult.error}"
                }
            }
        }
        CloudStreamEngine.logEvent("I", "INSTALL_SUMMARY", repo.name, "found=$found installed=$installed unverified=$unverified failed=${failed.size}")
        if (failed.isNotEmpty()) {
            CloudStreamEngine.logEvent("W", "INSTALL_FAILURES", repo.name, failed.take(15).joinToString(" | "))
        }
        return Report(repo.name, found, installed, unverified, failed)
    }

    /** Loads all enabled `.cs3` extensions already saved on disk (offline startup). */
    fun loadSaved(context: Context): Int {
        if (!CloudStreamSettings.isEnabled(context) || CloudStreamSettings.isSafeMode(context)) return 0
        val off = CloudStreamSettings.disabledPlugins(context)
        // Repositories switched OFF on the Plugins -> Repositories page ("repo_toggles" pref):
        // none of their .cs3 extensions are loaded, so their sources never run.
        val disabledRepoNames = runCatching {
            context.getSharedPreferences("repo_toggles", Context.MODE_PRIVATE)
                .getStringSet("disabled_repos", emptySet())
                .orEmpty()
                .map { CloudStreamEngine.sanitize(RepoParser.normalizeRepoUrl(it)) }
                .toSet()
        }.getOrDefault(emptySet())
        var count = 0

        val roots = listOf(CloudStreamEngine.installedRoot(context), CloudStreamEngine.root(context))
        for (root in roots) {
            root.listFiles()?.forEach { dir ->
                if (!dir.isDirectory) return@forEach
                if (dir.name in setOf("repository_cache", "extensions", "diagnostics", "logs")) return@forEach
                if (dir.name in disabledRepoNames) return@forEach
                dir.listFiles()?.filter { it.name.endsWith(".cs3") }?.forEach { file ->
                    val name = file.nameWithoutExtension
                    if (name in off) return@forEach
                    if (PluginLoader.load(context, name, file).ok) count++
                }
            }
        }
        return count
    }
}
