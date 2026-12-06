package com.example.media.download

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.DownloadService

@OptIn(UnstableApi::class)
class DownloadActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val downloadId = intent.getStringExtra(EXTRA_DOWNLOAD_ID) ?: return
        when (intent.action) {
            ACTION_PAUSE -> DownloadService.sendSetStopReason(
                context,
                CineDheuDownloadService::class.java,
                downloadId,
                1,
                false
            )
            ACTION_RESUME -> DownloadService.sendSetStopReason(
                context,
                CineDheuDownloadService::class.java,
                downloadId,
                0,
                false
            )
            ACTION_CANCEL -> DownloadService.sendRemoveDownload(
                context,
                CineDheuDownloadService::class.java,
                downloadId,
                false
            )
        }
    }

    companion object {
        const val ACTION_PAUSE = "com.example.action.DOWNLOAD_PAUSE"
        const val ACTION_RESUME = "com.example.action.DOWNLOAD_RESUME"
        const val ACTION_CANCEL = "com.example.action.DOWNLOAD_CANCEL"
        const val EXTRA_DOWNLOAD_ID = "extra_download_id"
    }
}
