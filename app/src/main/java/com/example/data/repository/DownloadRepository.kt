package com.example.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import com.example.core.database.DownloadRecordDao
import com.example.core.database.DownloadRecordEntity
import com.example.domain.model.DownloadRecord
import com.example.domain.model.DownloadState
import com.example.domain.model.stableHashId
import com.example.media.download.CineDheuDownloadService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@OptIn(UnstableApi::class)
class DownloadRepository(
    private val context: Context,
    private val dao: DownloadRecordDao
) {
    fun observeDownloads(): Flow<List<DownloadRecord>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    suspend fun getDownloadById(downloadId: String): DownloadRecord? =
        withContext(Dispatchers.IO) { dao.getById(downloadId)?.toDomain() }

    suspend fun enqueueDownload(
        mediaId: String,
        episodeId: String?,
        title: String,
        episodeTitle: String?,
        contentUrl: String,
        streamUrl: String,
        posterUrl: String?,
        qualityLabel: String?,
        wifiOnly: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        if (wifiOnly && !isOnWifi()) {
            return@withContext Result.failure(
                IllegalStateException("Wi-Fi Only Downloads is enabled in Settings. Connect to Wi-Fi to download.")
            )
        }
        val downloadId = stableHashId("$mediaId:${episodeId.orEmpty()}:$streamUrl")
        val entity = DownloadRecordEntity(
            downloadId = downloadId,
            mediaId = mediaId,
            episodeId = episodeId,
            title = title,
            episodeTitle = episodeTitle,
            contentUrl = contentUrl,
            streamUrl = streamUrl,
            localUri = null,
            posterUrl = posterUrl,
            qualityLabel = qualityLabel,
            state = DownloadState.QUEUED.name,
            bytesDownloaded = 0L,
            totalBytes = 0L,
            speedBytesPerSec = 0L,
            updatedAt = System.currentTimeMillis(),
            failureReason = null
        )
        dao.upsert(entity)

        val displayTitle = if (episodeTitle.isNullOrBlank()) title else "$title • $episodeTitle"
        val request = DownloadRequest.Builder(downloadId, Uri.parse(streamUrl))
            .setData(displayTitle.toByteArray(Charsets.UTF_8))
            .build()
        DownloadService.sendAddDownload(
            context,
            CineDheuDownloadService::class.java,
            request,
            false
        )
        Result.success(downloadId)
    }

    suspend fun pauseDownload(downloadId: String) = withContext(Dispatchers.IO) {
        val existing = dao.getById(downloadId) ?: return@withContext
        dao.upsert(existing.copy(state = DownloadState.PAUSED.name, updatedAt = System.currentTimeMillis()))
        DownloadService.sendSetStopReason(
            context,
            CineDheuDownloadService::class.java,
            downloadId,
            1,
            false
        )
    }

    suspend fun resumeDownload(downloadId: String, wifiOnly: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        if (wifiOnly && !isOnWifi()) {
            return@withContext Result.failure(
                IllegalStateException("Connect to Wi-Fi to resume downloads.")
            )
        }
        val existing = dao.getById(downloadId) ?: return@withContext Result.failure(IllegalStateException("Download not found"))
        dao.upsert(existing.copy(state = DownloadState.QUEUED.name, failureReason = null, updatedAt = System.currentTimeMillis()))
        DownloadService.sendSetStopReason(
            context,
            CineDheuDownloadService::class.java,
            downloadId,
            0,
            false
        )
        Result.success(Unit)
    }

    suspend fun retryDownload(downloadId: String, wifiOnly: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        if (wifiOnly && !isOnWifi()) {
            return@withContext Result.failure(
                IllegalStateException("Connect to Wi-Fi to retry download.")
            )
        }
        val existing = dao.getById(downloadId) ?: return@withContext Result.failure(IllegalStateException("Download not found"))
        dao.upsert(existing.copy(state = DownloadState.QUEUED.name, failureReason = null, updatedAt = System.currentTimeMillis()))
        val displayTitle = if (existing.episodeTitle.isNullOrBlank()) existing.title else "${existing.title} • ${existing.episodeTitle}"
        val request = DownloadRequest.Builder(downloadId, Uri.parse(existing.streamUrl))
            .setData(displayTitle.toByteArray(Charsets.UTF_8))
            .build()
        DownloadService.sendAddDownload(
            context,
            CineDheuDownloadService::class.java,
            request,
            false
        )
        Result.success(Unit)
    }

    suspend fun deleteDownload(downloadId: String) = withContext(Dispatchers.IO) {
        DownloadService.sendRemoveDownload(
            context,
            CineDheuDownloadService::class.java,
            downloadId,
            false
        )
        dao.deleteById(downloadId)
    }

    suspend fun deleteAllDownloads() = withContext(Dispatchers.IO) {
        DownloadService.sendRemoveAllDownloads(
            context,
            CineDheuDownloadService::class.java,
            false
        )
        dao.deleteAll()
    }

    fun isOnWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
