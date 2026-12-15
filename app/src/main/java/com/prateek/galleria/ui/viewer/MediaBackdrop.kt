package com.prateek.galleria.ui.viewer

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.scale
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.data.settings.MediaBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * "Media Background": what fills the screen around fullscreen media (the bars beside a
 * landscape photo, the space around a zoomed-out video).
 *
 * - [MediaBackground.BLUR]: the media's colours run top to bottom as a smooth gradient.
 *
 * It changes with the page, crossfading. [MediaBackground.DEFAULT] draws nothing (plain black),
 * and neither does a page [skip] picks (videos, with "Ambient Glow" on).
 */
@Composable
fun MediaBackdrop(media: Media?, style: MediaBackground, skip: (Media) -> Boolean, modifier: Modifier = Modifier) {
    if (style == MediaBackground.DEFAULT || media == null) return
    Crossfade(
        targetState = media,
        animationSpec = tween(BACKDROP_FADE_MS),
        modifier = modifier,
        label = "media-backdrop",
    ) { shown ->
        if (skip(shown)) return@Crossfade
        when (style) {
            MediaBackground.BLUR -> GradientBackdrop(shown, key = "${shown.id}:${shown.dateModified}")
            MediaBackground.DEFAULT -> Unit
        }
    }
}

/**
 * The Blur background for any picture Coil can load ([data]: a [Media], a drawable resource…):
 * its colours top to bottom, dimmed. [key] says when [data] is a different picture.
 */
@Composable
fun GradientBackdrop(data: Any, key: Any, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val colors by produceState<List<Color>?>(null, key) {
        value = withContext(Dispatchers.IO) {
            val request = ImageRequest.Builder(context)
                .data(data)
                .size(LOW_RES_PX * 2)
                .allowHardware(false)
                .memoryCachePolicy(CachePolicy.DISABLED)
                .build()
            val image = SingletonImageLoader.get(context).execute(request).image ?: return@withContext null
            runCatching { gradientColors(image.toBitmap()) }.getOrNull()
        }
    }
    val bands = colors ?: return
    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(bands.map { lerp(it, Color.Black, GRADIENT_DIM) })),
    )
}

/** The picture's colours from top to bottom: each band of rows, averaged. */
private fun gradientColors(source: Bitmap): List<Color> {
    val small = source.scale(SAMPLE_WIDTH, SAMPLE_HEIGHT)
    val pixels = IntArray(SAMPLE_WIDTH * SAMPLE_HEIGHT)
    small.getPixels(pixels, 0, SAMPLE_WIDTH, 0, 0, SAMPLE_WIDTH, SAMPLE_HEIGHT)
    if (small !== source) small.recycle()
    val rowsPerBand = SAMPLE_HEIGHT / GRADIENT_BANDS
    return List(GRADIENT_BANDS) { band ->
        var r = 0L
        var g = 0L
        var b = 0L
        val from = band * rowsPerBand * SAMPLE_WIDTH
        val to = from + rowsPerBand * SAMPLE_WIDTH
        for (i in from until to) {
            val p = pixels[i]
            r += (p shr 16) and 0xFF
            g += (p shr 8) and 0xFF
            b += p and 0xFF
        }
        val n = (to - from).toFloat() * 255f
        Color(r / n, g / n, b / n)
    }
}

private const val GRADIENT_DIM = 0.3f
private const val LOW_RES_PX = 24
private const val SAMPLE_WIDTH = 12
private const val SAMPLE_HEIGHT = 30
private const val GRADIENT_BANDS = 5
private const val BACKDROP_FADE_MS = 350
