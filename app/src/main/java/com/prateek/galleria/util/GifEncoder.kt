package com.prateek.galleria.util

import java.io.OutputStream

/**
 * Writes one picture as a still GIF. A GIF holds 256 colours at most, so the picture's colours
 * are reduced to the 256 that suit it best (median cut) and the rest are dithered; see-through
 * pixels stay see-through.
 */
object GifEncoder {
    /** [pixels] are ARGB, row by row, [width] × [height]. */
    fun encode(pixels: IntArray, width: Int, height: Int, out: OutputStream) {
        require(width in 1..0xFFFF && height in 1..0xFFFF && pixels.size >= width * height)
        val count = width * height
        var transparent = false
        for (i in 0 until count) if (pixels[i] ushr 24 < 128) { transparent = true; break }
        val first = if (transparent) 1 else 0
        val palette = buildPalette(pixels, count, 256 - first)
        val indexed = dither(pixels, width, height, palette, first)

        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        out.short(width)
        out.short(height)
        out.write(0xF7) // a table of 256 colours
        out.write(0)
        out.write(0)
        val table = ByteArray(768)
        palette.forEachIndexed { i, c ->
            table[(i + first) * 3] = (c shr 16).toByte()
            table[(i + first) * 3 + 1] = (c shr 8).toByte()
            table[(i + first) * 3 + 2] = c.toByte()
        }
        out.write(table)
        if (transparent) out.write(byteArrayOf(0x21, 0xF9.toByte(), 4, 1, 0, 0, 0, 0))
        out.write(0x2C)
        out.short(0)
        out.short(0)
        out.short(width)
        out.short(height)
        out.write(0)
        lzw(indexed, out)
        out.write(0x3B)
    }

    private fun OutputStream.short(v: Int) {
        write(v and 0xFF)
        write(v shr 8 and 0xFF)
    }

    private fun bin(c: Int): Int = (c shr 9 and 0x7C00) or (c shr 6 and 0x3E0) or (c shr 3 and 0x1F)

    /** Up to [max] colours (RGB) for the opaque pixels: median cut over a 5-bit-per-channel histogram. */
    private fun buildPalette(pixels: IntArray, count: Int, max: Int): IntArray {
        val population = IntArray(32768)
        val reds = LongArray(32768)
        val greens = LongArray(32768)
        val blues = LongArray(32768)
        for (i in 0 until count) {
            val c = pixels[i]
            if (c ushr 24 < 128) continue
            val b = bin(c)
            population[b]++
            reds[b] += (c shr 16 and 0xFF).toLong()
            greens[b] += (c shr 8 and 0xFF).toLong()
            blues[b] += (c and 0xFF).toLong()
        }
        val bins = (0 until 32768).filter { population[it] > 0 }.toIntArray()
        if (bins.isEmpty()) return intArrayOf(0)
        // Boxes are ranges of [bins]: lo, hi (inclusive), population.
        val boxes = ArrayList<IntArray>()
        boxes += intArrayOf(0, bins.lastIndex, bins.sumOf { population[it] })
        val shifts = intArrayOf(10, 5, 0)
        while (boxes.size < max) {
            val box = boxes.filter { it[1] > it[0] }.maxByOrNull { it[2] } ?: break
            // The channel this box is longest along.
            var axis = 0
            var longest = -1
            for (a in 0..2) {
                var lo = 31
                var hi = 0
                for (i in box[0]..box[1]) {
                    val v = bins[i] shr shifts[a] and 0x1F
                    if (v < lo) lo = v
                    if (v > hi) hi = v
                }
                if (hi - lo > longest) {
                    longest = hi - lo
                    axis = a
                }
            }
            val shift = shifts[axis]
            val sorted = (box[0]..box[1]).map { bins[it] }.sortedBy { it shr shift and 0x1F }
            sorted.forEachIndexed { i, b -> bins[box[0] + i] = b }
            // Split where half the box's pixels are on either side (each side keeps a bin).
            var running = 0
            var cut = box[0]
            while (cut < box[1] - 1 && (running + population[bins[cut]]) * 2 < box[2]) running += population[bins[cut++]]
            running += population[bins[cut]]
            boxes -= box
            boxes += intArrayOf(box[0], cut, running)
            boxes += intArrayOf(cut + 1, box[1], box[2] - running)
        }
        return IntArray(boxes.size) { n ->
            val box = boxes[n]
            var r = 0L
            var g = 0L
            var b = 0L
            for (i in box[0]..box[1]) {
                r += reds[bins[i]]
                g += greens[bins[i]]
                b += blues[bins[i]]
            }
            val total = box[2].coerceAtLeast(1)
            ((r / total).toInt() shl 16) or ((g / total).toInt() shl 8) or (b / total).toInt()
        }
    }

    /** Each pixel's place in the colour table ([first] onwards; 0 see-through when [first] is 1), Floyd–Steinberg dithered. */
    private fun dither(pixels: IntArray, width: Int, height: Int, palette: IntArray, first: Int): ByteArray {
        val out = ByteArray(width * height)
        val nearest = IntArray(32768) { -1 }
        // The error carried into this row and the next: three channels per pixel, a pixel spare either side.
        var here = IntArray((width + 2) * 3)
        var below = IntArray((width + 2) * 3)
        for (y in 0 until height) {
            below.fill(0)
            for (x in 0 until width) {
                val c = pixels[y * width + x]
                if (c ushr 24 < 128) continue // stays 0: see-through
                val e = (x + 1) * 3
                val r = ((c shr 16 and 0xFF) + here[e] / 16).coerceIn(0, 255)
                val g = ((c shr 8 and 0xFF) + here[e + 1] / 16).coerceIn(0, 255)
                val b = ((c and 0xFF) + here[e + 2] / 16).coerceIn(0, 255)
                val key = (r shr 3 shl 10) or (g shr 3 shl 5) or (b shr 3)
                var index = nearest[key]
                if (index < 0) {
                    var best = Int.MAX_VALUE
                    for (i in palette.indices) {
                        val p = palette[i]
                        val dr = (p shr 16 and 0xFF) - r
                        val dg = (p shr 8 and 0xFF) - g
                        val db = (p and 0xFF) - b
                        val d = dr * dr * 3 + dg * dg * 4 + db * db * 2
                        if (d < best) {
                            best = d
                            index = i
                        }
                    }
                    nearest[key] = index
                }
                out[y * width + x] = (index + first).toByte()
                val p = palette[index]
                val er = r - (p shr 16 and 0xFF)
                val eg = g - (p shr 8 and 0xFF)
                val eb = b - (p and 0xFF)
                here[e + 3] += er * 7; here[e + 4] += eg * 7; here[e + 5] += eb * 7
                below[e - 3] += er * 3; below[e - 2] += eg * 3; below[e - 1] += eb * 3
                below[e] += er * 5; below[e + 1] += eg * 5; below[e + 2] += eb * 5
                below[e + 3] += er; below[e + 4] += eg; below[e + 5] += eb
            }
            val swap = here
            here = below
            below = swap
        }
        return out
    }

    /** GIF's LZW, 8-bit: the code size byte, the data in blocks of up to 255 bytes, the end block. */
    private fun lzw(indexed: ByteArray, out: OutputStream) {
        out.write(8)
        val block = ByteArray(255)
        var blockSize = 0
        var bits = 0
        var bitCount = 0
        fun byte(b: Int) {
            block[blockSize++] = b.toByte()
            if (blockSize == 255) {
                out.write(255)
                out.write(block, 0, 255)
                blockSize = 0
            }
        }
        val clear = 256
        val end = 257
        var codeSize = 9
        var next = 258
        fun emit(code: Int) {
            bits = bits or (code shl bitCount)
            bitCount += codeSize
            while (bitCount >= 8) {
                byte(bits and 0xFF)
                bits = bits ushr 8
                bitCount -= 8
            }
        }
        // Strings seen so far: (the code before, the next byte) → their code.
        val keys = IntArray(TABLE_SIZE) { -1 }
        val codes = IntArray(TABLE_SIZE)
        emit(clear)
        if (indexed.isNotEmpty()) {
            var prefix = indexed[0].toInt() and 0xFF
            for (i in 1 until indexed.size) {
                val k = indexed[i].toInt() and 0xFF
                val key = (prefix shl 8) or k
                var slot = (key * -0x61c88647) ushr (32 - TABLE_BITS)
                while (keys[slot] != -1 && keys[slot] != key) slot = (slot + 1) and (TABLE_SIZE - 1)
                if (keys[slot] == key) {
                    prefix = codes[slot]
                    continue
                }
                emit(prefix)
                if (next < 4096) {
                    // The reader grows its codes a step behind: wider once this one doesn't fit.
                    if (next > (1 shl codeSize) - 1 && codeSize < 12) codeSize++
                    keys[slot] = key
                    codes[slot] = next++
                } else {
                    emit(clear)
                    keys.fill(-1)
                    next = 258
                    codeSize = 9
                }
                prefix = k
            }
            emit(prefix)
            if (next > (1 shl codeSize) - 1 && codeSize < 12) codeSize++
        }
        emit(end)
        if (bitCount > 0) byte(bits and 0xFF)
        if (blockSize > 0) {
            out.write(blockSize)
            out.write(block, 0, blockSize)
        }
        out.write(0)
    }

    private const val TABLE_BITS = 14
    private const val TABLE_SIZE = 1 shl TABLE_BITS
}
