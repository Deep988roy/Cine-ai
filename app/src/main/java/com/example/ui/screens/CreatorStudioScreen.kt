package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.catalog.CinePulseCatalog
import com.example.data.download.StorageUsageSnapshot
import com.example.data.model.CATALOG_ADMIN_EMAIL
import com.example.data.model.CatalogEpisodeDoc
import com.example.data.model.CatalogMovieDoc
import com.example.data.model.CatalogSeriesDoc
import com.example.data.model.ContentKind
import com.example.data.model.CoverPreset
import com.example.data.model.MediaCategory
import com.example.data.model.SubscriptionTier
import com.example.ui.components.MediaCoverImage
import com.example.ui.components.TierBadge
import com.example.ui.theme.LiveEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatorStudioScreen(
    isAdmin: Boolean,
    cloudMovies: List<CatalogMovieDoc>,
    cloudSeries: List<CatalogSeriesDoc>,
    episodesBySeries: Map<String, List<CatalogEpisodeDoc>>,
    storageUsage: StorageUsageSnapshot,
    onBack: () -> Unit,
    onRefreshStorage: () -> Unit,
    onSaveMovie: (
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
    onDeleteMovie: (String, String) -> Unit,
    onSaveSeries: (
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
    onDeleteSeries: (String, String) -> Unit,
    onSaveEpisode: (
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
    onDeleteEpisode: (String, String, String) -> Unit,
    onClearDownloads: (String?) -> Unit,
    onClearTempCache: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showMovieEditor by remember { mutableStateOf(false) }
    var editingMovie by remember { mutableStateOf<CatalogMovieDoc?>(null) }

    var showSeriesEditor by remember { mutableStateOf(false) }
    var editingSeries by remember { mutableStateOf<CatalogSeriesDoc?>(null) }

    var episodeEditorSeries by remember { mutableStateOf<CatalogSeriesDoc?>(null) }
    var editingEpisode by remember { mutableStateOf<CatalogEpisodeDoc?>(null) }

    var confirmClearType by remember { mutableStateOf<Pair<String?, String>?>(null) }
    var confirmDeleteMovie by remember { mutableStateOf<CatalogMovieDoc?>(null) }
    var confirmDeleteSeries by remember { mutableStateOf<CatalogSeriesDoc?>(null) }

    LaunchedEffect(Unit) {
        onRefreshStorage()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Creator Studio", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (isAdmin) "Cloud Publishing & Storage" else "Storage & Catalog Overview",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("studio_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            if (isAdmin && selectedTab == 0) {
                FloatingActionButton(
                    onClick = {
                        editingMovie = null
                        showMovieEditor = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("studio_add_movie_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add movie or webseries")
                }
            } else if (isAdmin && selectedTab == 1) {
                FloatingActionButton(
                    onClick = {
                        editingSeries = null
                        showSeriesEditor = true
                    },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.testTag("studio_add_series_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add audio series or podcast")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Movies (${cloudMovies.size})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Audio (${cloudSeries.size})") }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2; onRefreshStorage() },
                    text = { Text("Storage") }
                )
            }

            if (!isAdmin && selectedTab != 2) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Publishing is restricted to the studio admin account ($CATALOG_ADMIN_EMAIL). You can browse live cloud shows and manage your offline storage here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            when (selectedTab) {
                0 -> MoviesTabContent(
                    isAdmin = isAdmin,
                    cloudMovies = cloudMovies,
                    onAddNew = {
                        editingMovie = null
                        showMovieEditor = true
                    },
                    onEdit = {
                        editingMovie = it
                        showMovieEditor = true
                    },
                    onDelete = { confirmDeleteMovie = it }
                )
                1 -> SeriesTabContent(
                    isAdmin = isAdmin,
                    cloudSeries = cloudSeries,
                    episodesBySeries = episodesBySeries,
                    onAddSeries = {
                        editingSeries = null
                        showSeriesEditor = true
                    },
                    onEditSeries = {
                        editingSeries = it
                        showSeriesEditor = true
                    },
                    onDeleteSeries = { confirmDeleteSeries = it },
                    onAddEpisode = { series ->
                        editingEpisode = null
                        episodeEditorSeries = series
                    },
                    onEditEpisode = { series, ep ->
                        editingEpisode = ep
                        episodeEditorSeries = series
                    },
                    onDeleteEpisode = { sid, eid, title ->
                        onDeleteEpisode(sid, eid, title)
                    }
                )
                else -> StorageTabContent(
                    storageUsage = storageUsage,
                    cloudMoviesCount = cloudMovies.size,
                    cloudSeriesCount = cloudSeries.size,
                    cloudEpisodesCount = episodesBySeries.values.sumOf { it.size },
                    onRequestClear = { type, label -> confirmClearType = type to label },
                    onClearTempCache = onClearTempCache
                )
            }
        }
    }

    if (showMovieEditor) {
        MovieEditorSheet(
            editingMovie = editingMovie,
            onSave = onSaveMovie,
            onDismiss = { showMovieEditor = false }
        )
    }

    if (showSeriesEditor) {
        SeriesEditorSheet(
            editingSeries = editingSeries,
            onSave = onSaveSeries,
            onDismiss = { showSeriesEditor = false }
        )
    }

    episodeEditorSeries?.let { series ->
        val currentEps = episodesBySeries[series.id].orEmpty()
        val nextNum = (currentEps.maxOfOrNull { it.episodeNumber } ?: 0L).toInt() + 1
        EpisodeEditorSheet(
            series = series,
            nextEpisodeNumber = nextNum,
            editingEpisode = editingEpisode,
            onSave = onSaveEpisode,
            onDismiss = {
                episodeEditorSeries = null
                editingEpisode = null
            }
        )
    }

    confirmClearType?.let { (type, label) ->
        AlertDialog(
            onDismissRequest = { confirmClearType = null },
            title = { Text("Clear $label?") },
            text = { Text("This deletes the downloaded files from your phone to free up storage. You can re-download them anytime.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearDownloads(type)
                        confirmClearType = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearType = null }) { Text("Cancel") }
            }
        )
    }

    confirmDeleteMovie?.let { movie ->
        AlertDialog(
            onDismissRequest = { confirmDeleteMovie = null },
            title = { Text("Remove \"${movie.title}\"?") },
            text = { Text("This immediately unpublishes the show for all viewers.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMovie(movie.id, movie.title)
                        confirmDeleteMovie = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteMovie = null }) { Text("Cancel") }
            }
        )
    }

    confirmDeleteSeries?.let { series ->
        AlertDialog(
            onDismissRequest = { confirmDeleteSeries = null },
            title = { Text("Delete \"${series.title}\"?") },
            text = { Text("All episodes inside this series will also be removed from the cloud catalog.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSeries(series.id, series.title)
                        confirmDeleteSeries = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteSeries = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MoviesTabContent(
    isAdmin: Boolean,
    cloudMovies: List<CatalogMovieDoc>,
    onAddNew: () -> Unit,
    onEdit: (CatalogMovieDoc) -> Unit,
    onDelete: (CatalogMovieDoc) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isAdmin) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Publish New Show", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "Paste an HTTPS MP4/HLS link to go live immediately without rebuilding.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(onClick = onAddNew, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Add")
                        }
                    }
                }
            }
        }

        if (cloudMovies.isEmpty()) {
            item {
                EmptyStudioCard(
                    icon = Icons.Filled.Movie,
                    title = "No Cloud Shows Yet",
                    body = "Your ${CinePulseCatalog.movies.size} built-in titles are live. Add new movies or webseries here to publish instantly to all users."
                )
            }
        } else {
            items(cloudMovies, key = { it.id }) { doc ->
                val preset = CoverPreset.fromRaw(doc.coverPreset)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MediaCoverImage(
                            fallbackRes = preset.drawableRes,
                            imageUrl = doc.coverImageUrl,
                            contentDescription = doc.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(68.dp).clip(RoundedCornerShape(12.dp))
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TierBadge(isPremium = SubscriptionTier.fromRaw(doc.requiredTier) == SubscriptionTier.PREMIUM_29)
                                if (doc.liveBroadcast) {
                                    Text(
                                        text = "LIVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(doc.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${doc.durationLabel} • ${doc.directorAiModel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isAdmin) {
                            IconButton(onClick = { onEdit(doc) }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit ${doc.title}")
                            }
                            IconButton(onClick = { onDelete(doc) }) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete ${doc.title}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeriesTabContent(
    isAdmin: Boolean,
    cloudSeries: List<CatalogSeriesDoc>,
    episodesBySeries: Map<String, List<CatalogEpisodeDoc>>,
    onAddSeries: () -> Unit,
    onEditSeries: (CatalogSeriesDoc) -> Unit,
    onDeleteSeries: (CatalogSeriesDoc) -> Unit,
    onAddEpisode: (CatalogSeriesDoc) -> Unit,
    onEditEpisode: (CatalogSeriesDoc, CatalogEpisodeDoc) -> Unit,
    onDeleteEpisode: (String, String, String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isAdmin) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Create Audio Series", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "Publish KukuFM-style shows & podcasts, then add chapters inside each series.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onAddSeries,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Add")
                        }
                    }
                }
            }
        }

        if (cloudSeries.isEmpty()) {
            item {
                EmptyStudioCard(
                    icon = Icons.Filled.Headphones,
                    title = "No Cloud Series Yet",
                    body = "Your ${CinePulseCatalog.audioSeries.size} built-in series are live. Create a series here to add new audio stories and podcast episodes."
                )
            }
        } else {
            items(cloudSeries, key = { it.id }) { series ->
                val eps = episodesBySeries[series.id].orEmpty()
                val preset = CoverPreset.fromRaw(series.coverPreset)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MediaCoverImage(
                                fallbackRes = preset.drawableRes,
                                imageUrl = series.coverImageUrl,
                                contentDescription = series.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(60.dp).clip(RoundedCornerShape(12.dp))
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                TierBadge(isPremium = SubscriptionTier.fromRaw(series.requiredTier) == SubscriptionTier.PREMIUM_29)
                                Text(series.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${series.creator} • ${eps.size} episode(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isAdmin) {
                                IconButton(onClick = { onEditSeries(series) }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit ${series.title}")
                                }
                                IconButton(onClick = { onDeleteSeries(series) }) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete ${series.title}",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        if (eps.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            eps.forEach { ep ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Ep ${ep.episodeNumber}: ${ep.title}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${(ep.durationSeconds / 60).coerceAtLeast(1)}m",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isAdmin) {
                                        Row {
                                            IconButton(onClick = { onEditEpisode(series, ep) }) {
                                                Icon(Icons.Filled.Edit, contentDescription = "Edit episode", modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(onClick = { onDeleteEpisode(series.id, ep.id, ep.title) }) {
                                                Icon(
                                                    Icons.Filled.DeleteOutline,
                                                    contentDescription = "Delete episode",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (isAdmin) {
                            OutlinedButton(
                                onClick = { onAddEpisode(series) },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Episode")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageTabContent(
    storageUsage: StorageUsageSnapshot,
    cloudMoviesCount: Int,
    cloudSeriesCount: Int,
    cloudEpisodesCount: Int,
    onRequestClear: (String?, String) -> Unit,
    onClearTempCache: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            StorageBreakdownCard(
                storageUsage = storageUsage,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("Quick Cleanup", style = MaterialTheme.typography.titleMedium)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onRequestClear("MOVIE", "Movie Downloads") },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Clear Videos")
                        }
                        OutlinedButton(
                            onClick = { onRequestClear("AUDIO", "Audio Downloads") },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Clear Audio")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onClearTempCache,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Clear Cache")
                        }
                        Button(
                            onClick = { onRequestClear(null, "All Offline Media") },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Clear All")
                        }
                    }
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.CloudQueue, contentDescription = null, tint = LiveEmerald)
                        Text("Cloud Catalog Summary", style = MaterialTheme.typography.titleMedium)
                    }
                    StatLine("Cloud Movies & Webseries", "$cloudMoviesCount")
                    StatLine("Built-in Movies", "${CinePulseCatalog.movies.size}")
                    StatLine("Cloud Audio Series", "$cloudSeriesCount ($cloudEpisodesCount episodes)")
                    StatLine("Built-in Audio Series", "${CinePulseCatalog.audioSeries.size}")
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Text(
                        text = "Tip for large video files: Upload your MP4/HLS/MP3 files to Cloudflare R2, Firebase Storage, or a streaming CDN, then paste their HTTPS links when publishing a show or episode in Creator Studio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun StorageBreakdownCard(
    storageUsage: StorageUsageSnapshot,
    modifier: Modifier = Modifier
) {
    val total = storageUsage.deviceTotalBytes.coerceAtLeast(1L).toFloat()
    val movieFraction = (storageUsage.movieBytes / total).coerceIn(0f, 1f)
    val audioFraction = (storageUsage.audioBytes / total).coerceIn(0f, 1f)
    val cacheFraction = (storageUsage.tempCacheBytes / total).coerceIn(0f, 1f)

    val appTotal = (storageUsage.totalOfflineBytes + storageUsage.tempCacheBytes).coerceAtLeast(1L).toFloat()
    val movieVisual = if (storageUsage.movieBytes > 0L) (storageUsage.movieBytes / appTotal).coerceAtLeast(0.08f) else 0f
    val audioVisual = if (storageUsage.audioBytes > 0L) (storageUsage.audioBytes / appTotal).coerceAtLeast(0.08f) else 0f
    val cacheVisual = if (storageUsage.tempCacheBytes > 0L) (storageUsage.tempCacheBytes / appTotal).coerceAtLeast(0.05f) else 0f

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Device Storage", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = "${formatStorageBytes(storageUsage.deviceAvailableBytes)} free",
                    style = MaterialTheme.typography.labelLarge,
                    color = LiveEmerald
                )
            }

            // Segmented usage bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (movieVisual > 0f) {
                    Box(modifier = Modifier.weight(movieVisual).height(10.dp).background(MaterialTheme.colorScheme.primary))
                }
                if (audioVisual > 0f) {
                    Box(modifier = Modifier.weight(audioVisual).height(10.dp).background(MaterialTheme.colorScheme.secondary))
                }
                if (cacheVisual > 0f) {
                    Box(modifier = Modifier.weight(cacheVisual).height(10.dp).background(LiveEmerald))
                }
                val emptyWeight = (1f - movieFraction - audioFraction - cacheFraction).coerceAtLeast(0.2f)
                if (movieVisual == 0f && audioVisual == 0f && cacheVisual == 0f) {
                    Box(modifier = Modifier.weight(emptyWeight).height(10.dp))
                }
            }

            StatLine("Movies (${storageUsage.completedMoviesCount})", formatStorageBytes(storageUsage.movieBytes))
            StatLine("Audio (${storageUsage.completedAudioCount})", formatStorageBytes(storageUsage.audioBytes))
            StatLine("Temporary Cache", formatStorageBytes(storageUsage.tempCacheBytes))
            if (storageUsage.deviceTotalBytes > 0L) {
                StatLine("Phone Capacity", formatStorageBytes(storageUsage.deviceTotalBytes))
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun EmptyStudioCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(40.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

fun formatStorageBytes(bytes: Long): String {
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> "%.1f GB".format(gb)
        mb >= 0.1 -> "%.1f MB".format(mb)
        bytes > 0L -> "< 0.1 MB"
        else -> "0.0 MB"
    }
}
