package com.lagradost.api

import android.content.Context
import java.io.File

/**
 * Managing installed CloudStream (`.cs3`) extensions and multi-repository cleanup.
 */
object CloudStreamManager {

    private fun allRepoDirs(context: Context): List<File> {
        val dirs = ArrayList<File>()
        CloudStreamEngine.installedRoot(context).listFiles()?.filter { it.isDirectory }?.let(dirs::addAll)
        CloudStreamEngine.root(context).listFiles()?.filter {
            it.isDirectory && it.name !in setOf("repository_cache", "extensions", "diagnostics", "logs")
        }?.let(dirs::addAll)
        return dirs
    }

    /** Removes one extension from disk and calls `beforeUnload()`. */
    fun uninstall(context: Context, internalName: String): Boolean {
        val safe = CloudStreamEngine.sanitize(internalName)
        var removed = false
        for (dir in allRepoDirs(context)) {
            dir.listFiles()?.filter { it.name.startsWith(safe) && it.name.endsWith(".cs3") }?.forEach { file ->
                runCatching { file.setWritable(true, true) }
                if (file.delete()) removed = true
            }
        }
        PluginLoader.unload(internalName)
        return removed
    }

    /** Removes every extension of one repository and deletes its saved entry + cache. */
    fun removeRepository(context: Context, repoUrl: String): Boolean {
        val dir = CloudStreamEngine.repoDir(context, repoUrl)
        dir.listFiles()?.forEach { file ->
            if (file.name.endsWith(".cs3")) PluginLoader.unload(file.nameWithoutExtension)
            runCatching { file.setWritable(true, true) }
            file.delete()
        }
        val gone = dir.delete()
        CloudStreamEngine.legacyRepoDir(context, repoUrl).takeIf { it.exists() }?.deleteRecursively()
        val cache = File(CloudStreamEngine.repoCacheDir(context), CloudStreamEngine.sanitize(repoUrl) + ".json")
        if (cache.exists()) cache.delete()
        CloudStreamSettings.removeRepo(context, repoUrl)
        return gone
    }

    /** Re-fetches all saved CloudStream repositories. */
    fun updateAll(context: Context): List<RepoPipeline.Report> {
        return CloudStreamSettings.savedRepos(context).mapNotNull { url ->
            runCatching { RepoPipeline.installAll(context, url) }.getOrNull()
        }
    }

    /** All installed `.cs3` extension names on disk. */
    fun installed(context: Context): List<String> {
        val out = LinkedHashSet<String>()
        for (dir in allRepoDirs(context)) {
            dir.listFiles()?.filter { it.name.endsWith(".cs3") }?.forEach { out += it.nameWithoutExtension }
        }
        return out.sorted()
    }

    fun sizeOnDisk(context: Context): Long {
        var total = 0L
        for (dir in allRepoDirs(context)) {
            dir.listFiles()?.forEach { total += it.length() }
        }
        return total
    }
}
