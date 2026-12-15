package com.prateek.galleria

import com.prateek.galleria.data.MediaSearch
import com.prateek.galleria.data.model.Media
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

class MediaSearchTest {

    private val zone = ZoneOffset.UTC
    private val now = LocalDate.of(2025, 3, 10).atTime(12, 0).toInstant(zone).toEpochMilli()

    private fun at(date: LocalDate) = date.atTime(9, 0).toInstant(zone).toEpochMilli()

    private val library = listOf(
        media(1, "Beach_Sunset-01.jpg").copy(dateTaken = at(LocalDate.of(2025, 3, 10))),
        media(2, "IMG_0002 Café.jpg", bucket = "Trip").copy(dateTaken = at(LocalDate.of(2025, 3, 9))),
        media(3, "party.mp4", mime = "video/mp4").copy(dateTaken = at(LocalDate.of(2024, 7, 4))),
        media(4, "Screenshot_1.png", bucket = "Screenshots").copy(dateTaken = at(LocalDate.of(2024, 12, 25))),
        media(5, "dance.gif", mime = "image/gif").copy(dateTaken = at(LocalDate.of(2023, 1, 1)), isFavorite = true),
    )

    private fun find(query: String): List<Long> {
        val search = MediaSearch(query, zone, now, Locale.ENGLISH)
        return library.filter(search::matches).map(Media::id)
    }

    @Test
    fun `separators and case are ignored`() {
        assertEquals(listOf(1L), find("beach sunset"))
        assertEquals(listOf(1L), find("SUNSET 01"))
        assertEquals(listOf(1L), find("beachsunset"))
        assertEquals(listOf(2L), find("img0002"))
    }

    @Test
    fun `accents are ignored both ways`() {
        assertEquals(listOf(2L), find("cafe"))
        assertEquals(listOf(2L), find("Café 0002"))
    }

    @Test
    fun `folder names are not searched`() {
        assertEquals(emptyList<Long>(), find("trip"))
        assertEquals(emptyList<Long>(), find("camera"))
        // "Screenshot_1.png" is still found by its own name.
        assertEquals(listOf(4L), find("screenshots"))
    }

    @Test
    fun `closest matches come first`() {
        val items = listOf(
            media(10, "clip.mp4", mime = "video/mp4"),
            media(11, "sunset at the beach.jpg"),
            media(12, "Video_Beach_Sunset.jpg"),
            media(13, "notes.png"),
        )
        fun ranked(query: String) = MediaSearch(query, zone, now, Locale.ENGLISH).ranked(items).map(Media::id)

        // The query as typed, then every word in the name, keeping the list's order within each.
        assertEquals(listOf(12L, 11L), ranked("beach sunset"))
        // Names with the word come before items that only match as a type.
        assertEquals(listOf(12L, 10L), ranked("videos"))
        assertEquals(items.map(Media::id), ranked(" "))
    }

    @Test
    fun `type words match the kind of media`() {
        assertEquals(listOf(3L), find("videos"))
        assertEquals(listOf(1L, 2L, 4L, 5L), find("photos"))
        assertEquals(listOf(5L), find("gif"))
        assertEquals(listOf(5L), find("favourites"))
    }

    @Test
    fun `plural words match singular names`() {
        assertEquals(listOf(4L), find("screenshots"))
    }

    @Test
    fun `years, months and relative days match the capture date`() {
        assertEquals(listOf(3L, 4L), find("2024"))
        assertEquals(listOf(4L), find("december"))
        assertEquals(listOf(3L), find("jul"))
        assertEquals(listOf(1L, 2L), find("march 2025"))
        assertEquals(listOf(1L), find("today"))
        assertEquals(listOf(2L), find("yesterday"))
    }

    @Test
    fun `words combine`() {
        assertEquals(listOf(3L), find("video 2024"))
        assertEquals(emptyList<Long>(), find("video 2025"))
    }

    @Test
    fun `blank query matches everything`() {
        assertEquals(library.map(Media::id), find("  _ "))
    }
}
