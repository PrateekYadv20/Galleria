package com.prateek.galleria

import com.prateek.galleria.data.MediaRepository.Companion.filterFor
import com.prateek.galleria.data.model.MediaSource
import com.prateek.galleria.data.settings.GallerySettings
import com.prateek.galleria.data.settings.Grouping
import com.prateek.galleria.data.settings.MediaView
import com.prateek.galleria.data.settings.SortBy
import com.prateek.galleria.data.settings.SortOrder
import com.prateek.galleria.data.viewFor
import com.prateek.galleria.ui.home.videoFoldersOf
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoFoldersTest {

    private val library = listOf(
        media(1, "a.mp4", bucket = "Movies", mime = "video/mp4", daysAgo = 3),
        media(2, "b.jpg", bucket = "Movies", daysAgo = 0),
        media(3, "c.mp4", bucket = "Camera", mime = "video/mp4", daysAgo = 1),
        media(4, "d.mp4", bucket = "Movies", mime = "video/mp4", daysAgo = 2),
        media(5, "e.mp4", bucket = "clips 10", mime = "video/mp4", daysAgo = 5),
        media(6, "f.mp4", bucket = "Clips 2", mime = "video/mp4", daysAgo = 6),
    )

    @Test
    fun `folders list only videos, by name, with counts and newest date`() {
        val folders = videoFoldersOf(library.filterFor(MediaSource.Videos), SortOrder(SortBy.NAME, descending = false))
        assertEquals(listOf("Camera", "Clips 2", "clips 10", "Movies"), folders.map { it.name })
        val movies = folders.single { it.name == "Movies" }
        assertEquals(2, movies.count)
        assertEquals(library.single { it.id == 4L }.dateModified, movies.latest)
    }

    @Test
    fun `a folder's page holds just its videos and survives navigation encoding`() {
        val source = MediaSource.FolderVideos("Movies".hashCode().toLong())
        assertEquals(source, MediaSource.decode(source.encode()))
        assertEquals(listOf(1L, 4L), library.filterFor(source).map { it.id })
    }

    @Test
    fun `folders follow the Folders tab's date order, newest folder first`() {
        val folders = videoFoldersOf(library.filterFor(MediaSource.Videos), SortOrder(SortBy.DATE_TAKEN, descending = true))
        assertEquals(listOf("Camera", "Movies", "clips 10", "Clips 2"), folders.map { it.name })
    }

    @Test
    fun `All and Folders keep their own media order`() {
        val folder = MediaSource.FolderVideos(1L)
        val start = GallerySettings()
        val byMonth = MediaView(SortOrder(SortBy.SIZE), Grouping.MONTH)
        val foldersChanged = start.applyVideoFoldersView(byMonth)
        assertEquals(byMonth, foldersChanged.viewFor(folder))
        assertEquals(start.videosView, foldersChanged.viewFor(MediaSource.Videos))
        val allChanged = start.applyVideosView(byMonth)
        assertEquals(byMonth, allChanged.viewFor(MediaSource.Videos))
        assertEquals(start.videoFoldersView, allChanged.viewFor(folder))
    }
}
