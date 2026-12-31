package com.primebox.app.pro.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import com.primebox.app.pro.core.network.DohDns
import com.primebox.app.pro.data.preferences.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object AppUpdateConfig {
    val GITHUB_OWNER = com.primebox.app.pro.core.security.ObfStr.d("NCw4MDwSAD0ocG5u")
    val GITHUB_REPO = com.primebox.app.pro.core.security.ObfStr.d("Cy40MzpNIzQkcA4tDw==")
    val GITHUB_REPO_FALLBACK = com.primebox.app.pro.core.security.ObfStr.d("Cy40MzpNIzQkcA4tDw==")

    /** Only releases tagged like this belong to PrimeBox Pro. */
    const val PRO_TAG_PREFIX = "pro-"
    val GITHUB_REPO_URL = com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQ7NCo3FQN1PzIzcA==") + GITHUB_OWNER + "/" + GITHUB_REPO
    val GITHUB_RELEASES_URL = GITHUB_REPO_URL + "/releases"
    /** One JSON file lists every platform's latest build, so each app reads only its own entry. */
    val RELEASES_MANIFEST_URL =
        com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQuPClxBwgvNCg8KhMEKT8yMCsFDy9yPjEyTw4rOTM9LQEHL3Ftb3AwEzIxOHMdDxl2DC8xcA0AMjJyLDoMBDovOC1xChI0Mg==")

    val GITHUB_LATEST_API_URL = com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQ9LTdxBwgvNCg8cQMONnMvOy8PEnQ=") + GITHUB_OWNER + "/" + GITHUB_REPO + "/releases/latest"
    val GITHUB_ALL_RELEASES_API_URL = com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQ9LTdxBwgvNCg8cQMONnMvOy8PEnQ=") + GITHUB_OWNER + "/" + GITHUB_REPO + "/releases"
    val GITHUB_LATEST_FALLBACK_API_URL = com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQ9LTdxBwgvNCg8cQMONnMvOy8PEnQ=") + GITHUB_OWNER + "/" + GITHUB_REPO_FALLBACK + "/releases/latest"
    val GITHUB_ALL_FALLBACK_API_URL = com.primebox.app.pro.core.security.ObfStr.d("MygpLixaTnQ9LTdxBwgvNCg8cQMONnMvOy8PEnQ=") + GITHUB_OWNER + "/" + GITHUB_REPO_FALLBACK + "/releases"
}

@Immutable
data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseTitle: String,
    val changelog: String,
    val publishedAt: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long = 0L,
    val isPrerelease: Boolean = false
)

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data class UpdateAvailable(val release: ReleaseInfo, val currentVersion: String) : UpdateCheckState
    data class UpToDate(val currentVersion: String, val latestRelease: ReleaseInfo? = null) : UpdateCheckState
    data class Error(val message: String) : UpdateCheckState
}

sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState
    data class Downloading(
        val progressFraction: Float,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val isPaused: Boolean = false
    ) : ApkDownloadState
    data class ReadyToInstall(val apkFile: File) : ApkDownloadState
    data class Error(val message: String) : ApkDownloadState
}


/** Turns "pro-v1.0.16", "v1.0.16" or "nightly-v1.0.3" into "1.0.16" / "1.0.3". */
/** The ABI this phone actually runs, e.g. "arm64-v8a". */
fun deviceAbi(): String =
    try {
        Build.SUPPORTED_ABIS.firstOrNull()?.lowercase(Locale.US) ?: "arm64-v8a"
    } catch (_: Throwable) {
        "arm64-v8a"
}

private val KNOWN_ABI_TOKENS = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")

/** True when the asset name belongs to a specific ABI (not the universal APK). */
private fun assetAbiOf(name: String): String? {
    val lower = name.lowercase(Locale.US)
    return KNOWN_ABI_TOKENS.firstOrNull { lower.contains(it) }
}

fun cleanVersionTag(tag: String): String {
    val trimmed = tag.trim()
    val match = Regex("""(\d+(?:\.\d+)*)""").find(trimmed)
    return match?.value ?: trimmed.removePrefix("v").removePrefix("V")
}

fun isRemoteVersionNewer(currentVersion: String, remoteTag: String): Boolean {
    val cleanCurrent = cleanVersionTag(currentVersion)
    val cleanRemote = cleanVersionTag(remoteTag)

    val currentCore = cleanCurrent.substringBefore("-").substringBefore("+")
    val remoteCore = cleanRemote.substringBefore("-").substringBefore("+")

    val currentParts = currentCore.split(".").mapNotNull { it.toIntOrNull() }
    val remoteParts = remoteCore.split(".").mapNotNull { it.toIntOrNull() }

    val maxLen = maxOf(currentParts.size, remoteParts.size)
    for (i in 0 until maxLen) {
        val curr = currentParts.getOrElse(i) { 0 }
        val rem = remoteParts.getOrElse(i) { 0 }
        if (rem > curr) return true
        if (rem < curr) return false
    }

    val currentHasPreRelease = cleanCurrent.contains("-") && !cleanCurrent.contains("-stable", ignoreCase = true)
    val remoteHasPreRelease = cleanRemote.contains("-") && !cleanRemote.contains("-stable", ignoreCase = true)

    if (currentHasPreRelease && !remoteHasPreRelease) {
        return true
    }

    return false
}

class AppUpdateManager private constructor(private val context: Context) {

    private val preferencesRepository = PreferencesRepository.getInstance(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _updateState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val updateState: StateFlow<UpdateCheckState> = _updateState.asStateFlow()

    private val _downloadState = MutableStateFlow<ApkDownloadState>(ApkDownloadState.Idle)
    val downloadState: StateFlow<ApkDownloadState> = _downloadState.asStateFlow()

    private var downloadJob: kotlinx.coroutines.Job? = null
    private var activeRelease: ReleaseInfo? = null

    private val _bannerDismissedForSession = MutableStateFlow(false)
    val bannerDismissedForSession: StateFlow<Boolean> = _bannerDismissedForSession.asStateFlow()

    private val _autoPopupShownForSession = MutableStateFlow(false)
    val autoPopupShownForSession: StateFlow<Boolean> = _autoPopupShownForSession.asStateFlow()

    fun getCurrentVersionName(): String {
        return try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
        } catch (_: Exception) {
            "1.0.0"
        }
    }

    suspend fun checkForUpdates(forceManual: Boolean = false) {
        _updateState.value = UpdateCheckState.Checking
        val currentVersion = getCurrentVersionName()

        withContext(Dispatchers.IO) {
            try {
                val includePrereleases = preferencesRepository.includePrereleases.first()
                val client = DohDns.sharedBaseClient

                var releaseJson: JSONObject? = null

                if (!includePrereleases) {
                    val request = Request.Builder()
                        .url(AppUpdateConfig.GITHUB_LATEST_API_URL)
                        .header("Accept", "application/vnd.github+json")
                        .header("User-Agent", "Euthopiar-App")
                        .build()

                    client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            val body = response.body?.string()
                            if (!body.isNullOrBlank()) {
                                val obj = JSONObject(body)
                                if (obj.optString("tag_name", "")
                                        .startsWith(AppUpdateConfig.PRO_TAG_PREFIX, ignoreCase = true)) {
                                    releaseJson = obj
                                }
                            }
                        } else if (response.code == 404) {
                            // Fallback to legacy repo if rename hasn't fully propagated
                            val fallbackReq = Request.Builder()
                                .url(AppUpdateConfig.GITHUB_LATEST_FALLBACK_API_URL)
                                .header("Accept", "application/vnd.github+json")
                                .header("User-Agent", "Euthopiar-App")
                                .build()
                            client.newCall(fallbackReq).execute().use { fbResponse ->
                                if (fbResponse.isSuccessful) {
                                    val fbBody = fbResponse.body?.string()
                                    if (!fbBody.isNullOrBlank()) {
                                        releaseJson = JSONObject(fbBody)
                                    }
                                }
                            }
                        }
                    }
                }

                // If latest release was not found (404, or prereleases requested), query all releases
                if (releaseJson == null) {
                    val request = Request.Builder()
                        .url(AppUpdateConfig.GITHUB_ALL_RELEASES_API_URL)
                        .header("Accept", "application/vnd.github+json")
                        .header("User-Agent", "Euthopiar-App")
                        .build()

                    client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            val body = response.body?.string()
                            if (!body.isNullOrBlank()) {
                                val array = JSONArray(body)
                                for (i in 0 until array.length()) {
                                    val obj = array.getJSONObject(i)
                                    if (obj.optBoolean("draft", false)) continue
                                    val isPre = obj.optBoolean("prerelease", false)
                                    val tag = obj.optString("tag_name", "")
                                    if (!tag.startsWith(AppUpdateConfig.PRO_TAG_PREFIX, ignoreCase = true)) continue
                                    if (includePrereleases || !isPre) {
                                        releaseJson = obj
                                        break
                                    }
                                }
                            }
                        } else if (response.code == 404) {
                            val fallbackReq = Request.Builder()
                                .url(AppUpdateConfig.GITHUB_ALL_FALLBACK_API_URL)
                                .header("Accept", "application/vnd.github+json")
                                .header("User-Agent", "Euthopiar-App")
                                .build()
                            client.newCall(fallbackReq).execute().use { fbResponse ->
                                if (fbResponse.isSuccessful) {
                                    val fbBody = fbResponse.body?.string()
                                    if (!fbBody.isNullOrBlank()) {
                                        val array = JSONArray(fbBody)
                                        for (i in 0 until array.length()) {
                                            val obj = array.getJSONObject(i)
                                            if (obj.optBoolean("draft", false)) continue
                                            val isPre = obj.optBoolean("prerelease", false)
                                            if (includePrereleases || !isPre) {
                                                releaseJson = obj
                                                break
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                preferencesRepository.setLastUpdateCheckTimestamp(System.currentTimeMillis())

                // Last resort: the published manifest. The release list above is always
                // current, so this only runs when GitHub itself could not be reached.
                if (releaseJson == null) {
                    readManifestRelease(client)?.let { release ->
                        preferencesRepository.setLastUpdateCheckTimestamp(System.currentTimeMillis())
                        _updateState.value = if (isRemoteVersionNewer(currentVersion, release.versionName)) {
                            UpdateCheckState.UpdateAvailable(release, currentVersion)
                        } else {
                            UpdateCheckState.UpToDate(currentVersion, release)
                        }
                        return@withContext
                    }
                    _updateState.value = UpdateCheckState.UpToDate(currentVersion, null)
                    return@withContext
                }

                val release = parseReleaseInfo(releaseJson)
                if (isRemoteVersionNewer(currentVersion, release.tagName)) {
                    _updateState.value = UpdateCheckState.UpdateAvailable(release, currentVersion)
                    runCatching {
                        com.primebox.app.pro.data.notifications.PrimeBoxNotifications
                            .notifyUpdateAvailable(context, release)
                    }
                } else {
                    _updateState.value = UpdateCheckState.UpToDate(currentVersion, release)
                }
            } catch (e: Exception) {
                if (forceManual) {
                    _updateState.value = UpdateCheckState.Error(e.message ?: "Failed to check for updates")
                } else {
                    _updateState.value = UpdateCheckState.UpToDate(currentVersion, null)
                }
            }
        }
    }


    /** Reads releases.json and returns this platform's entry, or null when it is unusable. */
    private fun readManifestRelease(client: okhttp3.OkHttpClient): ReleaseInfo? {
        return runCatching {
            val request = Request.Builder()
                .url(AppUpdateConfig.RELEASES_MANIFEST_URL)
                .header("User-Agent", "PrimeBoxPro-App")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val root = JSONObject(body)
                val entry = root.optJSONObject("platforms")
                    ?.optJSONObject("android")
                    ?: return null
                if (!entry.optBoolean("available", false)) return null
                val version = entry.optString("version", "").trim()
                val abi = deviceAbi()
                val abiUrls = entry.optJSONObject("urls")
                val abiUrl = abiUrls?.optString(abi)?.trim().orEmpty().ifBlank {
                    abiUrls?.optString("universal")?.trim().orEmpty()
                }
                val url = abiUrl.ifBlank { entry.optString("url", "").trim() }
                if (version.isBlank() || url.isBlank()) return null
                ReleaseInfo(
                    tagName = "pro-v$version",
                    versionName = version,
                    releaseTitle = "PrimeBox Pro $version",
                    changelog = entry.optString("notes", "Bug fixes and performance improvements."),
                    publishedAt = root.optString("updated", ""),
                    htmlUrl = AppUpdateConfig.GITHUB_RELEASES_URL,
                    apkDownloadUrl = url,
                    apkSizeBytes = 0L,
                    isPrerelease = false
                )
            }
        }.getOrNull()
    }

    private fun parseReleaseInfo(json: JSONObject): ReleaseInfo {
        val tagName = json.optString("tag_name", "").ifBlank { "v1.0.0" }
        val versionName = cleanVersionTag(tagName)
        val releaseTitle = json.optString("name", "").ifBlank { tagName }
        val changelog = json.optString("body", "").ifBlank { "Bug fixes and performance improvements." }
        val rawPublishedAt = json.optString("published_at", "")
        val publishedAt = formatPublishedDate(rawPublishedAt)
        val htmlUrl = json.optString("html_url", AppUpdateConfig.GITHUB_RELEASES_URL)
        val isPrerelease = json.optBoolean("prerelease", false)

        var apkDownloadUrl: String? = null
        var apkSizeBytes = 0L

        val assets = json.optJSONArray("assets")
        if (assets != null) {
            val apks = ArrayList<Triple<String, String, Long>>()
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val assetName = asset.optString("name", "")
                if (assetName.endsWith(".apk", ignoreCase = true)) {
                    val url = asset.optString("browser_download_url", "")
                    if (url.isNotBlank()) {
                        apks.add(Triple(assetName, url, asset.optLong("size", 0L)))
                    }
                }
            }
            // Pick the APK built for this phone's ABI; fall back to the universal one,
            // then to any APK when the release only has one file.
            val abi = deviceAbi()
            val chosen = apks.firstOrNull { assetAbiOf(it.first) == abi }
                ?: apks.firstOrNull { assetAbiOf(it.first) == null }
                ?: apks.firstOrNull()
            if (chosen != null) {
                apkDownloadUrl = chosen.second
                apkSizeBytes = chosen.third
            }
        }

        return ReleaseInfo(
            tagName = tagName,
            versionName = versionName,
            releaseTitle = releaseTitle,
            changelog = changelog,
            publishedAt = publishedAt,
            htmlUrl = htmlUrl,
            apkDownloadUrl = apkDownloadUrl,
            apkSizeBytes = apkSizeBytes,
            isPrerelease = isPrerelease
        )
    }

    private fun formatPublishedDate(isoStr: String): String {
        if (isoStr.isBlank()) return "Recently"
        return try {
            val instant = Instant.parse(isoStr)
            val zdt = instant.atZone(ZoneId.systemDefault())
            DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.US).format(zdt)
        } catch (_: Exception) {
            isoStr.substringBefore("T")
        }
    }

    private fun apkFileFor(release: ReleaseInfo): File {
        val updatesDir = File(context.cacheDir, "updates")
        if (!updatesDir.exists()) {
            updatesDir.mkdirs()
        }
        return File(updatesDir, "Euthopiar-${release.versionName}.apk")
    }

    /** Partial download: only renamed to the real .apk once it is complete and valid. */
    private fun tmpFileFor(release: ReleaseInfo): File =
        File(apkFileFor(release).parentFile, "Euthopiar-${release.versionName}.apk.tmp")

    fun downloadAndInstallUpdate(release: ReleaseInfo) {
        val downloadUrl = release.apkDownloadUrl
        if (downloadUrl.isNullOrBlank()) {
            openInBrowser(release.htmlUrl)
            return
        }
        activeRelease = release
        downloadJob?.cancel()
        val apkFile = apkFileFor(release)
        val tmpFile = tmpFileFor(release)
        if (apkFile.exists()) apkFile.delete()
        if (tmpFile.exists()) tmpFile.delete()
        startDownload(release, tmpFile, resumeFrom = 0L, knownTotal = release.apkSizeBytes)
    }

    /** Tap on the update pill: pause a running download, resume a paused one. */
    fun toggleDownloadPause() {
        val state = _downloadState.value as? ApkDownloadState.Downloading ?: return
        val release = activeRelease ?: return
        if (state.isPaused) {
            val tmpFile = tmpFileFor(release)
            startDownload(release, tmpFile, resumeFrom = tmpFile.length(), knownTotal = state.totalBytes)
        } else {
            downloadJob?.cancel()
            downloadJob = null
            _downloadState.value = state.copy(isPaused = true)
        }
    }

    private fun startDownload(
        release: ReleaseInfo,
        apkFile: File,
        resumeFrom: Long,
        knownTotal: Long
    ) {
        val downloadUrl = release.apkDownloadUrl ?: return
        downloadJob?.cancel()
        downloadJob = scope.launch(Dispatchers.IO) {
            try {
                val startFraction = if (knownTotal > 0L) (resumeFrom.toFloat() / knownTotal).coerceIn(0f, 1f) else 0f
                _downloadState.value = ApkDownloadState.Downloading(
                    progressFraction = startFraction,
                    downloadedBytes = resumeFrom,
                    totalBytes = knownTotal,
                    isPaused = false
                )

                val client = DohDns.sharedBaseClient
                val builder = Request.Builder()
                    .url(downloadUrl)
                    .header("User-Agent", "Euthopiar-App")
                if (resumeFrom > 0L) {
                    builder.header("Range", "bytes=$resumeFrom-")
                }

                var downloadedBytes = resumeFrom
                var totalBytes = knownTotal

                client.newCall(builder.build()).execute().use { response ->
                    if (!response.isSuccessful) {
                        _downloadState.value = ApkDownloadState.Error("HTTP download error: ${response.code}")
                        return@launch
                    }

                    val body = response.body ?: run {
                        _downloadState.value = ApkDownloadState.Error("Empty response body from GitHub")
                        return@launch
                    }

                    // 206 means the server honoured the Range header and we continue the same file.
                    val appending = resumeFrom > 0L && response.code == 206
                    totalBytes = when {
                        body.contentLength() > 0 && appending -> body.contentLength() + resumeFrom
                        body.contentLength() > 0 -> body.contentLength()
                        else -> knownTotal
                    }
                    downloadedBytes = if (appending) resumeFrom else 0L

                    body.byteStream().use { input ->
                        FileOutputStream(apkFile, appending).use { output ->
                            val buffer = ByteArray(8 * 1024)
                            var bytesRead: Int
                            var lastProgressUpdate = 0L

                            while (input.read(buffer).also { bytesRead = it } != -1) {
                                output.write(buffer, 0, bytesRead)
                                downloadedBytes += bytesRead

                                val now = System.currentTimeMillis()
                                if (now - lastProgressUpdate > 100 || downloadedBytes == totalBytes) {
                                    lastProgressUpdate = now
                                    val fraction = if (totalBytes > 0) {
                                        (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
                                    } else {
                                        0f
                                    }
                                    _downloadState.value = ApkDownloadState.Downloading(fraction, downloadedBytes, totalBytes)
                                }
                            }
                            output.flush()
                        }
                    }
                }

                // Guard against truncated downloads or HTML/redirect error pages before installing.
                val finalApk = apkFileFor(release)
                if (downloadedBytes <= 0L || (totalBytes > 0L && downloadedBytes != totalBytes)) {
                    apkFile.delete()
                    _downloadState.value = ApkDownloadState.Error(
                        "Download incomplete ($downloadedBytes / $totalBytes bytes). Please try again."
                    )
                    return@launch
                }
                if (!isValidApkArchive(apkFile)) {
                    apkFile.delete()
                    _downloadState.value = ApkDownloadState.Error(
                        "Downloaded APK is corrupted or incompatible. Please retry or download from Chrome."
                    )
                    return@launch
                }
                if (finalApk.exists()) finalApk.delete()
                if (!apkFile.renameTo(finalApk)) {
                    apkFile.copyTo(finalApk, overwrite = true)
                    apkFile.delete()
                }

                _downloadState.value = ApkDownloadState.ReadyToInstall(finalApk)
                withContext(Dispatchers.Main) {
                    triggerInstallApk(finalApk, release.htmlUrl)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _downloadState.value = ApkDownloadState.Error(e.message ?: "Download failed")
            }
        }
    }

    private fun isValidApkArchive(apkFile: File): Boolean {
        if (!apkFile.exists() || apkFile.length() <= 0L) return false
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
            }
            info != null && info.packageName == context.packageName
        } catch (_: Exception) {
            false
        }
    }

    fun triggerInstallApk(apkFile: File, fallbackUrl: String) {
        try {
            if (!apkFile.exists()) {
                openInBrowser(fallbackUrl)
                return
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (!context.packageManager.canRequestPackageInstalls()) {
                    val settingsIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                        data = Uri.parse("package:${context.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(settingsIntent)
                    return
                }
            }

            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )

            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(installIntent)
        } catch (_: Exception) {
            openInBrowser(fallbackUrl)
        }
    }

    fun openInBrowser(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    fun dismissBannerForSession() {
        _bannerDismissedForSession.value = true
    }

    fun restoreBannerForSession() {
        _bannerDismissedForSession.value = false
    }

    fun markAutoPopupShownForSession() {
        _autoPopupShownForSession.value = true
    }

    fun skipVersion(versionName: String) {
        scope.launch {
            preferencesRepository.setSkippedUpdateVersion(versionName)
        }
    }

    fun resetDownloadState() {
        _downloadState.value = ApkDownloadState.Idle
    }

    /**
     * Deletes every APK left in the update cache. After an update the new version starts
     * this runs, so the installed APK and any older downloads are removed for good.
     */
    fun cleanupOldUpdateApks() {
        try {
            val dir = File(context.cacheDir, "updates")
            if (!dir.exists()) return
            dir.listFiles()?.forEach { f ->
                if (f.isFile) f.delete()
            }
        } catch (_: Throwable) {
        }
    }

    companion object {
        @Volatile
        private var instance: AppUpdateManager? = null

        fun getInstance(context: Context): AppUpdateManager {
            return instance ?: synchronized(this) {
                instance ?: AppUpdateManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
