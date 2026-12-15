package com.prateek.galleria

import com.prateek.galleria.util.gifFrameDelays
import com.prateek.galleria.util.gifFrameTimes
import org.junit.Assert.assertEquals
import org.junit.Test

class GifFramesTest {
    /** A tiny GIF: 1×1, a 2-colour table, then a frame per delay (hundredths of a second). */
    private fun gif(vararg delays: Int, loopBlock: Boolean = true): ByteArray {
        val out = ArrayList<Int>()
        out += "GIF89a".map { it.code }
        out += listOf(1, 0, 1, 0, 0x80, 0, 0) // 1×1, global table of 2 colours
        out += listOf(0, 0, 0, 255, 255, 255)
        if (loopBlock) {
            out += listOf(0x21, 0xFF, 11) + "NETSCAPE2.0".map { it.code } + listOf(3, 1, 0, 0, 0)
        }
        for (d in delays) {
            out += listOf(0x21, 0xF9, 4, 0, d and 0xFF, d shr 8, 0, 0)
            out += listOf(0x2C, 0, 0, 0, 0, 1, 0, 1, 0, 0)
            out += listOf(2, 2, 0x44, 0x01, 0) // code size, one data block, end
        }
        out += 0x3B
        return ByteArray(out.size) { out[it].toByte() }
    }

    @Test
    fun readsEachFramesDelay() {
        assertEquals(listOf(100, 50, 3000), gifFrameDelays(gif(10, 5, 300)))
        assertEquals(listOf(40), gifFrameDelays(gif(4, loopBlock = false)))
    }

    @Test
    fun notAGifOrCutShort() {
        assertEquals(emptyList<Int>(), gifFrameDelays(ByteArray(40)))
        assertEquals(emptyList<Int>(), gifFrameDelays("GIF89a".toByteArray()))
        val whole = gif(10, 20)
        // Cut in the middle of the second frame: the first still counts, and nothing crashes.
        assertEquals(listOf(100), gifFrameDelays(whole.copyOf(whole.size - 6)))
    }

    @Test
    fun frameTimes() {
        assertEquals(listOf(0, 100, 150), gifFrameTimes(listOf(100, 50, 3000), 3150))
        // The player runs it differently: spread evenly.
        assertEquals(listOf(0, 100, 200), gifFrameTimes(listOf(0, 0, 0), 300))
        assertEquals(listOf(0), gifFrameTimes(listOf(100), 100))
        assertEquals(listOf(0), gifFrameTimes(listOf(100, 100), 0))
        assertEquals(listOf(0), gifFrameTimes(emptyList(), 500))
    }
}
