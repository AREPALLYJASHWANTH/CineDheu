package com.example.media.download

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.Executors

@OptIn(UnstableApi::class)
object Media3Holder {
    const val DOWNLOAD_NOTIFICATION_CHANNEL_ID = "cinedheu_offline_downloads"
    const val DOWNLOAD_NOTIFICATION_ID = 4201

    @Volatile
    private var databaseProvider: StandaloneDatabaseProvider? = null

    @Volatile
    private var downloadCache: SimpleCache? = null

    @Volatile
    private var streamCache: SimpleCache? = null

    @Volatile
    private var downloadManager: DownloadManager? = null

    @Volatile
    private var notificationHelper: DownloadNotificationHelper? = null

    fun getDatabaseProvider(context: Context): StandaloneDatabaseProvider {
        return databaseProvider ?: synchronized(this) {
            databaseProvider ?: StandaloneDatabaseProvider(context.applicationContext)
                .also { databaseProvider = it }
        }
    }

    fun getDownloadCache(context: Context): SimpleCache {
        return downloadCache ?: synchronized(this) {
            downloadCache ?: run {
                val dir = File(context.applicationContext.filesDir, "media3_offline_cache")
                if (!dir.exists()) dir.mkdirs()
                SimpleCache(dir, NoOpCacheEvictor(), getDatabaseProvider(context))
            }.also { downloadCache = it }
        }
    }

    fun getStreamCache(context: Context): SimpleCache {
        return streamCache ?: synchronized(this) {
            streamCache ?: run {
                val dir = File(context.applicationContext.cacheDir, "media_stream_cache")
                if (!dir.exists()) dir.mkdirs()
                SimpleCache(
                    dir,
                    LeastRecentlyUsedCacheEvictor(150L * 1024L * 1024L),
                    getDatabaseProvider(context)
                )
            }.also { streamCache = it }
        }
    }

    fun createCacheDataSourceFactory(
        context: Context,
        okHttpClient: OkHttpClient,
        forOfflineDownload: Boolean
    ): CacheDataSource.Factory {
        val upstream = OkHttpDataSource.Factory(okHttpClient)
        val cache = if (forOfflineDownload) getDownloadCache(context) else getStreamCache(context)
        return CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(upstream)
            .setCacheWriteDataSinkFactory(null)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    fun getDownloadManager(context: Context, okHttpClient: OkHttpClient): DownloadManager {
        return downloadManager ?: synchronized(this) {
            downloadManager ?: run {
                val upstream = OkHttpDataSource.Factory(okHttpClient)
                DownloadManager(
                    context.applicationContext,
                    getDatabaseProvider(context),
                    getDownloadCache(context),
                    upstream,
                    Executors.newFixedThreadPool(4)
                ).apply {
                    maxParallelDownloads = 2
                }
            }.also { downloadManager = it }
        }
    }

    fun getNotificationHelper(context: Context): DownloadNotificationHelper {
        return notificationHelper ?: synchronized(this) {
            notificationHelper ?: DownloadNotificationHelper(
                context.applicationContext,
                DOWNLOAD_NOTIFICATION_CHANNEL_ID
            ).also { notificationHelper = it }
        }
    }
}
