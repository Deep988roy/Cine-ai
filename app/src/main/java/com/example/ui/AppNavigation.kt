package com.example.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.catalog.CinePulseCatalog
import com.example.data.download.OfflineDownloadManager
import com.example.data.local.CinePulseDatabase
import com.example.data.local.ThemePreferencesRepository
import com.example.data.model.AudioSeries
import com.example.data.model.SubscriptionTier
import com.example.data.model.UiState
import com.example.data.repository.FirestoreRepository
import com.example.data.repository.GeminiLoreRepository
import com.example.notifications.CinePulseNotificationManager
import com.example.payments.UpiPaymentHelper
import com.example.playback.AudioPlayerController
import com.example.ui.components.AiMoodPickerSheet
import com.example.ui.components.GeminiLoreSheet
import com.example.ui.components.UpiCheckoutSheet
import com.example.ui.screens.AudioHubScreen
import com.example.ui.screens.AudioSeriesDetailSheet
import com.example.ui.screens.CreatorStudioScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.FullAudioPlayerSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PersistentAudioMiniPlayer
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.WatchRoomScreen
import com.example.ui.theme.CinePulseTheme
import com.example.ui.theme.ThemePreference
import com.example.viewmodel.CinePulseViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object AudioHubRoute
@Serializable data object DownloadsRoute
@Serializable data object ProfileRoute
@Serializable data object CreatorStudioRoute
@Serializable data class WatchRoomRoute(val movieId: String)

private data class NavTab(
    val label: String,
    val route: Any,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private data class LoreTarget(val title: String, val synopsis: String)

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val themePrefs = remember(context) { ThemePreferencesRepository(context) }
    val themePreference by themePrefs.themePreference
        .collectAsStateWithLifecycle(initialValue = ThemePreference.DARK)

    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    CinePulseTheme(themePreference = themePreference) {
        val user = currentUser
        if (user == null) {
            AuthScreen(onAuthSuccess = { /* AuthStateListener drives navigation */ })
        } else {
            key(user.uid) {
                CinePulseAuthenticatedShell(currentUserId = user.uid)
            }
        }
    }
}

@Composable
private fun CinePulseAuthenticatedShell(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: CinePulseViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val roomDao = CinePulseDatabase.getInstance(app).cinePulseDao()
                val downloadMgr = OfflineDownloadManager(app, roomDao)
                val audioCtrl = AudioPlayerController(app, roomDao, downloadMgr)
                CinePulseViewModel(
                    appContext = app,
                    currentUserId = currentUserId,
                    firestoreRepo = FirestoreRepository(db),
                    geminiRepo = GeminiLoreRepository(),
                    dao = roomDao,
                    downloadManager = downloadMgr,
                    themePrefs = ThemePreferencesRepository(app),
                    audioController = audioCtrl
                )
            }
        }
    )

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = navBackStackEntry?.destination

    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val movies by viewModel.filteredMovies.collectAsStateWithLifecycle()
    val audioSeries by viewModel.filteredAudioSeries.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val reminderIds by viewModel.reminderIds.collectAsStateWithLifecycle()
    val downloadsMap by viewModel.downloadsMap.collectAsStateWithLifecycle()
    val downloadsList by viewModel.downloadsList.collectAsStateWithLifecycle()
    val progressMap by viewModel.playbackProgressMap.collectAsStateWithLifecycle()
    val audioState by viewModel.audioState.collectAsStateWithLifecycle()
    val themePreference by viewModel.themePreference.collectAsStateWithLifecycle()
    val loreState by viewModel.loreState.collectAsStateWithLifecycle()
    val moodPicksState by viewModel.moodPicksState.collectAsStateWithLifecycle()
    val feedback by viewModel.actionFeedback.collectAsStateWithLifecycle()
    val activeUpiTxRef by viewModel.activeUpiTxRef.collectAsStateWithLifecycle()
    val storageUsage by viewModel.storageUsage.collectAsStateWithLifecycle()
    val cloudMovies by viewModel.cloudMovieDocs.collectAsStateWithLifecycle()
    val cloudSeries by viewModel.cloudSeriesDocs.collectAsStateWithLifecycle()
    val cloudEpisodesBySeries by viewModel.cloudEpisodesBySeries.collectAsStateWithLifecycle()

    val userProfile = (profileState as? UiState.Success)?.data
    val userTier = SubscriptionTier.fromRaw(userProfile?.subscriptionTier)

    var selectedSeriesForSheet by remember { mutableStateOf<AudioSeries?>(null) }
    var loreTarget by remember { mutableStateOf<LoreTarget?>(null) }
    var showMoodPicker by remember { mutableStateOf(false) }
    var showFullAudioPlayer by remember { mutableStateOf(false) }
    var showUpiCheckout by remember { mutableStateOf(false) }
    var noUpiFallbackTxRef by remember { mutableStateOf<String?>(null) }

    var hasNotificationPermission by remember {
        mutableStateOf(CinePulseNotificationManager.hasNotificationPermission(context))
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    LaunchedEffect(Unit) {
        CinePulseNotificationManager.ensureChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val upiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        val txRef = activeUpiTxRef ?: return@rememberLauncherForActivityResult
        val parsed = UpiPaymentHelper.parseUpiIntentResult(activityResult.data)
        viewModel.completeUpiPayment(
            txRef = txRef,
            status = parsed.status,
            note = parsed.note,
            activatePass = parsed.activatePass
        )
        showUpiCheckout = false
        noUpiFallbackTxRef = null
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val isWatchRoom = currentDest?.hasRoute<WatchRoomRoute>() == true
    val isFullScreenRoute = isWatchRoom || currentDest?.hasRoute<CreatorStudioRoute>() == true
    val tabs = remember {
        listOf(
            NavTab("Home", HomeRoute, Icons.Filled.Home, Icons.Outlined.Home),
            NavTab("Audio", AudioHubRoute, Icons.Filled.Headphones, Icons.Outlined.Headphones),
            NavTab("Downloads", DownloadsRoute, Icons.Filled.CloudDownload, Icons.Outlined.CloudDownload),
            NavTab("Profile", ProfileRoute, Icons.Filled.Person, Icons.Outlined.Person)
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = if (isFullScreenRoute) WindowInsets(0) else WindowInsets.safeDrawing,
        bottomBar = {
            if (!isFullScreenRoute) {
                Column {
                    if (audioState.currentEpisode != null) {
                        PersistentAudioMiniPlayer(
                            audioState = audioState,
                            onTogglePlayPause = { viewModel.audioController.togglePlayPause() },
                            onExpand = { showFullAudioPlayer = true },
                            onDismiss = { viewModel.audioController.stopAndDismiss() }
                        )
                    }
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 8.dp
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable<HomeRoute> {
                HomeScreen(
                    movies = movies,
                    audioSeries = audioSeries,
                    selectedCategory = selectedCategory,
                    searchQuery = searchQuery,
                    userTier = userTier,
                    reminderIds = reminderIds,
                    downloadsMap = downloadsMap,
                    onSelectCategory = viewModel::selectCategory,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onOpenMovieWatchRoom = { movie ->
                        navController.navigate(WatchRoomRoute(movie.id))
                    },
                    onToggleReminder = viewModel::togglePremiereReminder,
                    onDownloadMovie = viewModel::enqueueMovieDownload,
                    onOpenLoreForMovie = { movie ->
                        loreTarget = LoreTarget(movie.title, movie.synopsis)
                        viewModel.fetchLore(movie.title, movie.synopsis)
                    },
                    onOpenSeries = { series -> selectedSeriesForSheet = series },
                    onOpenAiMoodConcierge = { showMoodPicker = true },
                    onOpenUpgradeSheet = {
                        noUpiFallbackTxRef = null
                        showUpiCheckout = true
                    }
                )
            }

            composable<AudioHubRoute> {
                AudioHubScreen(
                    seriesList = audioSeries,
                    selectedCategory = selectedCategory,
                    userTier = userTier,
                    downloadsMap = downloadsMap,
                    progressMap = progressMap,
                    onSelectCategory = viewModel::selectCategory,
                    onOpenSeries = { series -> selectedSeriesForSheet = series },
                    onPlayEpisode = { episode ->
                        viewModel.audioController.playEpisode(episode)
                    },
                    onOpenUpgradeSheet = {
                        noUpiFallbackTxRef = null
                        showUpiCheckout = true
                    }
                )
            }

            composable<DownloadsRoute> {
                DownloadsScreen(
                    downloads = downloadsList,
                    storageUsage = storageUsage,
                    onPlayDownload = { entity ->
                        if (entity.mediaType == "MOVIE") {
                            navController.navigate(WatchRoomRoute(entity.mediaId))
                        } else {
                            viewModel.findEpisodeById(entity.mediaId)?.let { ep ->
                                viewModel.audioController.playEpisode(ep)
                            }
                        }
                    },
                    onDeleteDownload = viewModel::deleteDownload,
                    onClearAllDownloads = { viewModel.clearDownloads(null) },
                    onOpenCreatorStudio = { navController.navigate(CreatorStudioRoute) }
                )
            }

            composable<ProfileRoute> {
                ProfileScreen(
                    profileState = profileState,
                    transactionsState = transactionsState,
                    themePreference = themePreference,
                    hasNotificationPermission = hasNotificationPermission,
                    isCatalogAdmin = viewModel.isCatalogAdmin,
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onSelectTheme = viewModel::setThemePreference,
                    onOpenUpiCheckout = {
                        noUpiFallbackTxRef = null
                        showUpiCheckout = true
                    },
                    onOpenCreatorStudio = { navController.navigate(CreatorStudioRoute) },
                    onUpdateNotificationPrefs = viewModel::updateNotificationPrefs,
                    onTriggerSampleNotification = viewModel::triggerSampleNotification,
                    onSignOut = {
                        viewModel.audioController.stopAndDismiss()
                        signOut(credentialManager, scope)
                    }
                )
            }

            composable<CreatorStudioRoute> {
                CreatorStudioScreen(
                    isAdmin = viewModel.isCatalogAdmin,
                    cloudMovies = cloudMovies,
                    cloudSeries = cloudSeries,
                    episodesBySeries = cloudEpisodesBySeries,
                    storageUsage = storageUsage,
                    onBack = { navController.popBackStack() },
                    onRefreshStorage = viewModel::refreshStorageUsage,
                    onSaveMovie = viewModel::saveCloudMovie,
                    onDeleteMovie = viewModel::deleteCloudMovie,
                    onSaveSeries = viewModel::saveCloudSeries,
                    onDeleteSeries = viewModel::deleteCloudSeries,
                    onSaveEpisode = viewModel::saveCloudEpisode,
                    onDeleteEpisode = viewModel::deleteCloudEpisode,
                    onClearDownloads = viewModel::clearDownloads,
                    onClearTempCache = viewModel::clearTempCache
                )
            }

            composable<WatchRoomRoute> { entry ->
                val route = entry.toRoute<WatchRoomRoute>()
                val movie = viewModel.findMovieById(route.movieId) ?: CinePulseCatalog.movies.first()

                DisposableEffect(movie.id) {
                    viewModel.setActiveWatchStream(movie.id)
                    onDispose {
                        viewModel.setActiveWatchStream(null)
                    }
                }

                val chatState by viewModel.watchChatState.collectAsStateWithLifecycle()

                WatchRoomScreen(
                    movie = movie,
                    currentUserId = currentUserId,
                    chatState = chatState,
                    downloadEntity = downloadsMap[movie.id],
                    isReminded = reminderIds.contains(movie.id),
                    onBack = { navController.popBackStack() },
                    onSendChat = { text, reaction ->
                        viewModel.sendChatMessage(movie.id, text, reaction)
                    },
                    onDeleteOwnMessage = { msgId ->
                        viewModel.deleteOwnChatMessage(movie.id, msgId)
                    },
                    onToggleReminder = { viewModel.togglePremiereReminder(movie) },
                    onDownloadMovie = {
                        if (viewModel.canAccess(movie.requiredTier)) {
                            viewModel.enqueueMovieDownload(movie)
                        } else {
                            noUpiFallbackTxRef = null
                            showUpiCheckout = true
                        }
                    },
                    onOpenAiLore = {
                        loreTarget = LoreTarget(movie.title, movie.synopsis)
                        viewModel.fetchLore(movie.title, movie.synopsis)
                    }
                )
            }
        }
    }

    selectedSeriesForSheet?.let { series ->
        AudioSeriesDetailSheet(
            series = series,
            userTier = userTier,
            downloadsMap = downloadsMap,
            progressMap = progressMap,
            onPlayEpisode = { episode ->
                viewModel.audioController.playEpisode(episode)
                selectedSeriesForSheet = null
            },
            onDownloadEpisode = viewModel::enqueueAudioDownload,
            onOpenAiRecap = { s ->
                loreTarget = LoreTarget(s.title, s.description)
                viewModel.fetchLore(s.title, s.description)
            },
            onOpenUpgradeSheet = {
                selectedSeriesForSheet = null
                noUpiFallbackTxRef = null
                showUpiCheckout = true
            },
            onDismiss = { selectedSeriesForSheet = null }
        )
    }

    if (showFullAudioPlayer && audioState.currentEpisode != null) {
        FullAudioPlayerSheet(
            audioState = audioState,
            onTogglePlayPause = { viewModel.audioController.togglePlayPause() },
            onSeekTo = { viewModel.audioController.seekTo(it) },
            onSkipBy = { viewModel.audioController.skipBy(it) },
            onSelectSpeed = { viewModel.audioController.setPlaybackSpeed(it) },
            onSelectSleepTimer = { viewModel.audioController.setSleepTimer(it) },
            onOpenAiLore = { ep ->
                loreTarget = LoreTarget(ep.title, ep.summary)
                viewModel.fetchLore(ep.title, ep.summary)
            },
            onDismiss = { showFullAudioPlayer = false }
        )
    }

    loreTarget?.let { target ->
        GeminiLoreSheet(
            title = target.title,
            synopsis = target.synopsis,
            loreState = loreState,
            onAskQuestion = { question ->
                viewModel.fetchLore(target.title, target.synopsis, question)
            },
            onRegenerateLore = {
                viewModel.fetchLore(target.title, target.synopsis)
            },
            onDismiss = {
                loreTarget = null
                viewModel.resetLore()
            }
        )
    }

    if (showMoodPicker) {
        AiMoodPickerSheet(
            state = moodPicksState,
            onSubmitMood = viewModel::fetchMoodRecommendations,
            onSelectPick = { pick ->
                showMoodPicker = false
                val movie = viewModel.findMovieById(pick.titleId)
                if (movie != null) {
                    if (viewModel.canAccess(movie.requiredTier)) {
                        navController.navigate(WatchRoomRoute(movie.id))
                    } else {
                        noUpiFallbackTxRef = null
                        showUpiCheckout = true
                    }
                } else {
                    val series = viewModel.findSeriesById(pick.titleId)
                    if (series != null) {
                        selectedSeriesForSheet = series
                    }
                }
            },
            onDismiss = { showMoodPicker = false }
        )
    }

    if (showUpiCheckout) {
        val installedUpiApps = remember(context) { UpiPaymentHelper.findInstalledUpiApps(context) }
        UpiCheckoutSheet(
            installedApps = installedUpiApps,
            noUpiAppFallbackTxRef = noUpiFallbackTxRef,
            onLaunchUpiApp = { pkg, label ->
                val txRef = viewModel.beginUpiPayment(label)
                val intent = UpiPaymentHelper.buildUpiIntent(txRef, pkg)
                try {
                    upiLauncher.launch(intent)
                } catch (_: ActivityNotFoundException) {
                    noUpiFallbackTxRef = txRef
                }
            },
            onSimulateTestPass = { txRef ->
                viewModel.completeUpiPayment(
                    txRef = txRef,
                    status = "SUCCESS",
                    note = "Emulator UPI verification (₹29.00)",
                    activatePass = true
                )
                showUpiCheckout = false
                noUpiFallbackTxRef = null
            },
            onDismiss = {
                showUpiCheckout = false
                noUpiFallbackTxRef = null
            }
        )
    }
}
