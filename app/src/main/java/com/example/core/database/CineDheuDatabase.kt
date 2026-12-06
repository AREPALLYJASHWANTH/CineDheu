package com.example.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.domain.model.DownloadRecord
import com.example.domain.model.DownloadState
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "home_catalogue_cache")
data class HomeCacheEntity(
    @PrimaryKey val cacheKey: String,
    val payloadJson: String,
    val cachedAt: Long
)

@Entity(tableName = "download_records")
data class DownloadRecordEntity(
    @PrimaryKey val downloadId: String,
    val mediaId: String,
    val episodeId: String?,
    val title: String,
    val episodeTitle: String?,
    val contentUrl: String,
    val streamUrl: String,
    val localUri: String?,
    val posterUrl: String?,
    val qualityLabel: String?,
    val state: String,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
    val updatedAt: Long,
    val failureReason: String?
) {
    fun toDomain(): DownloadRecord = DownloadRecord(
        downloadId = downloadId,
        mediaId = mediaId,
        episodeId = episodeId,
        title = title,
        episodeTitle = episodeTitle,
        contentUrl = contentUrl,
        streamUrl = streamUrl,
        localUri = localUri,
        posterUrl = posterUrl,
        qualityLabel = qualityLabel,
        state = DownloadState.fromName(state),
        bytesDownloaded = bytesDownloaded,
        totalBytes = totalBytes,
        speedBytesPerSec = speedBytesPerSec,
        updatedAt = updatedAt,
        failureReason = failureReason
    )
}

@Dao
interface HomeCacheDao {
    @Query("SELECT * FROM home_catalogue_cache WHERE cacheKey = :key LIMIT 1")
    suspend fun getCache(key: String): HomeCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCache(entity: HomeCacheEntity)

    @Query("DELETE FROM home_catalogue_cache")
    suspend fun clearAll()
}

@Dao
interface DownloadRecordDao {
    @Query("SELECT * FROM download_records ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<DownloadRecordEntity>>

    @Query("SELECT * FROM download_records WHERE downloadId = :downloadId LIMIT 1")
    suspend fun getById(downloadId: String): DownloadRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: DownloadRecordEntity)

    @Query("DELETE FROM download_records WHERE downloadId = :downloadId")
    suspend fun deleteById(downloadId: String)

    @Query("DELETE FROM download_records")
    suspend fun deleteAll()
}

@Database(
    entities = [HomeCacheEntity::class, DownloadRecordEntity::class],
    version = 1,
    exportSchema = false
)
abstract class CineDheuDatabase : RoomDatabase() {
    abstract fun homeCacheDao(): HomeCacheDao
    abstract fun downloadRecordDao(): DownloadRecordDao

    companion object {
        @Volatile
        private var INSTANCE: CineDheuDatabase? = null

        fun getInstance(context: Context): CineDheuDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CineDheuDatabase::class.java,
                    "cinedheu.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
