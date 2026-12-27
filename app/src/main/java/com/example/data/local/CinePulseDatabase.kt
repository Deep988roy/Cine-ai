package com.example.data.local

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
import kotlinx.coroutines.flow.Flow

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED
}

@Entity(tableName = "offline_media")
data class OfflineMediaEntity(
    @PrimaryKey val mediaId: String,
    val mediaType: String, // "MOVIE" or "AUDIO"
    val title: String,
    val subtitle: String,
    val categoryLabel: String,
    val localFilePath: String,
    val remoteUrl: String,
    val progressPercent: Int,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val status: String, // DownloadStatus.name
    val coverRes: Int,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playback_progress")
data class PlaybackProgressEntity(
    @PrimaryKey val mediaId: String,
    val positionMs: Long,
    val durationMs: Long,
    val playbackSpeed: Float = 1.0f,
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface CinePulseDao {
    @Query("SELECT * FROM offline_media ORDER BY updatedAt DESC")
    fun observeAllDownloads(): Flow<List<OfflineMediaEntity>>

    @Query("SELECT * FROM offline_media WHERE mediaId = :mediaId LIMIT 1")
    suspend fun getDownloadById(mediaId: String): OfflineMediaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownload(entity: OfflineMediaEntity)

    @Query("DELETE FROM offline_media WHERE mediaId = :mediaId")
    suspend fun deleteDownload(mediaId: String)

    @Query("SELECT * FROM playback_progress ORDER BY updatedAt DESC")
    fun observeAllProgress(): Flow<List<PlaybackProgressEntity>>

    @Query("SELECT * FROM playback_progress WHERE mediaId = :mediaId LIMIT 1")
    suspend fun getProgress(mediaId: String): PlaybackProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: PlaybackProgressEntity)
}

@Database(
    entities = [OfflineMediaEntity::class, PlaybackProgressEntity::class],
    version = 1,
    exportSchema = false
)
abstract class CinePulseDatabase : RoomDatabase() {
    abstract fun cinePulseDao(): CinePulseDao

    companion object {
        @Volatile
        private var INSTANCE: CinePulseDatabase? = null

        fun getInstance(context: Context): CinePulseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CinePulseDatabase::class.java,
                    "cinepulse_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
