package com.prateek.galleria

import com.prateek.galleria.data.MediaRepository.Companion.buildAlbums
import com.prateek.galleria.data.MediaRepository.Companion.filterFor
import com.prateek.galleria.data.MediaRepository.Companion.search
import com.prateek.galleria.data.model.MediaFilter
import com.prateek.galleria.data.model.MediaSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchScopedViewerTest {

    // Timeline order (newest first), mixing matches and non-matches.
    private val library = listOf(
        media(1, "beach_sunset.jpg", daysAgo = 0),
        media(2, "IMG_0002.jpg", daysAgo = 1),
        media(3, "beach_party.mp4", mime = "video/mp4", daysAgo = 2),
        media(4, "Screenshot_1.png", bucket = "Screenshots", daysAgo = 3),
        media(5, "BEACH-walk.gif", mime = "image/gif", daysAgo = 4),
        media(6, "IMG_0006.jpg", bucket = "Beach Trip", daysAgo = 5),
    )

    @Test
    fun `viewer list for a search is exactly the search results, in grid order`() {
        val source = MediaSource.Search("beach")
        val gridResults = library.search(source.query, source.filter)
        val viewerPages = library.filterFor(source)

        assertEquals(gridResults, viewerPages)
        // Swiping right from id 1 goes to 3, not to 2 (the next photo in the timeline).
        assertEquals(listOf(1L, 3L, 5L), viewerPages.map { it.id })
    }

    @Test
    fun `search source survives navigation encoding`() {
        val source = MediaSource.Search("beach walk", MediaFilter.VIDEOS)
        val decoded = MediaSource.decode(source.encode())
        assertEquals(source, decoded)
        assertEquals(library.filterFor(source), library.filterFor(decoded))
    }

    @Test
    fun `all sources round-trip`() {
        listOf(MediaSource.All, MediaSource.Favorites, MediaSource.Album(42), MediaSource.Search("x"))
            .forEach { assertEquals(it, MediaSource.decode(it.encode())) }
    }

    @Test
    fun `search is case-insensitive and skips folder names`() {
        // Id 6 is only in the "Beach Trip" folder, so it isn't a result.
        val ids = library.search("BEACH", MediaFilter.ALL).map { it.id }
        assertEquals(listOf(1L, 3L, 5L), ids)
    }

    @Test
    fun `every word must match`() {
        assertEquals(listOf(1L), library.search("beach sunset", MediaFilter.ALL).map { it.id })
        assertTrue(library.search("beach nothing", MediaFilter.ALL).isEmpty())
    }

    @Test
    fun `type filters narrow results`() {
        assertEquals(listOf(3L), library.search("beach", MediaFilter.VIDEOS).map { it.id })
        assertEquals(listOf(5L), library.search("beach", MediaFilter.GIFS).map { it.id })
        assertEquals(listOf(1L, 5L), library.search("beach", MediaFilter.PHOTOS).map { it.id })
        // A blank query with a filter lists everything of that type.
        assertEquals(listOf(3L), library.search("  ", MediaFilter.VIDEOS).map { it.id })
    }

    @Test
    fun `album source keeps timeline order within the folder`() {
        val camera = library.first().bucketId
        assertEquals(listOf(1L, 2L, 3L, 5L), library.filterFor(MediaSource.Album(camera)).map { it.id })
    }

    @Test
    fun `albums use newest item as cover and count all items`() {
        val albums = buildAlbums(library)
        assertEquals(listOf("Camera", "Screenshots", "Beach Trip"), albums.map { it.name })
        assertEquals(4, albums.first().count)
        assertEquals(1L, albums.first().cover.id)
    }

    @Test
    fun `search inside an album only finds that album's items, and survives encoding`() {
        val album = library.first { it.id == 6L }.bucketId
        val source = MediaSource.Search("img", within = MediaSource.Album(album))
        assertEquals(listOf(6L), library.filterFor(source).map { it.id })
        assertEquals(source, MediaSource.decode(source.encode()))
        // The same search everywhere finds both.
        assertEquals(listOf(2L, 6L), library.filterFor(MediaSource.Search("img")).map { it.id })
    }
}
