package com.melody.app.util

import java.util.Locale
import kotlin.math.roundToInt

/** Formats a duration in milliseconds as m:ss or h:mm:ss. */
fun formatDuration(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

/** Formats a countdown. Partial seconds are rounded up so 0:00 shows only at the end. */
fun formatCountdown(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalSeconds = (safeMs + 999L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

/** Formats a playback speed such as 1.0x, 0.75x, or 1.5x. */
fun formatSpeed(speed: Float): String {
    val percent = (speed * 100f).roundToInt()
    val whole = percent / 100
    val fraction = percent % 100
    val value = when {
        fraction == 0 -> String.format(Locale.US, "%d.0", whole)
        fraction % 10 == 0 -> String.format(Locale.US, "%d.%d", whole, fraction / 10)
        else -> String.format(Locale.US, "%d.%02d", whole, fraction)
    }
    return "${value}x"
}
