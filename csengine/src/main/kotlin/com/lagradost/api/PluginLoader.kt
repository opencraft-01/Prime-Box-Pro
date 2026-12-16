package com.lagradost.api

import android.content.Context
import dalvik.system.DexClassLoader
import java.io.File

/**
 * Loads a .cs3 file into the running app.
 *
 * A .cs3 is a dex archive holding one `BasePlugin` subclass. We give the archive its own
 * class loader, ask it for its entry class, call `load()` so it registers itself with
 * CloudStream's APIHolder, and keep the loader alive afterwards — dropping it would
 * unload the classes the plugin just registered.
 */
object PluginLoader {

    /** internalName -> the loader that owns it, kept alive for the life of the process. */
    private val loaders = HashMap<String, DexClassLoader>()
    private val loaded = HashMap<String, Any>()   // internalName -> MainAPI instance(s) holder

    data class Result(val ok: Boolean, val error: String? = null, val apiCount: Int = 0)

    fun loadedNames(): List<String> = synchronized(loaders) { loaders.keys.toList() }

    /**
     * Loads [file] and returns how many providers it registered.
     * Every failure is caught: a broken plugin must never take the app down.
     */
    fun load(context: Context, internalName: String, file: File): Result {
        if (!file.exists() || file.length() == 0L) return Result(false, "missing or empty file")
        synchronized(loaders) {
            if (loaders.containsKey(internalName)) return Result(true, null, 0)
        }
        return try {
            // Android 14+ refuses to load a dex file that is writable. The plugin is
            // therefore made read-only before it is handed to the class loader.
            runCatching { file.setReadOnly() }
            runCatching { file.setWritable(false, false) }

            val out = File(context.codeCacheDir, "cs_plugins").apply { mkdirs() }
            val loader = DexClassLoader(
                file.absolutePath,
                out.absolutePath,
                null,
                javaClass.classLoader
            )
            val before = providerCount()

            val entry = findPluginClass(loader, file)
                ?: return Result(false, "no plugin class inside ${file.name}")

            // BasePlugin.load() is what registers the provider in APIHolder
            val instance = entry.getDeclaredConstructor().newInstance()
            injectContext(instance, context)
            entry.getMethod("load").invoke(instance)

            synchronized(loaders) { loaders[internalName] = loader }
            val added = providerCount() - before
            Result(true, null, added.coerceAtLeast(0))
        } catch (e: Throwable) {
            Result(false, "${e.javaClass.simpleName}: ${e.message}")
        }
    }

    /**
     * CloudStream gives every plugin the application context before load(); without it most
     * extensions fail on their first call. The field is not public API, so it is set
     * reflectively and a miss is not fatal.
     */
    private fun injectContext(plugin: Any, context: android.content.Context) {
        val app = context.applicationContext
        var cls: Class<*>? = plugin.javaClass
        while (cls != null) {
            for (name in listOf("appContext", "context", "app", "mContext")) {
                runCatching {
                    val f = cls.getDeclaredField(name)
                    f.isAccessible = true
                    if (f.type.isAssignableFrom(app.javaClass) || f.type.name == "android.content.Context") {
                        f.set(plugin, app)
                        return
                    }
                }
            }
            cls = cls.superclass
        }
    }

    /**
     * Finds the BasePlugin subclass inside the archive.
     *
     * A .cs3 is a zip holding one or more classes.dex files, not a bare dex, so the classes
     * have to be read out of the archive first. Both layouts are handled: a plain dex, and
     * a zip with dex entries inside.
     */
    private fun findPluginClass(loader: DexClassLoader, file: File): Class<*>? {
        val names = classNamesIn(file, loader)
        val base = "com.lagradost.cloudstream3.plugins.BasePlugin"
        for (name in names) {
            val cls = runCatching { Class.forName(name, false, loader) }.getOrNull() ?: continue
            var c: Class<*>? = cls
            while (c != null) {
                if (c.name == base) return cls
                c = c.superclass
            }
        }
        // last resort: ask the loader for the well-known plugin name patterns
        for (suffix in listOf("Plugin", "Provider")) {
            runCatching {
                val guess = Class.forName(file.nameWithoutExtension + suffix, false, loader)
                var c: Class<*>? = guess
                while (c != null) {
                    if (c.name == base) return guess
                    c = c.superclass
                }
            }
        }
        return null
    }

    /** Every class name the archive defines, whether it is a dex or a zip of dex files. */
    private fun classNamesIn(file: File, loader: DexClassLoader): List<String> {
        val out = ArrayList<String>()

        // 1) a bare dex file
        runCatching {
            val dex = dalvik.system.DexFile(file.absolutePath)
            val it = dex.entries()
            while (it.hasMoreElements()) out.add(it.nextElement())
            dex.close()
        }
        if (out.isNotEmpty()) return out

        // 2) a zip holding classes.dex
        runCatching {
            java.util.zip.ZipFile(file).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (!entry.name.endsWith(".dex")) continue
                    val tmp = File.createTempFile("cs_plugin_", ".dex")
                    zip.getInputStream(entry).use { input ->
                        tmp.outputStream().use { input.copyTo(it) }
                    }
                    runCatching {
                        val dex = dalvik.system.DexFile(tmp.absolutePath)
                        val it = dex.entries()
                        while (it.hasMoreElements()) out.add(it.nextElement())
                        dex.close()
                    }
                    tmp.delete()
                }
            }
        }
        return out
    }

    /** How many providers CloudStream's global registry currently holds. */
    private fun providerCount(): Int = runCatching {
        CloudStreamProviders.count()
    }.getOrDefault(0)

    fun unload(internalName: String) {
        synchronized(loaders) { loaders.remove(internalName) }
    }
}
