package com.prateek.galleria

import com.prateek.galleria.ui.viewer.maxZoomFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MaxZoomTest {

    @Test
    fun `small media still zooms to 6x`() {
        assertEquals(6f, maxZoomFor(640, 480, 1080, 2400), 0.001f)
    }

    @Test
    fun `big photos zoom to twice their real pixels`() {
        // A 4000 px photo on a 1080 px wide phone: 1:1 is about 3.7x, so it goes past 7x.
        val max = maxZoomFor(4000, 3000, 1080, 2400)
        assertEquals(4000f / 1080f * 2f, max, 0.01f)
        assertTrue(max > 7f)
    }
}
