package com.example.data.model

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MediaCategory(val label: String) {
    ALL("All"),
    SCI_FI("Sci-Fi & Cyberpunk"),
    AI_NOIR("AI Noir & Thriller"),
    MYTHOLOGY("Mythology & Fantasy"),
    AUDIO_FICTION("Audio Fiction"),
    TRUE_CRIME("True Crime"),
    TECH_PODCAST("Tech & AI Podcasts"),
    MINDFULNESS("Mindfulness & Lore")
}

enum class ContentKind {
    AI_MOVIE,
    AUDIO_STORY,
    PODCAST
}

enum class SubscriptionTier(val label: String) {
    FREE("Free Viewer"),
    PREMIUM_29("All-Access Pass • ₹29/mo");

    companion object {
        fun fromRaw(raw: String?): SubscriptionTier =
            entries.firstOrNull { it.name == raw } ?: FREE
    }
}

const val CATALOG_ADMIN_EMAIL = "rasmoniroy.8005@gmail.com"

enum class CoverPreset(val label: String, @DrawableRes val drawableRes: Int) {
    CYBERPUNK("Neon Sci-Fi", com.example.R.drawable.img_hero_cyberpunk_1797516778213),
    MYTHOLOGY("Mythic Gold", com.example.R.drawable.img_movie_mythology_1797516781129),
    THRILLER("Noir Thriller", com.example.R.drawable.img_audio_thriller_1797516780563),
    TECH("Tech Studio", com.example.R.drawable.img_podcast_tech_1797516780494);

    companion object {
        fun fromRaw(raw: String?): CoverPreset =
            entries.firstOrNull { it.name == raw } ?: CYBERPUNK
    }
}

data class MovieStream(
    val id: String,
    val title: String,
    val tagline: String,
    val synopsis: String,
    val category: MediaCategory,
    val durationLabel: String,
    val releaseYear: Int,
    val streamUrl: String,
    val downloadableUrl: String,
    val liveBroadcast: Boolean,
    val activeViewers: Int,
    val requiredTier: SubscriptionTier,
    @DrawableRes val posterRes: Int,
    val directorAiModel: String,
    val rating: String,
    val coverImageUrl: String? = null,
    val coverPreset: CoverPreset = CoverPreset.CYBERPUNK,
    val isCloudManaged: Boolean = false
)

data class AudioEpisode(
    val id: String,
    val seriesId: String,
    val seriesTitle: String,
    val episodeNumber: Int,
    val title: String,
    val summary: String,
    val category: MediaCategory,
    val kind: ContentKind,
    val durationSeconds: Int,
    val audioUrl: String,
    val requiredTier: SubscriptionTier,
    @DrawableRes val coverRes: Int,
    val coverImageUrl: String? = null,
    val coverPreset: CoverPreset = CoverPreset.THRILLER,
    val isCloudManaged: Boolean = false
)

data class AudioSeries(
    val id: String,
    val title: String,
    val creator: String,
    val description: String,
    val category: MediaCategory,
    val kind: ContentKind,
    val totalEpisodesLabel: String,
    val rating: String,
    val requiredTier: SubscriptionTier,
    @DrawableRes val coverRes: Int,
    val episodes: List<AudioEpisode>,
    val coverImageUrl: String? = null,
    val coverPreset: CoverPreset = CoverPreset.THRILLER,
    val isCloudManaged: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class CatalogMovieDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val title: String = "",
    val tagline: String = "",
    val synopsis: String = "",
    val category: String = MediaCategory.SCI_FI.name,
    val durationLabel: String = "",
    val releaseYear: Long = 2026L,
    val streamUrl: String = "",
    val downloadableUrl: String = "",
    val liveBroadcast: Boolean = false,
    val activeViewers: Long = 0L,
    val requiredTier: String = SubscriptionTier.FREE.name,
    val coverPreset: String = CoverPreset.CYBERPUNK.name,
    val coverImageUrl: String? = null,
    val directorAiModel: String = "CinePulse Studio",
    val rating: String = "4.8",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toMovieStream(): MovieStream {
        val preset = CoverPreset.fromRaw(coverPreset)
        return MovieStream(
            id = id,
            title = title,
            tagline = tagline,
            synopsis = synopsis,
            category = MediaCategory.entries.firstOrNull { it.name == category } ?: MediaCategory.SCI_FI,
            durationLabel = durationLabel,
            releaseYear = releaseYear.toInt(),
            streamUrl = streamUrl,
            downloadableUrl = downloadableUrl,
            liveBroadcast = liveBroadcast,
            activeViewers = activeViewers.toInt(),
            requiredTier = SubscriptionTier.fromRaw(requiredTier),
            posterRes = preset.drawableRes,
            directorAiModel = directorAiModel,
            rating = rating,
            coverImageUrl = coverImageUrl?.takeIf { it.isNotBlank() },
            coverPreset = preset,
            isCloudManaged = true
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CatalogSeriesDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val title: String = "",
    val creator: String = "",
    val description: String = "",
    val category: String = MediaCategory.AUDIO_FICTION.name,
    val kind: String = ContentKind.AUDIO_STORY.name,
    val totalEpisodesLabel: String = "New Series",
    val rating: String = "4.8",
    val requiredTier: String = SubscriptionTier.FREE.name,
    val coverPreset: String = CoverPreset.THRILLER.name,
    val coverImageUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toAudioSeries(episodes: List<AudioEpisode>): AudioSeries {
        val preset = CoverPreset.fromRaw(coverPreset)
        val parsedKind = ContentKind.entries.firstOrNull { it.name == kind && it != ContentKind.AI_MOVIE }
            ?: ContentKind.AUDIO_STORY
        return AudioSeries(
            id = id,
            title = title,
            creator = creator,
            description = description,
            category = MediaCategory.entries.firstOrNull { it.name == category } ?: MediaCategory.AUDIO_FICTION,
            kind = parsedKind,
            totalEpisodesLabel = if (episodes.isNotEmpty()) "${episodes.size} Episodes" else totalEpisodesLabel,
            rating = rating,
            requiredTier = SubscriptionTier.fromRaw(requiredTier),
            coverRes = preset.drawableRes,
            episodes = episodes,
            coverImageUrl = coverImageUrl?.takeIf { it.isNotBlank() },
            coverPreset = preset,
            isCloudManaged = true
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CatalogEpisodeDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val seriesId: String = "",
    val seriesTitle: String = "",
    val episodeNumber: Long = 1L,
    val title: String = "",
    val summary: String = "",
    val category: String = MediaCategory.AUDIO_FICTION.name,
    val kind: String = ContentKind.AUDIO_STORY.name,
    val durationSeconds: Long = 300L,
    val audioUrl: String = "",
    val requiredTier: String = SubscriptionTier.FREE.name,
    val coverPreset: String = CoverPreset.THRILLER.name,
    val coverImageUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toAudioEpisode(): AudioEpisode {
        val preset = CoverPreset.fromRaw(coverPreset)
        val parsedKind = ContentKind.entries.firstOrNull { it.name == kind && it != ContentKind.AI_MOVIE }
            ?: ContentKind.AUDIO_STORY
        return AudioEpisode(
            id = id,
            seriesId = seriesId,
            seriesTitle = seriesTitle,
            episodeNumber = episodeNumber.toInt(),
            title = title,
            summary = summary,
            category = MediaCategory.entries.firstOrNull { it.name == category } ?: MediaCategory.AUDIO_FICTION,
            kind = parsedKind,
            durationSeconds = durationSeconds.toInt(),
            audioUrl = audioUrl,
            requiredTier = SubscriptionTier.fromRaw(requiredTier),
            coverRes = preset.drawableRes,
            coverImageUrl = coverImageUrl?.takeIf { it.isNotBlank() },
            coverPreset = preset,
            isCloudManaged = true
        )
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val subscriptionTier: String = SubscriptionTier.FREE.name,
    val subscriptionExpiresAtMs: Long = 0L,
    val premiereAlerts: Boolean = true,
    val episodeAlerts: Boolean = true,
    val downloadAlerts: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UpiTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val txRef: String = "",
    val planId: String = SubscriptionTier.PREMIUM_29.name,
    val amountInr: Long = 29L,
    val upiVpa: String = "",
    val upiApp: String = "",
    val status: String = "INITIATED",
    val responseNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StreamChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val streamId: String = "",
    val senderName: String = "",
    val senderTier: String = SubscriptionTier.FREE.name,
    val text: String = "",
    val reactionTag: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PremiereReminder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val streamId: String = "",
    val streamTitle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
