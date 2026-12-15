package com.prateek.galleria.util

/**
 * How long each frame of a GIF shows, in milliseconds, read from the file's own blocks (one
 * entry per frame, in order). Empty when [bytes] isn't a GIF or breaks off before any frame.
 */
fun gifFrameDelays(bytes: ByteArray): List<Int> {
    fun u(i: Int) = bytes[i].toInt() and 0xFF
    if (bytes.size < 13 || bytes[0] != 'G'.code.toByte() || bytes[1] != 'I'.code.toByte() || bytes[2] != 'F'.code.toByte()) return emptyList()
    val delays = ArrayList<Int>()
    var at = 13
    // The colour table after the header, if it has one.
    if (u(10) and 0x80 != 0) at += 3 shl ((u(10) and 0x07) + 1)
    var delay = 0
    // Data comes in blocks, each led by its length; a zero ends them.
    fun skipBlocks() {
        while (at < bytes.size) {
            val length = u(at)
            at += 1 + length
            if (length == 0) return
        }
    }
    while (at < bytes.size) {
        when (u(at++)) {
            0x21 -> {
                if (at >= bytes.size) return delays
                val label = u(at++)
                // Graphic control: this next frame's delay, in hundredths of a second.
                if (label == 0xF9 && at + 3 < bytes.size && u(at) >= 4) delay = (u(at + 2) or (u(at + 3) shl 8)) * 10
                skipBlocks()
            }
            0x2C -> {
                if (at + 9 > bytes.size) return delays
                val flags = u(at + 8)
                at += 9
                if (flags and 0x80 != 0) at += 3 shl ((flags and 0x07) + 1)
                at += 1 // the code size
                if (at > bytes.size) return delays
                skipBlocks()
                delays += delay
                delay = 0
            }
            else -> return delays // the end (0x3B), or not a GIF any more
        }
    }
    return delays
}

/**
 * When to look at a GIF to catch each of its frames once: the moment each one starts, given
 * its [delays] and how long the player says the whole thing runs ([durationMs]). When the two
 * don't agree (players stretch very short frames), the frames are spread evenly over the run;
 * a GIF that doesn't run at all has just its first frame.
 */
fun gifFrameTimes(delays: List<Int>, durationMs: Int): List<Int> {
    if (delays.isEmpty()) return listOf(0)
    if (delays.size == 1 || durationMs <= 0) return listOf(0)
    if (delays.sum() == durationMs) return delays.runningFold(0, Int::plus).dropLast(1)
    return delays.indices.map { (it.toLong() * durationMs / delays.size).toInt() }
}
