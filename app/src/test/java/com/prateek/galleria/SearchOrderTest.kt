package com.prateek.galleria

import com.prateek.galleria.data.settings.GallerySettings
import com.prateek.galleria.data.settings.Grouping
import com.prateek.galleria.data.settings.MediaView
import com.prateek.galleria.data.settings.SortBy
import com.prateek.galleria.data.settings.SortOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchOrderTest {
    @Test
    fun searchKeepsAnySortButOnlyFolderGrouping() {
        val byName = SortOrder(SortBy.NAME, descending = false)
        val folder = GallerySettings().applySearchView(MediaView(byName, Grouping.FOLDER)).searchView
        assertEquals(byName, folder.sort)
        assertEquals(Grouping.FOLDER, folder.grouping)
        // Day, month, year, type and extension don't apply to search results.
        assertEquals(Grouping.NONE, GallerySettings().applySearchView(MediaView(byName, Grouping.DAY)).searchView.grouping)
    }

    @Test
    fun searchOrderIsItsOwn() {
        val changed = GallerySettings().applySearchView(MediaView(SortOrder(SortBy.SIZE), Grouping.FOLDER))
        assertEquals(GallerySettings().sort, changed.sort)
        assertEquals(GallerySettings().view, changed.view)
    }
}
