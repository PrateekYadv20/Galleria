package com.prateek.galleria.ui.viewer

import android.graphics.Bitmap
import android.view.TextureView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * "Ambient Glow" (Settings → Videos), like YouTube's ambient mode: the colours of the frame on
 * screen spill softly into the space around the video, following the picture as it plays.
 *
 * Every so often the page copies its video surface into a tiny picture (about 32 pixels wide),
 * pads it with transparency, blurs it there (cheap at that size, and works on every Android
 * version), and draws it stretched behind the video, a little larger than the picture, so only
 * the soft edges show. Each new sample crossfades over the last one.
 */
@Stable
internal class AmbientGlowState {
    var current by mutableStateOf<ImageBitmap?>(null)
        private set
    var previous by mutableStateOf<ImageBitmap?>(null)
        private set
    val fade = Animatable(1f)

    private var sampleBuffer: Bitmap? = null

    /** Takes the frame now on [view], blurs it and crossfades it in. Must start on the main thread. */
    suspend fun sample(view: TextureView, aspect: Float) {
        if (!view.isAvailable || aspect <= 0f) return
        val width = SAMPLE_WIDTH
        val height = (SAMPLE_WIDTH / aspect).roundToInt().coerceIn(6, SAMPLE_WIDTH * 3)
        val buffer = sampleBuffer?.takeIf { it.width == width && it.height == height }
            ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { sampleBuffer = it }
        val frame = runCatching { view.getBitmap(buffer) }.getOrNull() ?: return
        val pixels = IntArray(width * height)
        frame.getPixels(pixels, 0, width, 0, 0, width, height)
        val glow = withContext(Dispatchers.Default) { glowBitmap(pixels, width, height) }
        previous = current
        current = glow.asImageBitmap()
        fade.snapTo(0f)
        fade.animateTo(1f, tween(GLOW_FADE_MS, easing = LinearEasing))
    }
}

/** Behind a video whose shape is [aspect] (width / height), fitted and centred in this space. */
@Composable
internal fun AmbientGlow(state: AmbientGlowState, aspect: Float?, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val a = aspect?.takeIf { it > 0f } ?: return@Canvas
        val fitWidth: Float
        val fitHeight: Float
        if (size.width / size.height > a) {
            fitHeight = size.height
            fitWidth = size.height * a
        } else {
            fitWidth = size.width
            fitHeight = size.width / a
        }
        // The padded picture spans the video plus the same share of padding on each side.
        val w = fitWidth * (1f + 2f * PAD_X)
        val h = fitHeight * (1f + 2f * PAD_Y)
        val offset = IntOffset(((size.width - w) / 2f).roundToInt(), ((size.height - h) / 2f).roundToInt())
        val dstSize = IntSize(w.roundToInt(), h.roundToInt())
        val p = state.fade.value
        state.previous?.let {
            if (p < 1f) drawImage(it, dstOffset = offset, dstSize = dstSize, alpha = GLOW_ALPHA * (1f - p), filterQuality = FilterQuality.Low)
        }
        state.current?.let {
            drawImage(it, dstOffset = offset, dstSize = dstSize, alpha = GLOW_ALPHA * p, filterQuality = FilterQuality.Low)
        }
    }
}

/**
 * The tiny frame centred on a transparent margin, then blurred (three box passes ≈ Gaussian) on
 * premultiplied colours, so the glow fades out evenly instead of darkening at its edge.
 */
private fun glowBitmap(frame: IntArray, width: Int, height: Int): Bitmap {
    val padX = (width * PAD_X).roundToInt().coerceAtLeast(BLUR_EXTENT)
    val padY = (height * PAD_Y).roundToInt().coerceAtLeast(BLUR_EXTENT)
    val w = width + 2 * padX
    val h = height + 2 * padY
    val a = FloatArray(w * h)
    val r = FloatArray(w * h)
    val g = FloatArray(w * h)
    val b = FloatArray(w * h)
    for (y in 0 until height) {
        for (x in 0 until width) {
            val p = frame[y * width + x]
            val i = (y + padY) * w + x + padX
            a[i] = 1f
            r[i] = ((p shr 16) and 0xFF) / 255f
            g[i] = ((p shr 8) and 0xFF) / 255f
            b[i] = (p and 0xFF) / 255f
        }
    }
    repeat(BLUR_PASSES) {
        for (channel in arrayOf(a, r, g, b)) {
            boxBlur(channel, w, h, BLUR_RADIUS, horizontal = true)
            boxBlur(channel, w, h, BLUR_RADIUS, horizontal = false)
        }
    }
    val out = IntArray(w * h)
    for (i in out.indices) {
        val coverage = a[i]
        if (coverage <= 0.002f) continue
        // Un-premultiply, and lift the colours a touch so the glow reads on black. The glow is
        // boosted so it's strong right at the video's edge and fades from there.
        fun c(v: Float) = ((v / coverage) * GLOW_LIFT).coerceIn(0f, 1f).times(255f).roundToInt()
        val alpha = (coverage * GLOW_BOOST).coerceIn(0f, 1f)
        out[i] = ((alpha * 255f).roundToInt() shl 24) or (c(r[i]) shl 16) or (c(g[i]) shl 8) or c(b[i])
    }
    return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
}

/** One running-sum box blur pass along rows or columns, in place. */
private fun boxBlur(data: FloatArray, w: Int, h: Int, radius: Int, horizontal: Boolean) {
    val lines = if (horizontal) h else w
    val length = if (horizontal) w else h
    val line = FloatArray(length)
    val span = 2 * radius + 1
    for (l in 0 until lines) {
        for (k in 0 until length) line[k] = data[if (horizontal) l * w + k else k * w + l]
        var sum = 0f
        for (k in -radius..radius) sum += line[k.coerceIn(0, length - 1)]
        for (k in 0 until length) {
            data[if (horizontal) l * w + k else k * w + l] = sum / span
            sum += line[(k + radius + 1).coerceAtMost(length - 1)] - line[(k - radius).coerceAtLeast(0)]
        }
    }
}

/** Width of the sampled frame, in pixels. */
private const val SAMPLE_WIDTH = 32

/** How far the glow reaches past the video's sides, as a share of the video's width… */
private const val PAD_X = 0.3f

/** …and past its top and bottom, as a share of its height. */
private const val PAD_Y = 0.9f

private const val BLUR_RADIUS = 4
private const val BLUR_PASSES = 3

/** Three passes of [BLUR_RADIUS] reach about this far; the margin is never smaller. */
private const val BLUR_EXTENT = BLUR_RADIUS * BLUR_PASSES + 1

private const val GLOW_ALPHA = 0.85f
private const val GLOW_BOOST = 1.8f
private const val GLOW_LIFT = 1.15f
private const val GLOW_FADE_MS = 500

/** How often a playing video's glow follows the picture (ms); paused, it checks less often. */
internal const val GLOW_SAMPLE_MS = 450L
internal const val GLOW_PAUSED_SAMPLE_MS = 1_200L
