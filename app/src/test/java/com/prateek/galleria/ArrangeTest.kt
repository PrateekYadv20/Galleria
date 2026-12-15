package com.prateek.galleria

import com.prateek.galleria.data.settings.Grouping
import com.prateek.galleria.data.settings.NaturalOrder
import com.prateek.galleria.data.settings.SortBy
import com.prateek.galleria.data.settings.SortOrder
import com.prateek.galleria.ui.components.GridEntry
import com.prateek.galleria.util.arrange
import com.prateek.galleria.util.withHeaders
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneOffset

class ArrangeTest {
    private val utc = ZoneOffset.UTC

    private val library = listOf(
        media(1, "IMG_10.jpg", daysAgo = 0),
        media(2, "clip.mp4", mime = "video/mp4", daysAgo = 1),
        media(3, "IMG_2.jpg", daysAgo = 2),
        media(4, "fun.gif", mime = "image/gif", daysAgo = 3),
        media(5, "IMG_1.png", daysAgo = 4),
    )

    @Test
    fun `natural order puts 2 before 10`() {
        val names = listOf("IMG_10.jpg", "img_2.jpg", "IMG_1.jpg").sortedWith(NaturalOrder)
        assertEquals(listOf("IMG_1.jpg", "img_2.jpg", "IMG_10.jpg"), names)
    }

    @Test
    fun `sort by name ascending`() {
        val ids = arrange(library, SortOrder(SortBy.NAME, descending = false), Grouping.NONE, utc).map { it.id }
        assertEquals(listOf(2L, 4L, 5L, 3L, 1L), ids)
    }

    @Test
    fun `oldest first reverses the timeline`() {
        val ids = arrange(library, SortOrder(SortBy.DATE_TAKEN, descending = false), Grouping.DAY, utc).map { it.id }
        assertEquals(listOf(5L, 4L, 3L, 2L, 1L), ids)
    }

    @Test
    fun `grouping by type keeps groups contiguous and the viewer order equals the grid order`() {
        val sort = SortOrder()
        val arranged = arrange(library, sort, Grouping.FILE_TYPE, utc)
        // Photos (newest first), then videos, then GIFs.
        assertEquals(listOf(1L, 3L, 5L, 2L, 4L), arranged.map { it.id })

        val entries = withHeaders(arranged, sort, Grouping.FILE_TYPE, utc)
        assertEquals(listOf("Photos", "Videos", "GIFs"), entries.filterIsInstance<GridEntry.Header>().map { it.label })
        // What the grid shows (minus headers) is exactly what the viewer pages through.
        assertEquals(arranged, entries.filterIsInstance<GridEntry.Item>().map { it.media })
    }

    @Test
    fun `grouping by extension is alphabetical`() {
        val entries = withHeaders(arrange(library, SortOrder(), Grouping.EXTENSION, utc), SortOrder(), Grouping.EXTENSION, utc)
        assertEquals(listOf("GIF", "JPG", "MP4", "PNG"), entries.filterIsInstance<GridEntry.Header>().map { it.label })
    }
}
