package com.melody.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.melody.app.data.Song
import com.melody.app.ui.theme.MelodyMuted
import com.melody.app.ui.theme.MelodyPrimary
import com.melody.app.ui.theme.MelodySurface
import com.melody.app.ui.theme.MelodySurfaceHigh
import com.melody.app.ui.theme.MelodyText
import com.melody.app.util.formatDuration

private val ArtworkGradients = listOf(
    listOf(Color(0xFF6A3DE8), Color(0xFFFF6B9D)),
    listOf(Color(0xFF1F7A8C), Color(0xFF64D8CB)),
    listOf(Color(0xFFB84A62), Color(0xFFFFA36C)),
    listOf(Color(0xFF3B4BCF), Color(0xFFA66BFF)),
    listOf(Color(0xFF1E8E5A), Color(0xFFB7E36B)),
    listOf(Color(0xFF8A3AB9), Color(0xFFFF8FB1))
)

/**
 * Shows album art when it is available. Otherwise it shows a soft gradient
 * with a music note, chosen from the song id.
 */
@Composable
fun SongArtwork(
    artworkUri: String?,
    seed: Any?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    iconSize: Dp = 24.dp
) {
    val gradient = remember(seed) {
        val hash = seed?.hashCode() ?: 0
        val index = ((hash % ArtworkGradients.size) + ArtworkGradients.size) % ArtworkGradients.size
        ArtworkGradients[index]
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.linearGradient(gradient)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.8f),
            modifier = Modifier.size(iconSize)
        )

        if (!artworkUri.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(artworkUri)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
                loading = { Box(Modifier.fillMaxSize()) },
                error = { Box(Modifier.fillMaxSize()) }
            )
        }
    }
}

/** One song in a list. The album art, title, artist, album, and length are shown. */
@Composable
fun SongRow(
    song: Song,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    val subtitle = listOfNotNull(song.artist, song.album).joinToString(" • ")

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isCurrent) MelodyPrimary.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SongArtwork(
            artworkUri = song.artworkUri,
            seed = song.id,
            modifier = Modifier.size(54.dp),
            shape = RoundedCornerShape(13.dp),
            iconSize = 24.dp
        )

        Spacer(Modifier.width(12.dp))

        Column(Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) MelodyPrimary else MelodyText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MelodyMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        if (isCurrent) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Pause,
                contentDescription = if (isPlaying) "Now playing" else "Paused",
                tint = MelodyPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
        }

        Text(
            text = formatDuration(song.durationMs),
            style = MaterialTheme.typography.labelMedium,
            color = MelodyMuted
        )
    }
}

/** A compact rounded button with an icon and a label. */
@Composable
fun ControlPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false
) {
    val shape = RoundedCornerShape(16.dp)
    val background = if (active) MelodyPrimary.copy(alpha = 0.16f) else MelodySurfaceHigh.copy(alpha = 0.85f)
    val borderColor = if (active) MelodyPrimary.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.06f)
    val contentColor = if (active) MelodyPrimary else MelodyText

    Row(
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** The shared rounded bottom sheet style used by the queue, speed, and timer panels. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MelodyBottomSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MelodySurface,
        contentColor = MelodyText,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = MelodyMuted.copy(alpha = 0.45f))
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp),
            content = content
        )
    }
}
