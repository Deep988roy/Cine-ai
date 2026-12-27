package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogEpisodeDoc
import com.example.data.model.CatalogMovieDoc
import com.example.data.model.CatalogSeriesDoc
import com.example.data.model.ContentKind
import com.example.data.model.CoverPreset
import com.example.data.model.MediaCategory
import com.example.data.model.SubscriptionTier

private val StudioCategories = MediaCategory.entries.filter { it != MediaCategory.ALL }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovieEditorSheet(
    editingMovie: CatalogMovieDoc?,
    onSave: (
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
        onDone: (Boolean) -> Unit
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(editingMovie) { mutableStateOf(editingMovie?.title.orEmpty()) }
    var tagline by remember(editingMovie) { mutableStateOf(editingMovie?.tagline.orEmpty()) }
    var synopsis by remember(editingMovie) { mutableStateOf(editingMovie?.synopsis.orEmpty()) }
    var category by remember(editingMovie) {
        mutableStateOf(
            MediaCategory.entries.firstOrNull { it.name == editingMovie?.category } ?: MediaCategory.SCI_FI
        )
    }
    var durationLabel by remember(editingMovie) { mutableStateOf(editingMovie?.durationLabel ?: "12m • HD") }
    var releaseYear by remember(editingMovie) { mutableStateOf((editingMovie?.releaseYear ?: 2026L).toString()) }
    var streamUrl by remember(editingMovie) { mutableStateOf(editingMovie?.streamUrl.orEmpty()) }
    var downloadableUrl by remember(editingMovie) { mutableStateOf(editingMovie?.downloadableUrl.orEmpty()) }
    var coverImageUrl by remember(editingMovie) { mutableStateOf(editingMovie?.coverImageUrl.orEmpty()) }
    var directorAiModel by remember(editingMovie) {
        mutableStateOf(editingMovie?.directorAiModel ?: "CinePulse Studio")
    }
    var rating by remember(editingMovie) { mutableStateOf(editingMovie?.rating ?: "4.8") }
    var liveBroadcast by remember(editingMovie) { mutableStateOf(editingMovie?.liveBroadcast ?: false) }
    var requiredTier by remember(editingMovie) {
        mutableStateOf(SubscriptionTier.fromRaw(editingMovie?.requiredTier))
    }
    var coverPreset by remember(editingMovie) {
        mutableStateOf(CoverPreset.fromRaw(editingMovie?.coverPreset))
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingMovie == null) "Publish Movie / Webseries" else "Edit Movie / Webseries",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close editor")
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it; errorMsg = null },
                label = { Text("Title *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("studio_movie_title_input")
            )
            OutlinedTextField(
                value = tagline,
                onValueChange = { tagline = it },
                label = { Text("Tagline") },
                placeholder = { Text("e.g., Live AI Premiere • Ep 1") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = synopsis,
                onValueChange = { synopsis = it; errorMsg = null },
                label = { Text("Synopsis *") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = streamUrl,
                onValueChange = { streamUrl = it; errorMsg = null },
                label = { Text("Video Stream URL (HTTPS MP4/HLS) *") },
                placeholder = { Text("https://cdn.example.com/episode1.mp4") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth().testTag("studio_movie_url_input")
            )
            OutlinedTextField(
                value = downloadableUrl,
                onValueChange = { downloadableUrl = it },
                label = { Text("Offline Download URL (optional, defaults to stream)") },
                placeholder = { Text("https://cdn.example.com/episode1.mp4") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = durationLabel,
                    onValueChange = { durationLabel = it },
                    label = { Text("Duration / Badge") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f)
                )
                OutlinedTextField(
                    value = releaseYear,
                    onValueChange = { releaseYear = it.filter(Char::isDigit).take(4) },
                    label = { Text("Year") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.8f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = directorAiModel,
                    onValueChange = { directorAiModel = it },
                    label = { Text("Studio / Creator") },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f)
                )
                OutlinedTextField(
                    value = rating,
                    onValueChange = { rating = it.take(5) },
                    label = { Text("Rating") },
                    singleLine = true,
                    modifier = Modifier.weight(0.7f)
                )
            }

            Text("Category", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StudioCategories) { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            Text("Access Tier", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = requiredTier == SubscriptionTier.FREE,
                    onClick = { requiredTier = SubscriptionTier.FREE },
                    label = { Text("Free") },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = requiredTier == SubscriptionTier.PREMIUM_29,
                    onClick = { requiredTier = SubscriptionTier.PREMIUM_29 },
                    label = { Text("₹29 Pass") },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Live Watch-Party Broadcast", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = liveBroadcast, onCheckedChange = { liveBroadcast = it })
            }

            CoverPresetPicker(
                selected = coverPreset,
                onSelect = { coverPreset = it }
            )

            OutlinedTextField(
                value = coverImageUrl,
                onValueChange = { coverImageUrl = it; errorMsg = null },
                label = { Text("Custom Poster URL (optional HTTPS)") },
                placeholder = { Text("https://cdn.example.com/poster.jpg") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMsg != null) {
                Text(
                    text = errorMsg.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val t = title.trim()
                    val syn = synopsis.trim()
                    val url = streamUrl.trim()
                    val dl = downloadableUrl.trim().ifBlank { url }
                    val cover = coverImageUrl.trim().takeIf { it.isNotEmpty() }
                    when {
                        t.isEmpty() -> errorMsg = "Title is required."
                        syn.isEmpty() -> errorMsg = "Synopsis is required."
                        !url.startsWith("https://") -> errorMsg = "Video stream URL must start with https://"
                        !dl.startsWith("https://") -> errorMsg = "Download URL must start with https://"
                        cover != null && !cover.startsWith("https://") ->
                            errorMsg = "Poster image URL must start with https://"
                        else -> {
                            isSaving = true
                            onSave(
                                editingMovie?.id,
                                t,
                                tagline,
                                syn,
                                category,
                                durationLabel,
                                releaseYear.toIntOrNull() ?: 2026,
                                url,
                                dl,
                                liveBroadcast,
                                requiredTier,
                                coverPreset,
                                cover,
                                directorAiModel,
                                rating
                            ) { ok ->
                                isSaving = false
                                if (ok) onDismiss()
                            }
                        }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("studio_movie_save_button"),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (editingMovie == null) "Publish Live" else "Save Changes")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesEditorSheet(
    editingSeries: CatalogSeriesDoc?,
    onSave: (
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
        onDone: (Boolean) -> Unit
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(editingSeries) { mutableStateOf(editingSeries?.title.orEmpty()) }
    var creator by remember(editingSeries) { mutableStateOf(editingSeries?.creator ?: "CinePulse Originals") }
    var description by remember(editingSeries) { mutableStateOf(editingSeries?.description.orEmpty()) }
    var category by remember(editingSeries) {
        mutableStateOf(
            MediaCategory.entries.firstOrNull { it.name == editingSeries?.category } ?: MediaCategory.AUDIO_FICTION
        )
    }
    var kind by remember(editingSeries) {
        mutableStateOf(
            if (editingSeries?.kind == ContentKind.PODCAST.name) ContentKind.PODCAST else ContentKind.AUDIO_STORY
        )
    }
    var totalEpisodesLabel by remember(editingSeries) {
        mutableStateOf(editingSeries?.totalEpisodesLabel ?: "New Series")
    }
    var rating by remember(editingSeries) { mutableStateOf(editingSeries?.rating ?: "4.8") }
    var requiredTier by remember(editingSeries) {
        mutableStateOf(SubscriptionTier.fromRaw(editingSeries?.requiredTier))
    }
    var coverPreset by remember(editingSeries) {
        mutableStateOf(CoverPreset.fromRaw(editingSeries?.coverPreset ?: CoverPreset.THRILLER.name))
    }
    var coverImageUrl by remember(editingSeries) { mutableStateOf(editingSeries?.coverImageUrl.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingSeries == null) "New Audio Series / Podcast" else "Edit Series",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close editor")
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it; errorMsg = null },
                label = { Text("Series Title *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("studio_series_title_input")
            )
            OutlinedTextField(
                value = creator,
                onValueChange = { creator = it },
                label = { Text("Creator / Host") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it; errorMsg = null },
                label = { Text("Description *") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Format", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = kind == ContentKind.AUDIO_STORY,
                    onClick = { kind = ContentKind.AUDIO_STORY },
                    label = { Text("Audio Story") },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = kind == ContentKind.PODCAST,
                    onClick = { kind = ContentKind.PODCAST },
                    label = { Text("Podcast") },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                )
            }

            Text("Category", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StudioCategories) { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            Text("Access Tier", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = requiredTier == SubscriptionTier.FREE,
                    onClick = { requiredTier = SubscriptionTier.FREE },
                    label = { Text("Free") },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = requiredTier == SubscriptionTier.PREMIUM_29,
                    onClick = { requiredTier = SubscriptionTier.PREMIUM_29 },
                    label = { Text("₹29 Pass") },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = totalEpisodesLabel,
                    onValueChange = { totalEpisodesLabel = it },
                    label = { Text("Episodes Label") },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f)
                )
                OutlinedTextField(
                    value = rating,
                    onValueChange = { rating = it.take(5) },
                    label = { Text("Rating") },
                    singleLine = true,
                    modifier = Modifier.weight(0.7f)
                )
            }

            CoverPresetPicker(selected = coverPreset, onSelect = { coverPreset = it })

            OutlinedTextField(
                value = coverImageUrl,
                onValueChange = { coverImageUrl = it; errorMsg = null },
                label = { Text("Custom Cover URL (optional HTTPS)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMsg != null) {
                Text(errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    val t = title.trim()
                    val desc = description.trim()
                    val cover = coverImageUrl.trim().takeIf { it.isNotEmpty() }
                    when {
                        t.isEmpty() -> errorMsg = "Series title is required."
                        desc.isEmpty() -> errorMsg = "Description is required."
                        cover != null && !cover.startsWith("https://") ->
                            errorMsg = "Cover URL must start with https://"
                        else -> {
                            isSaving = true
                            onSave(
                                editingSeries?.id,
                                t,
                                creator,
                                desc,
                                category,
                                kind,
                                totalEpisodesLabel,
                                rating,
                                requiredTier,
                                coverPreset,
                                cover
                            ) { ok ->
                                isSaving = false
                                if (ok) onDismiss()
                            }
                        }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("studio_series_save_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (editingSeries == null) "Create Series" else "Save Changes")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpisodeEditorSheet(
    series: CatalogSeriesDoc,
    nextEpisodeNumber: Int,
    editingEpisode: CatalogEpisodeDoc?,
    onSave: (
        series: CatalogSeriesDoc,
        episodeId: String?,
        episodeNumber: Int,
        title: String,
        summary: String,
        durationSeconds: Int,
        audioUrl: String,
        requiredTier: SubscriptionTier,
        coverImageUrl: String?,
        onDone: (Boolean) -> Unit
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var episodeNumber by remember(editingEpisode) {
        mutableStateOf((editingEpisode?.episodeNumber ?: nextEpisodeNumber.toLong()).toString())
    }
    var title by remember(editingEpisode) { mutableStateOf(editingEpisode?.title.orEmpty()) }
    var summary by remember(editingEpisode) { mutableStateOf(editingEpisode?.summary.orEmpty()) }
    var durationMinutes by remember(editingEpisode) {
        mutableStateOf(((editingEpisode?.durationSeconds ?: 360L) / 60L).coerceAtLeast(1L).toString())
    }
    var audioUrl by remember(editingEpisode) { mutableStateOf(editingEpisode?.audioUrl.orEmpty()) }
    var coverImageUrl by remember(editingEpisode) { mutableStateOf(editingEpisode?.coverImageUrl.orEmpty()) }
    var requiredTier by remember(editingEpisode) {
        mutableStateOf(SubscriptionTier.fromRaw(editingEpisode?.requiredTier ?: series.requiredTier))
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (editingEpisode == null) "Add Episode" else "Edit Episode",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = series.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close editor")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = episodeNumber,
                    onValueChange = { episodeNumber = it.filter(Char::isDigit).take(4) },
                    label = { Text("Ep #") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.5f)
                )
                OutlinedTextField(
                    value = durationMinutes,
                    onValueChange = { durationMinutes = it.filter(Char::isDigit).take(4) },
                    label = { Text("Minutes") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.5f)
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it; errorMsg = null },
                label = { Text("Episode Title *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("studio_episode_title_input")
            )
            OutlinedTextField(
                value = summary,
                onValueChange = { summary = it; errorMsg = null },
                label = { Text("Summary *") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = audioUrl,
                onValueChange = { audioUrl = it; errorMsg = null },
                label = { Text("Audio URL (HTTPS MP3/M4A) *") },
                placeholder = { Text("https://cdn.example.com/ep1.mp3") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth().testTag("studio_episode_url_input")
            )
            OutlinedTextField(
                value = coverImageUrl,
                onValueChange = { coverImageUrl = it; errorMsg = null },
                label = { Text("Episode Cover URL (optional HTTPS)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth()
            )

            Text("Access Tier", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = requiredTier == SubscriptionTier.FREE,
                    onClick = { requiredTier = SubscriptionTier.FREE },
                    label = { Text("Free") },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = requiredTier == SubscriptionTier.PREMIUM_29,
                    onClick = { requiredTier = SubscriptionTier.PREMIUM_29 },
                    label = { Text("₹29 Pass") },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                )
            }

            if (errorMsg != null) {
                Text(errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    val t = title.trim()
                    val sum = summary.trim()
                    val url = audioUrl.trim()
                    val cover = coverImageUrl.trim().takeIf { it.isNotEmpty() }
                    val epNum = (episodeNumber.toIntOrNull() ?: nextEpisodeNumber).coerceAtLeast(1)
                    val durSec = ((durationMinutes.toIntOrNull() ?: 5).coerceAtLeast(1)) * 60
                    when {
                        t.isEmpty() -> errorMsg = "Episode title is required."
                        sum.isEmpty() -> errorMsg = "Summary is required."
                        !url.startsWith("https://") -> errorMsg = "Audio URL must start with https://"
                        cover != null && !cover.startsWith("https://") ->
                            errorMsg = "Cover URL must start with https://"
                        else -> {
                            isSaving = true
                            onSave(series, editingEpisode?.id, epNum, t, sum, durSec, url, requiredTier, cover) { ok ->
                                isSaving = false
                                if (ok) onDismiss()
                            }
                        }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("studio_episode_save_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (editingEpisode == null) "Publish Episode" else "Save Changes")
            }
        }
    }
}

@Composable
private fun CoverPresetPicker(
    selected: CoverPreset,
    onSelect: (CoverPreset) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Default Artwork Theme", style = MaterialTheme.typography.labelLarge)
        LazyRow(
            contentPadding = PaddingValues(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(CoverPreset.entries) { preset ->
                val isSelected = preset == selected
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    border = if (isSelected) {
                        BorderStroke(2.dp, MaterialTheme.colorScheme.secondary)
                    } else {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    },
                    modifier = Modifier
                        .width(96.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(preset) }
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(modifier = Modifier.fillMaxWidth().height(56.dp)) {
                            Image(
                                painter = painterResource(id = preset.drawableRes),
                                contentDescription = preset.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(18.dp)
                                        .border(1.dp, MaterialTheme.colorScheme.surface, RoundedCornerShape(9.dp))
                                )
                            }
                        }
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}
