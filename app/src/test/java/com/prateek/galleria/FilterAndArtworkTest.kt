package com.prateek.galleria

import com.prateek.galleria.data.MediaLists
import com.prateek.galleria.data.model.MediaKind
import com.prateek.galleria.data.model.ofKinds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class FilterAndArtworkTest {
    private val photo = media(1, "a.jpg")
    private val raw = media(2, "b.dng", mime = "image/x-adobe-dng")
    private val gif = media(3, "c.gif", mime = "image/gif")
    private val video = media(4, "d.mp4", mime = "video/mp4")
    private val all = listOf(photo, raw, gif, video)

    @Test
    fun everyKindShownKeepsTheList() {
        assertSame(all, all.ofKinds(MediaKind.ALL))
    }

    @Test
    fun filterKeepsOnlyTickedKinds() {
        assertEquals(listOf(gif), all.ofKinds(setOf(MediaKind.GIFS)))
        assertEquals(listOf(video), all.ofKinds(setOf(MediaKind.VIDEOS)))
        // RAW counts as an image; a GIF does not.
        assertEquals(listOf(photo, raw), all.ofKinds(setOf(MediaKind.IMAGES)))
        assertEquals(listOf(photo, raw, video), all.ofKinds(setOf(MediaKind.IMAGES, MediaKind.VIDEOS)))
    }

    @Test
    fun chosenArtworkWinsWhileItIsInTheAlbum() {
        assertEquals(gif, MediaLists.coverOf(all, chosenId = 3) { all.first() })
    }

    @Test
    fun defaultArtworkIsTheTopItem() {
        assertEquals(photo, MediaLists.coverOf(all, chosenId = null) { all.first() })
        // The chosen item was deleted (or filtered out): back to the default.
        assertEquals(photo, MediaLists.coverOf(all, chosenId = 99) { all.first() })
    }
}
