package com.melody.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.melody.app.ui.MusicUiState
import com.melody.app.ui.theme.MelodyMuted
import com.melody.app.ui.theme.MelodyText

/** Shows the current playing list. Tap a song to jump to it. */
@Composable
fun QueueSheet(
    state: MusicUiState,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    MelodyBottomSheet(onDismiss = onDismiss) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Queue",
                    style = MaterialTheme.typography.titleLarge,
                    color = MelodyText
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when (state.queue.size) {
                        0 -> "Nothing in the queue"
                        1 -> "1 song"
                        else -> "${state.queue.size} songs"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MelodyMuted
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close queue",
                    tint = MelodyMuted
                )
            }
        }

        if (state.queue.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.QueueMusic,
                    contentDescription = null,
                    tint = MelodyMuted,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "The queue is empty",
                    style = MaterialTheme.typography.titleMedium,
                    color = MelodyText
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Play a song from your library to fill the queue.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MelodyMuted
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(
                    items = state.queue,
                    key = { index, song -> "${song.id}-$index" }
                ) { index, song ->
                    SongRow(
                        song = song,
                        isCurrent = index == state.currentIndex,
                        isPlaying = state.isPlaying,
                        onClick = { onSelect(index) }
                    )
                }
            }
        }
    }
}
