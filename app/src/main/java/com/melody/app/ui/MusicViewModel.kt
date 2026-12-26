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
import com.melody.app.data.sortSongs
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

/** How the player moves through the playlist. */
enum class PlayerMode(val label: String) {
    REPEAT_ALL("Repeat all"),
    REPEAT_ONE("Repeat one"),
    SHUFFLE("Shuffle")
}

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
    val mode: PlayerMode = PlayerMode.REPEAT_ALL,
    val playbackSpeed: Float = 1f,
    val playlist: List<Song> = emptyList(),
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
                // The player may already hold a playlist (for example after the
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
                applyMode(connected, _state.value.mode)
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

        // While paused the service clears the player queue to remove the
        // notification. Keep showing the last song and queue in that case.
        val count = player.mediaItemCount
        val keepPausedState = count == 0 && snapshot.playlist.isNotEmpty()
        if (keepPausedState) {
            _state.update { old ->
                old.copy(
                    isPlaying = false,
                    playbackState = player.playbackState,
                    sleepTimerMinutes = SleepTimer.activeMinutes,
                    sleepRemainingMs = SleepTimer.remainingMs()
                )
            }
            return
        }

        val playlist = ArrayList<Song>(count)
        for (index in 0 until count) {
            val id = player.getMediaItemAt(index).mediaId.toLongOrNull() ?: continue
            songsById[id]?.let { playlist.add(it) }
        }

        val currentId = player.currentMediaItem?.mediaId?.toLongOrNull()
        val current = currentId?.let { songsById[it] }
            ?: snapshot.currentSong?.takeIf { it.id == currentId }
        val currentIndex = current?.let { song -> playlist.indexOfFirst { it.id == song.id } } ?: -1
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
                playbackSpeed = player.playbackParameters.speed,
                playlist = playlist,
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
                    // The queue is empty while paused, so keep the last position.
                    val keepPosition = player.mediaItemCount == 0 && previous.currentSong != null

                    _state.update { old ->
                        if (keepPosition) {
                            old.copy(
                                isPlaying = false,
                                playbackState = player.playbackState,
                                sleepTimerMinutes = SleepTimer.activeMinutes,
                                sleepRemainingMs = remaining
                            )
                        } else {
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

    /**
     * Plays [song] using [list] as the playlist.
     * In Shuffle mode, a new shuffled list starts with [song] first.
     */
    fun playSong(song: Song, list: List<Song>) {
        if (!canStartPlayback()) return
        val mode = _state.value.mode
        val playlist: List<Song>
        val startIndex: Int
        if (mode == PlayerMode.SHUFFLE) {
            playlist = listOf(song) + list.filter { it.id != song.id }.shuffled()
            startIndex = 0
        } else {
            val ordered = list.toMutableList()
            var index = ordered.indexOfFirst { it.id == song.id }
            if (index < 0) {
                ordered.add(0, song)
                index = 0
            }
            playlist = ordered
            startIndex = index
        }

        runWhenConnected {
            applyMode(this, mode)
            setMediaItems(playlist.map { it.toMediaItem() }, startIndex, 0L)
            prepare()
            play()
        }
    }

    /**
     * Plays all [songs] from the start in Repeat all mode, or in Shuffle mode
     * with a new shuffled list that starts with the first shuffled song.
     */
    fun playAll(songs: List<Song>, shuffle: Boolean = false) {
        if (songs.isEmpty() || !canStartPlayback()) return
        val mode = if (shuffle) PlayerMode.SHUFFLE else PlayerMode.REPEAT_ALL
        val playlist = if (shuffle) songs.shuffled() else songs

        runWhenConnected {
            applyMode(this, mode)
            setMediaItems(playlist.map { it.toMediaItem() }, 0, 0L)
            prepare()
            play()
        }
        _state.update { it.copy(mode = mode) }
    }

    fun togglePlayPause() {
        val player = controller ?: return
        when {
            player.playbackState == Player.STATE_ENDED -> {
                player.seekTo(0, 0L)
                player.play()
            }

            player.playWhenReady -> player.pause()
            else -> {
                if (player.mediaItemCount == 0 && !restorePausedPlayer(player)) return
                player.play()
            }
        }
    }

    fun next() {
        val player = controller ?: return
        if (player.mediaItemCount == 0) {
            val count = _state.value.playlist.size
            if (count == 0) return
            val nextIndex = (_state.value.currentIndex + 1) % count
            if (restorePausedPlayer(player, nextIndex)) player.play()
            return
        }
        val count = player.mediaItemCount
        if (count == 0) return
        if (_state.value.mode == PlayerMode.REPEAT_ONE) {
            val index = player.currentMediaItemIndex
            if (index in 0 until count) {
                player.seekToDefaultPosition((index + 1) % count)
            }
        } else if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
        }
    }

    fun previous() {
        val player = controller ?: return
        if (player.mediaItemCount == 0) {
            val count = _state.value.playlist.size
            if (count == 0) return
            val prevIndex = (_state.value.currentIndex - 1 + count) % count
            if (restorePausedPlayer(player, prevIndex)) player.play()
            return
        }
        val count = player.mediaItemCount
        if (count == 0) return
        when {
            player.currentPosition > RESTART_THRESHOLD_MS -> player.seekTo(0L)
            _state.value.mode == PlayerMode.REPEAT_ONE -> {
                val index = player.currentMediaItemIndex
                if (index in 0 until count) {
                    player.seekToDefaultPosition((index - 1 + count) % count)
                }
            }
            player.hasPreviousMediaItem() -> player.seekToPreviousMediaItem()
            else -> player.seekToDefaultPosition(count - 1)
        }
    }

    /**
     * Loads the saved queue again when the player was cleared on pause.
     * Returns false when there is nothing to restore.
     */
    private fun restorePausedPlayer(
        player: MediaController,
        index: Int = _state.value.currentIndex,
        positionMs: Long = _state.value.positionMs
    ): Boolean {
        if (player.mediaItemCount > 0) return true
        val snapshot = _state.value
        if (snapshot.playlist.isEmpty()) return false
        val safeIndex = index.coerceIn(0, snapshot.playlist.size - 1)
        applyMode(player, snapshot.mode)
        player.setMediaItems(snapshot.playlist.map { it.toMediaItem() }, safeIndex, positionMs.coerceAtLeast(0L))
        player.prepare()
        return true
    }

    fun seekTo(positionMs: Long) {
        val player = controller ?: return
        val duration = player.duration.takeIf { it > 0L } ?: _state.value.durationMs
        val target = positionMs.coerceIn(0L, duration.coerceAtLeast(0L))
        player.seekTo(target)
        _state.update { it.copy(positionMs = target) }
    }

    /** Switches Repeat all -> Repeat one -> Shuffle -> Repeat all. */
    fun cyclePlaybackMode() {
        val next = when (_state.value.mode) {
            PlayerMode.REPEAT_ALL -> PlayerMode.REPEAT_ONE
            PlayerMode.REPEAT_ONE -> PlayerMode.SHUFFLE
            PlayerMode.SHUFFLE -> PlayerMode.REPEAT_ALL
        }
        val player = controller
        if (player == null) {
            _state.update { it.copy(mode = next) }
            return
        }

        val previousMode = _state.value.mode
        when (next) {
            PlayerMode.REPEAT_ALL -> {
                if (previousMode == PlayerMode.SHUFFLE) {
                    restoreSortedOrder(player)
                }
                applyMode(player, next)
            }
            PlayerMode.REPEAT_ONE -> applyMode(player, next)
            PlayerMode.SHUFFLE -> {
                shuffleCurrentPlaylist(player)
                applyMode(player, next)
            }
        }
        _state.update { it.copy(mode = next) }
        sync(player)
    }

    /** Sets the player flags for [mode]. The shuffled order is kept in the media items. */
    private fun applyMode(player: Player, mode: PlayerMode) {
        player.shuffleModeEnabled = false
        player.repeatMode = when (mode) {
            PlayerMode.REPEAT_ONE -> Player.REPEAT_MODE_ONE
            PlayerMode.REPEAT_ALL, PlayerMode.SHUFFLE -> Player.REPEAT_MODE_ALL
        }
    }

    /** Replaces the player list and keeps the current song and position. */
    private fun reorderPlayer(player: Player, songs: List<Song>, startIndex: Int) {
        val wasPlaying = player.playWhenReady
        val position = player.currentPosition.coerceAtLeast(0L)
        player.setMediaItems(songs.map { it.toMediaItem() }, startIndex, position)
        player.prepare()
        if (wasPlaying) player.play()
    }

    /** Builds one shuffled list for the current playlist. The current song stays first. */
    private fun shuffleCurrentPlaylist(player: Player) {
        val playlist = songsInPlayer(player)
        if (playlist.isEmpty()) return
        val currentId = player.currentMediaItem?.mediaId?.toLongOrNull()
        val current = playlist.firstOrNull { it.id == currentId }
        val rest = playlist.filter { it.id != currentId }.shuffled()
        val shuffled = buildList {
            if (current != null) add(current)
            addAll(rest)
        }
        reorderPlayer(player, shuffled, 0)
    }

    /** Puts the playlist back in the selected sort order at the current song. */
    private fun restoreSortedOrder(player: Player) {
        val currentId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val playlist = songsInPlayer(player)
        if (playlist.isEmpty()) return
        val sorted = sortSongs(playlist, _state.value.sort)
        val index = sorted.indexOfFirst { it.id == currentId }
        if (index < 0) return
        reorderPlayer(player, sorted, index)
    }

    /** The songs in the player, in the order the player holds them. */
    private fun songsInPlayer(player: Player): List<Song> {
        val songsById = _state.value.songs.associateBy { it.id }
        val result = ArrayList<Song>(player.mediaItemCount)
        for (index in 0 until player.mediaItemCount) {
            val id = player.getMediaItemAt(index).mediaId.toLongOrNull() ?: continue
            songsById[id]?.let { result.add(it) }
        }
        return result
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        runWhenConnected {
            setPlaybackSpeed(clamped)
        }
        _state.update { it.copy(playbackSpeed = clamped) }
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
