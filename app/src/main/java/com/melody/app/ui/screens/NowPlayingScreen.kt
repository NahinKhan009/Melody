package com.melody.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.melody.app.ui.MusicUiState
import com.melody.app.ui.components.ControlPill
import com.melody.app.ui.components.MelodyBottomSheet
import com.melody.app.ui.components.SongArtwork
import com.melody.app.ui.theme.MelodyBackground
import com.melody.app.ui.theme.MelodyMuted
import com.melody.app.ui.theme.MelodyPrimary
import com.melody.app.ui.theme.MelodyPrimaryDeep
import com.melody.app.ui.theme.MelodySurfaceHigh
import com.melody.app.ui.theme.MelodyText
import com.melody.app.util.formatCountdown
import com.melody.app.util.formatDuration
import com.melody.app.util.formatSpeed

private val SpeedOptions = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
private val SleepOptions = listOf<Int?>(null, 5, 10, 15, 30, 45, 60)
private const val RESTART_THRESHOLD_MS = 3_000L

/** Full-screen player with cover art, seek bar, transport controls, speed, and sleep timer. */
@Composable
fun NowPlayingScreen(
    state: MusicUiState,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onOpenQueue: () -> Unit
) {
    var showSpeedSheet by rememberSaveable { mutableStateOf(false) }
    var showSleepSheet by rememberSaveable { mutableStateOf(false) }
    val song = state.currentSong

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1D1236), MelodyBackground),
                    endY = 1000f
                )
            )
    ) {
        if (song == null) {
            NothingPlaying(onBack = onBack)
        } else {
            var dragPosition by remember(song.id) { mutableStateOf<Float?>(null) }
            val duration = state.durationMs.coerceAtLeast(1L)
            val sliderValue = dragPosition
                ?: (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
            val displayPositionMs = if (dragPosition != null) {
                (sliderValue * duration).toLong()
            } else {
                state.positionMs
            }
            val canSkipNext = state.currentIndex >= 0 &&
                (state.currentIndex < state.queue.lastIndex ||
                    state.repeatMode == Player.REPEAT_MODE_ALL)
            val canSkipPrevious = state.currentIndex >= 0 && (
                state.positionMs > RESTART_THRESHOLD_MS ||
                    state.currentIndex > 0 ||
                    state.repeatMode == Player.REPEAT_MODE_ALL
                )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(top = 6.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.06f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MelodyText
                        )
                    }
                    Text(
                        text = "NOW PLAYING",
                        style = MaterialTheme.typography.labelSmall,
                        color = MelodyMuted,
                        letterSpacing = 2.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(44.dp))
                }

                Spacer(Modifier.height(18.dp))

                // Cover art
                SongArtwork(
                    artworkUri = song.artworkUri,
                    seed = song.id,
                    modifier = Modifier
                        .widthIn(max = 350.dp)
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .shadow(
                            elevation = 24.dp,
                            shape = RoundedCornerShape(28.dp),
                            clip = false
                        ),
                    shape = RoundedCornerShape(28.dp),
                    iconSize = 76.dp
                )

                Spacer(Modifier.height(26.dp))

                // Song details
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MelodyText,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = song.artist ?: "Unknown artist",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MelodyMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )

                if (song.album != null) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = song.album,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MelodyMuted.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(18.dp))

                // Seek bar
                Slider(
                    value = sliderValue,
                    onValueChange = { dragPosition = it },
                    onValueChangeFinished = {
                        val target = (sliderValue * duration).toLong()
                        dragPosition = null
                        onSeek(target)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.durationMs > 0L,
                    colors = SliderDefaults.colors(
                        thumbColor = MelodyPrimary,
                        activeTrackColor = MelodyPrimary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.14f),
                        disabledThumbColor = MelodyMuted,
                        disabledActiveTrackColor = MelodyMuted.copy(alpha = 0.3f),
                        disabledInactiveTrackColor = Color.White.copy(alpha = 0.08f)
                    )
                )

                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = formatDuration(displayPositionMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MelodyMuted
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = formatDuration(state.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MelodyMuted
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Transport controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleShuffle,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = if (state.shuffle) "Shuffle on" else "Shuffle off",
                            tint = if (state.shuffle) MelodyPrimary else MelodyMuted,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    IconButton(
                        onClick = onPrevious,
                        enabled = canSkipPrevious,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            tint = if (canSkipPrevious) MelodyText else MelodyMuted.copy(alpha = 0.35f),
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    Box(
                        modifier = Modifier
                            .size(78.dp)
                            .shadow(elevation = 18.dp, shape = CircleShape, clip = false)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(MelodyPrimaryDeep, MelodyPrimary))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        IconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (state.isPlaying && state.playbackState == Player.STATE_BUFFERING) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(30.dp),
                                    color = Color.White,
                                    strokeWidth = 3.dp
                                )
                            } else {
                                Icon(
                                    imageVector = if (state.isPlaying) {
                                        Icons.Rounded.Pause
                                    } else {
                                        Icons.Rounded.PlayArrow
                                    },
                                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(42.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    IconButton(
                        onClick = onNext,
                        enabled = canSkipNext,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = if (canSkipNext) MelodyText else MelodyMuted.copy(alpha = 0.35f),
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    IconButton(
                        onClick = onCycleRepeat,
                        modifier = Modifier.size(48.dp)
                    ) {
                        val repeatDescription = when (state.repeatMode) {
                            Player.REPEAT_MODE_ALL -> "Repeat all"
                            Player.REPEAT_MODE_ONE -> "Repeat one"
                            else -> "Repeat off"
                        }
                        Icon(
                            imageVector = if (state.repeatMode == Player.REPEAT_MODE_ONE) {
                                Icons.Rounded.RepeatOne
                            } else {
                                Icons.Rounded.Repeat
                            },
                            contentDescription = repeatDescription,
                            tint = if (state.repeatMode == Player.REPEAT_MODE_OFF) {
                                MelodyMuted
                            } else {
                                MelodyPrimary
                            },
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))

                // Speed, sleep timer, and queue
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ControlPill(
                        icon = Icons.Rounded.Speed,
                        label = formatSpeed(state.playbackSpeed),
                        onClick = { showSpeedSheet = true },
                        modifier = Modifier.weight(1f)
                    )
                    ControlPill(
                        icon = Icons.Rounded.Timer,
                        label = state.sleepRemainingMs?.let { formatCountdown(it) } ?: "Sleep",
                        onClick = { showSleepSheet = true },
                        modifier = Modifier.weight(1f),
                        active = state.sleepRemainingMs != null
                    )
                    ControlPill(
                        icon = Icons.Rounded.QueueMusic,
                        label = "Queue",
                        onClick = onOpenQueue,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (song != null && showSpeedSheet) {
        SpeedSheet(
            currentSpeed = state.playbackSpeed,
            onSelect = onSetSpeed,
            onDismiss = { showSpeedSheet = false }
        )
    }

    if (song != null && showSleepSheet) {
        SleepSheet(
            selectedMinutes = state.sleepTimerMinutes,
            remainingMs = state.sleepRemainingMs,
            onSelect = onSetSleepTimer,
            onDismiss = { showSleepSheet = false }
        )
    }
}

@Composable
private fun NothingPlaying(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(MelodyPrimary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MelodyPrimary,
                modifier = Modifier.size(48.dp)
            )
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = "Nothing is playing",
            style = MaterialTheme.typography.titleLarge,
            color = MelodyText
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Pick a song from your library to start listening.",
            style = MaterialTheme.typography.bodyMedium,
            color = MelodyMuted,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onBack,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MelodyPrimary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text(text = "Back to library", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun SpeedSheet(
    currentSpeed: Float,
    onSelect: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    MelodyBottomSheet(onDismiss = onDismiss) {
        SheetHeader(
            title = "Playback speed",
            subtitle = "Choose how fast songs play."
        )
        SpeedOptions.forEach { speed ->
            ChoiceRow(
                label = formatSpeed(speed),
                selected = kotlin.math.abs(currentSpeed - speed) < 0.01f,
                onClick = {
                    onSelect(speed)
                    onDismiss()
                }
            )
        }
    }
}

@Composable
private fun SleepSheet(
    selectedMinutes: Int?,
    remainingMs: Long?,
    onSelect: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    MelodyBottomSheet(onDismiss = onDismiss) {
        SheetHeader(
            title = "Sleep timer",
            subtitle = if (remainingMs != null) {
                "Playback pauses in ${formatCountdown(remainingMs)}."
            } else {
                "Playback pauses when the timer ends."
            }
        )
        SleepOptions.forEach { minutes ->
            ChoiceRow(
                label = when (minutes) {
                    null -> "Off"
                    5 -> "5 minutes"
                    else -> "$minutes minutes"
                },
                selected = selectedMinutes == minutes,
                onClick = {
                    onSelect(minutes)
                    onDismiss()
                }
            )
        }
    }
}

@Composable
private fun SheetHeader(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 10.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MelodyText
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MelodyMuted
        )
    }
}

@Composable
private fun ChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) MelodyPrimary else MelodyText,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = MelodyPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
