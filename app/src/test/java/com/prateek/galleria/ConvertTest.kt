package com.prateek.galleria

import com.prateek.galleria.util.ConvertFormat
import com.prateek.galleria.util.GifEncoder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConvertTest {
    @Test
    fun aFormatEveryItemAlreadyIsIsNotOffered() {
        assertEquals(listOf(ConvertFormat.JPG, ConvertFormat.GIF), ConvertFormat.choicesFor(listOf("image/png", "image/png")))
        assertEquals(listOf(ConvertFormat.PNG, ConvertFormat.GIF), ConvertFormat.choicesFor(listOf("image/jpeg")))
        assertEquals(listOf(ConvertFormat.PNG, ConvertFormat.JPG), ConvertFormat.choicesFor(listOf("image/gif")))
    }

    @Test
    fun mixedOrOtherKindsKeepEveryFormat() {
        assertEquals(ConvertFormat.entries, ConvertFormat.choicesFor(listOf("image/png", "image/jpeg")))
        assertEquals(ConvertFormat.entries, ConvertFormat.choicesFor(listOf("image/webp")))
        assertEquals(ConvertFormat.entries, ConvertFormat.choicesFor(listOf("image/heic", "image/gif")))
    }

    private fun roundTrip(pixels: IntArray, w: Int, h: Int): java.awt.image.BufferedImage {
        val out = ByteArrayOutputStream()
        GifEncoder.encode(pixels, w, h, out)
        return checkNotNull(ImageIO.read(ByteArrayInputStream(out.toByteArray())))
    }

    @Test
    fun fewColoursComeBackExactly() {
        val colours = intArrayOf(0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFF0000FF.toInt(), 0xFFFFFFFF.toInt(), 0xFF000000.toInt())
        val w = 37
        val h = 23
        val pixels = IntArray(w * h) { colours[(it * 7 + it / w) % colours.size] }
        val image = roundTrip(pixels, w, h)
        assertEquals(w, image.width)
        assertEquals(h, image.height)
        for (i in pixels.indices) assertEquals("pixel $i", pixels[i], image.getRGB(i % w, i / w))
    }

    @Test
    fun aBigPhotoLikePictureSurvives() {
        // Smooth gradients with noise: thousands of colours, and enough data to fill the code table many times.
        val w = 300
        val h = 200
        var seed = 12345
        val pixels = IntArray(w * h) {
            seed = seed * 1103515245 + 12345
            val n = (seed ushr 16) and 15
            val x = it % w
            val y = it / w
            val r = (x * 255 / w + n).coerceAtMost(255)
            val g = (y * 255 / h + n).coerceAtMost(255)
            val b = ((x + y) * 255 / (w + h))
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        val image = roundTrip(pixels, w, h)
        var error = 0L
        for (i in pixels.indices) {
            val got = image.getRGB(i % w, i / w)
            error += abs((got shr 16 and 0xFF) - (pixels[i] shr 16 and 0xFF))
            error += abs((got shr 8 and 0xFF) - (pixels[i] shr 8 and 0xFF))
            error += abs((got and 0xFF) - (pixels[i] and 0xFF))
        }
        // Dithered to 256 colours: close on average, never the wrong picture.
        assertTrue("average error ${error / (pixels.size * 3.0)}", error / (pixels.size * 3.0) < 12.0)
    }

    @Test
    fun seeThroughPixelsStaySeeThrough() {
        val w = 16
        val h = 16
        val pixels = IntArray(w * h) { if (it % 3 == 0) 0x00000000 else 0xFF3366CC.toInt() }
        val image = roundTrip(pixels, w, h)
        for (i in pixels.indices) {
            val got = image.getRGB(i % w, i / w)
            if (i % 3 == 0) assertEquals(0, got ushr 24) else assertEquals(0xFF3366CC.toInt(), got)
        }
    }
}
