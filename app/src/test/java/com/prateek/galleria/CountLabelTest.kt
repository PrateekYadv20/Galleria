package com.prateek.galleria

import com.prateek.galleria.util.mediaCountLabel
import org.junit.Assert.assertEquals
import org.junit.Test

class CountLabelTest {

    @Test
    fun `album counts name each kind, capitalised, GIFs on their own`() {
        assertEquals("53 GIFs", mediaCountLabel(photos = 0, gifs = 53, videos = 0))
        assertEquals("12 Photos · 1 GIF · 2 Videos", mediaCountLabel(photos = 12, gifs = 1, videos = 2))
        assertEquals("1 Photo · 1 Video", mediaCountLabel(photos = 1, gifs = 0, videos = 1))
        assertEquals("", mediaCountLabel(photos = 0, gifs = 0, videos = 0))
    }
}
