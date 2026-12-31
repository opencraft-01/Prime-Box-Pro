package com.primebox.app.pro.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.primebox.app.pro.MainActivity

class EuthopiarDownloadService : Service() {

    private var wakeLock: android.os.PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel(this)
    }

    /** Keeps the CPU awake so a download continues on the lock screen / screen off. */
    private fun acquireWakeLock() {
        try {
            if (wakeLock?.isHeld == true) return
            val pm = getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager ?: return
            wakeLock = pm.newWakeLock(
                android.os.PowerManager.PARTIAL_WAKE_LOCK,
                "PrimeBox:downloads"
            ).apply {
                setReferenceCounted(false)
                acquire(6 * 60 * 60 * 1000L)
            }
        } catch (_: Throwable) {
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.let { if (it.isHeld) it.release() }
            wakeLock = null
        } catch (_: Throwable) {
        }
    }

    /** Swiping the app away must not stop an active download. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        releaseWakeLock()
        super.onDestroy()
    }

    override fun onTimeout(startId: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            super.onTimeout(startId)
        }
        try {
            DownloadRepository.getInstance(this).pauseAllDownloadsForTimeout()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
        } catch (_: Exception) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val downloadId = intent?.getStringExtra(EXTRA_DOWNLOAD_ID)

        val repository = DownloadRepository.getInstance(this)

        when (action) {
            ACTION_START -> {
                acquireWakeLock()
                val notification = buildNotification(this, "Preparing download...", "", 0, true)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceCompat.startForeground(
                        this,
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            }
            ACTION_PAUSE -> {
                if (!downloadId.isNullOrBlank()) {
                    repository.pauseDownload(downloadId)
                }
            }
            ACTION_RESUME -> {
                if (!downloadId.isNullOrBlank()) {
                    repository.resumeDownload(downloadId)
                }
            }
            ACTION_CANCEL -> {
                if (!downloadId.isNullOrBlank()) {
                    repository.removeDownload(downloadId)
                }
            }
            ACTION_STOP_SERVICE -> {
                releaseWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }

        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            super.onTimeout(startId, fgsType)
        }
        android.util.Log.w("DownloadService", "Foreground service timed out for startId=$startId, fgsType=$fgsType. Pausing active downloads for timeout.")
        try {
            DownloadRepository.getInstance(this).pauseAllDownloadsForTimeout()
        } catch (_: Exception) {}
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    companion object {
        const val CHANNEL_ID = "euthopiar_downloads"
        const val NOTIFICATION_ID = 1001

        fun createNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val name = "Downloads"
                val descriptionText = "Active download notifications and progress"
                val importance = NotificationManager.IMPORTANCE_LOW
                val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                    description = descriptionText
                    setShowBadge(false)
                }
                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                notificationManager.createNotificationChannel(channel)
            }
        }

        fun buildNotification(
            context: Context,
            title: String,
            content: String,
            progress: Int,
            indeterminate: Boolean
        ): Notification {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setContentTitle(title)
                .setContentText(content)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setProgress(100, progress, indeterminate)
                .setContentIntent(pendingIntent)
                .build()
        }

        const val ACTION_START = "com.primebox.app.pro.download.START"
        const val ACTION_PAUSE = "com.primebox.app.pro.download.PAUSE"
        const val ACTION_RESUME = "com.primebox.app.pro.download.RESUME"
        const val ACTION_CANCEL = "com.primebox.app.pro.download.CANCEL"
        const val ACTION_STOP_SERVICE = "com.primebox.app.pro.download.STOP_SERVICE"

        const val EXTRA_DOWNLOAD_ID = "extra_download_id"

        fun start(context: Context) {
            val intent = Intent(context, EuthopiarDownloadService::class.java).apply {
                action = ACTION_START
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                // Ignore service start exception
            }
        }

        private val thumbnailCache = java.util.concurrent.ConcurrentHashMap<String, android.graphics.Bitmap>()
        private val thumbnailLoading = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

        /** Centre-crops a bitmap to 16:9 so the notification picture keeps the film ratio. */
        private fun cropTo16x9(src: android.graphics.Bitmap): android.graphics.Bitmap {
            val w = src.width
            val h = src.height
            if (w <= 0 || h <= 0) return src
            val target = 16f / 9f
            val ratio = w.toFloat() / h.toFloat()
            return try {
                if (ratio > target) {
                    val newW = (h * target).toInt().coerceAtLeast(1)
                    android.graphics.Bitmap.createBitmap(src, (w - newW) / 2, 0, newW, h)
                } else {
                    val newH = (w / target).toInt().coerceAtLeast(1)
                    android.graphics.Bitmap.createBitmap(src, 0, (h - newH) / 2, w, newH)
                }
            } catch (_: Throwable) {
                src
            }
        }

        private fun loadThumbnailAsync(url: String, onReady: (android.graphics.Bitmap) -> Unit) {
            thumbnailCache[url]?.let { onReady(it); return }
            if (thumbnailLoading.putIfAbsent(url, true) != null) return
            Thread {
                try {
                    val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                    conn.connectTimeout = 8000
                    conn.readTimeout = 8000
                    conn.setRequestProperty("User-Agent", "Mozilla/5.0")
                    conn.inputStream.use { input ->
                        val bmp = android.graphics.BitmapFactory.decodeStream(input)
                        if (bmp != null) {
                            val cropped = cropTo16x9(bmp)
                            thumbnailCache[url] = cropped
                            onReady(cropped)
                        }
                    }
                } catch (_: Throwable) {
                } finally {
                    thumbnailLoading.remove(url)
                }
            }.start()
        }

        fun updateProgress(
            context: Context,
            title: String,
            subtitle: String,
            progress: Int,
            downloadId: String,
            thumbnailUrl: String? = null
        ) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

            val pauseIntent = Intent(context, EuthopiarDownloadService::class.java).apply {
                action = ACTION_PAUSE
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
            }
            val pausePendingIntent = PendingIntent.getService(
                context,
                downloadId.hashCode(),
                pauseIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val cancelIntent = Intent(context, EuthopiarDownloadService::class.java).apply {
                action = ACTION_CANCEL
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
            }
            val cancelPendingIntent = PendingIntent.getService(
                context,
                downloadId.hashCode() + 1,
                cancelIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentPendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val thumb = thumbnailUrl?.let { thumbnailCache[it] }
            if (thumb == null && !thumbnailUrl.isNullOrBlank()) {
                // Load the 16:9 thumbnail once, then re-post the same notification with it.
                loadThumbnailAsync(thumbnailUrl) {
                    updateProgress(context, title, subtitle, progress, downloadId, thumbnailUrl)
                }
            }

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setContentTitle(title)
                .setContentText(subtitle)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setProgress(100, progress, false)
                .setContentIntent(contentPendingIntent)
                .addAction(android.R.drawable.ic_media_pause, "Pause", pausePendingIntent)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelPendingIntent)
            if (thumb != null) {
                builder.setLargeIcon(thumb)
                builder.setStyle(
                    NotificationCompat.BigPictureStyle()
                        .bigPicture(thumb)
                        .setSummaryText(subtitle)
                )
            }

            manager.notify(NOTIFICATION_ID, builder.build())
        }

        fun notifyComplete(context: Context, title: String) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentPendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setContentTitle(title)
                .setContentText("Download complete • Ready to play offline")
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setOngoing(false)
                .setAutoCancel(true)
                .setContentIntent(contentPendingIntent)
                .build()

            manager.notify(NOTIFICATION_ID, notification)
        }

        fun stop(context: Context) {
            val intent = Intent(context, EuthopiarDownloadService::class.java).apply {
                action = ACTION_STOP_SERVICE
            }
            try {
                context.startService(intent)
            } catch (e: Exception) {
                // Ignore
            }
        }
    }
}
