package com.prateek.galleria

import com.prateek.galleria.ui.viewer.canBeKeptReady
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeptReadyTest {

    private fun video(width: Int, height: Int) =
        media(1, "v.mp4", mime = "video/mp4").copy(width = width, height = height)

    @Test
    fun `videos up to 1080p either way round are kept ready, bigger or unknown ones aren't`() {
        assertTrue(video(1920, 1080).canBeKeptReady())
        assertTrue(video(1080, 1920).canBeKeptReady())
        assertTrue(video(1280, 720).canBeKeptReady())
        assertFalse(video(3840, 2160).canBeKeptReady())
        assertFalse(video(2560, 1440).canBeKeptReady())
        assertFalse(video(0, 0).canBeKeptReady())
    }
}
