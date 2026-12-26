package com.melody.app.ui

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.melody.app.data.MusicRepository
import com.melody.app.data.Song
import com.melody.app.data.SongSort
import com.melody.app.playback.PlaybackService
import com.melody.app.playback.SleepTimer
import com.melody.app.util.hasAudioPermission
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Everything the screens need to show the library and the player. */
data class MusicUiState(
    val songs: List<Song> = emptyList(),
    val sort: SongSort = SongSort.TITLE,
    val isLoading: Boolean = true,
    val scanError: String? = null,
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val playbackState: Int = Player.STATE_IDLE,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val playbackSpeed: Float = 1f,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val sleepTimerMinutes: Int? = null,
    val sleepRemainingMs: Long? = null
)

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val repository = MusicRepository(context)
    private val preferences =
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(MusicUiState(sort = loadSort()))
    val state: StateFlow<MusicUiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val pendingActions = mutableListOf<MediaController.() -> Unit>()
    private var refreshJob: Job? = null
    private var tickerJob: Job? = null

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            sync(player)
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.e(TAG, "Playback failed", error)
            _state.update { it.copy(isPlaying = false) }
            message("Could not play this file. It may be missing or damaged.")
        }
    }

    init {
        connect()
        refreshLibrary()
        startTicker()
    }

    // ---------------------------------------------------------------------
    // Library
    // ---------------------------------------------------------------------

    /** Scans the device again. Keeps the old list visible while scanning. */
    fun refreshLibrary() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            if (!hasAudioPermission(context)) {
                _state.update { it.copy(songs = emptyList(), isLoading = false, scanError = null) }
                return@launch
            }

            _state.update { it.copy(isLoading = true, scanError = null) }
            try {
                val loaded = repository.loadSongs()
                _state.update { it.copy(songs = loaded, isLoading = false, scanError = null) }
                // The player may already hold a queue (for example after the
                // activity was recreated). Map it to the freshly loaded songs.
                controller?.let { sync(it) }
            } catch (error: SecurityException) {
                Log.e(TAG, "Music permission missing", error)
                _state.update {
                    it.copy(
                        isLoading = false,
                        scanError = "Music access was denied. Allow access and try again."
                    )
                }
            } catch (error: Exception) {
                Log.e(TAG, "Could not read the music library", error)
                _state.update {
                    it.copy(
                        isLoading = false,
                        scanError = "Could not read your music. Please try again."
                    )
                }
            }
        }
    }

    fun setSort(sort: SongSort) {
        _state.update { it.copy(sort = sort) }
        preferences.edit().putString(KEY_SORT, sort.name).apply()
    }

    /** Reads the saved sort order. Falls back to title order if it is missing. */
    private fun loadSort(): SongSort {
        val saved = preferences.getString(KEY_SORT, null)
        return SongSort.entries.firstOrNull { it.name == saved } ?: SongSort.TITLE
    }

    // ---------------------------------------------------------------------
    // Player connection
    // ---------------------------------------------------------------------

    private fun connect() {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                if (future.isCancelled) return@addListener
                val connected = future.get()
                controller = connected
                connected.addListener(playerListener)

                val actions = pendingActions.toList()
                pendingActions.clear()
                actions.forEach { action -> action(connected) }
                sync(connected)
            } catch (error: Exception) {
                Log.e(TAG, "Could not connect to the playback service", error)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun runWhenConnected(action: MediaController.() -> Unit) {
        val connected = controller
        if (connected != null) {
            action(connected)
        } else {
            pendingActions += action
        }
    }

    private fun sync(player: Player) {
        val snapshot = _state.value
        val songsById = snapshot.songs.associateBy { it.id }

        val count = player.mediaItemCount
        val queue = ArrayList<Song>(count)
        for (index in 0 until count) {
            val id = player.getMediaItemAt(index).mediaId.toLongOrNull() ?: continue
            songsById[id]?.let { queue.add(it) }
        }

        val currentId = player.currentMediaItem?.mediaId?.toLongOrNull()
        val current = currentId?.let { songsById[it] }
            ?: snapshot.currentSong?.takeIf { it.id == currentId }
        val currentIndex = current?.let { song -> queue.indexOfFirst { it.id == song.id } } ?: -1
        val duration = player.duration.takeIf { it > 0L } ?: current?.durationMs ?: 0L
        val isPlaying = player.playWhenReady && player.playbackState != Player.STATE_ENDED

        _state.update { old ->
            old.copy(
                currentSong = current,
                isPlaying = isPlaying,
                playbackState = player.playbackState,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                bufferedMs = player.bufferedPosition.coerceAtLeast(0L),
                shuffle = player.shuffleModeEnabled,
                repeatMode = player.repeatMode,
                playbackSpeed = player.playbackParameters.speed,
                queue = queue,
                currentIndex = currentIndex,
                sleepTimerMinutes = SleepTimer.activeMinutes,
                sleepRemainingMs = SleepTimer.remainingMs()
            )
        }
    }

    private fun startTicker() {
        tickerJob = viewModelScope.launch {
            while (isActive) {
                val player = controller
                if (player != null) {
                    val previous = _state.value
                    val remaining = SleepTimer.remainingMs()
                    val timerJustFinished = previous.sleepRemainingMs != null && remaining == null

                    _state.update { old ->
                        old.copy(
                            isPlaying = player.playWhenReady &&
                                player.playbackState != Player.STATE_ENDED,
                            playbackState = player.playbackState,
                            positionMs = player.currentPosition.coerceAtLeast(0L),
                            durationMs = player.duration.takeIf { it > 0L } ?: old.durationMs,
                            bufferedMs = player.bufferedPosition.coerceAtLeast(0L),
                            sleepTimerMinutes = SleepTimer.activeMinutes,
                            sleepRemainingMs = remaining
                        )
                    }

                    if (timerJustFinished) {
                        message("Sleep timer ended. Playback paused.")
                    }
                }
                delay(500L)
            }
        }
    }

    private fun Song.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist ?: "")
            .setAlbumTitle(album ?: "")
            .apply {
                artworkUri?.let { setArtworkUri(Uri.parse(it)) }
            }
            .build()

        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun canStartPlayback(): Boolean {
        if (hasAudioPermission(context)) return true
        message("Allow music access to play songs.")
        return false
    }

    // ---------------------------------------------------------------------
    // Playback commands
    // ---------------------------------------------------------------------

    /** Plays [song] with [list] as the queue, starting at that song. */
    fun playSong(song: Song, list: List<Song>) {
        if (!canStartPlayback()) return

        val queue = list.toMutableList()
        var index = queue.indexOfFirst { it.id == song.id }
        if (index < 0) {
            queue.add(0, song)
            index = 0
        }

        runWhenConnected {
            setMediaItems(queue.map { it.toMediaItem() }, index, 0L)
            prepare()
            play()
        }
    }

    /** Plays all [songs] from the start, or in shuffle mode. */
    fun playAll(songs: List<Song>, shuffle: Boolean = false) {
        if (songs.isEmpty() || !canStartPlayback()) return
        val startIndex = if (shuffle) songs.indices.random() else 0

        runWhenConnected {
            shuffleModeEnabled = shuffle
            setMediaItems(songs.map { it.toMediaItem() }, startIndex, 0L)
            prepare()
            play()
        }
    }

    fun togglePlayPause() {
        val player = controller ?: return
        when {
            player.playbackState == Player.STATE_ENDED -> {
                player.seekTo(0, 0L)
                player.play()
            }

            player.playWhenReady -> player.pause()
            player.mediaItemCount > 0 -> player.play()
        }
    }

    fun next() {
        val player = controller ?: return
        when {
            player.hasNextMediaItem() -> player.seekToNextMediaItem()
            player.repeatMode == Player.REPEAT_MODE_ALL && player.mediaItemCount > 0 ->
                player.seekToDefaultPosition(0)

            else -> Unit
        }
    }

    fun previous() {
        val player = controller ?: return
        when {
            player.currentPosition > RESTART_THRESHOLD_MS -> player.seekTo(0L)
            player.hasPreviousMediaItem() -> player.seekToPreviousMediaItem()
            player.repeatMode == Player.REPEAT_MODE_ALL && player.mediaItemCount > 0 ->
                player.seekToDefaultPosition(player.mediaItemCount - 1)

            else -> player.seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        val player = controller ?: return
        val duration = player.duration.takeIf { it > 0L } ?: _state.value.durationMs
        val target = positionMs.coerceIn(0L, duration.coerceAtLeast(0L))
        player.seekTo(target)
        _state.update { it.copy(positionMs = target) }
    }

    fun toggleShuffle() {
        val player = controller ?: return
        val nextValue = !player.shuffleModeEnabled
        player.shuffleModeEnabled = nextValue
        _state.update { it.copy(shuffle = nextValue) }
    }

    fun cycleRepeatMode() {
        val player = controller ?: return
        val nextMode = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        player.repeatMode = nextMode
        _state.update { it.copy(repeatMode = nextMode) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        runWhenConnected {
            setPlaybackSpeed(clamped)
        }
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun playQueueItem(index: Int) {
        val player = controller ?: return
        if (index !in 0 until player.mediaItemCount) return
        if (index != player.currentMediaItemIndex) {
            player.seekToDefaultPosition(index)
        }
        if (!player.playWhenReady) {
            player.play()
        }
    }

    // ---------------------------------------------------------------------
    // Sleep timer
    // ---------------------------------------------------------------------

    /** Pass null or 0 to turn the sleep timer off. */
    fun setSleepTimer(minutes: Int?) {
        if (minutes == null || minutes <= 0) {
            SleepTimer.cancel()
            _state.update { it.copy(sleepTimerMinutes = null, sleepRemainingMs = null) }
        } else {
            SleepTimer.start(minutes)
            _state.update {
                it.copy(
                    sleepTimerMinutes = SleepTimer.activeMinutes,
                    sleepRemainingMs = SleepTimer.remainingMs()
                )
            }
        }
    }

    private fun message(text: String) {
        _messages.tryEmit(text)
    }

    override fun onCleared() {
        tickerJob?.cancel()
        refreshJob?.cancel()
        controller?.removeListener(playerListener)
        controller?.release()
        controller = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onCleared()
    }

    private companion object {
        const val TAG = "MusicViewModel"
        const val RESTART_THRESHOLD_MS = 3_000L
        const val PREFERENCES_NAME = "melody_preferences"
        const val KEY_SORT = "song_sort"
    }
}
