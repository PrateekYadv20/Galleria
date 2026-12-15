package com.prateek.galleria

import com.prateek.galleria.data.MediaLists.Companion.withoutFolders
import com.prateek.galleria.data.model.Album
import com.prateek.galleria.data.settings.AlbumCountStyle
import com.prateek.galleria.data.settings.AlbumSort
import com.prateek.galleria.ui.components.AlbumTileStyle
import com.prateek.galleria.ui.components.albumLabelLines
import com.prateek.galleria.ui.home.SpecialAlbum
import com.prateek.galleria.ui.home.recycleBinPosition
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsOrderFeaturesTest {

    @Test
    fun `album tile text follows Album Thumbnail Style`() {
        assertEquals("Camera" to "18 items", albumLabelLines("Camera", 18, AlbumTileStyle(AlbumCountStyle.SEPARATE_LINE)))
        assertEquals("Camera (18)" to null, albumLabelLines("Camera", 18, AlbumTileStyle(AlbumCountStyle.BRACKETS)))
        assertEquals("Camera" to null, albumLabelLines("Camera", 18, AlbumTileStyle(AlbumCountStyle.HIDDEN)))
        assertEquals("Camera" to "1 item", albumLabelLines("Camera", 1, AlbumTileStyle(AlbumCountStyle.SEPARATE_LINE)))
    }

    @Test
    fun `without the album name only the count is left`() {
        val noName = AlbumTileStyle(AlbumCountStyle.BRACKETS, showName = false)
        assertEquals(null to "18 items", albumLabelLines("Camera", 18, noName))
        assertEquals(null to null, albumLabelLines("Camera", 18, noName.copy(count = AlbumCountStyle.HIDDEN)))
    }

    @Test
    fun `excluded folders take their media with them`() {
        val items = listOf(
            media(1, "a.jpg", bucket = "Camera"),
            media(2, "b.jpg", bucket = "WhatsApp"),
            media(3, "c.jpg", bucket = "Camera"),
        )
        val whatsApp = "WhatsApp".hashCode().toLong()
        assertEquals(listOf(1L, 3L), items.withoutFolders(setOf(whatsApp)).map { it.id })
        assertEquals(items, items.withoutFolders(emptySet()))
    }

    @Test
    fun `recycle bin is placed by the albums sort when not pinned last`() {
        fun album(name: String, count: Int, latest: Long) =
            Album(name.hashCode().toLong(), name, "DCIM/$name/", media(latest, "$name.jpg"), count, latest)
        val byName = listOf(album("Camera", 10, 0), album("Screenshots", 4, 0))
        val bin = SpecialAlbum(cover = media(9, "x.jpg", daysAgo = 1), count = 5)
        // "Recycle bin" sorts between "Camera" and "Screenshots".
        assertEquals(1, recycleBinPosition(byName, bin, AlbumSort.NAME))
        // 5 items: after the 10-item album, before the 4-item one.
        assertEquals(1, recycleBinPosition(byName, bin, AlbumSort.COUNT))
        // Nothing smaller: last.
        assertEquals(2, recycleBinPosition(byName, bin.copy(count = 1), AlbumSort.COUNT))
        val now = bin.cover!!.dateModified
        val byLatest = listOf(album("New", 3, now + 1), album("Old", 3, now - 1))
        assertEquals(1, recycleBinPosition(byLatest, bin, AlbumSort.LATEST))
    }
}
