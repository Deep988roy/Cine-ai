package com.example.data.download

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.util.Log
import com.example.data.local.CinePulseDao
import com.example.data.local.DownloadStatus
import com.example.data.local.OfflineMediaEntity
import com.example.data.model.AudioEpisode
import com.example.data.model.MovieStream
import com.example.notifications.CinePulseNotificationManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class StorageUsageSnapshot(
    val movieBytes: Long = 0L,
    val audioBytes: Long = 0L,
    val tempCacheBytes: Long = 0L,
    val deviceAvailableBytes: Long = 0L,
    val deviceTotalBytes: Long = 0L,
    val completedMoviesCount: Int = 0,
    val completedAudioCount: Int = 0
) {
    val totalOfflineBytes: Long get() = movieBytes + audioBytes
}

private const val TAG = "OfflineDownloadMgr"

class OfflineDownloadManager(
    context: Context,
    private val dao: CinePulseDao
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val downloadDir: File
        get() = File(appContext.filesDir, "offline_media").apply { mkdirs() }

    val downloadsFlow: Flow<List<OfflineMediaEntity>> = dao.observeAllDownloads()

    fun enqueueMovieDownload(movie: MovieStream, notifyOnComplete: Boolean) {
        val targetFile = File(downloadDir, "${movie.id}.mp4")
        val initial = OfflineMediaEntity(
            mediaId = movie.id,
            mediaType = "MOVIE",
            title = movie.title,
            subtitle = movie.durationLabel,
            categoryLabel = movie.category.label,
            localFilePath = targetFile.absolutePath,
            remoteUrl = movie.downloadableUrl,
            progressPercent = 0,
            bytesDownloaded = 0L,
            totalBytes = 0L,
            status = DownloadStatus.QUEUED.name,
            coverRes = movie.posterRes
        )
        startDownload(initial, targetFile, isVideo = true, notifyOnComplete = notifyOnComplete)
    }

    fun enqueueAudioDownload(episode: AudioEpisode, notifyOnComplete: Boolean) {
        val targetFile = File(downloadDir, "${episode.id}.mp3")
        val initial = OfflineMediaEntity(
            mediaId = episode.id,
            mediaType = "AUDIO",
            title = episode.title,
            subtitle = episode.seriesTitle,
            categoryLabel = episode.category.label,
            localFilePath = targetFile.absolutePath,
            remoteUrl = episode.audioUrl,
            progressPercent = 0,
            bytesDownloaded = 0L,
            totalBytes = 0L,
            status = DownloadStatus.QUEUED.name,
            coverRes = episode.coverRes
        )
        startDownload(initial, targetFile, isVideo = false, notifyOnComplete = notifyOnComplete)
    }

    private fun startDownload(
        initialEntity: OfflineMediaEntity,
        targetFile: File,
        isVideo: Boolean,
        notifyOnComplete: Boolean
    ) {
        activeJobs[initialEntity.mediaId]?.cancel()
        val job = scope.launch {
            dao.upsertDownload(initialEntity)
            val tempFile = File(targetFile.parentFile, "${targetFile.name}.part")
            try {
                val request = Request.Builder().url(initialEntity.remoteUrl).build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("HTTP ${response.code}")
                    }
                    val body = response.body ?: throw IllegalStateException("Empty response body")
                    val totalBytes = body.contentLength().coerceAtLeast(0L)
                    var downloaded = 0L
                    var lastReportTime = 0L

                    dao.upsertDownload(
                        initialEntity.copy(
                            status = DownloadStatus.DOWNLOADING.name,
                            totalBytes = totalBytes,
                            updatedAt = System.currentTimeMillis()
                        )
                    )

                    body.byteStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read

                                val now = System.currentTimeMillis()
                                if (now - lastReportTime >= 180L) {
                                    lastReportTime = now
                                    val pct = if (totalBytes > 0) {
                                        ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99)
                                    } else {
                                        50
                                    }
                                    dao.upsertDownload(
                                        initialEntity.copy(
                                            status = DownloadStatus.DOWNLOADING.name,
                                            progressPercent = pct,
                                            bytesDownloaded = downloaded,
                                            totalBytes = totalBytes,
                                            updatedAt = now
                                        )
                                    )
                                }
                            }
                        }
                    }

                    if (targetFile.exists()) targetFile.delete()
                    if (!tempFile.renameTo(targetFile)) {
                        tempFile.copyTo(targetFile, overwrite = true)
                        tempFile.delete()
                    }

                    dao.upsertDownload(
                        initialEntity.copy(
                            status = DownloadStatus.COMPLETED.name,
                            progressPercent = 100,
                            bytesDownloaded = downloaded,
                            totalBytes = if (totalBytes > 0) totalBytes else downloaded,
                            updatedAt = System.currentTimeMillis()
                        )
                    )

                    if (notifyOnComplete) {
                        CinePulseNotificationManager.showDownloadComplete(
                            appContext,
                            initialEntity.title,
                            isVideo
                        )
                    }
                }
            } catch (e: CancellationException) {
                tempFile.delete()
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Download failed for ${initialEntity.mediaId}", e)
                tempFile.delete()
                dao.upsertDownload(
                    initialEntity.copy(
                        status = DownloadStatus.FAILED.name,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            } finally {
                activeJobs.remove(initialEntity.mediaId)
            }
        }
        activeJobs[initialEntity.mediaId] = job
    }

    fun deleteDownload(mediaId: String) {
        activeJobs.remove(mediaId)?.cancel()
        scope.launch {
            val existing = dao.getDownloadById(mediaId)
            if (existing != null) {
                File(existing.localFilePath).delete()
                File("${existing.localFilePath}.part").delete()
            }
            dao.deleteDownload(mediaId)
        }
    }

    suspend fun resolvePlayableUri(mediaId: String, remoteUrl: String): Pair<Uri, Boolean> {
        val local = dao.getDownloadById(mediaId)
        if (local != null && local.status == DownloadStatus.COMPLETED.name) {
            val file = File(local.localFilePath)
            if (file.exists() && file.length() > 0L) {
                return Uri.fromFile(file) to true
            }
        }
        return Uri.parse(remoteUrl) to false
    }

    suspend fun computeStorageUsage(): StorageUsageSnapshot = withContext(Dispatchers.IO) {
        val all = dao.observeAllDownloads().first()
        val completedMovies = all.filter { it.mediaType == "MOVIE" && it.status == DownloadStatus.COMPLETED.name }
        val completedAudio = all.filter { it.mediaType == "AUDIO" && it.status == DownloadStatus.COMPLETED.name }
        val movieBytes = completedMovies.sumOf { File(it.localFilePath).takeIf(File::exists)?.length() ?: it.bytesDownloaded }
        val audioBytes = completedAudio.sumOf { File(it.localFilePath).takeIf(File::exists)?.length() ?: it.bytesDownloaded }
        val partBytes = downloadDir.listFiles()?.filter { it.name.endsWith(".part") }?.sumOf { it.length() } ?: 0L
        val appCacheBytes = directorySize(appContext.cacheDir)
        val statFs = try {
            StatFs(appContext.filesDir.absolutePath)
        } catch (_: Exception) {
            null
        }
        StorageUsageSnapshot(
            movieBytes = movieBytes,
            audioBytes = audioBytes,
            tempCacheBytes = partBytes + appCacheBytes,
            deviceAvailableBytes = statFs?.availableBytes ?: 0L,
            deviceTotalBytes = statFs?.totalBytes ?: 0L,
            completedMoviesCount = completedMovies.size,
            completedAudioCount = completedAudio.size
        )
    }

    suspend fun clearDownloadsByType(mediaType: String?): Int = withContext(Dispatchers.IO) {
        val all = dao.observeAllDownloads().first()
        val targets = if (mediaType == null) all else all.filter { it.mediaType == mediaType }
        targets.forEach { entity ->
            activeJobs.remove(entity.mediaId)?.cancel()
            File(entity.localFilePath).delete()
            File("${entity.localFilePath}.part").delete()
            dao.deleteDownload(entity.mediaId)
        }
        targets.size
    }

    suspend fun clearTempCache(): Long = withContext(Dispatchers.IO) {
        var cleared = 0L
        downloadDir.listFiles()?.filter { it.name.endsWith(".part") }?.forEach { file ->
            cleared += file.length()
            file.delete()
        }
        cleared += deleteDirContents(appContext.cacheDir)
        cleared
    }

    private fun directorySize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var total = 0L
        dir.listFiles()?.forEach { child ->
            total += if (child.isDirectory) directorySize(child) else child.length()
        }
        return total
    }

    private fun deleteDirContents(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var freed = 0L
        dir.listFiles()?.forEach { child ->
            freed += if (child.isDirectory) {
                val sub = deleteDirContents(child)
                child.delete()
                sub
            } else {
                val len = child.length()
                child.delete()
                len
            }
        }
        return freed
    }
}
