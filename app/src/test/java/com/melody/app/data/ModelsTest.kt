package com.melody.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelsTest {

    private fun song(
        id: Long,
        title: String,
        artist: String? = null,
        album: String? = null,
        durationMs: Long = 0L,
        dateAddedMs: Long = 0L
    ) = Song(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = 0L,
        durationMs = durationMs,
        uri = "content://media/external/audio/media/$id",
        artworkUri = null,
        trackNumber = 0,
        dateAddedMs = dateAddedMs
    )

    @Test
    fun sortByTitle_isCaseInsensitive() {
        val songs = listOf(
            song(1, "zebra"),
            song(2, "Apple"),
            song(3, "mango")
        )

        val sorted = sortSongs(songs, SongSort.TITLE)

        assertEquals(listOf("Apple", "mango", "zebra"), sorted.map { it.title })
        assertEquals(listOf(1L, 2L, 3L), songs.map { it.id })
    }

    @Test
    fun sortByDateAdded_putsNewestFirst() {
        val songs = listOf(
            song(1, "Old", dateAddedMs = 100L),
            song(2, "Newest", dateAddedMs = 300L),
            song(3, "Middle", dateAddedMs = 200L)
        )

        val sorted = sortSongs(songs, SongSort.DATE_ADDED)

        assertEquals(listOf("Newest", "Middle", "Old"), sorted.map { it.title })
    }

    @Test
    fun sortByDuration_putsShortestFirst() {
        val songs = listOf(
            song(1, "Long", durationMs = 300_000L),
            song(2, "Short", durationMs = 60_000L),
            song(3, "Medium", durationMs = 180_000L)
        )

        val sorted = sortSongs(songs, SongSort.DURATION)

        assertEquals(listOf("Short", "Medium", "Long"), sorted.map { it.title })
    }

    @Test
    fun matchesQuery_checksTitleArtistAndAlbum() {
        val item = song(1, "Midnight Drive", artist = "The Band", album = "Night Mix")

        assertTrue(item.matchesQuery("midnight"))
        assertTrue(item.matchesQuery("band"))
        assertTrue(item.matchesQuery("NIGHT"))
        assertTrue(item.matchesQuery("  drive  "))
        assertTrue(item.matchesQuery(""))
        assertFalse(item.matchesQuery("sunrise"))
    }

    @Test
    fun matchesQuery_handlesMissingArtistAndAlbum() {
        val item = song(1, "Untitled")

        assertTrue(item.matchesQuery("untitled"))
        assertFalse(item.matchesQuery("unknown"))
    }
}
