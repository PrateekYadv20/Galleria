package com.prateek.galleria

import com.prateek.galleria.ui.collection.glide
import com.prateek.galleria.ui.collection.smoothStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleJoinTest {
    @Test
    fun glideRunsFromHeaderToBarWithoutGoingBack() {
        assertEquals(0f, glide(0f), 1e-6f)
        assertEquals(1f, glide(1f), 1e-6f)
        var last = 0f
        for (i in 1..100) {
            val now = glide(i / 100f)
            assertTrue(now >= last)
            last = now
        }
    }

    @Test
    fun glideStartsAtScrollSpeedAndSettles() {
        // Slope 1 at the start (keeps pace with the content), 0 at the bar.
        assertEquals(1f, (glide(0.001f) - glide(0f)) / 0.001f, 0.01f)
        assertEquals(0f, (glide(1f) - glide(0.999f)) / 0.001f, 0.01f)
    }

    @Test
    fun smoothStepClampsOutsideItsRange() {
        assertEquals(0f, smoothStep(0.8f, 1f, 0.5f), 0f)
        assertEquals(1f, smoothStep(0.8f, 1f, 1f), 0f)
        assertEquals(0.5f, smoothStep(0.8f, 1f, 0.9f), 1e-5f)
    }
}
