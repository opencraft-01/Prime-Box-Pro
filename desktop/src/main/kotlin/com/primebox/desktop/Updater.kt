package com.primebox.desktop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

/** The desktop app's own version, shown in the title bar and used for update checks. */
const val DESKTOP_VERSION = "1.0.0"

data class UpdateOffer(val version: String, val url: String, val notes: String)

/**
 * Reads releases.json and returns the entry for this operating system only.
 *
 * The same file feeds the Android app; each platform takes just its own block, so a
 * Windows build can never be offered a Mac file.
 */
object DesktopUpdater {

    private const val MANIFEST =
        "https://raw.githubusercontent.com/opencraft-01/Prime-Box-Pro/main/releases.json"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** "windows", "macos" or "linux" — whatever this build is running on. */
    fun platformKey(): String {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        return when {
            os.contains("win") -> "windows"
            os.contains("mac") -> "macos"
            else -> "linux"
        }
    }

    private fun fetch(url: String): String? = runCatching {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("User-Agent", "PrimeBoxPro-Desktop")
        try {
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    /** Returns an offer only when the manifest's version is newer than this build. */
    suspend fun check(): UpdateOffer? = withContext(Dispatchers.IO) {
        val body = fetch(MANIFEST) ?: return@withContext null
        runCatching {
            val root = json.parseToJsonElement(body).jsonObject
            val entry = root["platforms"]?.jsonObject?.get(platformKey())?.jsonObject
                ?: return@withContext null
            if (!(entry["available"]?.jsonPrimitive?.content?.toBoolean() ?: false)) {
                return@withContext null
            }
            val version = entry["version"]?.jsonPrimitive?.content?.trim().orEmpty()
            val url = entry["url"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (version.isBlank() || url.isBlank()) return@withContext null
            if (!isNewer(version, DESKTOP_VERSION)) return@withContext null
            UpdateOffer(
                version = version,
                url = url,
                notes = entry["notes"]?.jsonPrimitive?.content ?: ""
            )
        }.getOrNull()
    }

    /** Compares dotted versions; a longer version with extra parts wins on those parts. */
    fun isNewer(remote: String, current: String): Boolean {
        fun parts(v: String) = v.trim().removePrefix("v").split(".").mapNotNull { it.toIntOrNull() }
        val r = parts(remote)
        val c = parts(current)
        for (i in 0 until maxOf(r.size, c.size)) {
            val rv = r.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (rv > cv) return true
            if (rv < cv) return false
        }
        return false
    }
}
