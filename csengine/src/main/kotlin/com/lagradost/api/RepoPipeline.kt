package com.lagradost.api

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * The whole path from a repository link to loaded providers:
 * repo.json -> plugins.json -> each .cs3 (hash-checked) -> PluginLoader.
 *
 * Every stage is isolated: one plugin failing never stops the others, and the caller
 * always gets a report of what loaded and what did not.
 */
object RepoPipeline {

    data class Report(
        val repoName: String,
        val found: Int,
        val installed: Int,
        val failed: List<String>
    )

    private fun get(url: String): String? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "PrimeBox")
        }
        val text = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()
        text
    }.getOrNull()

    /** Adds a repository and installs every plugin it lists. */
    fun installAll(context: Context, repoUrl: String): Report {
        val manifest = get(repoUrl) ?: return Report(repoUrl, 0, 0, listOf("repository not reachable"))
        val repo = RepoParser.parseRepository(manifest)
            ?: return Report(repoUrl, 0, 0, listOf("not a repository file"))

        val dir = CloudStreamEngine.repoDir(context, repoUrl)
        val failed = ArrayList<String>()
        var found = 0
        var installed = 0

        for (listUrl in repo.pluginLists) {
            val listText = get(listUrl)
            if (listText == null) { failed += "list unreachable: $listUrl"; continue }
            for (plugin in RepoParser.parsePlugins(listText)) {
                found++
                if (plugin.status == 0) { failed += "${plugin.internalName}: down"; continue }
                val target = File(dir, CloudStreamEngine.sanitize(plugin.internalName) + ".cs3")
                val dl = PluginDownloader.download(plugin.url, target, plugin.fileHash)
                if (dl.file == null) { failed += "${plugin.internalName}: ${dl.error}"; continue }
                val loaded = PluginLoader.load(context, plugin.internalName, dl.file)
                if (loaded.ok) installed++ else failed += "${plugin.internalName}: ${loaded.error}"
            }
        }
        return Report(repo.name, found, installed, failed)
    }

    /** Re-installs only what is already saved, used at startup when offline. */
    fun loadSaved(context: Context): Int {
        val off = CloudStreamSettings.disabledPlugins(context)
        var count = 0
        CloudStreamEngine.root(context).listFiles()?.forEach { repoDir ->
            repoDir.listFiles()?.filter { it.name.endsWith(".cs3") }?.forEach { file ->
                val name = file.nameWithoutExtension
                if (name in off) return@forEach
                if (PluginLoader.load(context, name, file).ok) count++
            }
        }
        return count
    }
}
