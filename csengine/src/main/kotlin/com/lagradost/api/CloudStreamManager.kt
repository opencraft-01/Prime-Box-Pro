package com.lagradost.api

import android.content.Context
import java.io.File

/**
 * Installing, removing and updating extensions.
 *
 * Removing a plugin deletes its .cs3 and drops its class loader, so the next launch does
 * not load it again. Updating re-runs the repository and replaces anything whose version
 * changed — the repository's own `version` field is the source of truth.
 */
object CloudStreamManager {

    /** Removes one plugin from disk and from the running app. */
    fun uninstall(context: Context, internalName: String): Boolean {
        var removed = false
        CloudStreamEngine.root(context).listFiles()?.forEach { dir ->
            dir.listFiles()?.filter { it.name.startsWith(CloudStreamEngine.sanitize(internalName)) }?.forEach { file ->
                if (file.delete()) removed = true
            }
        }
        PluginLoader.unload(internalName)
        return removed
    }

    /** Removes every plugin of one repository. */
    fun removeRepository(context: Context, repoUrl: String): Boolean {
        val dir = CloudStreamEngine.repoDir(context, repoUrl)
        dir.listFiles()?.forEach { it.delete() }
        val gone = dir.delete()
        CloudStreamStartup.setRepo(context, null)
        return gone
    }

    /** Re-fetches the saved repository; anything whose version changed is downloaded again. */
    fun updateAll(context: Context): RepoPipeline.Report? {
        val url = CloudStreamStartup.savedRepo(context) ?: return null
        return runCatching { RepoPipeline.installAll(context, url) }.getOrNull()
    }

    /** The .cs3 files currently on disk, by internal name. */
    fun installed(context: Context): List<String> {
        val out = ArrayList<String>()
        CloudStreamEngine.root(context).listFiles()?.forEach { dir ->
            dir.listFiles()?.filter { it.name.endsWith(".cs3") }?.forEach { out += it.nameWithoutExtension }
        }
        return out.sorted()
    }

    fun sizeOnDisk(context: Context): Long {
        var total = 0L
        CloudStreamEngine.root(context).listFiles()?.forEach { dir ->
            dir.listFiles()?.forEach { total += it.length() }
        }
        return total
    }
}
