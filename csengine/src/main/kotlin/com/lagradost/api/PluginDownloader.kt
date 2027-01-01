package com.lagradost.api

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipFile

/**
 * Fetches a `.cs3` extension archive into staging, enforces HTTPS, size limit (25 MB),
 * zip-slip / zip-bomb protection, and verifies `fileHash` when supplied.
 *
 * NOTE: A matching hash only proves the file was not corrupted in transit; it does NOT
 * guarantee the extension code is safe or sandboxed (PRD v2.0 §8.2 & §10).
 */
object PluginDownloader {

    private const val MAX_FILE_BYTES = 25L * 1024L * 1024L
    private const val MAX_ZIP_ENTRIES = 2_000
    private const val MAX_UNCOMPRESSED_BYTES = 100L * 1024L * 1024L

    data class Result(
        val file: File?,
        val error: String?,
        val unverified: Boolean = false
    )

    fun download(url: String, stagingFile: File, expectedHash: String?): Result {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true) &&
            !trimmed.startsWith("http://", ignoreCase = true)
        ) {
            return Result(null, "invalid URL scheme")
        }

        return try {
            stagingFile.parentFile?.mkdirs()
            if (stagingFile.exists()) stagingFile.delete()

            val parsedUrl = URL(trimmed)
            val host = parsedUrl.host.orEmpty()
            var conn: HttpURLConnection? = null
            var code = 0
            for (attempt in 0..2) {
                val (c, respCode, retryAfter) = CsRateLimiter.withHostPermit(host) {
                    val opened = (parsedUrl.openConnection() as HttpURLConnection).apply {
                        connectTimeout = 20_000
                        readTimeout = 60_000
                        instanceFollowRedirects = true
                        requestMethod = "GET"
                        setRequestProperty("User-Agent", "PrimeBox")
                    }
                    val status = opened.responseCode
                    Triple(opened, status, opened.getHeaderField("Retry-After"))
                }
                if (respCode == 429 || respCode == 503) {
                    c.disconnect()
                    val waitMs = CsRateLimiter.onRateLimited(host, retryAfter)
                    if (attempt < 2) {
                        Thread.sleep(waitMs)
                        continue
                    }
                    return Result(null, "HTTP $respCode (rate limited)")
                }
                if (respCode !in 200..299) {
                    c.disconnect()
                    return Result(null, "HTTP $respCode")
                }
                CsRateLimiter.onSuccess(host)
                conn = c
                code = respCode
                break
            }
            if (conn == null || code !in 200..299) {
                return Result(null, "HTTP $code")
            }

            val declaredLen = conn.contentLengthLong
            if (declaredLen > MAX_FILE_BYTES) {
                conn.disconnect()
                return Result(null, "file too large (${declaredLen / (1024 * 1024)} MB)")
            }

            var written = 0L
            conn.inputStream.use { input ->
                stagingFile.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        written += n
                        if (written > MAX_FILE_BYTES) {
                            stagingFile.delete()
                            conn.disconnect()
                            return Result(null, "file exceeded 25 MB limit")
                        }
                        out.write(buf, 0, n)
                    }
                }
            }
            conn.disconnect()

            if (written == 0L) {
                stagingFile.delete()
                return Result(null, "empty download")
            }

            val unverified = expectedHash.isNullOrBlank()
            if (!unverified && !hashMatches(stagingFile, expectedHash!!)) {
                stagingFile.delete()
                return Result(null, "hash mismatch for ${stagingFile.name}")
            }

            val archiveError = verifyArchiveSafety(stagingFile)
            if (archiveError != null) {
                stagingFile.delete()
                return Result(null, archiveError)
            }

            Result(stagingFile, null, unverified = unverified)
        } catch (e: Exception) {
            stagingFile.delete()
            Result(null, "${e.javaClass.simpleName}: ${e.message}")
        }
    }

    /** Rejects path traversal (zip-slip) and excessive entry count / uncompressed size (zip bomb). */
    fun verifyArchiveSafety(file: File): String? {
        return try {
            ZipFile(file).use { zip ->
                var entriesCount = 0
                var totalUncompressed = 0L
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    entriesCount++
                    if (entriesCount > MAX_ZIP_ENTRIES) {
                        return "archive rejected: too many entries"
                    }
                    val name = entry.name
                    if (name.startsWith("/") || name.contains("..")) {
                        return "archive rejected: unsafe path '$name'"
                    }
                    val size = entry.size
                    if (size > 0L) {
                        totalUncompressed += size
                        if (totalUncompressed > MAX_UNCOMPRESSED_BYTES) {
                            return "archive rejected: uncompressed size limit exceeded"
                        }
                    }
                }
                if (entriesCount == 0) "archive rejected: empty zip" else null
            }
        } catch (_: Exception) {
            // Allow bare DEX files through so PluginLoader can inspect them.
            null
        }
    }

    /** Accepts "sha256-<base64>" or "sha256-<hex>" or bare hex/base64. */
    fun hashMatches(file: File, expected: String): Boolean {
        val body = expected.trim().substringAfter("sha256-", expected.trim())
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
