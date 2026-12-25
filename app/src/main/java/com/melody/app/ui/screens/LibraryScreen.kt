package com.melody.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.melody.app.data.Song
import com.melody.app.data.SongSort
import com.melody.app.ui.components.SongRow
import com.melody.app.ui.theme.MelodyMuted
import com.melody.app.ui.theme.MelodyPrimary
import com.melody.app.ui.theme.MelodySecondary
import com.melody.app.ui.theme.MelodySurfaceHigh
import com.melody.app.ui.theme.MelodyText

/**
 * The main screen. It lists every song on the device and gives access to
 * search, sorting, rescanning, and playback.
 */
@Composable
fun LibraryScreen(
    songs: List<Song>,
    sort: SongSort,
    isLoading: Boolean,
    scanError: String?,
    currentSongId: Long?,
    isPlaying: Boolean,
    showNotificationBanner: Boolean,
    onPlaySong: (Song, List<Song>) -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onSortChange: (SongSort) -> Unit,
    onRefresh: () -> Unit,
    onOpenSearch: () -> Unit,
    onAllowNotifications: () -> Unit
) {
    when {
        isLoading && songs.isEmpty() -> LibraryLoadingState()

        scanError != null && songs.isEmpty() -> LibraryMessageState(
            icon = Icons.Rounded.ErrorOutline,
            title = "Could not load music",
            message = scanError,
            actionLabel = "Try again",
            onAction = onRefresh
        )

        songs.isEmpty() -> LibraryMessageState(
            icon = Icons.Rounded.LibraryMusic,
            title = "No music found",
            message = "Copy audio files to your phone, then tap refresh. New files may take a moment to appear.",
            actionLabel = "Refresh library",
            onAction = onRefresh
        )

        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item(key = "header") {
                LibraryHeader(
                    isLoading = isLoading,
                    scanError = scanError,
                    showNotificationBanner = showNotificationBanner,
                    onOpenSearch = onOpenSearch,
                    onRefresh = onRefresh,
                    onAllowNotifications = onAllowNotifications
                )
            }

            item(key = "actions") {
                LibraryActions(
                    songCount = songs.size,
                    sort = sort,
                    onPlayAll = onPlayAll,
                    onShuffleAll = onShuffleAll,
                    onSortChange = onSortChange
                )
            }

            itemsIndexed(
                items = songs,
                key = { _, song -> song.id }
            ) { _, song ->
                SongRow(
                    song = song,
                    isCurrent = song.id == currentSongId,
                    isPlaying = isPlaying,
                    onClick = { onPlaySong(song, songs) }
                )
            }
        }
    }
}

@Composable
private fun LibraryHeader(
    isLoading: Boolean,
    scanError: String?,
    showNotificationBanner: Boolean,
    onOpenSearch: () -> Unit,
    onRefresh: () -> Unit,
    onAllowNotifications: () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Melody",
                    style = MaterialTheme.typography.displaySmall,
                    color = MelodyText
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "All songs on this device",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MelodyMuted
                )
            }

            IconButton(
                onClick = onOpenSearch,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MelodySurfaceHigh)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = MelodyText
                )
            }

            Spacer(Modifier.width(8.dp))

            IconButton(
                onClick = onRefresh,
                enabled = !isLoading,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MelodySurfaceHigh)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MelodyPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh library",
                        tint = MelodyText
                    )
                }
            }
        }

        if (showNotificationBanner) {
            Spacer(Modifier.height(16.dp))
            NotificationBanner(onAllow = onAllowNotifications)
        }

        if (scanError != null) {
            Spacer(Modifier.height(12.dp))
            ErrorBanner(message = scanError, onRetry = onRefresh)
        }
    }
}

@Composable
private fun NotificationBanner(onAllow: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MelodySurfaceHigh)
            .border(1.dp, Color.White.copy(alpha = 0.06f), shape)
            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Notifications,
            contentDescription = null,
            tint = MelodySecondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "Show playback controls",
                style = MaterialTheme.typography.titleMedium,
                color = MelodyText
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Allow notifications to control music from the lock screen.",
                style = MaterialTheme.typography.bodySmall,
                color = MelodyMuted
            )
        }
        TextButton(
            onClick = onAllow,
            contentPadding = PaddingValues(horizontal = 8.dp)
        ) {
            Text(
                text = "Allow",
                style = MaterialTheme.typography.labelLarge,
                color = MelodyPrimary
            )
        }
    }
}

@Composable
private fun ErrorBanner(message: String, onRetry: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f))
            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MelodyText,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onRetry) {
            Text(
                text = "Retry",
                style = MaterialTheme.typography.labelLarge,
                color = MelodyPrimary
            )
        }
    }
}

@Composable
private fun LibraryActions(
    songCount: Int,
    sort: SongSort,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onSortChange: (SongSort) -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onPlayAll,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MelodyPrimary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Play all",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1
                )
            }

            OutlinedButton(
                onClick = onShuffleAll,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = MelodySurfaceHigh.copy(alpha = 0.6f),
                    contentColor = MelodyText
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Shuffle",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SortMenu(current = sort, onSelect = onSortChange)
            Spacer(Modifier.weight(1f))
            Text(
                text = if (songCount == 1) "1 song" else "$songCount songs",
                style = MaterialTheme.typography.labelLarge,
                color = MelodyMuted
            )
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SortMenu(
    current: SongSort,
    onSelect: (SongSort) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val sortShape = RoundedCornerShape(50)

    Box {
        OutlinedButton(
            onClick = { expanded = true },
            shape = sortShape,
            contentPadding = PaddingValues(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MelodySurfaceHigh.copy(alpha = 0.5f),
                contentColor = MelodyText
            )
        ) {
            Icon(
                imageVector = Icons.Rounded.Sort,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Sort: ${current.label}",
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1
            )
            Spacer(Modifier.width(2.dp))
            Icon(
                imageVector = Icons.Rounded.ArrowDropDown,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MelodySurfaceHigh
        ) {
            SongSort.entries.forEach { option ->
                val selected = option == current
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (selected) MelodyPrimary else MelodyText
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                    leadingIcon = {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MelodyPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun LibraryLoadingState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            CircularProgressIndicator(color = MelodyPrimary, strokeWidth = 3.dp)
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Looking for music…",
                style = MaterialTheme.typography.bodyLarge,
                color = MelodyMuted
            )
        }
    }
}

@Composable
private fun LibraryMessageState(
    icon: ImageVector,
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(MelodyPrimary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MelodyPrimary,
                    modifier = Modifier.size(40.dp)
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MelodyText,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MelodyMuted,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MelodyPrimary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
