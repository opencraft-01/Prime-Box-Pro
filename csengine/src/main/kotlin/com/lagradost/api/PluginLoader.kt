package com.lagradost.api

import android.content.Context
import android.content.res.AssetManager
import android.content.res.Resources
import dalvik.system.PathClassLoader
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipFile

/**
 * Loads a `.cs3` extension archive into the running process using [PathClassLoader],
 * matching PRD v2.0 §5.2 requirements (R-1..R-12).
 *
 * IMPORTANT: Until the pinned upstream `recloudstream/cloudstream` `library/` sources
 * are bundled into this module, real `.cs3` files that link against
 * `com.lagradost.cloudstream3.*` will fail gracefully with a classified
 * `INCOMPATIBLE` (`NoClassDefFoundError` / `NoSuchMethodError`) diagnostic instead of
 * crashing the host app.
 */
object PluginLoader {

    data class Manifest(
        val pluginClassName: String?,
        val name: String?,
        val version: Int,
        val requiresResources: Boolean
    )

    enum class ErrorCategory {
        NONE,
        MISSING_FILE,
        NO_PLUGIN_CLASS,
        LINKAGE_NO_CLASS,
        LINKAGE_NO_METHOD,
        LINKAGE_ABSTRACT_METHOD,
        CLASS_CAST,
        EXCEPTION
    }

    data class Result(
        val ok: Boolean,
        val error: String? = null,
        val category: ErrorCategory = ErrorCategory.NONE,
        val apiCount: Int = 0,
        val manifest: Manifest? = null
    )

    private val loaders = HashMap<String, PathClassLoader>()
    private val instances = HashMap<String, Any>()

    fun loadedNames(): List<String> = synchronized(loaders) { loaders.keys.toList() }

    /** Reads `manifest.json` from inside a `.cs3` zip archive when present (R-2). */
    fun readManifest(file: File): Manifest? = runCatching {
        ZipFile(file).use { zip ->
            val entry = zip.getEntry("manifest.json") ?: return null
            val raw = zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val o = JSONObject(raw)
            Manifest(
                pluginClassName = o.optString("pluginClassName").trim().takeIf { it.isNotBlank() },
                name = o.optString("name").trim().takeIf { it.isNotBlank() },
                version = o.optInt("version", 1),
                requiresResources = o.optBoolean("requiresResources", false)
            )
        }
    }.getOrNull()

    /**
     * Loads [file] with crash-loop marker protection, Android 14+ read-only enforcement,
     * and classified `LinkageError` / `Exception` diagnostics.
     */
    fun load(context: Context, internalName: String, file: File): Result {
        if (!file.exists() || file.length() == 0L) {
            return Result(false, "missing or empty file", ErrorCategory.MISSING_FILE)
        }
        synchronized(loaders) {
            if (loaders.containsKey(internalName)) {
                return Result(true, null, ErrorCategory.NONE, 0, readManifest(file))
            }
        }

        val manifest = readManifest(file)
        CloudStreamEngine.markLoading(context, internalName)
        return try {
            // Android 14+ / 16 (API 34-36) refuses dynamic code loading of writable files (R-3).
            runCatching { file.setReadOnly() }
            runCatching { file.setWritable(false, false) }
            runCatching { android.system.Os.chmod(file.absolutePath, 0x124) } // 0444 read-only

            // Upstream CloudStreamApp calls setContext() at app start; plugins rely on getContext().
            runCatching { setContext(context) }

            val loader = PathClassLoader(file.absolutePath, context.classLoader)
            val before = providerCount()

            val entry = findPluginClass(context, loader, file, manifest?.pluginClassName)
                ?: return Result(
                    false,
                    "no plugin entry class found in ${file.name}",
                    ErrorCategory.NO_PLUGIN_CLASS,
                    manifest = manifest
                ).also {
                    CloudStreamEngine.recordDiagnostic(context, internalName, it.category.name, it.error.orEmpty())
                }

            val instance = entry.getDeclaredConstructor().newInstance()
            // Match upstream PluginManager.kt: set filename BEFORE load() so registerMainAPI/registerExtractorAPI tag sourcePlugin.
            runCatching {
                entry.getMethod("setFilename", String::class.java).invoke(instance, file.absolutePath)
            }.onFailure {
                runCatching {
                    val f = findField(entry, "filename")
                    f?.isAccessible = true
                    f?.set(instance, file.absolutePath)
                }
            }
            if (manifest?.requiresResources == true) {
                runCatching {
                    val assets = AssetManager::class.java.getDeclaredConstructor().newInstance()
                    AssetManager::class.java.getMethod("addAssetPath", String::class.java)
                        .invoke(assets, file.absolutePath)
                    @Suppress("DEPRECATION")
                    val res = Resources(assets, context.resources.displayMetrics, context.resources.configuration)
                    entry.getMethod("setResources", Resources::class.java).invoke(instance, res)
                }
            }
            injectContext(instance, context)
            // Match upstream PluginManager.kt: Android plugins override load(context: Context).
            val loadCtxMethod = runCatching { entry.getMethod("load", Context::class.java) }.getOrNull()
            if (loadCtxMethod != null) {
                loadCtxMethod.invoke(instance, context)
            } else {
                entry.getMethod("load").invoke(instance)
            }

            synchronized(loaders) {
                loaders[internalName] = loader
                instances[internalName] = instance
            }
            val added = (providerCount() - before).coerceAtLeast(0)
            Result(true, null, ErrorCategory.NONE, added, manifest)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: NoClassDefFoundError) {
            Result(false, "Missing class (upstream CloudStream library required): ${e.message}", ErrorCategory.LINKAGE_NO_CLASS, manifest = manifest)
                .also { CloudStreamEngine.recordDiagnostic(context, internalName, it.category.name, it.error.orEmpty()) }
        } catch (e: NoSuchMethodError) {
            Result(false, "API mismatch (NoSuchMethodError): ${e.message}", ErrorCategory.LINKAGE_NO_METHOD, manifest = manifest)
                .also { CloudStreamEngine.recordDiagnostic(context, internalName, it.category.name, it.error.orEmpty()) }
        } catch (e: AbstractMethodError) {
            Result(false, "API mismatch (AbstractMethodError): ${e.message}", ErrorCategory.LINKAGE_ABSTRACT_METHOD, manifest = manifest)
                .also { CloudStreamEngine.recordDiagnostic(context, internalName, it.category.name, it.error.orEmpty()) }
        } catch (e: ClassCastException) {
            Result(false, "Type mismatch (ClassCastException): ${e.message}", ErrorCategory.CLASS_CAST, manifest = manifest)
                .also { CloudStreamEngine.recordDiagnostic(context, internalName, it.category.name, it.error.orEmpty()) }
        } catch (e: LinkageError) {
            Result(false, "${e.javaClass.simpleName}: ${e.message}", ErrorCategory.LINKAGE_NO_CLASS, manifest = manifest)
                .also { CloudStreamEngine.recordDiagnostic(context, internalName, it.category.name, it.error.orEmpty()) }
        } catch (e: Throwable) {
            // Reflection wraps the plugin's own exception: report the cause, not InvocationTargetException(null).
            val cause = unwrapReflection(e)
            val category = when (cause) {
                is NoClassDefFoundError -> ErrorCategory.LINKAGE_NO_CLASS
                is NoSuchMethodError -> ErrorCategory.LINKAGE_NO_METHOD
                is AbstractMethodError -> ErrorCategory.LINKAGE_ABSTRACT_METHOD
                is ClassCastException -> ErrorCategory.CLASS_CAST
                is LinkageError -> ErrorCategory.LINKAGE_NO_CLASS
                else -> ErrorCategory.EXCEPTION
            }
            val text = if (cause is NoClassDefFoundError) {
                "Missing class (upstream CloudStream library required): ${cause.message}"
            } else {
                "${cause.javaClass.simpleName}: ${cause.message}"
            }
            Result(false, text, category, manifest = manifest)
                .also { CloudStreamEngine.recordDiagnostic(context, internalName, it.category.name, it.error.orEmpty()) }
        } finally {
            CloudStreamEngine.clearLoading(context)
        }
    }



    /** Unwraps reflection wrappers (InvocationTargetException / UndeclaredThrowableException). */
    private fun unwrapReflection(e: Throwable): Throwable {
        var cur: Throwable = e
        var guard = 0
        while (guard++ < 8) {
            val c = cur.cause ?: break
            if (cur is java.lang.reflect.InvocationTargetException ||
                cur is java.lang.reflect.UndeclaredThrowableException
            ) cur = c else break
        }
        return cur
    }

    private fun findField(cls: Class<*>, name: String): java.lang.reflect.Field? {
        var cur: Class<*>? = cls
        while (cur != null) {
            runCatching { return cur.getDeclaredField(name) }
            cur = cur.superclass
        }
        return null
    }

    private fun injectContext(plugin: Any, context: Context) {
        val app = context.applicationContext ?: context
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

    private fun findPluginClass(context: Context, loader: PathClassLoader, file: File, manifestClassName: String?): Class<*>? {
        if (!manifestClassName.isNullOrBlank()) {
            try {
                return Class.forName(manifestClassName, false, loader)
            } catch (e: LinkageError) {
                // Propagate so load() classifies the exact missing upstream CloudStream symbol
                // instead of falling back to deprecated DexFile scanning.
                throw e
            } catch (_: ClassNotFoundException) {
                // Fall back to scanning dex entries when manifest class name is stale or missing.
            }
        }

        val names = classNamesIn(context, file)
        val base = "com.lagradost.cloudstream3.plugins.BasePlugin"
        var firstLinkageError: LinkageError? = null
        for (name in names) {
            val cls = try {
                Class.forName(name, false, loader)
            } catch (e: LinkageError) {
                if (firstLinkageError == null) firstLinkageError = e
                continue
            } catch (_: Throwable) {
                continue
            }
            var c: Class<*>? = cls
            while (c != null) {
                if (c.name == base) return cls
                c = c.superclass
            }
        }
        if (firstLinkageError != null) throw firstLinkageError
        return null
    }

    private fun classNamesIn(context: Context, file: File): List<String> {
        val out = ArrayList<String>()
        runCatching {
            ZipFile(file).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (!entry.name.endsWith(".dex")) continue
                    val dexDir = runCatching { context.codeCacheDir.takeIf { it.exists() || it.mkdirs() } }.getOrNull() ?: context.cacheDir
                    val tmp = File.createTempFile("cs_plugin_", ".dex", dexDir)
                    try {
                        zip.getInputStream(entry).use { input ->
                            tmp.outputStream().use { input.copyTo(it) }
                        }
                        // Android 14+/16 throws / rejects DexFile on writable .dex files.
                        runCatching { tmp.setReadOnly() }
                        runCatching { tmp.setWritable(false, false) }
                        runCatching { android.system.Os.chmod(tmp.absolutePath, 0x124) } // 0444 read-only
                        @Suppress("DEPRECATION")
                        val dex = dalvik.system.DexFile(tmp.absolutePath)
                        try {
                            val it = dex.entries()
                            while (it.hasMoreElements()) out.add(it.nextElement())
                        } finally {
                            runCatching { dex.close() }
                        }
                    } finally {
                        runCatching { tmp.setWritable(true, true) }
                        tmp.delete()
                    }
                }
            }
        }
        return out
    }

    private fun providerCount(): Int = runCatching { CloudStreamProviders.count() }.getOrDefault(0)

    /** Unloads an extension: calls `beforeUnload()` reflectively if present and removes references (R-7). */
    fun unload(internalName: String) {
        val instance = synchronized(loaders) {
            loaders.remove(internalName)
            instances.remove(internalName)
        }
        if (instance != null) {
            runCatching { instance.javaClass.getMethod("beforeUnload").invoke(instance) }
        }
    }
}
