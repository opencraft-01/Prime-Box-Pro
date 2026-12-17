package com.primebox.app.pro.data.downloads

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/**
 * Copies a finished download into the phone's gallery so other apps can see it.
 *
 * Android 10 and newer go through MediaStore, which needs no storage permission.
 * Older versions write straight into the public Movies folder.
 */
object SaveToGallery {

    private const val ALBUM = "PrimeBox Pro"

    /** Returns true when the file landed in the gallery. */
    fun save(context: Context, file: File, displayName: String): Boolean {
        if (!file.exists() || file.length() == 0L) return false
        val safeName = displayName
            .replace(Regex("""[\\/:*?"<>|]"""), " ")
            .trim()
            .ifBlank { "PrimeBox_${System.currentTimeMillis()}" }
        val nameWithExt = if (safeName.contains('.')) safeName else "$safeName.mp4"

        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, nameWithExt)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/$ALBUM")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return false
                resolver.openOutputStream(uri)?.use { out ->
                    file.inputStream().use { input -> input.copyTo(out) }
                } ?: return false
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                    ALBUM
                )
                if (!dir.exists()) dir.mkdirs()
                val target = File(dir, nameWithExt)
                file.copyTo(target, overwrite = true)
                true
            }
        }.getOrDefault(false)
    }
}
