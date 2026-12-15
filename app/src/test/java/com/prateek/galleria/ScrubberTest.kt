package com.prateek.galleria

import com.prateek.galleria.ui.viewer.Scrubber
import com.prateek.galleria.ui.viewer.SeekMode
import com.prateek.galleria.util.formatPreciseTime
import org.junit.Assert.assertEquals
import org.junit.Test

class ScrubberTest {
    // A one-minute video on a 1000 px bar: 60 ms per px normally, 1 s per 50 px precisely,
    // one frame (25 fps, 40 ms) per 20 px frame by frame.
    private fun scrubber(start: Float = 0.5f) = Scrubber(
        durationMs = 60_000,
        widthPx = 1000f,
        secondPx = 50f,
        framePx = 20f,
        frameRate = 25f,
        startFraction = start,
    )

    @Test
    fun `precise seeking moves a second per step and frame by frame lands on whole frames`() {
        val s = scrubber()
        s.move(550f, 50f, SeekMode.PRECISE)
        assertEquals(31_000.0, s.targetMs, 0.01)
        // Three frames on: the 3rd frame after 31 s; the seek goes just before it.
        s.move(610f, 60f, SeekMode.FRAMES)
        assertEquals(31_120L, s.shownMs)
        assertEquals(31_100.0, s.targetMs, 0.01)
    }

    @Test
    fun `back to normal the thumb carries on from where it is and still reaches both ends`() {
        val s = scrubber()
        s.move(600f, 100f, SeekMode.PRECISE) // 32 s, finger at 60 %
        s.move(600f, 0f, SeekMode.NORMAL)
        assertEquals(32_000.0, s.targetMs, 0.01)
        s.move(1000f, 400f, SeekMode.NORMAL)
        assertEquals(1f, s.fraction)
        s.move(0f, -1000f, SeekMode.NORMAL)
        assertEquals(0f, s.fraction)
    }

    @Test
    fun `precise times show hundredths`() {
        assertEquals("1:05.25", formatPreciseTime(65_250))
        assertEquals("1:02:03.40", formatPreciseTime(3_723_400))
    }
}
