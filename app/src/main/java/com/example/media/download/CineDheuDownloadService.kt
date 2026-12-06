package com.example.media.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.Scheduler
import com.example.CineDheuApplication
import com.example.R
import com.example.domain.model.DownloadState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class CineDheuDownloadService : DownloadService(
    Media3Holder.DOWNLOAD_NOTIFICATION_ID,
    DEFAULT_FOREGROUND_NOTIFICATION_UPDATE_INTERVAL,
    Media3Holder.DOWNLOAD_NOTIFICATION_CHANNEL_ID,
    R.string.download_channel_name,
    0
) {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        ensureNotificationChannel()
        super.onCreate()
    }

    override fun getDownloadManager(): DownloadManager {
        val app = application as CineDheuApplication
        val manager = Media3Holder.getDownloadManager(this, app.container.okHttpClient)
        attachSyncListener(manager, app)
        return manager
    }

    override fun getScheduler(): Scheduler? = null

    override fun getForegroundNotification(
        downloads: MutableList<Download>,
        notMetRequirements: Int
    ): Notification {
        val active = downloads.firstOrNull {
            it.state == Download.STATE_DOWNLOADING || it.state == Download.STATE_QUEUED
        } ?: downloads.firstOrNull()

        if (active == null) {
            return Media3Holder.getNotificationHelper(this).buildProgressNotification(
                this,
                R.drawable.ic_launcher_foreground,
                null,
                null,
                downloads,
                notMetRequirements
            )
        }

        val id = active.request.id
        val title = active.request.data.toString(Charsets.UTF_8).ifBlank { "Offline media" }
        val pct = active.percentDownloaded.toInt().coerceIn(0, 100)

        val pauseIntent = PendingIntent.getBroadcast(
            this,
            id.hashCode(),
            Intent(this, DownloadActionReceiver::class.java).apply {
                action = DownloadActionReceiver.ACTION_PAUSE
                putExtra(DownloadActionReceiver.EXTRA_DOWNLOAD_ID, id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cancelIntent = PendingIntent.getBroadcast(
            this,
            id.hashCode() + 1,
            Intent(this, DownloadActionReceiver::class.java).apply {
                action = DownloadActionReceiver.ACTION_CANCEL
                putExtra(DownloadActionReceiver.EXTRA_DOWNLOAD_ID, id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, Media3Holder.DOWNLOAD_NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(
                if (active.state == Download.STATE_DOWNLOADING) "Downloading • $pct%"
                else "Queued for download"
            )
            .setProgress(100, pct, pct <= 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_pause, "Pause", pauseIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelIntent)
            .build()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                Media3Holder.DOWNLOAD_NOTIFICATION_CHANNEL_ID,
                getString(R.string.download_channel_name),
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }
    }

    private fun attachSyncListener(manager: DownloadManager, app: CineDheuApplication) {
        if (listenerAttached) return
        listenerAttached = true
        manager.addListener(object : DownloadManager.Listener {
            override fun onDownloadChanged(
                downloadManager: DownloadManager,
                download: Download,
                finalException: Exception?
            ) {
                serviceScope.launch {
                    val dao = app.container.database.downloadRecordDao()
                    val existing = dao.getById(download.request.id) ?: return@launch
                    val mappedState = when (download.state) {
                        Download.STATE_QUEUED -> DownloadState.QUEUED
                        Download.STATE_DOWNLOADING -> DownloadState.DOWNLOADING
                        Download.STATE_STOPPED -> DownloadState.PAUSED
                        Download.STATE_COMPLETED -> DownloadState.COMPLETED
                        Download.STATE_FAILED -> DownloadState.FAILED
                        Download.STATE_REMOVING -> DownloadState.CANCELLED
                        else -> DownloadState.QUEUED
                    }
                    dao.upsert(
                        existing.copy(
                            state = mappedState.name,
                            bytesDownloaded = download.bytesDownloaded,
                            totalBytes = download.contentLength.coerceAtLeast(download.bytesDownloaded),
                            localUri = if (mappedState == DownloadState.COMPLETED) {
                                download.request.uri.toString()
                            } else existing.localUri,
                            updatedAt = System.currentTimeMillis(),
                            failureReason = finalException?.localizedMessage
                                ?: if (mappedState == DownloadState.FAILED) "Download failed (code ${download.failureReason})" else null
                        )
                    )
                }
            }
        })
    }

    companion object {
        @Volatile
        private var listenerAttached = false
    }
}
