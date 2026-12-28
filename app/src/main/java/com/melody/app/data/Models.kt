package com.melody.app.data

import java.util.Locale

/** One audio file found on the device. */
data class Song(
    val id: Long,
    val title: String,
    val artist: String?,
    val album: String?,
    val albumId: Long,
    val durationMs: Long,
    val uri: String,
    val artworkUri: String?,
    val trackNumber: Int,
    val dateAddedMs: Long
)

enum class SongSort(val label: String) {
    TITLE("Title"),
    DATE_ADDED("Recently added"),
    DURATION("Duration")
}

/** Returns a new, sorted list. The input list is not changed. */
fun sortSongs(songs: List<Song>, sort: SongSort): List<Song> = when (sort) {
    SongSort.TITLE -> songs.sortedWith(
        compareBy<Song> { it.title.lowercase(Locale.ROOT) }
            .thenBy { it.artist?.lowercase(Locale.ROOT) ?: "" }
            .thenBy { it.album?.lowercase(Locale.ROOT) ?: "" }
            .thenBy { it.id }
    )

    SongSort.DATE_ADDED -> songs.sortedWith(
        compareByDescending<Song> { it.dateAddedMs }
            .thenBy { it.title.lowercase(Locale.ROOT) }
            .thenBy { it.id }
    )

    SongSort.DURATION -> songs.sortedWith(
        compareBy<Song> { it.durationMs }
            .thenBy { it.title.lowercase(Locale.ROOT) }
            .thenBy { it.id }
    )
}

/** Matches a song by title, artist, or album name. */
fun Song.matchesQuery(query: String): Boolean {
    val cleaned = query.trim()
    if (cleaned.isEmpty()) return true
    return title.contains(cleaned, ignoreCase = true) ||
        artist?.contains(cleaned, ignoreCase = true) == true ||
        album?.contains(cleaned, ignoreCase = true) == true
}
