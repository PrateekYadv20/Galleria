package com.prateek.galleria

import com.prateek.galleria.data.model.MediaSource
import com.prateek.galleria.data.settings.GallerySettings
import com.prateek.galleria.data.settings.columnsKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColumnCountTest {
    private val app = GallerySettings(photoColumns = 4, albumColumns = 2, collectionColumns = 4)
    private val beach = MediaSource.Album(7L).columnsKey
    private val camera = MediaSource.Album(8L).columnsKey

    @Test
    fun anAlbumsCountStaysWithThatAlbum() {
        val changed = app.withColumns(beach, 3, applyToAll = false)
        assertEquals(3, changed.columnsOf(beach))
        // Other albums, Favorites, the Galleria page and the Albums page keep theirs.
        assertEquals(4, changed.columnsOf(camera))
        assertEquals(4, changed.columnsOf(MediaSource.Favorites.columnsKey))
        assertEquals(4, changed.photoColumns)
        assertEquals(2, changed.albumColumns)
    }

    @Test
    fun applyToAllSetsEveryAlbum() {
        val own = app.withColumns(beach, 3, applyToAll = false)
            .withColumns(MediaSource.Favorites.columnsKey, 2, applyToAll = false)
        val all = own.withColumns(camera, 6, applyToAll = true)
        assertTrue(all.ownColumns.isEmpty())
        assertEquals(6, all.columnsOf(beach))
        assertEquals(6, all.columnsOf(camera))
        assertEquals(6, all.columnsOf(MediaSource.Favorites.columnsKey))
        // Still only albums: the Galleria page is its own.
        assertEquals(4, all.photoColumns)
    }

    @Test
    fun onlyAlbumsAndFavoritesHaveTheirOwnCount() {
        assertNull(MediaSource.All.columnsKey)
        assertEquals(app.collectionColumns, app.columnsOf(null))
    }
}
