package com.melody.app.playback

import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/**
 * A small process-wide sleep timer.
 *
 * It lives outside the screen's ViewModel so it still pauses playback after the
 * activity is closed while the playback service keeps running.
 */
object SleepTimer {
    private val handler = Handler(Looper.getMainLooper())
    private var onFinished: (() -> Unit)? = null

    private val finishRunnable = Runnable {
        activeMinutes = null
        deadlineMs = null
        onFinished?.invoke()
    }

    private var deadlineMs: Long? = null

    /** The selected duration in minutes, or null when the timer is off. */
    var activeMinutes: Int? = null
        private set

    fun bind(listener: () -> Unit) {
        onFinished = listener
    }

    fun unbind() {
        onFinished = null
        cancel()
    }

    fun start(minutes: Int) {
        val durationMs = minutes.coerceAtLeast(1) * 60_000L
        handler.removeCallbacks(finishRunnable)
        activeMinutes = minutes.coerceAtLeast(1)
        deadlineMs = SystemClock.elapsedRealtime() + durationMs
        handler.postDelayed(finishRunnable, durationMs)
    }

    fun cancel() {
        handler.removeCallbacks(finishRunnable)
        activeMinutes = null
        deadlineMs = null
    }

    /** Milliseconds left, or null when no timer is active. */
    fun remainingMs(): Long? =
        deadlineMs?.let { (it - SystemClock.elapsedRealtime()).coerceAtLeast(0L) }
}
