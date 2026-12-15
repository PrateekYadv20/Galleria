package com.prateek.galleria.image

import android.graphics.Bitmap
import android.net.Uri
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.os.Build
import androidx.annotation.RequiresApi
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.map.Mapper
import coil3.request.Options
import coil3.request.bitmapConfig
import coil3.size.pxOrElse
import com.prateek.galleria.data.model.Media
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * Grid thumbnails come from the system thumbnail cache (`ContentResolver.loadThumbnail`,
 * Android 10+). This is the same cache the system photo picker uses, so it is usually already
 * warm and avoids decoding full-size photos or extracting video frames ourselves.
 *
 * Like Google Photos keeps a fast first scroll smooth:
 * - a tile scrolled away before its thumbnail arrives cancels the system's work for it (on a
 *   first run the system may still be generating thumbnails, which is the slow part), so the
 *   tiles on screen get the threads;
 * - the thumbnail is handed over as a hardware bitmap, uploaded to the GPU here on a background
 *   thread instead of on the render thread the first time the tile is drawn.
 */
@RequiresApi(Build.VERSION_CODES.Q)
class ThumbnailFetcher(
    private val media: Media,
    private val options: Options,
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val asked = thumbnailRequestSize(
            options.size.width.pxOrElse { DEFAULT_SIZE }.coerceAtLeast(1),
            options.size.height.pxOrElse { DEFAULT_SIZE }.coerceAtLeast(1),
            media.width,
            media.height,
        )
        val width = asked.first
        val height = asked.second
        val signal = CancellationSignal()
        val cancel = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
            if (cause is CancellationException) signal.cancel()
        }
        val loaded = try {
            options.context.contentResolver.loadThumbnail(media.uri, android.util.Size(width, height), signal)
        } catch (_: OperationCanceledException) {
            throw CancellationException("Thumbnail no longer needed")
        } finally {
            cancel?.dispose()
        }
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && options.bitmapConfig == Bitmap.Config.HARDWARE) {
            loaded.copy(Bitmap.Config.HARDWARE, false)?.also { loaded.recycle() } ?: loaded
        } else {
            loaded
        }
        return ImageFetchResult(
            image = bitmap.asImage(),
            isSampled = true,
            dataSource = DataSource.DISK,
        )
    }

    private companion object {
        const val DEFAULT_SIZE = 384
    }
}

class ThumbnailFetcherFactory : Fetcher.Factory<Media> {
    override fun create(data: Media, options: Options, imageLoader: ImageLoader): Fetcher? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !data.isLocked) ThumbnailFetcher(data, options) else null
}

/**
 * Before Android 10 there is no loadThumbnail: hand the content Uri to Coil's normal decoders.
 * Lock Folder files aren't in MediaStore at all, so theirs are always decoded from the file.
 */
class LegacyThumbnailMapper : Mapper<Media, Uri> {
    override fun map(data: Media, options: Options): Uri? =
        if (data.isLocked || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) data.uri else null
}

class MediaKeyer : Keyer<Media> {
    override fun key(data: Media, options: Options): String = "media:${data.id}:${data.dateModified}"
}

/**
 * The size to ask the system for a thumbnail of media [mediaWidth] × [mediaHeight] when
 * [width] × [height] is wanted. Asked for more than the media has (a small video's full-screen
 * preview), some phones hand back the picture at its own size in the middle of a bigger, empty
 * bitmap, which then shows small until the video starts. So never more than the media itself.
 */
internal fun thumbnailRequestSize(width: Int, height: Int, mediaWidth: Int, mediaHeight: Int): Pair<Int, Int> =
    if (mediaWidth in 1..width && mediaHeight in 1..height) mediaWidth to mediaHeight else width to height
