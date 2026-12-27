package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.catalog.CinePulseCatalog
import com.example.data.download.OfflineDownloadManager
import com.example.data.download.StorageUsageSnapshot
import com.example.data.local.CinePulseDao
import com.example.data.local.OfflineMediaEntity
import com.example.data.local.PlaybackProgressEntity
import com.example.data.local.ThemePreferencesRepository
import com.example.data.model.AudioEpisode
import com.example.data.model.AudioSeries
import com.example.data.model.CATALOG_ADMIN_EMAIL
import com.example.data.model.CatalogEpisodeDoc
import com.example.data.model.CatalogMovieDoc
import com.example.data.model.CatalogSeriesDoc
import com.example.data.model.ContentKind
import com.example.data.model.CoverPreset
import com.example.data.model.MediaCategory
import com.example.data.model.MovieStream
import com.example.data.model.PremiereReminder
import com.example.data.model.StreamChatMessage
import com.example.data.model.SubscriptionTier
import com.example.data.model.UiState
import com.example.data.model.UpiTransaction
import com.example.data.model.UserProfile
import com.example.data.repository.AiMoodPick
import com.example.data.repository.FirestoreRepository
import com.example.data.repository.GeminiLoreRepository
import com.example.notifications.CinePulseNotificationManager
import com.example.payments.UpiPaymentHelper
import com.example.playback.AudioPlayerController
import com.example.playback.AudioPlayerState
import com.example.ui.theme.ThemePreference
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "CinePulseVM"

sealed interface LoreUiState {
    data object Idle : LoreUiState
    data object Loading : LoreUiState
    data class Streaming(val text: String) : LoreUiState
    data class Success(val text: String) : LoreUiState
    data class Error(val message: String) : LoreUiState
}

sealed interface MoodPicksUiState {
    data object Idle : MoodPicksUiState
    data object Loading : MoodPicksUiState
    data class Success(val summary: String, val picks: List<AiMoodPick>) : MoodPicksUiState
    data class Error(val message: String) : MoodPicksUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class CinePulseViewModel(
    private val appContext: Context,
    private val currentUserId: String,
    private val firestoreRepo: FirestoreRepository,
    private val geminiRepo: GeminiLoreRepository,
    private val dao: CinePulseDao,
    private val downloadManager: OfflineDownloadManager,
    private val themePrefs: ThemePreferencesRepository,
    val audioController: AudioPlayerController
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow(MediaCategory.ALL)
    val selectedCategory: StateFlow<MediaCategory> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeWatchStreamId = MutableStateFlow<String?>(null)

    private val _loreState = MutableStateFlow<LoreUiState>(LoreUiState.Idle)
    val loreState: StateFlow<LoreUiState> = _loreState.asStateFlow()

    private val _moodPicksState = MutableStateFlow<MoodPicksUiState>(MoodPicksUiState.Idle)
    val moodPicksState: StateFlow<MoodPicksUiState> = _moodPicksState.asStateFlow()

    private val _actionFeedback = MutableStateFlow<String?>(null)
    val actionFeedback: StateFlow<String?> = _actionFeedback.asStateFlow()

    private val _activeUpiTxRef = MutableStateFlow<String?>(null)
    val activeUpiTxRef: StateFlow<String?> = _activeUpiTxRef.asStateFlow()

    private val _storageUsage = MutableStateFlow(StorageUsageSnapshot())
    val storageUsage: StateFlow<StorageUsageSnapshot> = _storageUsage.asStateFlow()

    val isCatalogAdmin: Boolean
        get() = Firebase.auth.currentUser?.email?.equals(CATALOG_ADMIN_EMAIL, ignoreCase = true) == true

    val themePreference: StateFlow<ThemePreference> = themePrefs.themePreference
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), ThemePreference.DARK)

    val audioState: StateFlow<AudioPlayerState> = audioController.state

    val downloadsMap: StateFlow<Map<String, OfflineMediaEntity>> = downloadManager.downloadsFlow
        .map { list -> list.associateBy { it.mediaId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyMap())

    val downloadsList: StateFlow<List<OfflineMediaEntity>> = downloadManager.downloadsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val playbackProgressMap: StateFlow<Map<String, PlaybackProgressEntity>> = dao.observeAllProgress()
        .map { list -> list.associateBy { it.mediaId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyMap())

    val userProfileState: StateFlow<UiState<UserProfile?>> = firestoreRepo.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fsError = unwrapFirestoreError(error)
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error((fsError ?: error).message ?: "Failed to load user profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    val transactionsState: StateFlow<UiState<List<UpiTransaction>>> =
        firestoreRepo.observeTransactions(currentUserId)
            .map<List<UpiTransaction>, UiState<List<UpiTransaction>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = unwrapFirestoreError(error)
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error((fsError ?: error).message ?: "Failed to load UPI transactions"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    val reminderIds: StateFlow<Set<String>> = firestoreRepo.observeReminders(currentUserId)
        .map { list -> list.map { it.streamId }.toSet() }
        .catch { error ->
            val fsError = unwrapFirestoreError(error)
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Reminder listener failed", fsError ?: error)
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptySet())

    val watchChatState: StateFlow<UiState<List<StreamChatMessage>>> = _activeWatchStreamId
        .flatMapLatest { streamId ->
            if (streamId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                firestoreRepo.observeStreamMessages(streamId)
                    .map<List<StreamChatMessage>, UiState<List<StreamChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsError = unwrapFirestoreError(error)
                        if (fsError == null && error is CancellationException) throw error
                        emit(UiState.Error((fsError ?: error).message ?: "Failed to load watch chat"))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    // ---- Cloud Catalog StateFlows ----

    val cloudMovieDocs: StateFlow<List<CatalogMovieDoc>> = firestoreRepo.observeCatalogMovies()
        .catch { error ->
            val fsError = unwrapFirestoreError(error)
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Cloud movies listener failed", fsError ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val cloudSeriesDocs: StateFlow<List<CatalogSeriesDoc>> = firestoreRepo.observeCatalogSeries()
        .catch { error ->
            val fsError = unwrapFirestoreError(error)
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Cloud series listener failed", fsError ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val cloudEpisodesBySeries: StateFlow<Map<String, List<CatalogEpisodeDoc>>> = cloudSeriesDocs
        .flatMapLatest { seriesList ->
            val ids = seriesList.map { it.id }.filter { it.isNotBlank() }
            if (ids.isEmpty()) {
                flowOf(emptyMap())
            } else {
                val perSeriesFlows = ids.map { sid ->
                    firestoreRepo.observeSeriesEpisodes(sid)
                        .map { eps -> sid to eps }
                        .catch { error ->
                            val fsError = unwrapFirestoreError(error)
                            if (fsError == null && error is CancellationException) throw error
                            Log.w(TAG, "Episodes listener failed for $sid", fsError ?: error)
                            emit(sid to emptyList())
                        }
                }
                combine(perSeriesFlows) { pairs -> pairs.toMap() }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyMap())

    val allMovies: StateFlow<List<MovieStream>> = cloudMovieDocs
        .map { cloud -> cloud.map { it.toMovieStream() } + CinePulseCatalog.movies }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), CinePulseCatalog.movies)

    val allAudioSeries: StateFlow<List<AudioSeries>> =
        combine(cloudSeriesDocs, cloudEpisodesBySeries) { seriesDocs, epsMap ->
            val cloud = seriesDocs.map { doc ->
                val eps = epsMap[doc.id].orEmpty().map { it.toAudioEpisode() }
                doc.toAudioSeries(eps)
            }
            cloud + CinePulseCatalog.audioSeries
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), CinePulseCatalog.audioSeries)

    val filteredMovies: StateFlow<List<MovieStream>> =
        combine(allMovies, _selectedCategory, _searchQuery) { list, category, query ->
            val q = query.trim().lowercase()
            list.filter { movie ->
                val catMatch = category == MediaCategory.ALL || movie.category == category
                val qMatch = q.isEmpty() ||
                    movie.title.lowercase().contains(q) ||
                    movie.synopsis.lowercase().contains(q) ||
                    movie.category.label.lowercase().contains(q)
                catMatch && qMatch
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), CinePulseCatalog.movies)

    val filteredAudioSeries: StateFlow<List<AudioSeries>> =
        combine(allAudioSeries, _selectedCategory, _searchQuery) { list, category, query ->
            val q = query.trim().lowercase()
            list.filter { series ->
                val catMatch = category == MediaCategory.ALL || series.category == category
                val qMatch = q.isEmpty() ||
                    series.title.lowercase().contains(q) ||
                    series.description.lowercase().contains(q) ||
                    series.creator.lowercase().contains(q) ||
                    series.category.label.lowercase().contains(q)
                catMatch && qMatch
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), CinePulseCatalog.audioSeries)

    init {
        audioController.connect()
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                firestoreRepo.ensureUserProfile(user)
            }
        }
        viewModelScope.launch {
            downloadsList.collect {
                refreshStorageUsage()
            }
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? {
        return generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }

    fun selectCategory(category: MediaCategory) {
        _selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setActiveWatchStream(streamId: String?) {
        _activeWatchStreamId.value = streamId
    }

    fun clearFeedback() {
        _actionFeedback.value = null
    }

    fun setThemePreference(preference: ThemePreference) {
        viewModelScope.launch {
            themePrefs.setThemePreference(preference)
        }
    }

    fun currentTier(): SubscriptionTier {
        val profile = (userProfileState.value as? UiState.Success)?.data
        return SubscriptionTier.fromRaw(profile?.subscriptionTier)
    }

    fun canAccess(requiredTier: SubscriptionTier): Boolean {
        return requiredTier == SubscriptionTier.FREE || currentTier() == SubscriptionTier.PREMIUM_29
    }

    fun sendChatMessage(streamId: String, text: String, reactionTag: String? = null) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val profile = (userProfileState.value as? UiState.Success)?.data
        val senderName = profile?.displayName?.takeIf { it.isNotBlank() }
            ?: Firebase.auth.currentUser?.displayName
            ?: "CinePulse Viewer"
        val tier = SubscriptionTier.fromRaw(profile?.subscriptionTier)

        viewModelScope.launch {
            val result = firestoreRepo.sendChatMessage(
                streamId = streamId,
                senderName = senderName,
                senderTier = tier,
                text = trimmed,
                reactionTag = reactionTag
            )
            result.onFailure { err ->
                _actionFeedback.value = err.localizedMessage ?: "Couldn't send chat message."
            }
        }
    }

    fun deleteOwnChatMessage(streamId: String, messageId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteChatMessage(streamId, messageId).onFailure { err ->
                _actionFeedback.value = err.localizedMessage ?: "Unable to delete message."
            }
        }
    }

    fun togglePremiereReminder(movie: MovieStream) {
        val enabled = reminderIds.value.contains(movie.id)
        viewModelScope.launch {
            val result = firestoreRepo.toggleReminder(
                userId = currentUserId,
                streamId = movie.id,
                streamTitle = movie.title,
                currentlyEnabled = enabled
            )
            result.onSuccess { nowEnabled ->
                if (nowEnabled) {
                    val profile = (userProfileState.value as? UiState.Success)?.data
                    if (profile?.premiereAlerts != false) {
                        CinePulseNotificationManager.showPremiereAlert(
                            appContext,
                            "Reminder Set: ${movie.title}",
                            "We'll alert you when the AI watch party starts."
                        )
                    }
                    _actionFeedback.value = "Premiere reminder saved for ${movie.title}."
                } else {
                    _actionFeedback.value = "Premiere reminder removed."
                }
            }.onFailure { err ->
                _actionFeedback.value = err.localizedMessage ?: "Failed to update reminder."
            }
        }
    }

    fun enqueueMovieDownload(movie: MovieStream) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        downloadManager.enqueueMovieDownload(
            movie = movie,
            notifyOnComplete = profile?.downloadAlerts != false
        )
        _actionFeedback.value = "Downloading \"${movie.title}\" for offline viewing…"
    }

    fun enqueueAudioDownload(episode: AudioEpisode) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        downloadManager.enqueueAudioDownload(
            episode = episode,
            notifyOnComplete = profile?.downloadAlerts != false
        )
        _actionFeedback.value = "Downloading \"${episode.title}\" for offline listening…"
    }

    fun deleteDownload(mediaId: String) {
        downloadManager.deleteDownload(mediaId)
        _actionFeedback.value = "Removed offline download."
    }

    fun updateNotificationPrefs(
        premiereAlerts: Boolean,
        episodeAlerts: Boolean,
        downloadAlerts: Boolean
    ) {
        viewModelScope.launch {
            firestoreRepo.updateNotificationPreferences(
                userId = currentUserId,
                premiereAlerts = premiereAlerts,
                episodeAlerts = episodeAlerts,
                downloadAlerts = downloadAlerts
            ).onFailure { err ->
                _actionFeedback.value = err.localizedMessage ?: "Couldn't save notification settings."
            }
        }
    }

    fun triggerSampleNotification() {
        CinePulseNotificationManager.showEpisodeDropAlert(
            appContext,
            "Echoes of Colaba Rain",
            "Live watch party & new audio chapter streaming now on CinePulse AI."
        )
        _actionFeedback.value = "Push alert preview sent to notification shade."
    }

    fun beginUpiPayment(upiAppLabel: String): String {
        val txRef = UpiPaymentHelper.generateTransactionRef()
        _activeUpiTxRef.value = txRef
        viewModelScope.launch {
            firestoreRepo.initiateUpiTransaction(
                userId = currentUserId,
                txRef = txRef,
                upiVpa = UpiPaymentHelper.MERCHANT_VPA,
                upiApp = upiAppLabel
            ).onFailure { err ->
                _actionFeedback.value = err.localizedMessage ?: "Could not start UPI record."
            }
        }
        return txRef
    }

    fun completeUpiPayment(
        txRef: String,
        status: String,
        note: String?,
        activatePass: Boolean
    ) {
        viewModelScope.launch {
            firestoreRepo.finalizeUpiTransaction(
                userId = currentUserId,
                txRef = txRef,
                status = status,
                responseNote = note,
                activateSubscription = activatePass
            ).onSuccess {
                _activeUpiTxRef.value = null
                _actionFeedback.value = if (activatePass) {
                    "₹29 All-Access Pass activated! Enjoy unlimited movies & audio."
                } else {
                    "UPI payment not completed ($status)."
                }
            }.onFailure { err ->
                _actionFeedback.value = err.localizedMessage ?: "Failed to record UPI transaction."
            }
        }
    }

    fun fetchLore(title: String, synopsis: String, question: String? = null) {
        viewModelScope.launch {
            _loreState.value = LoreUiState.Loading
            try {
                var latest = ""
                geminiRepo.streamLore(title, synopsis, question).collect { partial ->
                    latest = partial
                    _loreState.value = LoreUiState.Streaming(partial)
                }
                if (latest.isNotBlank()) {
                    _loreState.value = LoreUiState.Success(latest)
                } else {
                    _loreState.value = LoreUiState.Error("Gemini returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Lore timed out", e)
                _loreState.value = LoreUiState.Error("AI Lore timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Lore failed", e)
                _loreState.value = LoreUiState.Error(e.localizedMessage ?: "AI Lore failed.")
            }
        }
    }

    fun resetLore() {
        _loreState.value = LoreUiState.Idle
    }

    fun fetchMoodRecommendations(moodQuery: String) {
        if (moodQuery.isBlank()) return
        viewModelScope.launch {
            _moodPicksState.value = MoodPicksUiState.Loading
            try {
                val catalogSummary = buildString {
                    allMovies.value.forEach {
                        appendLine("MOVIE | id=${it.id} | title=${it.title} | category=${it.category.label} | ${it.synopsis}")
                    }
                    allAudioSeries.value.forEach {
                        appendLine("AUDIO | id=${it.id} | title=${it.title} | category=${it.category.label} | ${it.description}")
                    }
                }
                val (summary, picks) = geminiRepo.getMoodRecommendations(moodQuery, catalogSummary)
                _moodPicksState.value = MoodPicksUiState.Success(summary, picks)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Mood recommendations timed out", e)
                _moodPicksState.value = MoodPicksUiState.Error("AI recommendation timed out. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Mood recommendations failed", e)
                _moodPicksState.value = MoodPicksUiState.Error(
                    e.localizedMessage ?: "Unable to fetch AI recommendations."
                )
            }
        }
    }

    // ---- Merged Catalog Lookups ----

    fun findMovieById(id: String): MovieStream? = allMovies.value.firstOrNull { it.id == id }
        ?: CinePulseCatalog.findMovieById(id)

    fun findSeriesById(id: String): AudioSeries? = allAudioSeries.value.firstOrNull { it.id == id }
        ?: CinePulseCatalog.findSeriesById(id)

    fun findEpisodeById(id: String): AudioEpisode? {
        allAudioSeries.value.forEach { series ->
            series.episodes.firstOrNull { it.id == id }?.let { return it }
        }
        return CinePulseCatalog.findEpisodeById(id)
    }

    // ---- Storage Management ----

    fun refreshStorageUsage() {
        viewModelScope.launch {
            _storageUsage.value = downloadManager.computeStorageUsage()
        }
    }

    fun clearDownloads(mediaType: String?) {
        viewModelScope.launch {
            val count = downloadManager.clearDownloadsByType(mediaType)
            _storageUsage.value = downloadManager.computeStorageUsage()
            val label = when (mediaType) {
                "MOVIE" -> "movie downloads"
                "AUDIO" -> "audio downloads"
                else -> "offline downloads"
            }
            _actionFeedback.value = if (count > 0) "Cleared $count $label." else "No $label to clear."
        }
    }

    fun clearTempCache() {
        viewModelScope.launch {
            val freed = downloadManager.clearTempCache()
            _storageUsage.value = downloadManager.computeStorageUsage()
            val mb = freed / (1024.0 * 1024.0)
            _actionFeedback.value = "Cleared %.1f MB of temporary cache.".format(mb)
        }
    }

    // ---- Creator Studio CRUD ----

    fun saveCloudMovie(
        movieId: String?,
        title: String,
        tagline: String,
        synopsis: String,
        category: MediaCategory,
        durationLabel: String,
        releaseYear: Int,
        streamUrl: String,
        downloadableUrl: String,
        liveBroadcast: Boolean,
        requiredTier: SubscriptionTier,
        coverPreset: CoverPreset,
        coverImageUrl: String?,
        directorAiModel: String,
        rating: String,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            firestoreRepo.saveCatalogMovie(
                movieId = movieId,
                title = title,
                tagline = tagline,
                synopsis = synopsis,
                category = category,
                durationLabel = durationLabel,
                releaseYear = releaseYear,
                streamUrl = streamUrl,
                downloadableUrl = downloadableUrl,
                liveBroadcast = liveBroadcast,
                requiredTier = requiredTier,
                coverPreset = coverPreset,
                coverImageUrl = coverImageUrl,
                directorAiModel = directorAiModel,
                rating = rating
            ).onSuccess {
                _actionFeedback.value = if (movieId.isNullOrBlank()) {
                    "Published \"$title\" live!"
                } else {
                    "Updated \"$title\"!"
                }
                onComplete(true)
            }.onFailure { err ->
                _actionFeedback.value = err.localizedMessage ?: "Failed to save movie/webseries."
                onComplete(false)
            }
        }
    }

    fun deleteCloudMovie(movieId: String, title: String) {
        viewModelScope.launch {
            firestoreRepo.deleteCatalogMovie(movieId)
                .onSuccess { _actionFeedback.value = "Removed \"$title\" from catalog." }
                .onFailure { err -> _actionFeedback.value = err.localizedMessage ?: "Failed to delete movie." }
        }
    }

    fun saveCloudSeries(
        seriesId: String?,
        title: String,
        creator: String,
        description: String,
        category: MediaCategory,
        kind: ContentKind,
        totalEpisodesLabel: String,
        rating: String,
        requiredTier: SubscriptionTier,
        coverPreset: CoverPreset,
        coverImageUrl: String?,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            firestoreRepo.saveCatalogSeries(
                seriesId = seriesId,
                title = title,
                creator = creator,
                description = description,
                category = category,
                kind = kind,
                totalEpisodesLabel = totalEpisodesLabel,
                rating = rating,
                requiredTier = requiredTier,
                coverPreset = coverPreset,
                coverImageUrl = coverImageUrl
            ).onSuccess {
                _actionFeedback.value = if (seriesId.isNullOrBlank()) {
                    "Published series \"$title\"!"
                } else {
                    "Updated series \"$title\"!"
                }
                onComplete(true)
            }.onFailure { err ->
                _actionFeedback.value = err.localizedMessage ?: "Failed to save series."
                onComplete(false)
            }
        }
    }

    fun deleteCloudSeries(seriesId: String, title: String) {
        viewModelScope.launch {
            firestoreRepo.deleteCatalogSeries(seriesId)
                .onSuccess { _actionFeedback.value = "Deleted series \"$title\" and its episodes." }
                .onFailure { err -> _actionFeedback.value = err.localizedMessage ?: "Failed to delete series." }
        }
    }

    fun saveCloudEpisode(
        series: CatalogSeriesDoc,
        episodeId: String?,
        episodeNumber: Int,
        title: String,
        summary: String,
        durationSeconds: Int,
        audioUrl: String,
        requiredTier: SubscriptionTier,
        coverImageUrl: String?,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val cat = MediaCategory.entries.firstOrNull { it.name == series.category } ?: MediaCategory.AUDIO_FICTION
            val kind = ContentKind.entries.firstOrNull { it.name == series.kind && it != ContentKind.AI_MOVIE }
                ?: ContentKind.AUDIO_STORY
            val preset = CoverPreset.fromRaw(series.coverPreset)
            firestoreRepo.saveCatalogEpisode(
                seriesId = series.id,
                seriesTitle = series.title,
                episodeId = episodeId,
                episodeNumber = episodeNumber,
                title = title,
                summary = summary,
                category = cat,
                kind = kind,
                durationSeconds = durationSeconds,
                audioUrl = audioUrl,
                requiredTier = requiredTier,
                coverPreset = preset,
                coverImageUrl = coverImageUrl ?: series.coverImageUrl
            ).onSuccess {
                _actionFeedback.value = if (episodeId.isNullOrBlank()) {
                    "Added Episode $episodeNumber to \"${series.title}\"!"
                } else {
                    "Updated Episode $episodeNumber!"
                }
                onComplete(true)
            }.onFailure { err ->
                _actionFeedback.value = err.localizedMessage ?: "Failed to save episode."
                onComplete(false)
            }
        }
    }

    fun deleteCloudEpisode(seriesId: String, episodeId: String, title: String) {
        viewModelScope.launch {
            firestoreRepo.deleteCatalogEpisode(seriesId, episodeId)
                .onSuccess { _actionFeedback.value = "Removed episode \"$title\"." }
                .onFailure { err -> _actionFeedback.value = err.localizedMessage ?: "Failed to delete episode." }
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioController.release()
    }
}
