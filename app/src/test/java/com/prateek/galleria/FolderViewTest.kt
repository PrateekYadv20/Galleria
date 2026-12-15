package com.prateek.galleria

import com.prateek.galleria.data.settings.GallerySettings
import com.prateek.galleria.data.settings.Grouping
import com.prateek.galleria.data.settings.MediaView
import com.prateek.galleria.data.settings.SortBy
import com.prateek.galleria.data.settings.SortOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class FolderViewTest {
    private val app = GallerySettings(sort = SortOrder(SortBy.DATE_TAKEN, descending = true), grouping = Grouping.DAY)

    @Test
    fun withoutItsOwnAnAlbumFollowsAndChangesTheAlbumsOrderOnly() {
        val changed = app.changeView(7L) { it.copy(grouping = Grouping.MONTH) }
        assertEquals(Grouping.MONTH, changed.albumsView.grouping)
        assertEquals(changed.albumsView, changed.viewOf(7L))
        assertEquals(changed.albumsView, changed.viewOf(8L))
        // The Galleria page keeps its own.
        assertEquals(app.view, changed.view)
    }

    @Test
    fun thisFolderOnlyKeepsChangesToThatFolder() {
        val own = app.withOwnView(7L, own = true)
        assertEquals(app.view, own.viewOf(7L))
        val changed = own.changeView(7L) { it.copy(sort = SortOrder(SortBy.NAME, descending = false)) }
        assertEquals(MediaView(SortOrder(SortBy.NAME, false), Grouping.DAY), changed.viewOf(7L))
        // The app's order and other folders are untouched.
        assertEquals(app.view, changed.view)
        assertEquals(app.view, changed.viewOf(8L))
    }

    @Test
    fun untickingGoesBackToTheAppsOrder() {
        val own = app.withOwnView(7L, own = true).changeView(7L) { it.copy(grouping = Grouping.YEAR) }
        val back = own.withOwnView(7L, own = false)
        assertFalse(7L in back.folderViews)
        assertEquals(app.view, back.viewOf(7L))
    }

    @Test
    fun thisAlbumOnlyKeepsTheOrderToThatAlbum() {
        val chosen = MediaView(SortOrder(SortBy.NAME, descending = false), Grouping.MONTH)
        val applied = app.applyView(7L, chosen, albumOnly = true)
        assertEquals(chosen, applied.viewOf(7L))
        assertEquals(app.view, applied.view)
        assertEquals(app.view, applied.viewOf(8L))
    }

    @Test
    fun withoutThisAlbumOnlyEveryAlbumFollowsAgain() {
        val own = app.applyView(7L, MediaView(SortOrder(SortBy.NAME, descending = true), Grouping.YEAR), albumOnly = true)
            .applyView(GallerySettings.FAVORITES_KEY, MediaView(SortOrder(SortBy.SIZE, descending = true), Grouping.NONE), albumOnly = true)
        val chosen = MediaView(SortOrder(SortBy.DATE_TAKEN, descending = false), Grouping.MONTH)
        val applied = own.applyView(9L, chosen, albumOnly = false)
        assertEquals(chosen, applied.albumsView)
        // The Galleria and Videos pages keep theirs.
        assertEquals(app.view, applied.view)
        assertEquals(app.videosView, applied.videosView)
        assertEquals(chosen, applied.viewOf(7L))
        assertEquals(chosen, applied.viewOf(GallerySettings.FAVORITES_KEY))
        assertEquals(emptyMap<Long, MediaView>(), applied.folderViews)
    }

    @Test
    fun theGalleriaPageLeavesAlbumsWithTheirOwnOrder() {
        val ownView = MediaView(SortOrder(SortBy.NAME, descending = true), Grouping.YEAR)
        val own = app.applyView(7L, ownView, albumOnly = true)
        val chosen = MediaView(SortOrder(SortBy.DATE_TAKEN, descending = false), Grouping.MONTH)
        val applied = own.applyView(null, chosen, albumOnly = false)
        assertEquals(chosen, applied.view)
        assertEquals(ownView, applied.viewOf(7L))
        // Other albums and the Videos page keep theirs.
        assertEquals(app.albumsView, applied.viewOf(8L))
        assertEquals(app.videosView, applied.videosView)
    }

    @Test
    fun theVideosPageKeepsItsOwnOrder() {
        val chosen = MediaView(SortOrder(SortBy.SIZE, descending = true), Grouping.NONE)
        val applied = app.applyVideosView(chosen)
        assertEquals(chosen, applied.videosView)
        assertEquals(app.view, applied.view)
        assertEquals(app.albumsView, applied.albumsView)
    }
}
