package com.melody.app.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionResult
import com.melody.app.MainActivity

/**
 * Hosts the player so music keeps playing in the background.
 *
 * Media3 creates and updates the media notification, handles headset buttons,
 * and shows controls on the lock screen.
 *
 * Some Android versions leave a dead notification behind when the app is
 * swiped away while paused. To prevent that, the player drops its queue when
 * it is paused, which makes Media3 remove the notification. The queue, song
 * and position are kept in memory and loaded again when the user presses play.
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    // State saved when the queue is cleared on pause.
    private var pausedItems: List<MediaItem>? = null
    private var pausedIndex: Int = 0
    private var pausedPositionMs: Long = 0L
    private var pausedRepeatMode: Int = Player.REPEAT_MODE_ALL

    private val playerListener = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady && reason != Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS) {
                clearForPause()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player.addListener(playerListener)

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .setCallback(object : MediaSession.Callback {
                @Suppress("DEPRECATION")
                override fun onPlayerCommandRequest(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    playerCommand: Int
                ): Int {
                    // Reload the queue when play is pressed after a pause cleared it.
                    if (playerCommand == Player.COMMAND_PLAY_PAUSE && !session.player.playWhenReady) {
                        restoreIfCleared()
                    }
                    return SessionResult.RESULT_SUCCESS
                }
            })
            .build()

        SleepTimer.bind {
            mediaSession?.player?.pause()
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            // The system restarted the service after it killed the app process
            // (for example after the app was swiped away while paused). No
            // playback is loaded, so remove any leftover notification and stop.
            shutdown()
            return START_NOT_STICKY
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // The user closed the app from the recent apps screen. Stop playback,
        // release the session, and remove the notification in every state,
        // including when the player is paused.
        shutdown()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        SleepTimer.unbind()
        val session = mediaSession
        mediaSession = null
        if (session != null) {
            session.player.removeListener(playerListener)
            session.player.release()
            session.release()
        }
        removeNotification()
        super.onDestroy()
    }

    /**
     * Saves the queue and clears it when playback pauses. With an empty queue
     * Media3 removes the notification right away, so no stale notification can
     * stay behind if the app is swiped away.
     */
    private fun clearForPause() {
        val session = mediaSession ?: return
        val player = session.player
        val count = player.mediaItemCount
        if (count == 0) return

        val items = ArrayList<MediaItem>(count)
        for (index in 0 until count) {
            items.add(player.getMediaItemAt(index))
        }
        pausedItems = items
        pausedIndex = player.currentMediaItemIndex.coerceIn(0, count - 1)
        pausedPositionMs = player.currentPosition.coerceAtLeast(0L)
        pausedRepeatMode = player.repeatMode

        player.clearMediaItems()
    }

    /** Loads the saved queue again when play is pressed after a pause. */
    private fun restoreIfCleared() {
        val session = mediaSession ?: return
        val player = session.player
        if (player.mediaItemCount > 0) return
        val items = pausedItems ?: return

        pausedItems = null
        val index = pausedIndex.coerceIn(0, items.size - 1)
        player.setMediaItems(items, index, pausedPositionMs)
        player.repeatMode = pausedRepeatMode
        player.prepare()
    }

    /** Releases the player and session, removes the notification, and stops the service. */
    private fun shutdown() {
        pausedItems = null
        val session = mediaSession
        mediaSession = null
        if (session != null) {
            session.player.removeListener(playerListener)
            session.player.stop()
            session.player.clearMediaItems()
            session.player.release()
            session.release()
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        removeNotification()
        stopSelf()
    }

    private fun removeNotification() {
        NotificationManagerCompat.from(this)
            .cancel(DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID)
    }
}
