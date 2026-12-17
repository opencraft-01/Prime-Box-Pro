package com.primebox.desktop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/** One download the desktop app is tracking. */
data class DesktopDownload(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val file: File,
    val totalBytes: Long = 0L,
    val doneBytes: Long = 0L,
    val state: State = State.QUEUED,
    val error: String? = null,
) {
    enum class State { QUEUED, RUNNING, PAUSED, DONE, FAILED }

    val percent: Int
        get() = if (totalBytes <= 0L) 0 else ((doneBytes * 100) / totalBytes).toInt().coerceIn(0, 100)
}

/**
 * Downloads a file to disk with progress and resume.
 *
 * A paused or interrupted download continues from where it stopped by asking the server
 * for the remaining byte range, so a 2 GB file never starts again from zero.
 */
object DesktopDownloads {

    fun folder(): File {
        val home = System.getProperty("user.home") ?: "."
        val dir = File(home, "Downloads/PrimeBox Pro")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun safeName(title: String): String {
        val cleaned = title.replace(Regex("""[\\/:*?"<>|]"""), " ").trim().ifBlank { "video" }
        return if (cleaned.endsWith(".mp4", true)) cleaned else "$cleaned.mp4"
    }

    fun newDownload(title: String, url: String): DesktopDownload =
        DesktopDownload(title = title, url = url, file = File(folder(), safeName(title)))

    /** Runs until the file is complete, reporting progress as it goes. */
    suspend fun run(
        item: DesktopDownload,
        onProgress: (Long, Long) -> Unit,
    ): DesktopDownload = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val existing = if (item.file.exists()) item.file.length() else 0L
            conn = (URL(item.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "PrimeBoxPro-Desktop")
                if (existing > 0) setRequestProperty("Range", "bytes=$existing-")
            }
            val code = conn.responseCode
            if (code !in 200..299 && code != 206) {
                return@withContext item.copy(state = DesktopDownload.State.FAILED, error = "HTTP $code")
            }

            val resume = code == 206
            val startAt = if (resume) existing else 0L
            val total = conn.contentLengthLong.let { if (it > 0) it + startAt else 0L }

            conn.inputStream.use { input ->
                RandomAccessFile(item.file, "rw").use { raf ->
                    raf.seek(startAt)
                    var written = startAt
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        raf.write(buffer, 0, read)
                        written += read
                        onProgress(written, total)
                    }
                }
            }
            item.copy(
                totalBytes = total,
                doneBytes = item.file.length(),
                state = DesktopDownload.State.DONE
            )
        } catch (e: Exception) {
            item.copy(
                state = DesktopDownload.State.FAILED,
                doneBytes = if (item.file.exists()) item.file.length() else 0L,
                error = e.message ?: "Download failed"
            )
        } finally {
            runCatching { conn?.disconnect() }
        }
    }
}
