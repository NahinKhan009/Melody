package com.melody.app.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.melody.app.MainActivity

/**
 * Hosts the player so music keeps playing in the background.
 *
 * Media3 creates and updates the media notification, handles headset buttons,
 * and shows controls on the lock screen.
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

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
            session.player.release()
            session.release()
        }
        removeNotification()
        super.onDestroy()
    }

    /** Releases the player and session, removes the notification, and stops the service. */
    private fun shutdown() {
        val session = mediaSession
        mediaSession = null
        if (session != null) {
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
