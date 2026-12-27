package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.download.OfflineDownloadManager
import com.example.data.local.CinePulseDao
import com.example.data.local.PlaybackProgressEntity
import com.example.data.model.AudioEpisode
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "AudioPlayerCtrl"

data class AudioPlayerState(
    val currentEpisode: AudioEpisode? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerMinutes: Int = 0,
    val playingFromOffline: Boolean = false,
    val errorMessage: String? = null
)

class AudioPlayerController(
    context: Context,
    private val dao: CinePulseDao,
    private val downloadManager: OfflineDownloadManager
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var pendingEpisode: AudioEpisode? = null

    private val _state = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            val duration = mediaController?.duration?.takeIf { it > 0 }
                ?: _state.value.currentEpisode?.durationSeconds?.times(1000L)
                ?: 0L
            _state.update { it.copy(isBuffering = buffering, durationMs = duration) }
            if (playbackState == Player.STATE_ENDED && _state.value.sleepTimerMinutes == -1) {
                setSleepTimer(0)
            }
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            Log.e(TAG, "Audio playback error", error)
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = error.localizedMessage ?: "Unable to stream audio."
                )
            }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    startProgressPolling()
                    pendingEpisode?.let {
                        pendingEpisode = null
                        playEpisode(it)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to bind MediaController", e)
                }
            },
            ContextCompat.getMainExecutor(appContext)
        )
    }

    fun playEpisode(episode: AudioEpisode) {
        connect()
        val controller = mediaController
        if (controller == null) {
            pendingEpisode = episode
            _state.update {
                it.copy(
                    currentEpisode = episode,
                    isBuffering = true,
                    errorMessage = null,
                    durationMs = episode.durationSeconds * 1000L
                )
            }
            return
        }

        scope.launch {
            val (uri, isOffline) = downloadManager.resolvePlayableUri(episode.id, episode.audioUrl)
            val savedProgress = dao.getProgress(episode.id)
            val resumeMs = savedProgress?.positionMs?.takeIf {
                it > 3_000L && it < (episode.durationSeconds * 1000L - 5_000L)
            } ?: 0L
            val speed = savedProgress?.playbackSpeed ?: _state.value.playbackSpeed

            val mediaItem = MediaItem.Builder()
                .setMediaId(episode.id)
                .setUri(uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(episode.title)
                        .setArtist(episode.seriesTitle)
                        .setAlbumTitle(episode.category.label)
                        .build()
                )
                .build()

            controller.setMediaItem(mediaItem)
            controller.prepare()
            if (resumeMs > 0L) {
                controller.seekTo(resumeMs)
            }
            controller.setPlaybackSpeed(speed)
            controller.play()

            _state.update {
                it.copy(
                    currentEpisode = episode,
                    isBuffering = true,
                    playingFromOffline = isOffline,
                    playbackSpeed = speed,
                    positionMs = resumeMs,
                    durationMs = episode.durationSeconds * 1000L,
                    errorMessage = null
                )
            }
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        controller.seekTo(positionMs.coerceAtLeast(0L))
        _state.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun skipBy(deltaMs: Long) {
        val controller = mediaController ?: return
        val maxDur = controller.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        val target = (controller.currentPosition + deltaMs).coerceIn(0L, maxDur)
        controller.seekTo(target)
        _state.update { it.copy(positionMs = target) }
    }

    fun setPlaybackSpeed(speed: Float) {
        mediaController?.setPlaybackSpeed(speed)
        _state.update { it.copy(playbackSpeed = speed) }
    }

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        _state.update { it.copy(sleepTimerMinutes = minutes) }
        if (minutes > 0) {
            sleepTimerJob = scope.launch {
                delay(minutes * 60_000L)
                mediaController?.pause()
                _state.update { it.copy(sleepTimerMinutes = 0) }
            }
        }
    }

    fun stopAndDismiss() {
        mediaController?.stop()
        sleepTimerJob?.cancel()
        _state.update { AudioPlayerState() }
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = scope.launch {
            var tick = 0
            while (true) {
                val controller = mediaController
                val ep = _state.value.currentEpisode
                if (controller != null && ep != null) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it > 0 } ?: (ep.durationSeconds * 1000L)
                    _state.update {
                        it.copy(
                            positionMs = pos,
                            durationMs = dur,
                            isPlaying = controller.isPlaying
                        )
                    }
                    if (tick % 4 == 0 && pos > 0L) {
                        dao.upsertProgress(
                            PlaybackProgressEntity(
                                mediaId = ep.id,
                                positionMs = pos,
                                durationMs = dur,
                                playbackSpeed = _state.value.playbackSpeed
                            )
                        )
                    }
                }
                tick++
                delay(500L)
            }
        }
    }

    fun release() {
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }
}
