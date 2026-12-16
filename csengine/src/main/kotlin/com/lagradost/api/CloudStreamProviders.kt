package com.lagradost.api

import android.content.Context

/**
 * The providers the engine has loaded, in the shape the app needs: a name, a base url
 * and the live object it can call for home, search, details and sources.
 *
 * Everything goes through reflection so this module never needs the extension classes at
 * compile time — only at runtime, where the .cs3 files provide them.
 */
object CloudStreamProviders {

    data class Provider(
        val internalName: String,
        val name: String,
        val mainUrl: String,
        val api: Any
    )

    private fun holder(): Class<*>? =
        runCatching { Class.forName("com.lagradost.cloudstream3.APIHolder") }.getOrNull()


    /** CloudStream keeps its providers in an atomic list, so the value must be read out. */
    private fun readProviders(holder: Class<*>): List<Any> = runCatching {
        val field = holder.getField("allProviders")
        val ref = field.get(null) ?: return emptyList()
        val value = runCatching { ref.javaClass.getMethod("getValue").invoke(ref) }.getOrNull()
            ?: runCatching { ref.javaClass.getMethod("get").invoke(ref) }.getOrNull()
            ?: runCatching { ref.javaClass.getDeclaredField("value").let { f -> f.isAccessible = true; f.get(ref) } }.getOrNull()
        when (value) {
            is Collection<*> -> value.filterNotNull()
            else -> emptyList()
        }
    }.getOrDefault(emptyList())

    /** Every provider currently registered by a loaded extension. */
    fun all(): List<Provider> {
        val holder = holder() ?: return emptyList()
        val list = readProviders(holder)
        return list.mapNotNull { api ->
            val cls = api.javaClass
            val name = runCatching { cls.getMethod("getName").invoke(api) as? String }.getOrNull()
                ?: cls.simpleName
            val url = runCatching { cls.getMethod("getMainUrl").invoke(api) as? String }.getOrNull()
                ?: ""
            Provider(name, name, url, api)
        }
    }

    fun count(): Int = all().size

    fun names(): List<String> = all().map { it.name }

    /** One-line summary for the settings screen and the log. */
    fun summary(): String {
        val list = all()
        if (list.isEmpty()) return "no extensions loaded"
        return list.joinToString(", ") { it.name }
    }

    /** Loads the saved .cs3 files, then reports what came up. */
    fun loadSaved(context: Context): Int = RepoPipeline.loadSaved(context)
}
