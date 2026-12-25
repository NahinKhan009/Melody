package com.melody.app.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.Player
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.melody.app.data.sortSongs
import com.melody.app.ui.components.MiniPlayer
import com.melody.app.ui.components.QueueSheet
import com.melody.app.ui.screens.LibraryScreen
import com.melody.app.ui.screens.NowPlayingScreen
import com.melody.app.ui.screens.PermissionScreen
import com.melody.app.ui.screens.SearchScreen
import com.melody.app.ui.theme.MelodyBackground
import com.melody.app.ui.theme.MelodyText
import com.melody.app.util.audioPermissionName
import com.melody.app.util.hasAudioPermission
import com.melody.app.util.hasNotificationPermission

private const val ROUTE_LIBRARY = "library"
private const val ROUTE_SEARCH = "search"
private const val ROUTE_NOW_PLAYING = "now_playing"

/** Root of the app: handles permissions, navigation, the mini player, and the queue sheet. */
@Composable
fun MelodyApp(viewModel: MusicViewModel = viewModel()) {
    val context = LocalContext.current
    var audioGranted by remember { mutableStateOf(hasAudioPermission(context)) }
    var notificationsGranted by remember { mutableStateOf(hasNotificationPermission(context)) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val nowAudio = hasAudioPermission(context)
        val gainedAudio = nowAudio && !audioGranted
        audioGranted = nowAudio
        notificationsGranted = hasNotificationPermission(context)
        if (gainedAudio) {
            viewModel.refreshLibrary()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowAudio = hasAudioPermission(context)
                if (nowAudio && !audioGranted) {
                    viewModel.refreshLibrary()
                }
                audioGranted = nowAudio
                notificationsGranted = hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val requestPermissions: (Boolean) -> Unit = { includeAudio ->
        val permissions = buildList {
            if (includeAudio) add(audioPermissionName())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (permissions.isNotEmpty()) {
            permissionLauncher.launch(permissions.toTypedArray())
        }
    }

    val openAppSettings: () -> Unit = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
        runCatching { context.startActivity(intent) }
        Unit
    }

    if (!audioGranted) {
        PermissionScreen(
            onAllow = { requestPermissions(true) },
            onOpenSettings = openAppSettings
        )
        return
    }

    val state by viewModel.state.collectAsStateWithLifecycle()
    val sortedSongs = remember(state.songs, state.sort) {
        sortSongs(state.songs, state.sort)
    }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var showQueue by rememberSaveable { mutableStateOf(false) }
    val currentSong = state.currentSong
    val canSkipNextFromBar = state.currentIndex >= 0 && (
        state.currentIndex < state.queue.lastIndex ||
            state.repeatMode == Player.REPEAT_MODE_ALL
        )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MelodyBackground,
        contentColor = MelodyText,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (currentRoute != ROUTE_NOW_PLAYING && currentSong != null) {
                MiniPlayer(
                    song = currentSong,
                    isPlaying = state.isPlaying,
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    canSkipNext = canSkipNextFromBar,
                    onOpen = {
                        navController.navigate(ROUTE_NOW_PLAYING) { launchSingleTop = true }
                    },
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onNext = viewModel::next
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ROUTE_LIBRARY,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(ROUTE_LIBRARY) {
                LibraryScreen(
                    songs = sortedSongs,
                    sort = state.sort,
                    isLoading = state.isLoading,
                    scanError = state.scanError,
                    currentSongId = currentSong?.id,
                    isPlaying = state.isPlaying,
                    showNotificationBanner = !notificationsGranted &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
                    onPlaySong = viewModel::playSong,
                    onPlayAll = { viewModel.playAll(sortedSongs) },
                    onShuffleAll = { viewModel.playAll(sortedSongs, shuffle = true) },
                    onSortChange = viewModel::setSort,
                    onRefresh = viewModel::refreshLibrary,
                    onOpenSearch = {
                        navController.navigate(ROUTE_SEARCH) { launchSingleTop = true }
                    },
                    onAllowNotifications = { requestPermissions(false) }
                )
            }

            composable(ROUTE_SEARCH) {
                SearchScreen(
                    songs = sortedSongs,
                    sort = state.sort,
                    currentSongId = currentSong?.id,
                    isPlaying = state.isPlaying,
                    onBack = { navController.popBackStack() },
                    onPlaySong = viewModel::playSong
                )
            }

            composable(ROUTE_NOW_PLAYING) {
                NowPlayingScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onNext = viewModel::next,
                    onPrevious = viewModel::previous,
                    onSeek = viewModel::seekTo,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onSetSpeed = viewModel::setPlaybackSpeed,
                    onSetSleepTimer = viewModel::setSleepTimer,
                    onOpenQueue = { showQueue = true }
                )
            }
        }
    }

    if (showQueue) {
        QueueSheet(
            state = state,
            onDismiss = { showQueue = false },
            onSelect = { index ->
                viewModel.playQueueItem(index)
                showQueue = false
            }
        )
    }
}
