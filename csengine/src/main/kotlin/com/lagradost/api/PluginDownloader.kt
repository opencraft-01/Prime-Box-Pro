package com.lagradost.api

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Fetches a .cs3 file and checks it against the hash the repository published.
 *
 * Written to a temp file first and renamed only after the hash matches, so a broken
 * download can never leave a half-written plugin behind.
 */
object PluginDownloader {

    data class Result(val file: File?, val error: String?)

    fun download(url: String, target: File, expectedHash: String?): Result {
        val temp = File(target.parentFile, target.name + ".tmp")
        return try {
            temp.parentFile?.mkdirs()
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 60_000
                instanceFollowRedirects = true
                requestMethod = "GET"
            }
            conn.inputStream.use { input ->
                temp.outputStream().use { out -> input.copyTo(out, 64 * 1024) }
            }
            conn.disconnect()

            if (expectedHash != null && !hashMatches(temp, expectedHash)) {
                temp.delete()
                return Result(null, "hash mismatch for ${target.name}")
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.delete()
                return Result(null, "could not move ${target.name} into place")
            }
            Result(target, null)
        } catch (e: Exception) {
            temp.delete()
            Result(null, "${e.javaClass.simpleName}: ${e.message}")
        }
    }

    /** The repository sends "sha256-<base64>" or "sha256-<hex>"; both are accepted. */
    fun hashMatches(file: File, expected: String): Boolean {
        val body = expected.substringAfter("sha256-", expected)
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        val bytes = digest.digest()
        val hex = bytes.joinToString("") { "%02x".format(it) }
        val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
        val b64url = android.util.Base64.encodeToString(
            bytes,
            android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING
        )
        return hex.equals(body, true) ||
            b64 == body ||
            b64.trimEnd('=') == body.trimEnd('=') ||
            b64url == body ||
            b64url.trimEnd('=') == body.trimEnd('=')
    }
}
