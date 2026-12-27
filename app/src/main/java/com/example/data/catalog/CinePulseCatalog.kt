package com.example.data.catalog

import com.example.R
import com.example.data.model.AudioEpisode
import com.example.data.model.AudioSeries
import com.example.data.model.ContentKind
import com.example.data.model.MediaCategory
import com.example.data.model.MovieStream
import com.example.data.model.SubscriptionTier

object CinePulseCatalog {

    val movies: List<MovieStream> = listOf(
        MovieStream(
            id = "movie_neon_horizon",
            title = "Neon Horizon 2099",
            tagline = "Live AI Cinema Premiere • Synchronized Watch Party",
            synopsis = "In rain-drenched Neo-Mumbai, a memory archivist uncovers a rogue neural film reel that predicts city-wide blackouts before they happen.",
            category = MediaCategory.SCI_FI,
            durationLabel = "14m • LIVE",
            releaseYear = 2026,
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
            downloadableUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
            liveBroadcast = true,
            activeViewers = 1842,
            requiredTier = SubscriptionTier.FREE,
            posterRes = R.drawable.img_hero_cyberpunk_1797516778213,
            directorAiModel = "CineGen Diffusion v4",
            rating = "4.9"
        ),
        MovieStream(
            id = "movie_astra_vault",
            title = "The Astra Vault",
            tagline = "Mythic Celestial Epic • 4K Stream",
            synopsis = "Floating temples above golden cloudbanks guard an ancient portal where astral architects battle an awakening crimson eclipse.",
            category = MediaCategory.MYTHOLOGY,
            durationLabel = "15m • HD",
            releaseYear = 2026,
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
            downloadableUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
            liveBroadcast = true,
            activeViewers = 964,
            requiredTier = SubscriptionTier.FREE,
            posterRes = R.drawable.img_movie_mythology_1797516781129,
            directorAiModel = "Mythos Render Engine",
            rating = "4.8"
        ),
        MovieStream(
            id = "movie_midnight_signal",
            title = "Midnight Signal",
            tagline = "AI Noir Director's Cut • ₹29 Pass",
            synopsis = "A sleepless radio operator intercepts encrypted cinema frames from a vanished satellite orbiting above the monsoon coast.",
            category = MediaCategory.AI_NOIR,
            durationLabel = "11m • 4K",
            releaseYear = 2026,
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
            downloadableUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
            liveBroadcast = false,
            activeViewers = 412,
            requiredTier = SubscriptionTier.PREMIUM_29,
            posterRes = R.drawable.img_audio_thriller_1797516780563,
            directorAiModel = "NoirFrame AI",
            rating = "4.7"
        ),
        MovieStream(
            id = "movie_crimson_orbit",
            title = "Crimson Orbit",
            tagline = "Deep Space Anthology • Free Preview",
            synopsis = "Three autonomous probes exchange poetic logbooks while crossing an uncharted crimson nebula at the edge of solar reach.",
            category = MediaCategory.SCI_FI,
            durationLabel = "10m • HD",
            releaseYear = 2026,
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            downloadableUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            liveBroadcast = false,
            activeViewers = 328,
            requiredTier = SubscriptionTier.FREE,
            posterRes = R.drawable.img_hero_cyberpunk_1797516778213,
            directorAiModel = "OrbitSynth v2",
            rating = "4.6"
        ),
        MovieStream(
            id = "movie_golden_chronicle",
            title = "Chronicles of Surya",
            tagline = "Animated Fantasy Feature • ₹29 Pass",
            synopsis = "When the sky-forge dims, a young cartographer pilots a solar glider across sunken observatories to relight the crown spire.",
            category = MediaCategory.MYTHOLOGY,
            durationLabel = "10m • 4K",
            releaseYear = 2026,
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
            downloadableUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
            liveBroadcast = false,
            activeViewers = 518,
            requiredTier = SubscriptionTier.PREMIUM_29,
            posterRes = R.drawable.img_movie_mythology_1797516781129,
            directorAiModel = "SuryaVisions AI",
            rating = "4.9"
        )
    )

    val audioSeries: List<AudioSeries> = listOf(
        AudioSeries(
            id = "series_rain_detective",
            title = "Echoes of Colaba Rain",
            creator = "CinePulse Audio Originals",
            description = "An immersive bilingual-style neo-noir audio drama following Inspector Kabir Rao through ciphered voice tapes and midnight ferries.",
            category = MediaCategory.AUDIO_FICTION,
            kind = ContentKind.AUDIO_STORY,
            totalEpisodesLabel = "3 Episodes • 22m",
            rating = "4.9",
            requiredTier = SubscriptionTier.FREE,
            coverRes = R.drawable.img_audio_thriller_1797516780563,
            episodes = listOf(
                AudioEpisode(
                    id = "ep_rain_1",
                    seriesId = "series_rain_detective",
                    seriesTitle = "Echoes of Colaba Rain",
                    episodeNumber = 1,
                    title = "Ep 1: The Last Cassette at Platform 4",
                    summary = "A damp courier envelope arrives at midnight containing a voice note recorded three days in the future.",
                    category = MediaCategory.AUDIO_FICTION,
                    kind = ContentKind.AUDIO_STORY,
                    durationSeconds = 372,
                    audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
                    requiredTier = SubscriptionTier.FREE,
                    coverRes = R.drawable.img_audio_thriller_1797516780563
                ),
                AudioEpisode(
                    id = "ep_rain_2",
                    seriesId = "series_rain_detective",
                    seriesTitle = "Echoes of Colaba Rain",
                    episodeNumber = 2,
                    title = "Ep 2: Frequency 99.4",
                    summary = "Kabir traces the static harmonic to an abandoned lighthouse studio overlooking the harbor.",
                    category = MediaCategory.AUDIO_FICTION,
                    kind = ContentKind.AUDIO_STORY,
                    durationSeconds = 425,
                    audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3",
                    requiredTier = SubscriptionTier.FREE,
                    coverRes = R.drawable.img_audio_thriller_1797516780563
                ),
                AudioEpisode(
                    id = "ep_rain_3",
                    seriesId = "series_rain_detective",
                    seriesTitle = "Echoes of Colaba Rain",
                    episodeNumber = 3,
                    title = "Ep 3: Monsoon Alibi (Pass Finale)",
                    summary = "The final transmission reveals who spliced the timeline and why the clock stopped at 02:14.",
                    category = MediaCategory.AUDIO_FICTION,
                    kind = ContentKind.AUDIO_STORY,
                    durationSeconds = 344,
                    audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3",
                    requiredTier = SubscriptionTier.PREMIUM_29,
                    coverRes = R.drawable.img_audio_thriller_1797516780563
                )
            )
        ),
        AudioSeries(
            id = "series_ai_directors_pod",
            title = "Synthetic Frame Podcast",
            creator = "Dr. Meera Sen & Arjun Dev",
            description = "Deep-dive conversations on generative cinema, spatial soundscapes, neural dubbing, and indie creators building AI worlds.",
            category = MediaCategory.TECH_PODCAST,
            kind = ContentKind.PODCAST,
            totalEpisodesLabel = "3 Episodes • 24m",
            rating = "4.8",
            requiredTier = SubscriptionTier.FREE,
            coverRes = R.drawable.img_podcast_tech_1797516780494,
            episodes = listOf(
                AudioEpisode(
                    id = "ep_pod_1",
                    seriesId = "series_ai_directors_pod",
                    seriesTitle = "Synthetic Frame Podcast",
                    episodeNumber = 1,
                    title = "Ep 1: Directing Real-Time AI Premieres",
                    summary = "How multi-agent storyboards and live watch-party telemetry transform passive streaming.",
                    category = MediaCategory.TECH_PODCAST,
                    kind = ContentKind.PODCAST,
                    durationSeconds = 302,
                    audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-4.mp3",
                    requiredTier = SubscriptionTier.FREE,
                    coverRes = R.drawable.img_podcast_tech_1797516780494
                ),
                AudioEpisode(
                    id = "ep_pod_2",
                    seriesId = "series_ai_directors_pod",
                    seriesTitle = "Synthetic Frame Podcast",
                    episodeNumber = 2,
                    title = "Ep 2: Spatial Foley for Audio Fiction",
                    summary = "Designing binaural rain, neon hums, and chapter pacing for mobile commuters.",
                    category = MediaCategory.TECH_PODCAST,
                    kind = ContentKind.PODCAST,
                    durationSeconds = 353,
                    audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-5.mp3",
                    requiredTier = SubscriptionTier.FREE,
                    coverRes = R.drawable.img_podcast_tech_1797516780494
                ),
                AudioEpisode(
                    id = "ep_pod_3",
                    seriesId = "series_ai_directors_pod",
                    seriesTitle = "Synthetic Frame Podcast",
                    episodeNumber = 3,
                    title = "Ep 3: Creator Monetization at ₹29",
                    summary = "Why micro-subscriptions unlock sustainable indie sci-fi studios across India.",
                    category = MediaCategory.TECH_PODCAST,
                    kind = ContentKind.PODCAST,
                    durationSeconds = 279,
                    audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-6.mp3",
                    requiredTier = SubscriptionTier.PREMIUM_29,
                    coverRes = R.drawable.img_podcast_tech_1797516780494
                )
            )
        ),
        AudioSeries(
            id = "series_crimson_files",
            title = "The Velvet Vault: True Crime",
            creator = "Rohan Kulkarni",
            description = "Gripping investigative audio series reconstructing high-tech art heists and encrypted vault mysteries.",
            category = MediaCategory.TRUE_CRIME,
            kind = ContentKind.AUDIO_STORY,
            totalEpisodesLabel = "2 Episodes • 14m",
            rating = "4.8",
            requiredTier = SubscriptionTier.FREE,
            coverRes = R.drawable.img_audio_thriller_1797516780563,
            episodes = listOf(
                AudioEpisode(
                    id = "ep_crime_1",
                    seriesId = "series_crimson_files",
                    seriesTitle = "The Velvet Vault: True Crime",
                    episodeNumber = 1,
                    title = "Ep 1: Zero-Day at the Clocktower",
                    summary = "How a fake maintenance badge bypassed three biometric doors in forty seconds.",
                    category = MediaCategory.TRUE_CRIME,
                    kind = ContentKind.AUDIO_STORY,
                    durationSeconds = 420,
                    audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-7.mp3",
                    requiredTier = SubscriptionTier.FREE,
                    coverRes = R.drawable.img_audio_thriller_1797516780563
                ),
                AudioEpisode(
                    id = "ep_crime_2",
                    seriesId = "series_crimson_files",
                    seriesTitle = "The Velvet Vault: True Crime",
                    episodeNumber = 2,
                    title = "Ep 2: The Gold Ledger Trail",
                    summary = "Tracing micro-transfers across three continents reveals the inside accomplice.",
                    category = MediaCategory.TRUE_CRIME,
                    kind = ContentKind.AUDIO_STORY,
                    durationSeconds = 398,
                    audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-8.mp3",
                    requiredTier = SubscriptionTier.PREMIUM_29,
                    coverRes = R.drawable.img_audio_thriller_1797516780563
                )
            )
        ),
        AudioSeries(
            id = "series_astral_calm",
            title = "Nocturne Lore & Sleepscapes",
            creator = "Tara Acoustic Labs",
            description = "Narrated cosmic mythology meditations and deep-focus acoustic journeys engineered for late-night unwinding.",
            category = MediaCategory.MINDFULNESS,
            kind = ContentKind.PODCAST,
            totalEpisodesLabel = "2 Episodes • 13m",
            rating = "4.9",
            requiredTier = SubscriptionTier.FREE,
            coverRes = R.drawable.img_movie_mythology_1797516781129,
            episodes = listOf(
                AudioEpisode(
                    id = "ep_calm_1",
                    seriesId = "series_astral_calm",
                    seriesTitle = "Nocturne Lore & Sleepscapes",
                    episodeNumber = 1,
                    title = "Ep 1: Cloud Temples of Twilight",
                    summary = "Slow-breathing guided visualization through floating marble courtyards.",
                    category = MediaCategory.MINDFULNESS,
                    kind = ContentKind.PODCAST,
                    durationSeconds = 385,
                    audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-9.mp3",
                    requiredTier = SubscriptionTier.FREE,
                    coverRes = R.drawable.img_movie_mythology_1797516781129
                ),
                AudioEpisode(
                    id = "ep_calm_2",
                    seriesId = "series_astral_calm",
                    seriesTitle = "Nocturne Lore & Sleepscapes",
                    episodeNumber = 2,
                    title = "Ep 2: Starlight Observatory Drift",
                    summary = "Warm analog synthesizer drones paired with gentle cosmic storytelling.",
                    category = MediaCategory.MINDFULNESS,
                    kind = ContentKind.PODCAST,
                    durationSeconds = 410,
                    audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-10.mp3",
                    requiredTier = SubscriptionTier.FREE,
                    coverRes = R.drawable.img_podcast_tech_1797516780494
                )
            )
        )
    )

    fun findMovieById(id: String): MovieStream? = movies.firstOrNull { it.id == id }

    fun findSeriesById(id: String): AudioSeries? = audioSeries.firstOrNull { it.id == id }

    fun findEpisodeById(id: String): AudioEpisode? =
        audioSeries.asSequence().flatMap { it.episodes.asSequence() }.firstOrNull { it.id == id }
}
