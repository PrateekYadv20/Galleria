package com.prateek.galleria.ui.viewer

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.prateek.galleria.data.model.Media
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Taking a screenshot of a video frame needs MediaStore's folders (Android 10+). */
val canScreenshotVideos: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

/** The frame of [media] at [positionMs], at the video's own size (not the screen's). */
suspend fun captureVideoFrame(context: Context, media: Media, positionMs: Long): Bitmap? = withContext(Dispatchers.IO) {
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, media.uri)
        retriever.getFrameAtTime(positionMs.coerceAtLeast(0L) * 1000, MediaMetadataRetriever.OPTION_CLOSEST)
    } catch (_: RuntimeException) {
        null
    } finally {
        retriever.release()
    }
}

/**
 * Saves [frame] as a PNG where the phone keeps its own screenshots, or in Pictures/Screenshots
 * when it has no such folder. Returns false if it couldn't be saved.
 */
@RequiresApi(Build.VERSION_CODES.Q)
suspend fun saveScreenshot(context: Context, frame: Bitmap): Boolean = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val now = System.currentTimeMillis()
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, "Screenshot_${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(now))}.png")
        put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
        put(MediaStore.MediaColumns.RELATIVE_PATH, screenshotsFolder(context))
        put(MediaStore.MediaColumns.DATE_TAKEN, now)
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    val uri = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return@withContext false
    val written = runCatching {
        resolver.openOutputStream(uri)!!.use { out -> check(frame.compress(Bitmap.CompressFormat.PNG, 100, out)) }
    }.isSuccess
    if (!written) {
        runCatching { resolver.delete(uri, null, null) }
        return@withContext false
    }
    resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
    true
}

/**
 * The phone's own screenshots folder: where its newest screenshot is (DCIM/Screenshots on some
 * phones, Pictures/Screenshots on others), or an empty one Android has made; otherwise
 * Pictures/Screenshots, which Galleria then makes.
 */
@RequiresApi(Build.VERSION_CODES.Q)
private fun screenshotsFolder(context: Context): String {
    val path = MediaStore.MediaColumns.RELATIVE_PATH
    runCatching {
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(path),
            "$path LIKE ?",
            arrayOf("%Screenshots/"),
            "${MediaStore.MediaColumns.DATE_ADDED} DESC",
        )?.use { c ->
            while (c.moveToNext()) {
                val folder = c.getString(0) ?: continue
                if (folder.isTopLevelScreenshots()) return folder
            }
        }
    }
    for (top in listOf(Environment.DIRECTORY_DCIM, Environment.DIRECTORY_PICTURES)) {
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(top), "Screenshots")
        if (runCatching { dir.isDirectory }.getOrDefault(false)) return "$top/Screenshots/"
    }
    return "${Environment.DIRECTORY_PICTURES}/Screenshots/"
}

/** "DCIM/Screenshots/" or "Pictures/Screenshots/", not some app's own Screenshots folder deeper down. */
internal fun String.isTopLevelScreenshots(): Boolean {
    val parts = trimEnd('/').split('/')
    return parts.size == 2 &&
        parts[1].equals("Screenshots", ignoreCase = true) &&
        (parts[0].equals("DCIM", ignoreCase = true) || parts[0].equals("Pictures", ignoreCase = true))
}

/**
 * The screenshot animation, like the phone's own: the frame, exactly where and as big as the
 * video shows on screen, dips back as a card with rounded corners, shrinks away to the bottom-left
 * corner and slides off the left edge. Nothing stays on screen; [onFinished] runs once it is gone.
 */
@Composable
fun BoxScope.ScreenshotAnimation(frame: ImageBitmap, key: Int, onFinished: () -> Unit) {
    val time = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        time.animateTo(SHOT_TOTAL_MS, tween(SHOT_TOTAL_MS.toInt(), easing = LinearEasing))
        onFinished()
    }
    val corner = 28.dp
    BoxWithConstraints(Modifier.matchParentSize()) {
        val screenW = constraints.maxWidth.toFloat()
        val screenH = constraints.maxHeight.toFloat()
        // The video's own shape, fitted to the screen like the player shows it.
        val ratio = frame.width.toFloat() / frame.height.coerceAtLeast(1)
        val cardW = if (ratio > screenW / screenH) screenW else screenH * ratio
        val cardH = cardW / ratio
        val left = (screenW - cardW) / 2f
        val top = (screenH - cardH) / 2f
        // Small enough to read as a thumbnail: within 30% of the width and 26% of the height.
        val thumbScale = minOf(THUMB_WIDTH * screenW / cardW, THUMB_HEIGHT * screenH / cardH)
        val density = LocalDensity.current
        Box(
            Modifier
                .size(with(density) { cardW.toDp() }, with(density) { cardH.toDp() })
                .graphicsLayer {
                    val t = time.value
                    // 1: the frame dips back a little, corners rounding.
                    val dip = phase(t, 0f, SHOT_DIP_MS, Settle)
                    // 2: it shrinks into the bottom-left corner.
                    val shrink = phase(t, SHOT_DIP_MS, SHOT_SHRUNK_MS, Settle)
                    // 3: straight off the left edge, without stopping there.
                    val away = phase(t, SHOT_SHRUNK_MS + SHOT_PAUSE_MS, SHOT_TOTAL_MS, Leave)
                    val scale = 1f + (DIP_SCALE - 1f) * dip + (thumbScale - DIP_SCALE) * shrink
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = scale
                    scaleY = scale
                    // The card's top-left corner on screen: centred on the video while dipping,
                    // then out to the thumbnail's spot.
                    val dipX = left + cardW * (1f - scale) / 2f
                    val dipY = top + cardH * (1f - scale) / 2f
                    val thumbX = 16.dp.toPx()
                    val thumbY = screenH * 0.72f - cardH * scale / 2f
                    val x = dipX + (thumbX - dipX) * shrink
                    val y = dipY + (thumbY - dipY) * shrink
                    translationX = x - away * (x + cardW * scale + 24.dp.toPx())
                    translationY = y
                    shape = RoundedCornerShape(corner * dip)
                    clip = true
                    shadowElevation = 16.dp.toPx() * dip
                    alpha = 1f - 0.4f * away
                },
        ) {
            Image(frame, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
            // A soft flash as the frame is taken.
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = 0.55f * (1f - phase(time.value, 0f, SHOT_FLASH_MS, LinearEasing)) }
                    .background(Color.White),
            )
        }
    }
}

private fun phase(t: Float, from: Float, to: Float, easing: androidx.compose.animation.core.Easing): Float =
    easing.transform(((t - from) / (to - from)).coerceIn(0f, 1f))

private val Settle = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val Leave = CubicBezierEasing(0.4f, 0f, 1f, 1f)
private const val DIP_SCALE = 0.9f
private const val THUMB_WIDTH = 0.30f
private const val THUMB_HEIGHT = 0.26f
private const val SHOT_FLASH_MS = 180f
private const val SHOT_DIP_MS = 160f
private const val SHOT_SHRUNK_MS = 560f
private const val SHOT_PAUSE_MS = 40f
private const val SHOT_TOTAL_MS = 900f
